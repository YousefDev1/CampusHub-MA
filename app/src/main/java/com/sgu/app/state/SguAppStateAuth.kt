package com.sgu.app.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.*
import com.sgu.app.data.SguDataSnapshot
import com.sgu.app.data.SguRepository
import com.sgu.app.data.*
import com.sgu.app.data.SessionLifecycleSignal
import com.sgu.app.data.SguSnapshotCacheCodec
import com.sgu.app.data.UserSessionStore
import com.sgu.app.di.SessionExpiryNotifier
import com.sgu.app.model.*
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.network.ApiResult
import com.sgu.app.notifications.SguServerUpdateBus
import com.sgu.app.network.StudentPersonalDetailsDto
import com.sgu.app.network.UpsertStudentPersonalDetailsRequest
import com.sgu.app.network.PusherChatClient
import com.sgu.app.network.AppPreferencesStorage
import com.sgu.app.network.InMemoryAppPreferences
import com.sgu.app.network.AttendanceSessionRecordInput
import com.sgu.app.network.MediaConfirmResponse
import com.sgu.app.network.PaymentIntentDto
import com.sgu.app.network.TwoFactorSetupDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

import com.sgu.app.feature.common.SguTimeFormatters

fun SguAppState.cancelTwoFactorChallenge() {
    _uiState.update {
        it.copy(
            pendingTwoFactorChallengeToken = null,
            authError = null,
            isLoading = false
        )
    }
}

fun SguAppState.submitTwoFactorLoginCode(
    code: String,
    deviceId: String = sessionDeviceId,
    deviceName: String = "SGU Mobile Android"
) {
    val challengeToken = _uiState.value.pendingTwoFactorChallengeToken
    if (challengeToken.isNullOrBlank()) return
    val cleanCode = code.trim()
    if (cleanCode.length < 6) {
        _uiState.update {
            it.copy(
                authError = if (it.isArabic) {
                    "أدخل رمز التحقق المكوّن من 6 أرقام."
                } else {
                    "Enter the 6-digit verification code."
                }
            )
        }
        return
    }
    val service = syncService ?: return
    _uiState.update { it.copy(isLoading = true, authError = null) }
    viewModelScope.launch {
        pendingLogoutJob?.join()
        val opGeneration = userSessionStore.incrementGeneration()
        when (val result = service.completeTwoFactorLogin(challengeToken, cleanCode, deviceId, deviceName)) {
            is ApiResult.Success -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val hydration = result.data
                val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
                    (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                }
                val userWithAvatar = if (!avatarUrl.isNullOrBlank()) {
                    hydration.user.copy(avatarUrl = avatarUrl)
                } else {
                    hydration.user
                }
                if (authSessionGeneration.get() != opGeneration) return@launch
                appPreferences.setHasCompletedOnboarding(true)
                persistCachedUser(userWithAvatar, expectedGeneration = opGeneration)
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
                val home = homeRouteForRole(userWithAvatar.role)
                val merged = updateDataSnapshot(
                    updateUi = { it, mergedSnap ->
                        val shouldNavigateHome = it.currentRoute == SguRoute.Splash || SguRbac.isAuthRoute(it.currentRoute)
                        it.copy(
                            isAuthenticated = true,
                            isSyncing = false,
                            hasCompletedOnboarding = true,
                            currentUser = userWithAvatar,
                            data = mergedSnap,
                            privacySettings = hydration.privacySettings,
                            notificationPreferences = hydration.notificationPreferences,
                            syncWarnings = hydration.syncWarnings,
                            currentRoute = if (shouldNavigateHome) home else it.currentRoute,
                            backStack = if (shouldNavigateHome) listOf(home) else it.backStack,
                            permissionDeniedRoute = null,
                            isLoading = false,
                            isOffline = false,
                            authError = null,
                            pendingTwoFactorChallengeToken = null,
                            lastBannerMessageEn = "Welcome back, ${userWithAvatar.nameEn}.",
                            lastBannerMessageAr = "مرحباً بعودتك، ${userWithAvatar.nameAr}.",
                            isBannerError = false
                        )
                    }
                ) { existing ->
                    mergePreservingLoadedData(existing, hydration.snapshot, hydration.syncWarnings)
                }
                persistCachedSnapshot(merged, expectedGeneration = opGeneration)
            }
            is ApiResult.HttpError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val msgEn = result.message.ifBlank { "Invalid verification code. Please try again." }
                val msgAr = if (result.statusCode in listOf(401, 422)) {
                    "رمز التحقق غير صحيح أو منتهي الصلاحية. حاول مرة أخرى."
                } else {
                    msgEn
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authError = if (it.isArabic) msgAr else msgEn
                    )
                }
            }
            is ApiResult.NetworkError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOffline = true,
                        authError = if (it.isArabic) {
                            "تعذر الاتصال بالخادم. تحقق من الإنترنت وحاول مجدداً."
                        } else {
                            "Unable to reach server. Check your connection and try again."
                        }
                    )
                }
            }
        }
    }
}

