package com.sgu.app.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.sgu.app.MainActivity
import com.sgu.app.R
import com.sgu.app.navigation.SguRoute
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.sgu.app.core.di.ApplicationScope
import com.sgu.app.core.network.RegisterDeviceRequest
import com.sgu.app.core.network.SguApiClient
import com.sgu.app.core.network.TokenStorage
import com.sgu.app.core.network.registerDevice
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * Handles incoming Firebase Cloud Messaging (FCM) push notifications and token refreshes
 * for SGU / Campus Hub (`https://ro2ya-tech.com/api/v1/devices`).
 */
@AndroidEntryPoint
class SguFirebaseMessagingService : FirebaseMessagingService() {

    @Inject
    lateinit var tokenStorage: TokenStorage

    @Inject
    lateinit var apiClient: SguApiClient

    @Inject
    @ApplicationScope
    lateinit var appScope: CoroutineScope

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        SguPushTokenManager.saveToken(applicationContext, token)
        if (!::tokenStorage.isInitialized || !::apiClient.isInitialized || !::appScope.isInitialized) return
        if (tokenStorage.getAccessToken().isNullOrBlank()) return
        val deviceUuid = SguPushTokenManager.getOrCreateDeviceUuid(applicationContext)
        appScope.launch {
            runCatching {
                apiClient.registerDevice(
                    RegisterDeviceRequest(
                        device_uuid = deviceUuid,
                        device_name = SguPushTokenManager.deviceDisplayName(),
                        platform = "android",
                        push_token = token,
                    )
                )
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        // Notify in-app state that the server pushed a real update (event-driven refresh, zero polling)
        SguServerUpdateBus.notifyUpdate(remoteMessage.data["type"] ?: "push")
        val incomingConversationId = remoteMessage.data["conversation_id"]
            ?: remoteMessage.data["conversationId"]
            ?: remoteMessage.data["chat_id"]
        if (ActiveChatTracker.isViewingConversation(incomingConversationId)) {
            Log.d("SGU_FCM", "Suppressed notification for active open chat: $incomingConversationId")
            return
        }
        ensureNotificationChannel(applicationContext)

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: getString(R.string.app_name)
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: remoteMessage.data["message"]
            ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            remoteMessage.data.forEach { (k, v) -> putExtra(k, v) }
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            (System.currentTimeMillis() and 0xFFFFFF).toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_sgu_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)
        }
    }

    companion object {
        const val CHANNEL_ID = "sgu_campus_notifications"
        private const val CHANNEL_NAME = "SGU Campus Notifications"
        private const val CHANNEL_DESC = "Messages, grades, announcements, and campus alerts"

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_HIGH,
                    ).apply {
                        description = CHANNEL_DESC
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }
    }
}

object SguPushTokenManager {
    private const val PREFS_NAME = "sgu_fcm_prefs"
    private const val KEY_FCM_TOKEN = "fcm_push_token"
    private const val KEY_DEVICE_UUID = "fcm_device_uuid"

    fun saveToken(context: Context, token: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FCM_TOKEN, token)
            .apply()
    }

    fun getSavedToken(context: Context): String? =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_FCM_TOKEN, null)

    fun getOrCreateDeviceUuid(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_UUID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "android-${UUID.randomUUID()}"
        prefs.edit().putString(KEY_DEVICE_UUID, created).apply()
        return created
    }

    fun deviceDisplayName(): String {
        val brand = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return when {
            brand.isNotBlank() && model.startsWith(brand, ignoreCase = true) -> model
            brand.isNotBlank() && model.isNotBlank() -> "$brand $model"
            model.isNotBlank() -> model
            else -> "SGU Android Device"
        }
    }

    fun fetchFcmToken(context: Context, onToken: (String, String, String) -> Unit) {
        val deviceUuid = getOrCreateDeviceUuid(context)
        val deviceName = deviceDisplayName()
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        Log.d("SGU_FCM", "Fetched real FCM token (len=${token.length}) for $deviceUuid")
                        saveToken(context, token)
                        onToken(token, deviceUuid, deviceName)
                    } else {
                        Log.w("SGU_FCM", "FirebaseMessaging returned blank token")
                    }
                }
                .addOnFailureListener { err ->
                    Log.w("SGU_FCM", "Failed to fetch FCM token: ${err.message}")
                    val cached = getSavedToken(context)
                    if (!cached.isNullOrBlank()) {
                        onToken(cached, deviceUuid, deviceName)
                    }
                }
        }.onFailure { err ->
            Log.w("SGU_FCM", "FirebaseMessaging unavailable: ${err.message}")
        }
    }
}

