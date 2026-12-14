package com.sgu.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SessionLifecycleSignal
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.getMediaDownloadUrl
import com.sgu.app.core.model.NotificationPreferences
import com.sgu.app.core.model.PrivacySettings
import com.sgu.app.core.model.User
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.AppPreferencesStorage
import com.sgu.app.core.network.TwoFactorSetupDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Focused feature ViewModel (SecurityViewModel) sharing ProfileUiState and UserSessionStore.
 *
 * Shares [UserSessionStore] and [SguSnapshotStore] as the single source of truth with
 * [com.sgu.app.state.SguAppState], eliminating split-brain state across screens.
 */
@HiltViewModel
class SecurityViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService,
    private val snapshotStore: SguSnapshotStore,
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
     * Seeds initial state in standalone unit tests where [com.sgu.app.state.SguAppState] is not running.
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

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        deviceId: String = userSessionStore.sessionDeviceId,
        onTwoFactorRequired: (String) -> Unit = {},
        onSessionInvalidated: () -> Unit = {},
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
        if (!inFlightActionKeys.add("change_password")) {
            onComplete(false)
            return
        }

        val previousUser = _uiState.value.user
        val loginIdentifier = previousUser.universityId.ifBlank { previousUser.email }
        val opGeneration = userSessionStore.currentGeneration()

        viewModelScope.launch {
            _uiState.update { it.copy(isChangingPassword = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                when (val res = syncService.changePassword(currentPassword = currentPassword, newPassword = newPassword)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        if (loginIdentifier.isNotBlank()) {
                            when (
                                val relogin = syncService.login(
                                    email = loginIdentifier,
                                    password = newPassword,
                                    deviceId = deviceId,
                                    deviceName = "SGU Mobile Android",
                                )
                            ) {
                                is ApiResult.Success -> {
                                    if (userSessionStore.currentGeneration() != opGeneration) {
                                        onComplete(false)
                                        return@launch
                                    }
                                    val hydrated = relogin.data
                                    val resolvedAvatarUrl = hydrated.user.avatarMediaId?.let { mediaId ->
                                        (syncService.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                                    } ?: hydrated.user.avatarUrl
                                    val refreshedUser = hydrated.user.copy(
                                        avatarLocalPath = previousUser.avatarLocalPath,
                                        avatarUrl = resolvedAvatarUrl,
                                    )
                                    persistCachedUser(refreshedUser, expectedGeneration = opGeneration)
                                    userSessionStore.update {
                                        it.copy(
                                            currentUser = refreshedUser,
                                            notificationPreferences = hydrated.notificationPreferences,
                                            privacySettings = hydrated.privacySettings,
                                        )
                                    }
                                    userSessionStore.emitSignal(
                                        SessionLifecycleSignal.RefreshFullSnapshot(
                                            user = refreshedUser,
                                            snapshot = hydrated.snapshot,
                                            privacySettings = hydrated.privacySettings,
                                            notificationPreferences = hydrated.notificationPreferences,
                                            syncWarnings = hydrated.syncWarnings,
                                            authGeneration = opGeneration,
                                        )
                                    )
                                    _uiState.update {
                                        it.copy(
                                            user = refreshedUser,
                                            notificationPreferences = hydrated.notificationPreferences,
                                            privacySettings = hydrated.privacySettings,
                                            isChangingPassword = false,
                                            bannerMessageEn = "Password updated and session refreshed.",
                                            bannerMessageAr = "تم تحديث كلمة المرور وتجديد الجلسة.",
                                            isBannerError = false,
                                        )
                                    }
                                    onComplete(true)
                                }
                                is ApiResult.HttpError -> {
                                    _uiState.update { it.copy(isChangingPassword = false) }
                                    if (userSessionStore.currentGeneration() != opGeneration) {
                                        onComplete(false)
                                        return@launch
                                    }
                                    if (relogin.code == "TWO_FACTOR_REQUIRED") {
                                        userSessionStore.emitSignal(
                                            SessionLifecycleSignal.RequireTwoFactorChallenge(
                                                challengeToken = relogin.message,
                                                authGeneration = opGeneration,
                                            )
                                        )
                                        onTwoFactorRequired(relogin.message)
                                        onComplete(true)
                                    } else {
                                        userSessionStore.emitSignal(
                                            SessionLifecycleSignal.RequestLogout(
                                                allDevices = false,
                                                bannerEn = "Password updated. Please sign in with your new password.",
                                                bannerAr = "تم تحديث كلمة المرور. يرجى تسجيل الدخول بكلمة المرور الجديدة.",
                                                isError = false,
                                                authGeneration = opGeneration,
                                            )
                                        )
                                        onSessionInvalidated()
                                        onComplete(false)
                                    }
                                }
                                is ApiResult.NetworkError -> {
                                    _uiState.update { it.copy(isChangingPassword = false) }
                                    if (userSessionStore.currentGeneration() != opGeneration) {
                                        onComplete(false)
                                        return@launch
                                    }
                                    userSessionStore.emitSignal(
                                        SessionLifecycleSignal.RequestLogout(
                                            allDevices = false,
                                            bannerEn = "Password updated. Please sign in with your new password.",
                                            bannerAr = "تم تحديث كلمة المرور. يرجى تسجيل الدخول بكلمة المرور الجديدة.",
                                            isError = false,
                                            authGeneration = opGeneration,
                                        )
                                    )
                                    onSessionInvalidated()
                                    onComplete(false)
                                }
                            }
                        } else {
                            _uiState.update { it.copy(isChangingPassword = false) }
                            if (userSessionStore.currentGeneration() != opGeneration) {
                                onComplete(false)
                                return@launch
                            }
                            userSessionStore.emitSignal(
                                SessionLifecycleSignal.RequestLogout(
                                    allDevices = false,
                                    bannerEn = "Password updated. Please sign in again.",
                                    bannerAr = "تم تحديث كلمة المرور. يرجى تسجيل الدخول مجدداً.",
                                    isError = false,
                                    authGeneration = opGeneration,
                                )
                            )
                            onSessionInvalidated()
                            onComplete(true)
                        }
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Password change failed.", "تعذر تغيير كلمة المرور.")
                            _uiState.update {
                                it.copy(
                                    isChangingPassword = false,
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
                inFlightActionKeys.remove("change_password")
                _uiState.update { it.copy(isChangingPassword = false) }
            }
        }
    }

    fun initiateTwoFactorSetup(onResult: (TwoFactorSetupDto?) -> Unit = {}) {
        if (isOffline()) {
            setOfflineBanner()
            onResult(null)
            return
        }
        if (!inFlightActionKeys.add("init_2fa_setup")) {
            onResult(null)
            return
        }
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
            try {
                when (val res = syncService.setupTwoFactor()) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(null)
                            return@launch
                        }
                        userSessionStore.update { it.copy(pendingTwoFactorSetup = res.data) }
                        _uiState.update {
                            it.copy(
                                pendingTwoFactorSetup = res.data,
                                bannerMessageEn = "2FA setup initialized. Enter the 6-digit code from your authenticator app.",
                                bannerMessageAr = "تم تهيئة التحقق الثنائي. أدخل الرمز المكون من 6 أرقام من تطبيق المصادقة.",
                                isBannerError = false,
                            )
                        }
                        onResult(res.data)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Failed to initialize 2FA.", "تعذر تهيئة التحقق الثنائي.")
                            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                        }
                        onResult(null)
                    }
                }
            } finally {
                inFlightActionKeys.remove("init_2fa_setup")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }

    fun confirmTwoFactorSetup(code: String, onComplete: (Boolean) -> Unit = {}) {
        if (isOffline()) { setOfflineBanner(); onComplete(false); return }
        if (!inFlightActionKeys.add("confirm_2fa")) {
            onComplete(false)
            return
        }
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
            try {
                when (val res = syncService.verifyTwoFactor(code.trim())) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val updated = _uiState.value.user.copy(twoFactorEnabled = true)
                        persistCachedUser(updated)
                        snapshotStore.update { data ->
                            data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                        }
                        userSessionStore.update { it.copy(currentUser = updated, pendingTwoFactorSetup = null) }
                        _uiState.update {
                            it.copy(
                                user = updated,
                                pendingTwoFactorSetup = null,
                                bannerMessageEn = "Two-factor authentication enabled.",
                                bannerMessageAr = "تم تفعيل التحقق الثنائي.",
                                isBannerError = false,
                            )
                        }
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Invalid 2FA code.", "رمز التحقق الثنائي غير صحيح.")
                            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                        }
                        onComplete(false)
                    }
                }
            } finally {
                inFlightActionKeys.remove("confirm_2fa")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }

    fun disableTwoFactor(password: String, onComplete: (Boolean) -> Unit = {}) {
        if (isOffline()) { setOfflineBanner(); onComplete(false); return }
        if (!inFlightActionKeys.add("disable_2fa")) {
            onComplete(false)
            return
        }
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
            try {
                when (val res = syncService.disableTwoFactor(password)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val updated = _uiState.value.user.copy(twoFactorEnabled = false)
                        persistCachedUser(updated)
                        snapshotStore.update { data ->
                            data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                        }
                        userSessionStore.update { it.copy(currentUser = updated, pendingTwoFactorSetup = null) }
                        _uiState.update {
                            it.copy(
                                user = updated,
                                pendingTwoFactorSetup = null,
                                bannerMessageEn = "Two-factor authentication disabled.",
                                bannerMessageAr = "تم تعطيل التحقق الثنائي.",
                                isBannerError = false,
                            )
                        }
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Failed to disable 2FA.", "تعذر تعطيل التحقق الثنائي.")
                            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                        }
                        onComplete(false)
                    }
                }
            } finally {
                inFlightActionKeys.remove("disable_2fa")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }

    fun requestDataExport() {
        if (isOffline()) { setOfflineBanner(); return }
        if (!inFlightActionKeys.add("request_data_export")) return
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
            try {
                when (val res = syncService.requestDataExport()) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        _uiState.update {
                            it.copy(
                                bannerMessageEn = "Data export request submitted. You will be notified when your archive is ready.",
                                bannerMessageAr = "تم إرسال طلب تصدير البيانات. سيتم إعلامك عند جاهزية الملف.",
                                isBannerError = false,
                            )
                        }
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Data export request failed.", "تعذر طلب تصدير البيانات.")
                            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove("request_data_export")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }

    fun requestAccountDeactivation(password: String = "") {
        if (password.isBlank()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "Enter your current password to confirm account deactivation.",
                    bannerMessageAr = "أدخل كلمة المرور الحالية لتأكيد تعطيل الحساب.",
                    isBannerError = true,
                )
            }
            return
        }
        if (isOffline()) { setOfflineBanner(); return }
        if (!inFlightActionKeys.add("deactivate_account")) return
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
            try {
                when (val res = syncService.requestAccountDeactivation(password)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        userSessionStore.emitSignal(
                            SessionLifecycleSignal.RequestLogout(
                                allDevices = true,
                                bannerEn = "Your account has been deactivated.",
                                bannerAr = "تم تعطيل حسابك.",
                                isError = false,
                                authGeneration = opGeneration,
                            )
                        )
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Account deactivation failed.", "تعذر تعطيل الحساب.")
                            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove("deactivate_account")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }

    fun revokeSession(sessionId: String) {
        if (isOffline()) { setOfflineBanner(); return }
        if (_uiState.value.activeSessions.any { it.id == sessionId && it.isCurrent }) return
        if (!inFlightActionKeys.add("revoke_session_$sessionId")) return
        val opGeneration = userSessionStore.currentGeneration()
        _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
        viewModelScope.launch {
            try {
                val target = _uiState.value.activeSessions.firstOrNull { it.id == sessionId }
                val res = if (target?.isPushDeviceOnly == true) {
                    syncService.revokeDevice(target.devicePublicId ?: sessionId)
                } else {
                    val primary = syncService.revokeSession(sessionId)
                    val fallbackDeviceId = target?.devicePublicId
                    if (primary is ApiResult.HttpError && primary.statusCode in setOf(400, 404, 405, 422) && !fallbackDeviceId.isNullOrBlank()) {
                        syncService.revokeDevice(fallbackDeviceId)
                    } else {
                        primary
                    }
                }
                if (userSessionStore.currentGeneration() != opGeneration) return@launch
                when (res) {
                    is ApiResult.Success -> {
                        snapshotStore.update { data ->
                            data.copy(activeSessions = data.activeSessions.filterNot { it.id == sessionId && !it.isCurrent })
                        }
                        _uiState.update {
                            it.copy(
                                bannerMessageEn = "Session revoked.",
                                bannerMessageAr = "تم إنهاء الجلسة.",
                                isBannerError = false,
                            )
                        }
                    }
                    else -> {
                        val (en, ar) = formatErrorMessage(res, "Failed to revoke session.", "تعذر إنهاء الجلسة.")
                        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                    }
                }
            } finally {
                inFlightActionKeys.remove("revoke_session_$sessionId")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }

    fun revokeAllOtherSessions() {
        val allSessions = _uiState.value.activeSessions
        if (allSessions.none { it.isCurrent }) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "Cannot identify the current device. Refresh sessions and try again.",
                    bannerMessageAr = "تعذر تحديد الجهاز الحالي. حدّث الجلسات وحاول مجدداً.",
                    isBannerError = true,
                )
            }
            return
        }
        val otherSessions = allSessions.filterNot { it.isCurrent }
        if (otherSessions.isEmpty()) return
        if (isOffline()) { setOfflineBanner(); return }
        if (!inFlightActionKeys.add("revoke_all_other_sessions")) return
        val opGeneration = userSessionStore.currentGeneration()
        _uiState.update { it.copy(isMutatingSecurityOrAccount = true) }
        viewModelScope.launch {
            try {
                val revokedIds = mutableSetOf<String>()
                var lastError: ApiResult<Unit>? = null
                for (session in otherSessions) {
                    val res = if (session.isPushDeviceOnly) {
                        syncService.revokeDevice(session.devicePublicId ?: session.id)
                    } else {
                        val primary = syncService.revokeSession(session.id)
                        if (primary is ApiResult.HttpError && primary.statusCode in setOf(400, 404, 405, 422) && !session.devicePublicId.isNullOrBlank()) {
                            syncService.revokeDevice(session.devicePublicId)
                        } else {
                            primary
                        }
                    }
                    if (res is ApiResult.Success) {
                        revokedIds.add(session.id)
                    } else {
                        lastError = res
                    }
                }
                if (userSessionStore.currentGeneration() != opGeneration) return@launch
                if (revokedIds.isNotEmpty()) {
                    snapshotStore.update { data ->
                        data.copy(activeSessions = data.activeSessions.filterNot { it.id in revokedIds })
                    }
                }
                if (lastError != null) {
                    val (en, ar) = formatErrorMessage(lastError, "Some sessions could not be revoked.", "تعذر إنهاء بعض الجلسات.")
                    _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                } else {
                    _uiState.update {
                        it.copy(
                            bannerMessageEn = "All other sessions revoked.",
                            bannerMessageAr = "تم إنهاء جميع الجلسات الأخرى.",
                            isBannerError = false,
                        )
                    }
                }
            } finally {
                inFlightActionKeys.remove("revoke_all_other_sessions")
                _uiState.update { it.copy(isMutatingSecurityOrAccount = false) }
            }
        }
    }
}