fun SguAppState.clearAuthError() {
    _uiState.update { it.copy(authError = null) }
}

fun SguAppState.completeOnboarding() {
    appPreferences.setHasCompletedOnboarding(true)
    _uiState.update {
        it.copy(
            hasCompletedOnboarding = true,
            currentRoute = SguRoute.Welcome,
            backStack = listOf(SguRoute.Welcome)
        )
    }
}

fun SguAppState.loginWithCredentials(
    identifier: String,
    password: String,
    deviceId: String = sessionDeviceId,
    deviceName: String = "SGU Mobile Android"
): Boolean {
    val cleanId = identifier.trim()
    if (cleanId.isEmpty() || password.isEmpty()) {
        _uiState.update {
            it.copy(
                authError = "Please enter your email or university ID and password.",
                lastBannerMessageEn = "Please enter your credentials.",
                lastBannerMessageAr = "يرجى إدخال البريد الإلكتروني وكلمة المرور.",
                isBannerError = true
            )
        }
        return false
    }
    if (isCurrentlyOffline()) {
        _uiState.update {
            it.copy(
                isOffline = true,
                authError = if (it.isArabic) {
                    "لا يوجد اتصال بالإنترنت. تحقق من الواي فاي أو بيانات الهاتف وحاول مجدداً."
                } else {
                    "No internet connection. Check your Wi-Fi or mobile data and try again."
                },
                lastBannerMessageEn = "No internet connection.",
                lastBannerMessageAr = "لا يوجد اتصال بالإنترنت.",
                isBannerError = true
            )
        }
        return false
    }
    val service = syncService
    if (service == null) {
        _uiState.update {
            it.copy(
                authError = "Backend service unavailable. Cannot verify credentials offline.",
                lastBannerMessageEn = "Backend service unavailable.",
                lastBannerMessageAr = "خدمة الخادم غير متاحة.",
                isBannerError = true
            )
        }
        return false
    }
    _uiState.update {
        it.copy(
            isLoading = true,
            authError = null,
            isOffline = false,
            screenErrorEn = null,
            screenErrorAr = null
        )
    }
    viewModelScope.launch {
        pendingLogoutJob?.join()
        val opGeneration = userSessionStore.incrementGeneration()
        when (val result = service.login(cleanId, password, deviceId, deviceName)) {
            is ApiResult.Success -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val hydration = result.data
                val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
                    (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                }
                val userWithAvatar = if (!avatarUrl.isNullOrBlank()) {
                    hydration.user.copy(avatarUrl = avatarUrl)
                } else {
                    hydration.user
                }
                if (authSessionGeneration.get() != opGeneration) return@launch
                appPreferences.setHasCompletedOnboarding(true)
                persistCachedUser(userWithAvatar, expectedGeneration = opGeneration)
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
                val home = homeRouteForRole(userWithAvatar.role)
                updateDataSnapshot(
                    updateUi = { it, snap ->
                        it.copy(
                            isAuthenticated = true,
                            isSyncing = false,
                            hasCompletedOnboarding = true,
                            currentUser = userWithAvatar,
                            data = snap,
                            privacySettings = hydration.privacySettings,
                            notificationPreferences = hydration.notificationPreferences,
                            syncWarnings = hydration.syncWarnings,
                            currentRoute = home,
                            backStack = listOf(home),
                            permissionDeniedRoute = null,
                            isLoading = false,
                            isOffline = false,
                            authError = null,
                            pendingTwoFactorChallengeToken = null,
                            lastBannerMessageEn = "Welcome back, ${userWithAvatar.nameEn}.",
                            lastBannerMessageAr = "مرحباً بعودتك، ${userWithAvatar.nameAr}.",
                            isBannerError = false
                        )
                    }
                ) { hydration.snapshot }
                persistCachedSnapshot(hydration.snapshot, expectedGeneration = opGeneration)
            }
            is ApiResult.HttpError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                if (result.code == "TWO_FACTOR_REQUIRED") {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = null,
                            pendingTwoFactorChallengeToken = result.message,
                            lastBannerMessageEn = null,
                            lastBannerMessageAr = null,
                            isBannerError = false
                        )
                    }
                    return@launch
                }
                val isUserCodeRequired = result.statusCode == 422 &&
                    result.message.contains("user code", ignoreCase = true)
                val msgEn = when {
                    isUserCodeRequired -> "Please sign in using your 6-digit university code (e.g., 260001)."
                    result.code == "ACCOUNT_SUSPENDED" -> "This account is suspended. Please contact university administration."
                    result.code == "ACCOUNT_INACTIVE" || result.code == "ACCOUNT_DISABLED" -> "This account is inactive. Please contact university administration."
                    else -> result.message.ifBlank { "Sign-in failed (${result.statusCode})." }
                }
                val msgAr = when {
                    isUserCodeRequired -> "يرجى تسجيل الدخول باستخدام كود المستخدم المكون من 6 أرقام (مثال: 260001)."
                    result.code == "ACCOUNT_SUSPENDED" -> "هذا الحساب موقوف. يرجى التواصل مع إدارة الجامعة."
                    result.code == "ACCOUNT_INACTIVE" || result.code == "ACCOUNT_DISABLED" -> "هذا الحساب غير نشط. يرجى التواصل مع إدارة الجامعة."
                    else -> msgEn
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authError = if (it.isArabic) msgAr else msgEn,
                        lastBannerMessageEn = msgEn,
                        lastBannerMessageAr = msgAr,
                        isBannerError = true
                    )
                }
            }
            is ApiResult.NetworkError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val msg = result.message.ifBlank { "Network error. Please check your connection." }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isOffline = true,
                        authError = msg,
                        lastBannerMessageEn = msg,
                        lastBannerMessageAr = "تعذر الاتصال بالخادم.",
                        isBannerError = true
                    )
                }
            }
        }
    }
    return true
}

