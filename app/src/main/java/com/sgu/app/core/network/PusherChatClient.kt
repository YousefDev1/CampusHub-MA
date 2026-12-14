package com.sgu.app.core.network

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
    val id: FlexibleId = "",
    val conversation_id: FlexibleId = "",
    val sender_id: FlexibleId = "",
    val sender_name: String? = null,
    val sender_avatar: String? = null,
    val body: String? = null,
    val message_type: String = "text",
    val attachments: List<MessageAttachmentDto> = emptyList(),
    val created_at: String? = null,
)

/**
 * Lightweight native OkHttp WebSocket client for Pusher Channels (Protocol v7).
 * Subscribes to `private-conversation.{conversationPublicId}` via Laravel
 * `POST /api/v1/broadcasting/auth` and streams `message.sent` events in real time.
 *
 * Supports dynamic Pusher key/cluster configuration, automatic exponential-backoff
 * reconnection on unexpected drops while subscribed, and [close] for lifecycle cleanup.
 */
class PusherChatClient(
    private val appKey: String = PUSHER_APP_KEY,
    private val cluster: String = PUSHER_CLUSTER,
    private val authEndpoint: String = "${BackendConfig.BASE_URL.trimEnd('/')}/broadcasting/auth",
    private val configProvider: (() -> Pair<String?, String?>)? = null,
    private val wsUrlBuilder: ((appKey: String, cluster: String) -> String)? = null,
    baseClient: OkHttpClient = SharedHttpClient.baseClient,
    private val reconnectBaseDelayMs: Long = DEFAULT_RECONNECT_BASE_DELAY_MS,
    private val reconnectMaxDelayMs: Long = DEFAULT_RECONNECT_MAX_DELAY_MS,
    private val isNetworkAvailable: () -> Boolean = { true },
    private val tokenProvider: (() -> String?)? = null,
    private val refreshAccessToken: (suspend () -> String?)? = null,
) {
    private data class ChannelSubscription(
        val conversationPublicId: String,
        val channelName: String,
        val accessToken: String,
        val onMessage: (PusherIncomingMessage) -> Unit,
    )

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    private val wsClient = baseClient.newBuilder()
        .readTimeout(0, TimeUnit.MILLISECONDS) // Required for persistent WebSocket
        .pingInterval(30, TimeUnit.SECONDS)
        .build()

    // Bounded HTTP client for /broadcasting/auth so channel auth cannot hang indefinitely on weak networks.
    private val authHttpClient = baseClient.newBuilder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val stateLock = Any()

    @Volatile
    private var configuredAppKey: String? = null

    @Volatile
    private var configuredCluster: String? = null

    @Volatile
    private var closed: Boolean = false

    private var shouldStayConnected: Boolean = false
    private var reconnectAttempt: Int = 0
    private var currentSocketId: String? = null
    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private val activeSubscriptions = LinkedHashMap<String, ChannelSubscription>()

    /**
     * Dynamically updates the Pusher app key and/or cluster (e.g. from `/platform/settings`),
     * taking effect on the next connection or reconnect while preserving safe defaults.
     */
    fun updateConfig(appKey: String? = null, cluster: String? = null) {
        if (!appKey.isNullOrBlank()) {
            configuredAppKey = appKey.trim()
        }
        if (!cluster.isNullOrBlank()) {
            configuredCluster = cluster.trim()
        }
    }

    internal fun currentAppKey(): String {
        val dynamic = configProvider?.invoke()?.first?.takeIf { it.isNotBlank() }
        return dynamic
            ?: configuredAppKey?.takeIf { it.isNotBlank() }
            ?: appKey.ifBlank { PUSHER_APP_KEY }
    }

    internal fun currentCluster(): String {
        val dynamic = configProvider?.invoke()?.second?.takeIf { it.isNotBlank() }
        return dynamic
            ?: configuredCluster?.takeIf { it.isNotBlank() }
            ?: cluster.ifBlank { PUSHER_CLUSTER }
    }

    internal fun buildWebSocketUrl(): String {
        val resolvedKey = currentAppKey()
        val resolvedCluster = currentCluster()
        return wsUrlBuilder?.invoke(resolvedKey, resolvedCluster)
            ?: "wss://ws-$resolvedCluster.pusher.com/app/$resolvedKey?protocol=7&client=sgu-android&version=1.0&flash=false"
    }

    internal fun computeBackoffDelayMs(attempt: Int): Long {
        val safeAttempt = attempt.coerceIn(0, 20)
        val multiplier = 1L shl safeAttempt
        return (reconnectBaseDelayMs * multiplier).coerceAtMost(reconnectMaxDelayMs)
    }

    internal fun isScopeActive(): Boolean = scope.isActive

    internal fun activeChannelCount(): Int = synchronized(stateLock) { activeSubscriptions.size }

    fun subscribe(
        conversationPublicId: String,
        accessToken: String,
        onMessage: (PusherIncomingMessage) -> Unit,
    ) {
        if (closed || conversationPublicId.isBlank() || accessToken.isBlank()) {
            return
        }
        val channelName = "private-conversation.$conversationPublicId"
        val sub = ChannelSubscription(
            conversationPublicId = conversationPublicId,
            channelName = channelName,
            accessToken = accessToken,
            onMessage = onMessage,
        )
        var existingOpenSocket: WebSocket? = null
        var openSocketId: String? = null
        synchronized(stateLock) {
            if (closed) return
            activeSubscriptions[channelName] = sub
            shouldStayConnected = true
            reconnectAttempt = 0
            val ws = webSocket
            val sid = currentSocketId
            if (ws != null && !sid.isNullOrBlank()) {
                existingOpenSocket = ws
                openSocketId = sid
            } else if (ws == null) {
                connectLocked()
            }
        }
        val wsToSub = existingOpenSocket
        val sidToSub = openSocketId
        if (wsToSub != null && !sidToSub.isNullOrBlank()) {
            scope.launch {
                authorizeAndSubscribeChannel(wsToSub, sidToSub, sub)
            }
        }
    }

    fun unsubscribe(conversationPublicId: String) {
        if (conversationPublicId.isBlank()) return
        val channelName = "private-conversation.$conversationPublicId"
        var socketToSend: WebSocket? = null
        synchronized(stateLock) {
            activeSubscriptions.remove(channelName)
            if (activeSubscriptions.isEmpty()) {
                disconnectLocked()
            } else {
                socketToSend = webSocket
            }
        }
        socketToSend?.let { ws ->
            val unsubFrame = buildJsonObject {
                put("event", "pusher:unsubscribe")
                put("data", buildJsonObject {
                    put("channel", channelName)
                })
            }.toString()
            runCatching { ws.send(unsubFrame) }
        }
    }

    fun onNetworkRestored() {
        synchronized(stateLock) {
            if (!closed && shouldStayConnected && activeSubscriptions.isNotEmpty() && webSocket == null && isNetworkAvailable()) {
                reconnectAttempt = 0
                reconnectJob?.cancel()
                reconnectJob = null
                connectLocked()
            }
        }
    }

    fun disconnect() {
        synchronized(stateLock) {
            disconnectLocked()
        }
    }

    /**
     * Permanently shuts down the client, closes any active WebSocket, and cancels the coroutine scope.
     */
    fun close() {
        synchronized(stateLock) {
            closed = true
            disconnectLocked()
        }
        scope.cancel()
    }

    private fun disconnectLocked() {
        shouldStayConnected = false
        reconnectAttempt = 0
        currentSocketId = null
        reconnectJob?.cancel()
        reconnectJob = null
        activeSubscriptions.clear()
        val existingSocket = webSocket
        webSocket = null
        if (existingSocket != null) {
            runCatching { existingSocket.close(1000, "Leaving chat room") }
        }
    }

    private fun connectLocked() {
        if (closed || !shouldStayConnected || activeSubscriptions.isEmpty() || !isNetworkAvailable()) return

        reconnectJob?.cancel()
        reconnectJob = null
        currentSocketId = null

        val previousSocket = webSocket
        webSocket = null
        if (previousSocket != null) {
            runCatching { previousSocket.close(1000, "Reconnecting") }
        }

        val wsUrl = buildWebSocketUrl()
        val request = Request.Builder().url(wsUrl).build()
        val createdSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val isCurrent = synchronized(stateLock) { webSocket === this@PusherChatClient.webSocket && !closed }
                if (!isCurrent) return
                handleFrame(ws = webSocket, rawFrame = text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val channelSummary: String
                synchronized(stateLock) {
                    if (webSocket !== this@PusherChatClient.webSocket) return
                    currentSocketId = null
                    this@PusherChatClient.webSocket = null
                    channelSummary = activeSubscriptions.keys.joinToString(",")
                    if (!closed && shouldStayConnected && activeSubscriptions.isNotEmpty()) {
                        scheduleReconnectLocked()
                    }
                }
                logWarn("Pusher WebSocket failure on [$channelSummary]: ${t.message}")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                val safeCode = if (code in 1000..4999 && code != 1005 && code != 1006 && code != 1015) code else 1000
                runCatching { webSocket.close(safeCode, reason) }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                synchronized(stateLock) {
                    if (webSocket !== this@PusherChatClient.webSocket) return
                    currentSocketId = null
                    this@PusherChatClient.webSocket = null
                    if (!closed && shouldStayConnected && activeSubscriptions.isNotEmpty()) {
                        scheduleReconnectLocked()
                    }
                }
            }
        })
        webSocket = createdSocket
    }

    private fun scheduleReconnectLocked() {
        if (closed || !shouldStayConnected || activeSubscriptions.isEmpty() || !isNetworkAvailable()) return
        if (reconnectJob?.isActive == true) return
        val baseDelayMs = computeBackoffDelayMs(reconnectAttempt)
        val jitterMs = (baseDelayMs * 0.2 * Math.random()).toLong()
        reconnectAttempt++
        reconnectJob = scope.launch {
            delay(baseDelayMs + jitterMs)
            synchronized(stateLock) {
                if (!closed && shouldStayConnected && activeSubscriptions.isNotEmpty() && webSocket == null && isNetworkAvailable()) {
                    connectLocked()
                }
            }
        }
    }

    internal fun parseMessageSentPayload(rawData: String): PusherIncomingMessage? {
        return runCatching {
            json.decodeFromString(PusherIncomingMessage.serializer(), rawData)
        }.getOrNull()
    }

    private fun handleFrame(
        ws: WebSocket,
        rawFrame: String,
    ) {
        val root = runCatching { json.parseToJsonElement(rawFrame).jsonObject }.getOrNull() ?: return
        val eventName = root["event"]?.jsonPrimitive?.contentOrNull.orEmpty()
        val channelInFrame = root["channel"]?.jsonPrimitive?.contentOrNull
        val dataElement = root["data"]
        val dataStr = dataElement?.jsonPrimitive?.contentOrNull ?: dataElement?.toString().orEmpty()

        when (eventName) {
            "pusher:connection_established" -> {
                val socketId = runCatching {
                    json.parseToJsonElement(dataStr).jsonObject["socket_id"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                if (!socketId.isNullOrBlank()) {
                    val subscriptions = synchronized(stateLock) {
                        if (ws !== webSocket || closed || !shouldStayConnected) emptyList()
                        else {
                            currentSocketId = socketId
                            activeSubscriptions.values.toList()
                        }
                    }
                    if (subscriptions.isNotEmpty()) {
                        scope.launch {
                            var subscribedAny = false
                            for (sub in subscriptions) {
                                if (authorizeAndSubscribeChannel(ws, socketId, sub)) {
                                    subscribedAny = true
                                }
                            }
                            if (subscribedAny) {
                                synchronized(stateLock) {
                                    if (ws === webSocket) {
                                        reconnectAttempt = 0
                                    }
                                }
                            }
                        }
                    }
                }
            }
            "pusher:subscription_succeeded" -> {
                synchronized(stateLock) {
                    if (ws === webSocket) {
                        reconnectAttempt = 0
                    }
                }
            }
            "pusher:ping" -> {
                ws.send("""{"event":"pusher:pong","data":{}}""")
            }
            "message.sent", ".message.sent" -> {
                val msg = parseMessageSentPayload(dataStr)
                if (msg != null && msg.id.isNotBlank()) {
                    val targets = synchronized(stateLock) {
                        if (ws !== webSocket || closed) emptyList()
                        else if (!channelInFrame.isNullOrBlank()) {
                            listOfNotNull(activeSubscriptions[channelInFrame])
                        } else if (msg.conversation_id.isNotBlank()) {
                            val expectedChannel = "private-conversation.${msg.conversation_id}"
                            listOfNotNull(activeSubscriptions[expectedChannel])
                        } else {
                            emptyList()
                        }
                    }
                    targets.forEach { it.onMessage(msg) }
                }
            }
        }
    }

    private suspend fun authorizeAndSubscribeChannel(
        ws: WebSocket,
        socketId: String,
        sub: ChannelSubscription,
    ): Boolean {
        val stillValid = synchronized(stateLock) {
            ws === webSocket && !closed && shouldStayConnected &&
                activeSubscriptions.containsKey(sub.channelName)
        }
        if (!stillValid) return false
        val liveToken = tokenProvider?.invoke()?.takeIf { it.isNotBlank() } ?: sub.accessToken
        val authResult = authorizeChannel(socketId, sub.channelName, liveToken)
        val refresher = refreshAccessToken
        val authSignature = when {
            authResult.signature != null -> authResult.signature
            authResult.httpCode == 401 && refresher != null -> {
                val refreshed = runCatching { refresher.invoke() }.getOrNull()
                if (!refreshed.isNullOrBlank()) {
                    authorizeChannel(socketId, sub.channelName, refreshed).signature
                } else {
                    null
                }
            }
            else -> null
        }
        if (authSignature.isNullOrBlank()) {
            if (authResult.httpCode != 403) {
                synchronized(stateLock) {
                    if (ws === webSocket && shouldStayConnected && !closed) {
                        scheduleReconnectLocked()
                    }
                }
            }
            return false
        }
        val subFrame = buildJsonObject {
            put("event", "pusher:subscribe")
            put("data", buildJsonObject {
                put("auth", authSignature)
                put("channel", sub.channelName)
            })
        }.toString()
        return if (ws.send(subFrame)) {
            logDebug("Subscribed to Pusher channel ${sub.channelName}")
            true
        } else {
            false
        }
    }

    private data class ChannelAuthResult(val signature: String?, val httpCode: Int?)

    private fun authorizeChannel(
        socketId: String,
        channelName: String,
        accessToken: String,
    ): ChannelAuthResult {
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
            authHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    logWarn("Broadcasting auth failed (${resp.code}) for $channelName")
                    return@use ChannelAuthResult(null, resp.code)
                }
                val body = resp.body?.string().orEmpty()
                val obj: JsonObject = json.parseToJsonElement(body).jsonObject
                val sig = obj["auth"]?.jsonPrimitive?.contentOrNull
                    ?: obj["data"]?.jsonObject?.get("auth")?.jsonPrimitive?.contentOrNull
                ChannelAuthResult(sig, resp.code)
            }
        }.getOrElse { ChannelAuthResult(null, null) }
    }

    private fun logDebug(message: String) {
        runCatching { Log.d(TAG, message) }
    }

    private fun logWarn(message: String) {
        runCatching { Log.w(TAG, message) }
    }

    companion object {
        private const val TAG = "SGU_PUSHER"
        const val DEFAULT_RECONNECT_BASE_DELAY_MS = 1_000L
        const val DEFAULT_RECONNECT_MAX_DELAY_MS = 30_000L
        const val PUSHER_APP_KEY = "88321de31184cf847d98"
        const val PUSHER_CLUSTER = "eu"
    }
}
