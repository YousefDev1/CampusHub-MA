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
import com.sgu.app.core.model.NotificationItem
import com.sgu.app.navigation.SguRoute
import kotlinx.coroutines.flow.*
import java.util.UUID
import com.sgu.app.core.di.ApplicationScope
import com.sgu.app.core.network.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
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
        private const val CHANNEL_NAME = "Campus Hub Notifications"
        private const val CHANNEL_DESC = "Announcements, grades, events, and campus alerts"

        fun showSystemNotification(
            context: Context,
            notificationId: Int,
            title: String,
            body: String,
            extras: Map<String, String> = emptyMap(),
        ) {
            ensureNotificationChannel(context)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                extras.forEach { (k, v) -> putExtra(k, v) }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                notificationId and 0xFFFFFF,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_sgu_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            runCatching {
                NotificationManagerCompat.from(context).notify(notificationId, notification)
            }
        }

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

        clean("announcement_id")?.let { return SguRoute.AnnouncementDetail(it) }
        clean("event_id")?.let { return SguRoute.EventDetail(it) }
        clean("course_id")?.let { return SguRoute.CourseDetail(it) }

        val type = clean("type")?.lowercase() ?: return null
        return when {
            type.contains("announcement") -> SguRoute.AnnouncementsFeed
            type.contains("grade") -> SguRoute.GradesOverview
            type.contains("event") -> SguRoute.EventsList
            else -> SguRoute.NotificationsCenter
        }
    }

    fun handleIntent(intent: Intent?) {
        val extras = intent?.extras ?: return
        val keys = listOf(
            "type", "announcement_id", "event_id", "course_id"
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

/**
 * Posts local Android system notifications whenever new unread server notifications
 * arrive (works reliably even when FCM server credentials are not configured).
 * First sync for a user seeds known IDs so historical notifications never spam on login.
 */
object CampusLocalNotifier {
    private const val PREFS_NAME = "campus_local_notif_prefs"

    fun notifyNewServerNotifications(
        context: Context,
        userId: String,
        notifications: List<NotificationItem>,
    ) {
        if (userId.isBlank() || notifications.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val initKey = "initialized_$userId"
        val seenKey = "seen_ids_$userId"

        val currentIds = notifications.map { it.id }.filter { it.isNotBlank() }.toSet()
        if (!prefs.getBoolean(initKey, false)) {
            prefs.edit()
                .putBoolean(initKey, true)
                .putStringSet(seenKey, currentIds)
                .apply()
            return
        }

        val seen = prefs.getStringSet(seenKey, emptySet())?.toMutableSet() ?: mutableSetOf()
        val freshUnread = notifications.filter { !it.isRead && it.id.isNotBlank() && it.id !in seen }
        if (freshUnread.isEmpty()) return

        freshUnread.take(3).forEach { item ->
            val title = item.titleEn.ifBlank { "Campus Hub" }
            val body = item.bodyEn.ifBlank { title }
            val cat = item.category.lowercase()
            val extras = buildMap {
                put("type", cat)
                item.actionRoute?.takeIf { it.isNotBlank() }?.let { target ->
                    when {
                        cat.contains("announcement") -> put("announcement_id", target)
                        cat.contains("event") -> put("event_id", target)
                        cat.contains("course") -> put("course_id", target)
                        else -> Unit
                    }
                }
            }
            SguFirebaseMessagingService.showSystemNotification(
                context = context,
                notificationId = item.id.hashCode() and 0x7FFFFFFF,
                title = title,
                body = body,
                extras = extras,
            )
        }

        seen.addAll(currentIds)
        val trimmed = if (seen.size > 200) seen.toList().takeLast(200).toSet() else seen
        prefs.edit().putStringSet(seenKey, trimmed).apply()
    }
}