fun SguAppState.registerAccount(
    name: String,
    email: String,
    password: String,
    universityId: String? = null,
    facultyId: String? = null,
    departmentId: String? = null,
    nameAr: String? = null,
    phone: String? = null,
    onResult: (Boolean) -> Unit = {}
) {
    val service = requireBackendService() ?: run {
        onResult(false)
        return
    }
    if (isCurrentlyOffline()) {
        setBanner(
            en = "No internet connection. Check your network and try again.",
            ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
        _uiState.update { it.copy(isOffline = true) }
        onResult(false)
        return
    }
    _uiState.update { it.copy(isLoading = true, authError = null) }
    viewModelScope.launch {
        pendingLogoutJob?.join()
        val opGeneration = userSessionStore.incrementGeneration()
        val instInt = universityId?.trim()?.toIntOrNull()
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
                if (authSessionGeneration.get() != opGeneration) {
                    onResult(false)
                    return@launch
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        lastBannerMessageEn = "Account created. Completing workspace setup...",
                        lastBannerMessageAr = "تم إنشاء الحساب بنجاح.",
                        isBannerError = false
                    )
                }
                restoreSession()
                onResult(true)
            }
            is ApiResult.HttpError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val msg = res.message.ifBlank { "Registration failed (${res.statusCode})." }
                _uiState.update { it.copy(isLoading = false, authError = msg) }
                handleBackendFailure(res)
                onResult(false)
            }
            is ApiResult.NetworkError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val msg = res.message.ifBlank { "Registration failed." }
                _uiState.update { it.copy(isLoading = false, authError = msg) }
                handleBackendFailure(res)
                onResult(false)
            }
        }
    }
}

