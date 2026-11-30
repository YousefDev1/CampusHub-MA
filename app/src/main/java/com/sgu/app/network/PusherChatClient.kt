package com.sgu.app.network

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

@Serializable
data class PusherIncomingMessage(
    val id: String = "",
    val conversation_id: String = "",
    val sender_id: String = "",
    val sender_name: String? = null,
    val sender_avatar: String? = null,
    val body: String? = null,
    val message_type: String = "text",
    val created_at: String? = null,
)

/**
 * Lightweight native OkHttp WebSocket client for Pusher Channels (Protocol v7).
 * Subscribes to `private-conversation.{conversationPublicId}` via Laravel
 * `POST /api/v1/broadcasting/auth` and streams `message.sent` events in real time.
 */
class PusherChatClient(
    private val appKey: String = PUSHER_APP_KEY,
    private val cluster: String = PUSHER_CLUSTER,
    private val authEndpoint: String = "${BackendConfig.BASE_URL.trimEnd('/')}/broadcasting/auth",
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSocket
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var webSocket: WebSocket? = null
    private var heartbeatJob: Job? = null
    private var activeConversationId: String? = null

    fun subscribe(
        conversationPublicId: String,
        accessToken: String,
        onMessage: (PusherIncomingMessage) -> Unit,
    ) {
        disconnect()
        if (conversationPublicId.isBlank() || accessToken.isBlank()) return
        activeConversationId = conversationPublicId
        val channelName = "private-conversation.$conversationPublicId"
        val wsUrl = "wss://ws-$cluster.pusher.com/app/$appKey?protocol=7&client=sgu-android&version=1.0&flash=false"

        val request = Request.Builder().url(wsUrl).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(ws: WebSocket, text: String) {
                handleFrame(
                    ws = ws,
                    rawFrame = text,
                    channelName = channelName,
                    accessToken = accessToken,
                    onMessage = onMessage,
                )
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                heartbeatJob = null
                Log.w(TAG, "Pusher WebSocket failure on $channelName: ${t.message}")
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
            }
        })

        heartbeatJob = scope.launch {
            while (isActive) {
                delay(50_000L)
                runCatching {
                    webSocket?.send("""{"event":"pusher:ping","data":{}}""")
                }
            }
        }
    }

    fun disconnect() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        activeConversationId = null
        runCatching { webSocket?.close(1000, "Leaving chat room") }
        webSocket = null
    }

    internal fun parseMessageSentPayload(rawData: String): PusherIncomingMessage? {
        return runCatching {
            json.decodeFromString(PusherIncomingMessage.serializer(), rawData)
        }.getOrNull()
    }

    private fun handleFrame(
        ws: WebSocket,
        rawFrame: String,
        channelName: String,
        accessToken: String,
        onMessage: (PusherIncomingMessage) -> Unit,
    ) {
        val root = runCatching { json.parseToJsonElement(rawFrame).jsonObject }.getOrNull() ?: return
        val eventName = root["event"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val dataElement = root["data"]
        val dataStr = dataElement?.jsonPrimitive?.contentOrNull ?: dataElement?.toString().orEmpty()

        when (eventName) {
            "pusher:connection_established" -> {
                val socketId = runCatching {
                    json.parseToJsonElement(dataStr).jsonObject["socket_id"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                if (!socketId.isNullOrBlank()) {
                    scope.launch {
                        val authSignature = authorizeChannel(socketId, channelName, accessToken)
                        if (!authSignature.isNullOrBlank()) {
                            val subFrame = buildJsonObject {
                                put("event", "pusher:subscribe")
                                put("data", buildJsonObject {
                                    put("auth", authSignature)
                                    put("channel", channelName)
                                })
                            }.toString()
                            ws.send(subFrame)
                            Log.d(TAG, "Subscribed to Pusher channel $channelName")
                        }
                    }
                }
            }
            "pusher:ping" -> {
                ws.send("""{"event":"pusher:pong","data":{}}""")
            }
            "message.sent", ".message.sent" -> {
                val msg = parseMessageSentPayload(dataStr)
                if (msg != null && msg.id.isNotBlank()) {
                    onMessage(msg)
                }
            }
        }
    }

    private fun authorizeChannel(
        socketId: String,
        channelName: String,
        accessToken: String,
    ): String? {
        return runCatching {
            val payload = buildJsonObject {
                put("socket_id", socketId)
                put("channel_name", channelName)
            }.toString()
            val req = Request.Builder()
                .url(authEndpoint)
                .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    Log.w(TAG, "Broadcasting auth failed (${resp.code}) for $channelName")
                    return@use null
                }
                val body = resp.body?.string().orEmpty()
                val obj: JsonObject = json.parseToJsonElement(body).jsonObject
                obj["auth"]?.jsonPrimitive?.contentOrNull
                    ?: obj["data"]?.jsonObject?.get("auth")?.jsonPrimitive?.contentOrNull
            }
        }.getOrNull()
    }

    companion object {
        private const val TAG = "SGU_PUSHER"
        const val PUSHER_APP_KEY = "88321de31184cf847d98"
        const val PUSHER_CLUSTER = "eu"
    }
}
