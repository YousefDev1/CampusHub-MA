package com.sgu.app.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.CampusSnapshotStore
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.SessionLifecycleSignal
import com.sgu.app.data.UserSessionStore
import com.sgu.app.model.NotificationPreferences
import com.sgu.app.model.PrivacySettings
import com.sgu.app.model.User
import com.sgu.app.network.ApiResult
import com.sgu.app.network.AppPreferencesStorage
import com.sgu.app.network.StudentPersonalDetailsDto
import com.sgu.app.network.TwoFactorSetupDto
import com.sgu.app.network.UpsertStudentPersonalDetailsRequest
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Focused feature ViewModel (ProfileViewModel) sharing ProfileUiState and UserSessionStore.
 *
 * Shares [UserSessionStore] and [CampusSnapshotStore] as the single source of truth with
 * [com.sgu.app.state.CampusAppState], eliminating split-brain state across screens.
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val syncService: RemoteCampusSyncService,
    private val snapshotStore: CampusSnapshotStore,
    private val appPreferences: AppPreferencesStorage,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val inFlightActionKeys = ConcurrentHashMap.newKeySet<String>()

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            user = userSessionStore.state.value.currentUser,
            notificationPreferences = userSessionStore.state.value.notificationPreferences,
            privacySettings = userSessionStore.state.value.privacySettings,
            activeSessions = snapshotStore.current().activeSessions,
            pendingTwoFactorSetup = userSessionStore.state.value.pendingTwoFactorSetup,
            isOffline = userSessionStore.state.value.isOffline,
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        ProfileUiState(
                            user = session.currentUser,
                            notificationPreferences = session.notificationPreferences,
                            privacySettings = session.privacySettings,
                            activeSessions = snapshotStore.current().activeSessions,
                            pendingTwoFactorSetup = session.pendingTwoFactorSetup,
                            isOffline = session.isOffline,
                        )
                    } else {
                        current.copy(
                            user = session.currentUser,
                            notificationPreferences = session.notificationPreferences,
                            privacySettings = session.privacySettings,
                            pendingTwoFactorSetup = session.pendingTwoFactorSetup,
                            isOffline = session.isOffline,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            snapshotStore.snapshotFlow.collect { snap ->
                _uiState.update { current ->
                    if (current.activeSessions == snap.activeSessions) current
                    else current.copy(activeSessions = snap.activeSessions)
                }
            }
        }
    }

    /**
     * Seeds initial state in standalone unit tests where [CampusAppState] is not running.
     */
    fun bindInitialState(
        user: User,
        notificationPreferences: NotificationPreferences = NotificationPreferences(),
        privacySettings: PrivacySettings = PrivacySettings(),
    ) {
        userSessionStore.update {
            it.copy(
                isAuthenticated = user.id.isNotBlank(),
                currentUser = user,
                notificationPreferences = notificationPreferences,
                privacySettings = privacySettings,
            )
        }
    }

    fun clearBanner() {
        _uiState.update {
            it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false)
        }
    }

    fun dismissTwoFactorSetup() {
        userSessionStore.update { it.copy(pendingTwoFactorSetup = null) }
        _uiState.update { it.copy(pendingTwoFactorSetup = null) }
    }

    private fun setOfflineBanner() {
        _uiState.update {
            it.copy(
                bannerMessageEn = "No internet connection. Please reconnect and try again.",
                bannerMessageAr = "لا يوجد اتصال بالإنترنت. يرجى إعادة المحاولة.",
                isBannerError = true,
            )
        }
    }

    private fun isOffline(): Boolean =
        userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun persistCachedUser(user: User?, expectedGeneration: Long? = null) {
        userSessionStore.persistCachedUser(appPreferences, user, expectedGeneration)
    }

    private fun formatErrorMessage(res: ApiResult<*>, fallbackEn: String, fallbackAr: String): Pair<String, String> =
        when (res) {
            is ApiResult.HttpError -> ApiResult.sanitizeUserMessage(res.message, fallback = fallbackEn) to fallbackAr
            is ApiResult.NetworkError -> "Network error. Please check your connection." to "خطأ في الشبكة. تحقق من الاتصال."
            is ApiResult.Success -> fallbackEn to fallbackAr
        }


    fun updateProfile(
        nameEn: String,
        nameAr: String,
        phone: String,
        bioEn: String,
        bioAr: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (isOffline()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "لا يوجد اتصال بالإنترنت. يرجى إعادة المحاولة.",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }
        if (!inFlightActionKeys.add("update_profile")) {
            onComplete(false)
            return
        }

        val current = _uiState.value.user
        val opGeneration = userSessionStore.currentGeneration()
        val cleanName = nameEn.trim().ifBlank { current.nameEn }
        val cleanBioEn = bioEn.trim().ifBlank { bioAr.trim() }.takeIf { it.isNotBlank() }
        val cleanBioAr = bioAr.trim().takeIf { it.isNotBlank() }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                when (
                    val res = syncService.updateProfile(
                        name = cleanName,
                        nameAr = nameAr.trim().takeIf { it.isNotBlank() },
                        phone = phone.trim().takeIf { it.isNotBlank() },
                        bio = cleanBioEn,
                        bioAr = cleanBioAr,
                        timezone = current.timezone.takeIf { it.isNotBlank() },
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val serverUser = res.data.copy(
                            bioAr = cleanBioAr ?: res.data.bioAr,
                            gpa = res.data.gpa ?: current.gpa,
                            completedCredits = if (res.data.completedCredits > 0) res.data.completedCredits else current.completedCredits,
                            totalRequiredCredits = if (res.data.totalRequiredCredits > 0) res.data.totalRequiredCredits else current.totalRequiredCredits,
                            avatarLocalPath = current.avatarLocalPath,
                            avatarUrl = res.data.avatarUrl ?: current.avatarUrl,
                            preferredLocale = current.preferredLocale,
                            institutionNumericId = current.institutionNumericId,
                            studentNumericId = current.studentNumericId,
                        )
                        persistCachedUser(serverUser, expectedGeneration = opGeneration)
                        snapshotStore.update { data ->
                            data.copy(users = data.users.map { if (it.id == serverUser.id) serverUser else it })
                        }
                        userSessionStore.update { it.copy(currentUser = serverUser) }
                        _uiState.update {
                            it.copy(
                                user = serverUser,
                                isSavingProfile = false,
                                bannerMessageEn = "Profile saved on server.",
                                bannerMessageAr = "تم حفظ الملف الشخصي على الخادم.",
                                isBannerError = false,
                            )
                        }
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Failed to update profile.", "تعذر تحديث الملف الشخصي.")
                            _uiState.update {
                                it.copy(
                                    isSavingProfile = false,
                                    bannerMessageEn = en,
                                    bannerMessageAr = ar,
                                    isBannerError = true,
                                )
                            }
                        }
                        onComplete(false)
                    }
                }
            } finally {
                inFlightActionKeys.remove("update_profile")
                _uiState.update { it.copy(isSavingProfile = false) }
            }
        }
    }

    fun updateProfileAvatar(
        localPath: String,
        bytes: ByteArray?,
        filename: String = "avatar.jpg",
        mimeType: String = "image/jpeg",
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (bytes == null || bytes.isEmpty()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "Could not read selected image file.",
                    bannerMessageAr = "تعذر قراءة الصورة المختارة.",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }
        if (isOffline()) {
            runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "لا يوجد اتصال بالإنترنت. يرجى إعادة المحاولة.",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }
        if (!inFlightActionKeys.add("update_avatar")) {
            runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
            onComplete(false)
            return
        }

        val current = _uiState.value.user
        val opGeneration = userSessionStore.currentGeneration()

        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                val uploadRes = syncService.uploadMediaToR2(filename, mimeType, bytes, category = "avatars")
                val confirmed = when (uploadRes) {
                    is ApiResult.Success -> uploadRes.data
                    else -> {
                        runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(uploadRes, "Failed to upload profile photo.", "تعذر رفع الصورة الشخصية.")
                            _uiState.update {
                                it.copy(
                                    isUploadingAvatar = false,
                                    bannerMessageEn = en,
                                    bannerMessageAr = ar,
                                    isBannerError = true,
                                )
                            }
                        }
                        onComplete(false)
                        return@launch
                    }
                }

                if (userSessionStore.currentGeneration() != opGeneration) {
                    runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                    onComplete(false)
                    return@launch
                }

                val mediaId = confirmed.effectiveMediaId.takeIf { it.isNotBlank() }
                val resolvedUrl = mediaId?.let { id ->
                    (syncService.getMediaDownloadUrl(id) as? ApiResult.Success)?.data
                } ?: confirmed.url

                when (
                    val profileRes = syncService.updateProfile(
                        name = current.nameEn.takeIf { it.isNotBlank() },
                        nameAr = current.nameAr.takeIf { it.isNotBlank() },
                        phone = current.phone.takeIf { it.isNotBlank() },
                        bio = current.bioEn.takeIf { it.isNotBlank() },
                        bioAr = current.bioAr.takeIf { it.isNotBlank() },
                        avatarMediaId = mediaId,
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                            onComplete(false)
                            return@launch
                        }
                        val oldAvatarPath = current.avatarLocalPath
                        if (!oldAvatarPath.isNullOrBlank() && oldAvatarPath != localPath) {
                            runCatching { File(oldAvatarPath).delete() }
                        }
                        val serverUser = profileRes.data
                        val updatedUser = serverUser.copy(
                            avatarLocalPath = localPath.ifBlank { serverUser.avatarLocalPath ?: current.avatarLocalPath },
                            avatarUrl = resolvedUrl ?: serverUser.avatarUrl ?: current.avatarUrl,
                            gpa = serverUser.gpa ?: current.gpa,
                            completedCredits = if (serverUser.completedCredits > 0) serverUser.completedCredits else current.completedCredits,
                            totalRequiredCredits = if (serverUser.totalRequiredCredits > 0) serverUser.totalRequiredCredits else current.totalRequiredCredits,
                            preferredLocale = current.preferredLocale,
                            institutionNumericId = current.institutionNumericId,
                            studentNumericId = current.studentNumericId,
                        )
                        persistCachedUser(updatedUser, expectedGeneration = opGeneration)
                        snapshotStore.update { data ->
                            data.copy(users = data.users.map { if (it.id == updatedUser.id) updatedUser else it })
                        }
                        userSessionStore.update { it.copy(currentUser = updatedUser) }
                        _uiState.update {
                            it.copy(
                                user = updatedUser,
                                isUploadingAvatar = false,
                                bannerMessageEn = "Profile photo updated.",
                                bannerMessageAr = "تم تحديث الصورة الشخصية.",
                                isBannerError = false,
                            )
                        }
                        onComplete(true)
                    }
                    else -> {
                        runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(profileRes, "Failed to save profile photo.", "تعذر حفظ الصورة الشخصية.")
                            _uiState.update {
                                it.copy(
                                    isUploadingAvatar = false,
                                    bannerMessageEn = en,
                                    bannerMessageAr = ar,
                                    isBannerError = true,
                                )
                            }
                        }
                        onComplete(false)
                    }
                }
            } finally {
                inFlightActionKeys.remove("update_avatar")
                _uiState.update { it.copy(isUploadingAvatar = false) }
            }
        }
    }

    fun updateNotificationPreferences(preferences: NotificationPreferences) {
        if (isOffline()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "لا يوجد اتصال بالإنترنت. يرجى إعادة المحاولة.",
                    isBannerError = true,
                )
            }
            return
        }
        if (!inFlightActionKeys.add("update_notif_prefs")) return

        val prev = _uiState.value.notificationPreferences
        val opGeneration = userSessionStore.currentGeneration()
        val quietStart = if (preferences.quietHoursEnabled) "22:00:00" else null
        val quietEnd = if (preferences.quietHoursEnabled) "07:00:00" else null

        val updates = buildList {
            if (prev.academicUpdates != preferences.academicUpdates) add(Triple("push", "academic", preferences.academicUpdates))
            if (prev.gradePublished != preferences.gradePublished) add(Triple("push", "grades", preferences.gradePublished))
            if (prev.attendanceAlerts != preferences.attendanceAlerts) add(Triple("push", "attendance", preferences.attendanceAlerts))
            if (prev.announcements != preferences.announcements) add(Triple("push", "announcements", preferences.announcements))
            if (prev.chatMessages != preferences.chatMessages) add(Triple("push", "messages", preferences.chatMessages))
            if (prev.campusEvents != preferences.campusEvents) add(Triple("push", "events", preferences.campusEvents))
            if (prev.serviceRequests != preferences.serviceRequests) add(Triple("push", "services", preferences.serviceRequests))
            if (prev.socialActivity != preferences.socialActivity) add(Triple("push", "social", preferences.socialActivity))
            if (prev.emailDigest != preferences.emailDigest) add(Triple("email", "digest", preferences.emailDigest))
            if (isEmpty()) add(Triple("push", "academic", preferences.academicUpdates))
        }

        viewModelScope.launch {
            try {
                var committed = prev
                var failure: ApiResult<Unit>? = null
                for ((channel, category, enabled) in updates) {
                    val res = syncService.updateNotificationPreferences(
                        channel = channel,
                        category = category,
                        isEnabled = enabled,
                        quietHoursStart = quietStart,
                        quietHoursEnd = quietEnd,
                    )
                    if (res is ApiResult.Success) {
                        committed = when (category) {
                            "academic" -> committed.copy(academicUpdates = enabled)
                            "grades" -> committed.copy(gradePublished = enabled)
                            "attendance" -> committed.copy(attendanceAlerts = enabled)
                            "announcements" -> committed.copy(announcements = enabled)
                            "messages" -> committed.copy(chatMessages = enabled)
                            "events" -> committed.copy(campusEvents = enabled)
                            "services" -> committed.copy(serviceRequests = enabled)
                            "social" -> committed.copy(socialActivity = enabled)
                            "digest" -> committed.copy(emailDigest = enabled)
                            else -> committed
                        }.copy(quietHoursEnabled = preferences.quietHoursEnabled)
                    } else {
                        failure = res
                        break
                    }
                }
                if (userSessionStore.currentGeneration() != opGeneration) return@launch
                if (failure == null) {
                    userSessionStore.update { it.copy(notificationPreferences = preferences) }
                    _uiState.update {
                        it.copy(
                            notificationPreferences = preferences,
                            bannerMessageEn = "Notification preferences saved.",
                            bannerMessageAr = "تم حفظ تفضيلات الإشعارات.",
                            isBannerError = false,
                        )
                    }
                } else {
                    userSessionStore.update { it.copy(notificationPreferences = committed) }
                    val (en, ar) = formatErrorMessage(failure, "Failed to save notification preferences.", "تعذر حفظ تفضيلات الإشعارات.")
                    _uiState.update {
                        it.copy(
                            notificationPreferences = committed,
                            bannerMessageEn = en,
                            bannerMessageAr = ar,
                            isBannerError = true,
                        )
                    }
                }
            } finally {
                inFlightActionKeys.remove("update_notif_prefs")
            }
        }
    }

    fun updatePrivacySettings(settings: PrivacySettings) {
        if (isOffline()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "لا يوجد اتصال بالإنترنت. يرجى إعادة المحاولة.",
                    isBannerError = true,
                )
            }
            return
        }
        if (!inFlightActionKeys.add("update_privacy")) return

        val opGeneration = userSessionStore.currentGeneration()
        val privacyObj = buildJsonObject {
            put("show_profile_to_students", settings.showProfileToStudents)
            put("show_email", settings.showEmail)
            put("show_phone", settings.showPhone)
            put("allow_direct_messages", settings.allowDirectMessages)
            put("show_online_status", settings.showOnlineStatus)
            put("share_academic_badges", settings.shareAcademicBadges)
        }

        viewModelScope.launch {
            try {
                when (val res = syncService.updatePrivacySettings(privacyObj)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        userSessionStore.update { it.copy(privacySettings = settings) }
                        _uiState.update {
                            it.copy(
                                privacySettings = settings,
                                bannerMessageEn = "Privacy settings saved.",
                                bannerMessageAr = "تم حفظ إعدادات الخصوصية.",
                                isBannerError = false,
                            )
                        }
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Failed to save privacy settings.", "تعذر حفظ إعدادات الخصوصية.")
                            _uiState.update {
                                it.copy(
                                    bannerMessageEn = en,
                                    bannerMessageAr = ar,
                                    isBannerError = true,
                                )
                            }
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove("update_privacy")
            }
        }
    }

}