fun SguAppState.requestPasswordReset(email: String, onSuccess: () -> Unit = {}) {
    val trimmed = email.trim()
    if (!trimmed.contains("@")) {
        setBanner("Enter a valid email address.", "أدخل بريداً إلكترونياً صحيحاً.", isError = true)
        return
    }
    launchGuardedAction(actionKey = "forgot_pw_$trimmed") { service, opGeneration ->
        when (val res = service.forgotPassword(trimmed)) {
            is ApiResult.Success -> {
                if (opGeneration != authSessionGeneration.get()) return@launchGuardedAction
                _uiState.update {
                    it.copy(
                        pendingResetEmail = trimmed,
                        pendingResetToken = "",
                        currentRoute = SguRoute.OtpVerification,
                        backStack = it.backStack + SguRoute.OtpVerification,
                        lastBannerMessageEn = "Verification code sent to $trimmed.",
                        lastBannerMessageAr = "تم إرسال رمز التحقق إلى $trimmed.",
                        isBannerError = false
                    )
                }
                onSuccess()
            }
            else -> if (opGeneration == authSessionGeneration.get()) handleBackendFailure(res)
        }
    }
}

fun SguAppState.verifyOtp(code: String, onSuccess: () -> Unit = {}) {
    val trimmedCode = code.trim()
    if (trimmedCode.length < 4) {
        setBanner("Enter the verification code.", "أدخل رمز التحقق.", isError = true)
        return
    }
    val email = _uiState.value.pendingResetEmail
    launchGuardedAction(actionKey = "verify_otp_$email") { service, opGeneration ->
        when (val res = service.verifyOtp(email, trimmedCode)) {
            is ApiResult.Success -> {
                if (opGeneration != authSessionGeneration.get()) return@launchGuardedAction
                _uiState.update {
                    it.copy(
                        pendingResetOtp = trimmedCode,
                        pendingResetToken = res.data.reset_token.orEmpty(),
                        currentRoute = SguRoute.ResetPassword,
                        backStack = it.backStack + SguRoute.ResetPassword,
                        isBannerError = false
                    )
                }
                onSuccess()
            }
            else -> if (opGeneration == authSessionGeneration.get()) handleBackendFailure(res)
        }
    }
}

fun SguAppState.resetPassword(newPassword: String, onSuccess: () -> Unit = {}) {
    if (newPassword.length < 8) {
        setBanner("Password must be at least 8 characters.", "يجب أن تكون كلمة المرور 8 أحرف على الأقل.", isError = true)
        return
    }
    val resetToken = _uiState.value.pendingResetToken.ifBlank { _uiState.value.pendingResetOtp }
    launchGuardedAction(actionKey = "reset_pw") { service, opGeneration ->
        when (val res = service.resetPassword(resetToken, newPassword)) {
            is ApiResult.Success -> {
                if (opGeneration != authSessionGeneration.get()) return@launchGuardedAction
                _uiState.update {
                    it.copy(
                        pendingResetOtp = "",
                        pendingResetToken = "",
                        currentRoute = SguRoute.Login,
                        backStack = listOf(SguRoute.Welcome, SguRoute.Login),
                        lastBannerMessageEn = "Password updated. Sign in with your new credentials.",
                        lastBannerMessageAr = "تم تحديث كلمة المرور. سجل الدخول ببياناتك الجديدة.",
                        isBannerError = false
                    )
                }
                onSuccess()
            }
            else -> if (opGeneration == authSessionGeneration.get()) handleBackendFailure(res)
        }
    }
}