/**
 * Resolves FCM notification data payloads into in-app [SguRoute] targets
 * for both cold-start (onCreate) and warm-start (onNewIntent) notification taps.
 */
object SguNotificationDeepLinkRouter {
    private val _pendingRoute = MutableStateFlow<SguRoute?>(null)
    val pendingRoute: StateFlow<SguRoute?> = _pendingRoute.asStateFlow()

    fun resolveRouteFromData(data: Map<String, String?>): SguRoute? {
        fun clean(key: String): String? = data[key]?.trim()?.takeIf { it.isNotEmpty() }

        (clean("conversation_id") ?: clean("conversationId") ?: clean("chat_id"))
            ?.let { return SguRoute.ChatRoom(it) }
        (clean("service_request_id") ?: clean("request_id"))
            ?.let { return SguRoute.RequestDetail(it) }
        clean("ticket_id")?.let { return SguRoute.TicketDetail(it) }
        clean("complaint_id")?.let { return SguRoute.ComplaintsList }
        clean("announcement_id")?.let { return SguRoute.AnnouncementDetail(it) }
        clean("event_id")?.let { return SguRoute.EventDetail(it) }
        clean("post_id")?.let { return SguRoute.PostDetail(it) }
        clean("assignment_id")?.let { return SguRoute.AssignmentDetail(it) }
        clean("course_id")?.let { return SguRoute.CourseDetail(it) }

        val type = clean("type")?.lowercase() ?: return null
        return when {
            type.contains("chat") || type.contains("message") -> SguRoute.ChatList
            type.contains("service") || type.contains("request") -> SguRoute.MyRequests
            type.contains("ticket") || type.contains("support") -> SguRoute.SupportTickets
            type.contains("complaint") -> SguRoute.ComplaintsList
            type.contains("announcement") -> SguRoute.AnnouncementsFeed
            type.contains("grade") -> SguRoute.GradesOverview
            type.contains("event") -> SguRoute.EventsList
            else -> SguRoute.NotificationsCenter
        }
    }

    fun handleIntent(intent: Intent?) {
        val extras = intent?.extras ?: return
        val keys = listOf(
            "type", "conversation_id", "conversationId", "chat_id",
            "service_request_id", "request_id", "ticket_id",
            "complaint_id", "announcement_id", "event_id", "post_id",
            "assignment_id", "course_id"
        )
        val map = keys.associateWith { key -> extras.getString(key) }
        val resolved = resolveRouteFromData(map) ?: return
        _pendingRoute.value = resolved
    }

    fun consumePendingRoute(): SguRoute? {
        val current = _pendingRoute.value
        _pendingRoute.value = null
        return current
    }
}


/**
 * Tracks the currently visible open conversation (resumed on screen) so incoming FCM
 * notifications for that exact chat are suppressed — matching WhatsApp behavior.
 */
object ActiveChatTracker {
    @Volatile
    var activeConversationId: String? = null

    fun isViewingConversation(conversationId: String?): Boolean {
        val incoming = conversationId?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        val active = activeConversationId?.trim()?.takeIf { it.isNotEmpty() } ?: return false
        return incoming.equals(active, ignoreCase = true)
    }
}


/**
 * Lightweight event bus emitting whenever Firebase FCM delivers a real server-side update,
 * allowing SguAppState to run a selective delta sync without any periodic polling loops.
 */
object SguServerUpdateBus {
    private val _updates = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val updates: SharedFlow<String> = _updates.asSharedFlow()

    fun notifyUpdate(eventType: String) {
        _updates.tryEmit(eventType)
    }
}
