package com.sgu.app.features.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SessionLifecycleSignal
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.SyncHydrationResult
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.getMediaDownloadUrl
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.AppPreferencesStorage
import com.sgu.app.core.network.InMemoryAppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Focused authentication and password-recovery ViewModel for SGU.
 * Coordinates credential login, 2FA login challenge completion, account registration,
 * and forgot-password / OTP / reset flows while keeping [UserSessionStore] and
 * [SguSnapshotStore] synchronized via [SessionLifecycleSignal.RefreshFullSnapshot].
 */
@HiltViewModel
class AuthViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val appPreferences: AppPreferencesStorage,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    constructor(
        syncService: SguRemoteSyncService? = null,
        appPreferences: AppPreferencesStorage = InMemoryAppPreferences(),
        userSessionStore: UserSessionStore = UserSessionStore(),
    ) : this(
        syncService = syncService,
        snapshotStore = SguRepository(),
        appPreferences = appPreferences,
        userSessionStore = userSessionStore,
    )

    private val inFlightActionKeys = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var pendingResetOtp: String = ""

    private val _uiState = MutableStateFlow(
        AuthUiState(isOffline = userSessionStore.state.value.isOffline)
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                _uiState.update { current ->
                    if (current.isOffline == session.isOffline) current
                    else current.copy(isOffline = session.isOffline)
                }
            }
        }
        viewModelScope.launch {
            userSessionStore.signals.collect { signal ->
                if (signal.authGeneration != userSessionStore.currentGeneration()) return@collect
                when (signal) {
                    is SessionLifecycleSignal.RequireTwoFactorChallenge -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authError = null,
                                pendingTwoFactorChallengeToken = signal.challengeToken,
                            )
                        }
                    }
                    is SessionLifecycleSignal.RequestLogout -> {
                        pendingResetOtp = ""
                        _uiState.update {
                            AuthUiState(isOffline = userSessionStore.state.value.isOffline)
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun isArabic(): Boolean = appPreferences.getIsArabic() == true

    private fun isNetworkOffline(): Boolean =
        userSessionStore.state.value.isOffline || (syncService?.isNetworkAvailable() == false)

    internal fun attachTwoFactorChallenge(challengeToken: String) {
        if (challengeToken.isBlank()) return
        _uiState.update { current ->
            if (current.pendingTwoFactorChallengeToken == challengeToken) current
            else current.copy(
                isLoading = false,
                authError = null,
                pendingTwoFactorChallengeToken = challengeToken,
            )
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun cancelTwoFactorChallenge() {
        _uiState.update {
            it.copy(
                pendingTwoFactorChallengeToken = null,
                authError = null,
                isLoading = false,
            )
        }
    }

    fun loginWithCredentials(
        identifier: String,
        password: String,
        onSuccess: () -> Unit = {},
    ): Boolean {
        val cleanId = identifier.trim()
        if (cleanId.isEmpty() || password.isEmpty()) {
            _uiState.update {
                it.copy(
                    authError = if (isArabic()) {
                        "يرجى إدخال البريد الإلكتروني وكلمة المرور."
                    } else {
                        "Please enter your email or university ID and password."
                    }
                )
            }
            return false
        }
        if (isNetworkOffline()) {
            val msg = if (isArabic()) {
                "لا يوجد اتصال بالإنترنت. تحقق من الواي فاي أو بيانات الهاتف وحاول مجدداً."
            } else {
                "No internet connection. Check your Wi-Fi or mobile data and try again."
            }
            _uiState.update { it.copy(isOffline = true, authError = msg) }
            return false
        }
        val service = syncService
        if (service == null) {
            _uiState.update {
                it.copy(
                    authError = if (isArabic()) {
                        "خدمة الخادم غير متاحة."
                    } else {
                        "Backend service unavailable. Cannot verify credentials offline."
                    }
                )
            }
            return false
        }
        if (!inFlightActionKeys.add("login")) return false

        _uiState.update {
            it.copy(
                isLoading = true,
                authError = null,
                isOffline = false,
            )
        }
        viewModelScope.launch {
            try {
                val opGeneration = userSessionStore.incrementGeneration()
                when (
                    val result = service.login(
                        email = cleanId,
                        password = password,
                        deviceId = userSessionStore.sessionDeviceId,
                        deviceName = "SGU Mobile Android",
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        completeHydratedSignIn(service, result.data, opGeneration)
                        onSuccess()
                    }
                    is ApiResult.HttpError -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        if (result.code == "TWO_FACTOR_REQUIRED") {
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    authError = null,
                                    pendingTwoFactorChallengeToken = result.message,
                                )
                            }
                            return@launch
                        }
                        val isUserCodeRequired = result.statusCode == 422 &&
                            result.message.contains("user code", ignoreCase = true)
                        val msgEn = when {
                            isUserCodeRequired -> "Please sign in using your 6-digit university code (e.g., 260001)."
                            result.code == "ACCOUNT_SUSPENDED" -> "This account is suspended. Please contact university administration."
                            result.code == "ACCOUNT_INACTIVE" || result.code == "ACCOUNT_DISABLED" ->
                                "This account is inactive. Please contact university administration."
                            else -> ApiResult.sanitizeUserMessage(result.message, "Sign-in failed (${result.statusCode}).")
                        }
                        val msgAr = when {
                            isUserCodeRequired -> "يرجى تسجيل الدخول باستخدام كود المستخدم المكون من 6 أرقام (مثال: 260001)."
                            result.code == "ACCOUNT_SUSPENDED" -> "هذا الحساب موقوف. يرجى التواصل مع إدارة الجامعة."
                            result.code == "ACCOUNT_INACTIVE" || result.code == "ACCOUNT_DISABLED" ->
                                "هذا الحساب غير نشط. يرجى التواصل مع إدارة الجامعة."
                            else -> msgEn
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authError = if (isArabic()) msgAr else msgEn,
                            )
                        }
                    }
                    is ApiResult.NetworkError -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val msgEn = ApiResult.sanitizeUserMessage(
                            result.message,
                            "Network error. Please check your connection.",
                        )
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isOffline = true,
                                authError = if (isArabic()) "تعذر الاتصال بالخادم." else msgEn,
                            )
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove("login")
                _uiState.update { if (it.isLoading) it.copy(isLoading = false) else it }
            }
        }
        return true
    }

    fun submitTwoFactorLoginCode(
        code: String,
        onSuccess: () -> Unit = {},
    ) {
        val challengeToken = _uiState.value.pendingTwoFactorChallengeToken
        if (challengeToken.isNullOrBlank()) return
        val cleanCode = code.trim()
        if (cleanCode.length < 6) {
            _uiState.update {
                it.copy(
                    authError = if (isArabic()) {
                        "أدخل رمز التحقق المكوّن من 6 أرقام."
                    } else {
                        "Enter the 6-digit verification code."
                    }
                )
            }
            return
        }
        if (isNetworkOffline()) {
            _uiState.update {
                it.copy(
                    isOffline = true,
                    authError = if (isArabic()) {
                        "تعذر الاتصال بالخادم. تحقق من الإنترنت وحاول مجدداً."
                    } else {
                        "Unable to reach server. Check your connection and try again."
                    }
                )
            }
            return
        }
        val service = syncService ?: return
        if (!inFlightActionKeys.add("submit_2fa")) return

        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            try {
                val opGeneration = userSessionStore.incrementGeneration()
                when (
                    val result = service.completeTwoFactorLogin(
                        challengeToken = challengeToken,
                        code = cleanCode,
                        deviceId = userSessionStore.sessionDeviceId,
                        deviceName = "SGU Mobile Android",
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        completeHydratedSignIn(service, result.data, opGeneration)
                        onSuccess()
                    }
                    is ApiResult.HttpError -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val msgEn = ApiResult.sanitizeUserMessage(
                            result.message,
                            "Invalid verification code. Please try again.",
                        )
                        val msgAr = if (result.statusCode in listOf(401, 422)) {
                            "رمز التحقق غير صحيح أو منتهي الصلاحية. حاول مرة أخرى."
                        } else {
                            msgEn
                        }
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authError = if (isArabic()) msgAr else msgEn,
                            )
                        }
                    }
                    is ApiResult.NetworkError -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isOffline = true,
                                authError = if (isArabic()) {
                                    "تعذر الاتصال بالخادم. تحقق من الإنترنت وحاول مجدداً."
                                } else {
                                    "Unable to reach server. Check your connection and try again."
                                }
                            )
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove("submit_2fa")
                _uiState.update { if (it.isLoading) it.copy(isLoading = false) else it }
            }
        }
    }

    fun registerAccount(
        name: String,
        email: String,
        password: String,
        universityId: String? = null,
        facultyId: String? = null,
        departmentId: String? = null,
        nameAr: String? = null,
        phone: String? = null,
        onResult: (Boolean) -> Unit = {},
    ) {
        val service = syncService
        if (service == null) {
            val en = "Backend connection is not configured."
            val ar = "الاتصال بالخادم غير مُعدّ."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            onResult(false)
            return
        }
        if (isNetworkOffline()) {
            val en = "No internet connection. Check your network and try again."
            val ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى."
            _uiState.update { it.copy(isOffline = true, authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            onResult(false)
            return
        }
        if (!inFlightActionKeys.add("register")) {
            onResult(false)
            return
        }

        _uiState.update { it.copy(isLoading = true, authError = null, isOffline = false) }
        viewModelScope.launch {
            try {
                val opGeneration = userSessionStore.incrementGeneration()
                val instInt = snapshotStore.current().institutionNumericId.toIntOrNull()
                when (
                    val res = service.register(
                        name = name.trim(),
                        nameAr = nameAr?.trim()?.takeIf { it.isNotBlank() },
                        email = email.trim(),
                        password = password,
                        phone = phone?.trim()?.takeIf { it.isNotBlank() },
                        institutionId = instInt,
                        facultyId = facultyId?.trim()?.takeIf { it.isNotBlank() },
                        departmentId = departmentId?.trim()?.takeIf { it.isNotBlank() },
                        universityId = universityId?.trim()?.takeIf { it.isNotBlank() },
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(false)
                            return@launch
                        }
                        userSessionStore.postBanner(
                            en = "Account created. Completing workspace setup...",
                            ar = "تم إنشاء الحساب بنجاح.",
                            isError = false,
                        )
                        if (service.hasSavedSession()) {
                            when (val restored = service.restoreSession(userSessionStore.sessionDeviceId)) {
                                is ApiResult.Success -> {
                                    if (userSessionStore.currentGeneration() == opGeneration) {
                                        completeHydratedSignIn(service, restored.data, opGeneration)
                                    }
                                }
                                else -> _uiState.update { it.copy(isLoading = false, authError = null) }
                            }
                        } else {
                            _uiState.update { it.copy(isLoading = false, authError = null) }
                        }
                        onResult(true)
                    }
                    is ApiResult.HttpError -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val msg = ApiResult.sanitizeUserMessage(
                                res.message,
                                "Registration failed (${res.statusCode}).",
                            )
                            _uiState.update { it.copy(isLoading = false, authError = msg) }
                            userSessionStore.postBanner(msg, msg, isError = true)
                        }
                        onResult(false)
                    }
                    is ApiResult.NetworkError -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val msg = ApiResult.sanitizeUserMessage(res.message, "Registration failed.")
                            val ar = "تعذر الاتصال بالخادم. يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى."
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isOffline = true,
                                    authError = if (isArabic()) ar else msg,
                                )
                            }
                            userSessionStore.postBanner(msg, ar, isError = true)
                        }
                        onResult(false)
                    }
                }
            } finally {
                inFlightActionKeys.remove("register")
                _uiState.update { if (it.isLoading) it.copy(isLoading = false) else it }
            }
        }
    }

    fun requestPasswordReset(
        email: String,
        onSuccess: () -> Unit = {},
    ) {
        val trimmed = email.trim()
        if (!trimmed.contains("@")) {
            val en = "Enter a valid email address."
            val ar = "أدخل بريداً إلكترونياً صحيحاً."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        val service = syncService
        if (service == null) {
            val en = "Backend connection is not configured."
            val ar = "الاتصال بالخادم غير مُعدّ."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        if (isNetworkOffline()) {
            val en = "No internet connection. Check your network and try again."
            val ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى."
            _uiState.update { it.copy(isOffline = true, authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        val actionKey = "forgot_pw_$trimmed"
        if (!inFlightActionKeys.add(actionKey)) return

        val opGeneration = userSessionStore.currentGeneration()
        _uiState.update { it.copy(isLoading = true, authError = null, isOffline = false) }
        viewModelScope.launch {
            try {
                when (val res = service.forgotPassword(trimmed)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        pendingResetOtp = ""
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                pendingResetEmail = trimmed,
                                pendingResetToken = "",
                                authError = null,
                            )
                        }
                        userSessionStore.postBanner(
                            en = "Verification code sent to $trimmed.",
                            ar = "تم إرسال رمز التحقق إلى $trimmed.",
                            isError = false,
                        )
                        onSuccess()
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            handleRecoveryFailure(res)
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove(actionKey)
                _uiState.update { if (it.isLoading) it.copy(isLoading = false) else it }
            }
        }
    }

    fun verifyOtp(
        code: String,
        onSuccess: () -> Unit = {},
    ) {
        val trimmedCode = code.trim()
        if (trimmedCode.length < 4) {
            val en = "Enter the verification code."
            val ar = "أدخل رمز التحقق."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        val service = syncService
        if (service == null) {
            val en = "Backend connection is not configured."
            val ar = "الاتصال بالخادم غير مُعدّ."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        if (isNetworkOffline()) {
            val en = "No internet connection. Check your network and try again."
            val ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى."
            _uiState.update { it.copy(isOffline = true, authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        val email = _uiState.value.pendingResetEmail
        val actionKey = "verify_otp_$email"
        if (!inFlightActionKeys.add(actionKey)) return

        val opGeneration = userSessionStore.currentGeneration()
        _uiState.update { it.copy(isLoading = true, authError = null, isOffline = false) }
        viewModelScope.launch {
            try {
                when (val res = service.verifyOtp(email, trimmedCode)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        pendingResetOtp = trimmedCode
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                pendingResetToken = res.data.reset_token.orEmpty(),
                                authError = null,
                            )
                        }
                        onSuccess()
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            handleRecoveryFailure(res)
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove(actionKey)
                _uiState.update { if (it.isLoading) it.copy(isLoading = false) else it }
            }
        }
    }

    fun resetPassword(
        newPassword: String,
        onSuccess: () -> Unit = {},
    ) {
        if (newPassword.length < 8) {
            val en = "Password must be at least 8 characters."
            val ar = "يجب أن تكون كلمة المرور 8 أحرف على الأقل."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        val service = syncService
        if (service == null) {
            val en = "Backend connection is not configured."
            val ar = "الاتصال بالخادم غير مُعدّ."
            _uiState.update { it.copy(authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        if (isNetworkOffline()) {
            val en = "No internet connection. Check your network and try again."
            val ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى."
            _uiState.update { it.copy(isOffline = true, authError = if (isArabic()) ar else en) }
            userSessionStore.postBanner(en, ar, isError = true)
            return
        }
        val actionKey = "reset_pw"
        if (!inFlightActionKeys.add(actionKey)) return

        val opGeneration = userSessionStore.currentGeneration()
        val resetToken = _uiState.value.pendingResetToken.ifBlank { pendingResetOtp }
        _uiState.update { it.copy(isLoading = true, authError = null, isOffline = false) }
        viewModelScope.launch {
            try {
                when (val res = service.resetPassword(resetToken, newPassword)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        pendingResetOtp = ""
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                pendingResetToken = "",
                                authError = null,
                            )
                        }
                        userSessionStore.postBanner(
                            en = "Password updated. Sign in with your new credentials.",
                            ar = "تم تحديث كلمة المرور. سجل الدخول ببياناتك الجديدة.",
                            isError = false,
                        )
                        onSuccess()
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            handleRecoveryFailure(res)
                        }
                    }
                }
            } finally {
                inFlightActionKeys.remove(actionKey)
                _uiState.update { if (it.isLoading) it.copy(isLoading = false) else it }
            }
        }
    }

    private suspend fun completeHydratedSignIn(
        service: SguRemoteSyncService,
        hydration: SyncHydrationResult,
        opGeneration: Long,
    ) {
        val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
            (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
        }
        val userWithAvatar = if (!avatarUrl.isNullOrBlank()) {
            hydration.user.copy(avatarUrl = avatarUrl)
        } else {
            hydration.user
        }
        if (userSessionStore.currentGeneration() != opGeneration) return

        appPreferences.setHasCompletedOnboarding(true)
        userSessionStore.persistCachedUser(appPreferences, userWithAvatar, expectedGeneration = opGeneration)
        snapshotStore.update { hydration.snapshot }
        userSessionStore.update {
            it.copy(
                isAuthenticated = true,
                currentUser = userWithAvatar,
                privacySettings = hydration.privacySettings,
                notificationPreferences = hydration.notificationPreferences,
                pendingTwoFactorSetup = null,
                isOffline = false,
            )
        }
        userSessionStore.emitSignal(
            SessionLifecycleSignal.RefreshFullSnapshot(
                user = userWithAvatar,
                snapshot = hydration.snapshot,
                privacySettings = hydration.privacySettings,
                notificationPreferences = hydration.notificationPreferences,
                syncWarnings = hydration.syncWarnings,
                navigateToHome = true,
                authGeneration = opGeneration,
            )
        )
        userSessionStore.postBanner(
            en = "Welcome back, ${userWithAvatar.nameEn}.",
            ar = "مرحباً بعودتك، ${userWithAvatar.nameAr}.",
            isError = false,
        )
        _uiState.update {
            it.copy(
                isLoading = false,
                isOffline = false,
                authError = null,
                pendingTwoFactorChallengeToken = null,
            )
        }
    }

    private fun handleRecoveryFailure(result: ApiResult<*>) {
        val isNetErr = result is ApiResult.NetworkError
        val msgEn = when (result) {
            is ApiResult.HttpError -> ApiResult.sanitizeUserMessage(result.message, "Request failed (${result.statusCode}).")
            is ApiResult.NetworkError -> ApiResult.sanitizeUserMessage(
                result.message,
                "Unable to connect. Please check your internet connection.",
            )
            is ApiResult.Success -> return
        }
        val msgAr = when (result) {
            is ApiResult.HttpError -> ApiResult.sanitizeUserMessage(
                result.message,
                "تعذر تنفيذ الطلب (${result.statusCode}).",
            )
            is ApiResult.NetworkError -> "تعذر الاتصال بالخادم. يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى."
            is ApiResult.Success -> return
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                isOffline = isNetErr,
                authError = if (isArabic()) msgAr else msgEn,
            )
        }
        userSessionStore.postBanner(msgEn, msgAr, isError = true)
    }
}