fun SguAppState.logout(allDevices: Boolean = false) {
    val oldAvatarPath = _uiState.value.currentUser.avatarLocalPath
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    pusherChatClient.disconnect()
    sessionLoadedRouteKeys.clear()
    persistCachedUser(null)
    persistCachedSnapshot(null)
    syncService?.clearCache()
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
            notificationPreferences = NotificationPreferences(),
            privacySettings = PrivacySettings(),
            pendingTwoFactorSetup = null,
        )
    }
    if (!oldAvatarPath.isNullOrBlank()) {
        runCatching { File(oldAvatarPath).delete() }
    }
    val service = syncService
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                notificationPreferences = NotificationPreferences(),
                privacySettings = PrivacySettings(),
                data = SguDataSnapshot(),
                notificationsPage = 1,
                notificationsHasMore = true,
                syncWarnings = emptyList(),
                screenErrorEn = null,
                screenErrorAr = null,
                pendingResetToken = "",
                pendingTwoFactorSetup = null,
                pendingTwoFactorChallengeToken = null,
                authError = null,
                currentRoute = SguRoute.Welcome,
                backStack = listOf(SguRoute.Welcome),
                permissionDeniedRoute = null
            )
        }
    }
    if (service != null) {
        val prevLogout = pendingLogoutJob
        pendingLogoutJob = viewModelScope.launch {
            prevLogout?.join()
            runCatching { service.logout(allDevices) }
        }
    }
}


internal fun SguAppState.clearLocalSessionForTwoFactorChallenge(challengeToken: String) {
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    pusherChatClient.disconnect()
    sessionLoadedRouteKeys.clear()
    persistCachedUser(null)
    persistCachedSnapshot(null)
    syncService?.clearSessionTokens()
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
            notificationPreferences = NotificationPreferences(),
            privacySettings = PrivacySettings(),
            pendingTwoFactorSetup = null,
        )
    }
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                notificationPreferences = NotificationPreferences(),
                privacySettings = PrivacySettings(),
                data = SguDataSnapshot(),
                pendingTwoFactorChallengeToken = challengeToken,
                pendingTwoFactorSetup = null,
                authError = null,
                currentRoute = SguRoute.Login,
                backStack = listOf(SguRoute.Welcome, SguRoute.Login),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Password updated. Enter your 2FA code to sign in.",
                lastBannerMessageAr = "تم تحديث كلمة المرور. أدخل رمز التحقق الثنائي لإتمام الدخول.",
                isBannerError = false
            )
        }
    }
}


fun SguAppState.restoreSession() {
    val service = syncService ?: run {
        _uiState.update { it.copy(isRestoringSession = false, isLoading = false) }
        return
    }
    if (!service.hasSavedSession()) {
        _uiState.update {
            it.copy(
                isRestoringSession = false,
                isLoading = false,
                isAuthenticated = false,
                currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack
            )
        }
        return
    }
    val hasInstantSession = _uiState.value.isAuthenticated && _uiState.value.currentUser.id.isNotBlank()
    viewModelScope.launch {
        pendingLogoutJob?.join()
        val opGeneration = userSessionStore.incrementGeneration()
        _uiState.update {
            it.copy(
                isRestoringSession = !hasInstantSession,
                isLoading = !hasInstantSession,
                isSyncing = hasInstantSession,
                authError = null,
                screenErrorEn = null,
                screenErrorAr = null,
                isOffline = false
            )
        }
        when (val result = service.restoreSession(sessionDeviceId)) {
            null -> if (authSessionGeneration.get() == opGeneration) _uiState.update {
                it.copy(
                    isLoading = false,
                    isRestoringSession = false,
                    isAuthenticated = false,
                    currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                    backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack
                )
            }
            is ApiResult.Success -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val hydration = result.data
                val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
                    (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                }
                val userWithAvatar = if (!avatarUrl.isNullOrBlank()) {
                    hydration.user.copy(avatarUrl = avatarUrl)
                } else {
                    hydration.user
                }
                if (authSessionGeneration.get() != opGeneration) return@launch
                appPreferences.setHasCompletedOnboarding(true)
                persistCachedUser(userWithAvatar, expectedGeneration = opGeneration)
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
                val home = homeRouteForRole(userWithAvatar.role)
                val merged = updateDataSnapshot(
                    updateUi = { it, mergedSnap ->
                        val shouldNavigateHome = it.currentRoute == SguRoute.Splash || SguRbac.isAuthRoute(it.currentRoute)
                        it.copy(
                            isAuthenticated = true,
                            isSyncing = false,
                            hasCompletedOnboarding = true,
                            currentUser = userWithAvatar,
                            data = mergedSnap,
                            privacySettings = hydration.privacySettings,
                            notificationPreferences = hydration.notificationPreferences,
                            syncWarnings = hydration.syncWarnings,
                            currentRoute = if (shouldNavigateHome) home else it.currentRoute,
                            backStack = if (shouldNavigateHome) listOf(home) else it.backStack,
                            permissionDeniedRoute = null,
                            isLoading = false,
                            isRestoringSession = false,
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null,
                            authError = null
                        )
                    }
                ) { existing ->
                    mergePreservingLoadedData(existing, hydration.snapshot, hydration.syncWarnings)
                }
                persistCachedSnapshot(merged, expectedGeneration = opGeneration)
            }
            is ApiResult.HttpError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val unauthorized = result.statusCode == 401 || result.statusCode == 403
                if (unauthorized) {
                    userSessionStore.incrementGeneration()
                    sessionLoadedRouteKeys.clear()
                    persistCachedUser(null)
                    persistCachedSnapshot(null)
                    userSessionStore.update {
                        it.copy(
                            isAuthenticated = false,
                            currentUser = User.empty(),
                            notificationPreferences = NotificationPreferences(),
                            privacySettings = PrivacySettings(),
                            pendingTwoFactorSetup = null,
                        )
                    }
                    synchronized(snapshotLock) {
                        repository.clear()
                        _uiState.update {
                            it.copy(
                                notificationPreferences = NotificationPreferences(),
                                privacySettings = PrivacySettings(),
                                pendingTwoFactorSetup = null,
                                isLoading = false,
                                isRestoringSession = false,
                                isAuthenticated = false,
                                currentUser = User.empty(),
                                data = SguDataSnapshot(),
                                currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                                backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack,
                                screenErrorEn = null,
                                screenErrorAr = null,
                                authError = null
                            )
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRestoringSession = false,
                            isAuthenticated = false,
                            currentUser = User.empty(),
                            currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                            backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack,
                            screenErrorEn = result.message,
                            screenErrorAr = result.message,
                            authError = result.message
                        )
                    }
                }
            }
            is ApiResult.NetworkError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val msg = result.message.ifBlank { "Network error. Please check your connection." }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSyncing = false,
                        isRestoringSession = false,
                        isOffline = true,
                        screenErrorEn = msg,
                        screenErrorAr = "تعذر الاتصال بالخادم.",
                        currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                        backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack,
                        lastBannerMessageEn = msg,
                        lastBannerMessageAr = "تعذر الاتصال بالخادم.",
                        isBannerError = true
                    )
                }
            }
        }
    }
}

fun SguAppState.onSessionExpired() {
    val current = _uiState.value
    if (!current.isAuthenticated &&
        (current.currentRoute == SguRoute.Welcome || current.currentRoute == SguRoute.Login)
    ) {
        return
    }
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    pusherChatClient.disconnect()
    persistCachedUser(null)
    sessionLoadedRouteKeys.clear()
    persistCachedSnapshot(null)
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
            notificationPreferences = NotificationPreferences(),
            privacySettings = PrivacySettings(),
            pendingTwoFactorSetup = null,
        )
    }
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                notificationPreferences = NotificationPreferences(),
                privacySettings = PrivacySettings(),
                pendingTwoFactorSetup = null,
                data = SguDataSnapshot(),
                authError = null,
                pendingTwoFactorChallengeToken = null,
                currentRoute = SguRoute.Welcome,
                backStack = listOf(SguRoute.Welcome),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Your session expired. Please sign in again.",
                lastBannerMessageAr = "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى.",
                isBannerError = true
            )
        }
    }
}
