package com.example.sgumobile.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sgumobile.data.BackendMapper
import com.example.sgumobile.data.CampusDataSnapshot
import com.example.sgumobile.data.CampusRepository
import com.example.sgumobile.data.RemoteCampusSyncService
import com.example.sgumobile.model.*
import com.example.sgumobile.navigation.CampusRbac
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.navigation.homeRouteForRole
import com.example.sgumobile.network.ApiResult
import com.example.sgumobile.network.MediaConfirmResponse
import com.example.sgumobile.network.PaymentIntentDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Full reactive UI state for SGU across Modules A–P.
 * Starts empty and unauthenticated; populated strictly from backend responses.
 */
data class CampusUiState(
    val isAuthenticated: Boolean = false,
    val hasCompletedOnboarding: Boolean = true,
    val currentUser: User = User.empty(),
    val currentRoute: CampusRoute = CampusRoute.Splash,
    val backStack: List<CampusRoute> = listOf(CampusRoute.Splash),
    val permissionDeniedRoute: CampusRoute? = null,
    val isDarkTheme: Boolean = false,
    val isArabic: Boolean = false,
    val simulationMode: UiSimulationMode = UiSimulationMode.NORMAL,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val data: CampusDataSnapshot = CampusDataSnapshot(),
    val pendingResetEmail: String = "",
    val pendingResetOtp: String = "",
    val lastBannerMessageEn: String? = null,
    val lastBannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
    val isOffline: Boolean = false,
    val screenErrorEn: String? = null,
    val screenErrorAr: String? = null,
    val syncWarnings: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isSyncing: Boolean = false,
    val authError: String? = null
) {
    val unreadNotificationsCount: Int
        get() = data.notifications.count { !it.isRead }

    val unreadMessagesCount: Int
        get() = data.conversations.sumOf { it.unreadCount }

    /**
     * Students only see PUBLISHED grades; academic staff / TAs / Admin see all grades.
     */
    val visibleGradesForCurrentUser: List<GradeItem>
        get() = if (currentUser.role == UserRole.STUDENT) {
            data.grades.filter { it.status == GradeStatus.PUBLISHED }
        } else {
            data.grades
        }
}

/**
 * Single source of truth reactive state holder (ViewModel) for SGU.
 * Pure-JVM friendly (no Android Context required) so unit tests run directly on JUnit.
 */
class CampusAppState(
    private val repository: CampusRepository = CampusRepository(),
    private val syncService: RemoteCampusSyncService? = null
) : ViewModel() {

    private val sessionDeviceId = "android-${UUID.randomUUID()}"

    private val _uiState = MutableStateFlow(
        CampusUiState(
            currentUser = User.empty(),
            data = repository.current()
        )
    )
    val uiState: StateFlow<CampusUiState> = _uiState.asStateFlow()

    init {
        if (syncService != null) {
            restoreSession()
        }
    }

    // ========================================================================
    // RBAC & Navigation
    // ========================================================================

    fun canAccessRoute(role: UserRole, route: CampusRoute): Boolean =
        CampusRbac.canAccessRoute(role, route)

    fun navigateTo(route: CampusRoute): Boolean {
        val state = _uiState.value
        if (!state.isAuthenticated && !CampusRbac.isAuthRoute(route)) {
            setBanner(
                en = "Please sign in first to access SGU.",
                ar = "يرجى تسجيل الدخول أولاً للوصول إلى التطبيق.",
                isError = true
            )
            _uiState.update {
                it.copy(
                    currentRoute = CampusRoute.Welcome,
                    backStack = listOf(CampusRoute.Welcome),
                    permissionDeniedRoute = null
                )
            }
            return false
        }
        if (!CampusRbac.canAccessRoute(state.currentUser.role, route)) {
            _uiState.update {
                it.copy(
                    permissionDeniedRoute = route,
                    isBannerError = true,
                    lastBannerMessageEn = "Access restricted for ${state.currentUser.role.displayNameEn}.",
                    lastBannerMessageAr = "الوصول مقيد لدور ${state.currentUser.role.displayNameAr}."
                )
            }
            return false
        }
        _uiState.update { current ->
            val updatedStack = if (current.currentRoute == route) {
                current.backStack
            } else {
                current.backStack + route
            }
            current.copy(
                currentRoute = route,
                backStack = updatedStack,
                permissionDeniedRoute = null
            )
        }
        return true
    }

    fun selectBottomTab(route: CampusRoute): Boolean {
        val state = _uiState.value
        if (!state.isAuthenticated && !CampusRbac.isAuthRoute(route)) {
            setBanner(
                en = "Please sign in first.",
                ar = "يرجى تسجيل الدخول أولاً.",
                isError = true
            )
            _uiState.update {
                it.copy(
                    currentRoute = CampusRoute.Welcome,
                    backStack = listOf(CampusRoute.Welcome),
                    permissionDeniedRoute = null
                )
            }
            return false
        }
        if (!CampusRbac.canAccessRoute(state.currentUser.role, route)) {
            _uiState.update { it.copy(permissionDeniedRoute = route) }
            return false
        }
        _uiState.update {
            it.copy(
                currentRoute = route,
                backStack = listOf(route),
                permissionDeniedRoute = null
            )
        }
        return true
    }

    fun navigateBack(): Boolean {
        val stack = _uiState.value.backStack
        if (stack.size <= 1) return false
        val newStack = stack.dropLast(1)
        _uiState.update {
            it.copy(
                currentRoute = newStack.last(),
                backStack = newStack,
                permissionDeniedRoute = null
            )
        }
        return true
    }

    fun clearPermissionDenied() {
        _uiState.update { it.copy(permissionDeniedRoute = null) }
    }

    // ========================================================================
    // Theme & Locale
    // ========================================================================

    fun setDarkTheme(enabled: Boolean) {
        _uiState.update { it.copy(isDarkTheme = enabled) }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(isDarkTheme = !it.isDarkTheme) }
    }

    fun setArabic(isArabic: Boolean) {
        _uiState.update { it.copy(isArabic = isArabic) }
    }

    fun toggleLanguage() {
        _uiState.update { it.copy(isArabic = !it.isArabic) }
    }

    fun setSimulationMode(mode: UiSimulationMode) {
        _uiState.update { it.copy(simulationMode = mode) }
    }

    fun clearBannerMessage() {
        _uiState.update {
            it.copy(
                lastBannerMessageEn = null,
                lastBannerMessageAr = null,
                isBannerError = false
            )
        }
    }

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(
                lastBannerMessageEn = en,
                lastBannerMessageAr = ar,
                isBannerError = isError
            )
        }
    }

    private fun requireBackendService(): RemoteCampusSyncService? {
        val service = syncService
        if (service == null) {
            setBanner(
                en = "Backend connection is not configured.",
                ar = "الاتصال بالخادم غير مُعدّ.",
                isError = true
            )
            return null
        }
        return service
    }

    private fun handleBackendFailure(result: ApiResult<*>) {
        val isNetErr = result is ApiResult.NetworkError
        val msgEn = when (result) {
            is ApiResult.HttpError -> result.message.ifBlank { "Request failed (${result.statusCode})." }
            is ApiResult.NetworkError -> result.message.ifBlank { "Network error. Please check your connection." }
            is ApiResult.Success -> return
        }
        val msgAr = when (result) {
            is ApiResult.HttpError -> result.message.ifBlank { "تعذر تنفيذ الطلب (${result.statusCode})." }
            is ApiResult.NetworkError -> result.message.ifBlank { "خطأ في الشبكة. يرجى التحقق من الاتصال." }
            is ApiResult.Success -> return
        }
        _uiState.update {
            it.copy(
                isOffline = isNetErr,
                screenErrorEn = msgEn,
                screenErrorAr = msgAr,
                lastBannerMessageEn = msgEn,
                lastBannerMessageAr = msgAr,
                isBannerError = true
            )
        }
    }

    // ========================================================================
    // Module A – Authentication & Session Restoration
    // ========================================================================

    fun restoreSession() {
        val service = syncService ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    authError = null,
                    screenErrorEn = null,
                    screenErrorAr = null,
                    isOffline = false
                )
            }
            when (val result = service.restoreSession(sessionDeviceId)) {
                null -> _uiState.update {
                    it.copy(
                        isLoading = false,
                        isAuthenticated = false,
                        currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                        backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack
                    )
                }
                is ApiResult.Success -> {
                    val hydration = result.data
                    repository.update { hydration.snapshot }
                    val home = homeRouteForRole(hydration.user.role)
                    _uiState.update {
                        it.copy(
                            isAuthenticated = true,
                            hasCompletedOnboarding = true,
                            currentUser = hydration.user,
                            data = hydration.snapshot,
                            syncWarnings = hydration.syncWarnings,
                            currentRoute = home,
                            backStack = listOf(home),
                            permissionDeniedRoute = null,
                            isLoading = false,
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null,
                            authError = null
                        )
                    }
                }
                is ApiResult.HttpError -> {
                    val unauthorized = result.statusCode == 401 || result.statusCode == 403
                    if (unauthorized) {
                        repository.clear()
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = false,
                            currentUser = User.empty(),
                            data = if (unauthorized) CampusDataSnapshot() else it.data,
                            currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                            backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack,
                            screenErrorEn = if (unauthorized) null else result.message,
                            screenErrorAr = if (unauthorized) null else result.message,
                            authError = if (unauthorized) null else result.message
                        )
                    }
                }
                is ApiResult.NetworkError -> {
                    val msg = result.message.ifBlank { "Network error. Please check your connection." }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isOffline = true,
                            screenErrorEn = msg,
                            screenErrorAr = "تعذر الاتصال بالخادم.",
                            currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                            backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack,
                            lastBannerMessageEn = msg,
                            lastBannerMessageAr = "تعذر الاتصال بالخادم.",
                            isBannerError = true
                        )
                    }
                }
            }
        }
    }

    fun refreshFromBackend() {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    screenErrorEn = null,
                    screenErrorAr = null,
                    isOffline = false
                )
            }
            val result = service.restoreSession(sessionDeviceId)
            when (result) {
                is ApiResult.Success -> {
                    val hydration = result.data
                    repository.update { hydration.snapshot }
                    _uiState.update {
                        it.copy(
                            currentUser = hydration.user,
                            data = hydration.snapshot,
                            syncWarnings = hydration.syncWarnings,
                            isSyncing = false,
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null
                        )
                    }
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSyncing = false) }
                    handleBackendFailure(result)
                }
                null -> {
                    _uiState.update { it.copy(isSyncing = false) }
                    onSessionExpired()
                }
            }
        }
    }

    fun syncDelta() {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, screenErrorEn = null, screenErrorAr = null) }
            when (val result = service.syncDelta(_uiState.value.data)) {
                is ApiResult.Success -> {
                    repository.update { result.data }
                    _uiState.update {
                        it.copy(
                            data = result.data,
                            isSyncing = false,
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null
                        )
                    }
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSyncing = false) }
                    handleBackendFailure(result)
                }
            }
        }
    }

    fun onSessionExpired() {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isSyncing = false,
                currentUser = User.empty(),
                data = CampusDataSnapshot(),
                authError = null,
                currentRoute = CampusRoute.Welcome,
                backStack = listOf(CampusRoute.Welcome),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Your session expired. Please sign in again.",
                lastBannerMessageAr = "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى.",
                isBannerError = true
            )
        }
    }

    fun completeOnboarding() {
        _uiState.update {
            it.copy(
                hasCompletedOnboarding = true,
                currentRoute = CampusRoute.Welcome,
                backStack = listOf(CampusRoute.Welcome)
            )
        }
    }

    fun loginWithCredentials(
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
            when (val result = service.login(cleanId, password, deviceId, deviceName)) {
                is ApiResult.Success -> {
                    val hydration = result.data
                    repository.update { hydration.snapshot }
                    val home = homeRouteForRole(hydration.user.role)
                    _uiState.update {
                        it.copy(
                            isAuthenticated = true,
                            hasCompletedOnboarding = true,
                            currentUser = hydration.user,
                            data = hydration.snapshot,
                            syncWarnings = hydration.syncWarnings,
                            currentRoute = home,
                            backStack = listOf(home),
                            permissionDeniedRoute = null,
                            isLoading = false,
                            isOffline = false,
                            authError = null,
                            lastBannerMessageEn = "Welcome back, ${hydration.user.nameEn}.",
                            lastBannerMessageAr = "مرحباً بعودتك، ${hydration.user.nameAr}.",
                            isBannerError = false
                        )
                    }
                }
                is ApiResult.HttpError -> {
                    val msg = result.message.ifBlank { "Sign-in failed (${result.statusCode})." }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authError = msg,
                            lastBannerMessageEn = msg,
                            lastBannerMessageAr = msg,
                            isBannerError = true
                        )
                    }
                }
                is ApiResult.NetworkError -> {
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

    fun registerAccount(
        name: String,
        email: String,
        password: String,
        universityId: String? = null,
        facultyId: String? = null,
        departmentId: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onResult(false)
            return
        }
        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            when (val res = service.register(name.trim(), email.trim(), password, universityId, facultyId, departmentId)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentRoute = CampusRoute.AccountPending,
                            backStack = it.backStack + CampusRoute.AccountPending,
                            lastBannerMessageEn = "Registration submitted for approval.",
                            lastBannerMessageAr = "تم إرسال طلب التسجيل للمراجعة.",
                            isBannerError = false
                        )
                    }
                    onResult(true)
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    val msg = when (res) {
                        is ApiResult.HttpError -> res.message
                        is ApiResult.NetworkError -> res.message
                        else -> "Registration failed."
                    }
                    _uiState.update { it.copy(isLoading = false, authError = msg) }
                    handleBackendFailure(res)
                    onResult(false)
                }
            }
        }
    }

    fun requestPasswordReset(email: String, onSuccess: () -> Unit = {}) {
        val trimmed = email.trim()
        if (!trimmed.contains("@")) {
            setBanner("Enter a valid email address.", "أدخل بريداً إلكترونياً صحيحاً.", isError = true)
            return
        }
        val service = requireBackendService() ?: return
        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            when (val res = service.forgotPassword(trimmed)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingResetEmail = trimmed,
                            currentRoute = CampusRoute.OtpVerification,
                            backStack = it.backStack + CampusRoute.OtpVerification,
                            lastBannerMessageEn = "Verification code sent to $trimmed.",
                            lastBannerMessageAr = "تم إرسال رمز التحقق إلى $trimmed.",
                            isBannerError = false
                        )
                    }
                    onSuccess()
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(res)
                }
            }
        }
    }

    fun verifyOtp(code: String, onSuccess: () -> Unit = {}) {
        val trimmedCode = code.trim()
        if (trimmedCode.length < 4) {
            setBanner("Enter the verification code.", "أدخل رمز التحقق.", isError = true)
            return
        }
        val email = _uiState.value.pendingResetEmail
        val service = requireBackendService() ?: return
        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            when (val res = service.verifyOtp(email, trimmedCode)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingResetOtp = trimmedCode,
                            currentRoute = CampusRoute.ResetPassword,
                            backStack = it.backStack + CampusRoute.ResetPassword,
                            isBannerError = false
                        )
                    }
                    onSuccess()
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(res)
                }
            }
        }
    }

    fun resetPassword(newPassword: String, onSuccess: () -> Unit = {}) {
        if (newPassword.length < 6) {
            setBanner("Password must be at least 6 characters.", "يجب أن تكون كلمة المرور 6 أحرف على الأقل.", isError = true)
            return
        }
        val service = requireBackendService() ?: return
        val email = _uiState.value.pendingResetEmail
        val otp = _uiState.value.pendingResetOtp
        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            when (val res = service.resetPassword(email, otp, newPassword)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingResetOtp = "",
                            currentRoute = CampusRoute.Login,
                            backStack = listOf(CampusRoute.Welcome, CampusRoute.Login),
                            lastBannerMessageEn = "Password updated. Sign in with your new credentials.",
                            lastBannerMessageAr = "تم تحديث كلمة المرور. سجل الدخول ببياناتك الجديدة.",
                            isBannerError = false
                        )
                    }
                    onSuccess()
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(res)
                }
            }
        }
    }

    fun logout(allDevices: Boolean = false) {
        syncService?.let { service ->
            viewModelScope.launch {
                service.logout(allDevices)
            }
        }
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isSyncing = false,
                currentUser = User.empty(),
                data = CampusDataSnapshot(),
                authError = null,
                currentRoute = CampusRoute.Welcome,
                backStack = listOf(CampusRoute.Welcome),
                permissionDeniedRoute = null
            )
        }
    }

    // ========================================================================
    // Media Upload Helper (Cloudflare R2 Presigned URL flow)
    // ========================================================================

    fun uploadMedia(
        bytes: ByteArray,
        filename: String,
        mimeType: String,
        category: String,
        onResult: (ApiResult<MediaConfirmResponse>) -> Unit
    ) {
        val service = requireBackendService() ?: run {
            onResult(ApiResult.NetworkError(IllegalStateException("Backend connection is not configured.")))
            return
        }
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val res = service.uploadMediaToR2(
                filename = filename,
                mimeType = mimeType,
                bytes = bytes,
                category = category
            )
            _uiState.update { it.copy(isLoading = false) }
            if (res !is ApiResult.Success) {
                handleBackendFailure(res)
            }
            onResult(res)
        }
    }

    // ========================================================================
    // Module C – Profile, Settings, Privacy & Active Sessions
    // ========================================================================

    fun updateProfile(
        nameEn: String,
        nameAr: String,
        phone: String,
        bioEn: String,
        bioAr: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        val cleanName = nameEn.trim().ifBlank { _uiState.value.currentUser.nameEn }
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (
                val res = service.updateProfile(
                    name = cleanName,
                    nameAr = nameAr.trim().takeIf { it.isNotBlank() },
                    phone = phone.trim().takeIf { it.isNotBlank() },
                    bio = bioEn.trim().takeIf { it.isNotBlank() },
                    bioAr = bioAr.trim().takeIf { it.isNotBlank() }
                )
            ) {
                is ApiResult.Success -> {
                    val serverUser = res.data.copy(
                        nameAr = nameAr.trim().ifBlank { res.data.nameAr },
                        bioEn = bioEn.trim().ifBlank { res.data.bioEn },
                        bioAr = bioAr.trim().ifBlank { res.data.bioAr },
                        avatarLocalPath = _uiState.value.currentUser.avatarLocalPath
                    )
                    val snap = repository.update { data ->
                        data.copy(users = data.users.map { if (it.id == serverUser.id) serverUser else it })
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = serverUser,
                            data = snap,
                            lastBannerMessageEn = "Profile saved on server.",
                            lastBannerMessageAr = "تم حفظ الملف الشخصي على الخادم.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun updateProfileAvatar(
        localPath: String,
        bytes: ByteArray? = null,
        filename: String = "avatar.jpg",
        mimeType: String = "image/jpeg",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        if (bytes == null || bytes.isEmpty()) {
            setBanner("Could not read selected image file.", "تعذر قراءة الصورة المختارة.", isError = true)
            onComplete(false)
            return
        }
        val current = _uiState.value.currentUser
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val uploadRes = service.uploadMediaToR2(filename, mimeType, bytes, category = "profile_avatar")
            val confirmed = when (uploadRes) {
                is ApiResult.Success -> uploadRes.data
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(uploadRes)
                    onComplete(false)
                    return@launch
                }
            }
            val mediaId = confirmed.effectiveMediaId.takeIf { it.isNotBlank() }
            when (
                val profileRes = service.updateProfile(
                    name = current.nameEn,
                    nameAr = current.nameAr.takeIf { it.isNotBlank() },
                    phone = current.phone.takeIf { it.isNotBlank() },
                    bio = current.bioEn.takeIf { it.isNotBlank() },
                    bioAr = current.bioAr.takeIf { it.isNotBlank() },
                    avatarMediaId = mediaId
                )
            ) {
                is ApiResult.Success -> {
                    val updatedUser = profileRes.data.copy(avatarLocalPath = localPath)
                    val snap = repository.update { data ->
                        data.copy(users = data.users.map { if (it.id == updatedUser.id) updatedUser else it })
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            currentUser = updatedUser,
                            data = snap,
                            lastBannerMessageEn = "Profile photo uploaded and saved.",
                            lastBannerMessageAr = "تم رفع صورة البروفايل وحفظها.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(profileRes)
                    onComplete(false)
                }
            }
        }
    }

    fun changePassword(
        currentPassword: String,
        newPassword: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val res = service.changePassword(currentPassword, newPassword)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            lastBannerMessageEn = "Password updated successfully.",
                            lastBannerMessageAr = "تم تحديث كلمة المرور بنجاح.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun updateNotificationPreferences(preferences: NotificationPreferences) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            val res = service.updateNotificationPreferences(
                channel = "push",
                category = "academic",
                isEnabled = preferences.academicUpdates,
                quietHoursStart = if (preferences.quietHoursEnabled) "22:00" else null,
                quietHoursEnd = if (preferences.quietHoursEnabled) "07:00" else null
            )
            when (res) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        notificationPreferences = preferences,
                        lastBannerMessageEn = "Notification preferences updated.",
                        lastBannerMessageAr = "تم تحديث تفضيلات الإشعارات.",
                        isBannerError = false
                    )
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun updatePrivacySettings(settings: PrivacySettings) {
        val service = requireBackendService() ?: return
        val jsonPayload = """{"show_profile_to_students":${settings.showProfileToStudents},"show_email":${settings.showEmail},"show_phone":${settings.showPhone},"allow_direct_messages":${settings.allowDirectMessages},"show_online_status":${settings.showOnlineStatus},"share_academic_badges":${settings.shareAcademicBadges}}"""
        viewModelScope.launch {
            when (val res = service.updatePrivacySettings(jsonPayload)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        privacySettings = settings,
                        lastBannerMessageEn = "Privacy settings saved.",
                        lastBannerMessageAr = "تم حفظ إعدادات الخصوصية.",
                        isBannerError = false
                    )
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun toggleTwoFactor() {
        val service = requireBackendService() ?: return
        val nextEnabled = !_uiState.value.currentUser.twoFactorEnabled
        viewModelScope.launch {
            when (val res = service.toggleTwoFactor(nextEnabled)) {
                is ApiResult.Success -> {
                    val updated = _uiState.value.currentUser.copy(twoFactorEnabled = nextEnabled)
                    val snap = repository.update { data ->
                        data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                    }
                    _uiState.update {
                        it.copy(
                            currentUser = updated,
                            data = snap,
                            lastBannerMessageEn = if (nextEnabled) "Two-factor verification enabled." else "Two-factor verification turned off.",
                            lastBannerMessageAr = if (nextEnabled) "تم تفعيل التحقق بخطوتين." else "تم إيقاف التحقق بخطوتين.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun requestDataExport() {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.requestDataExport()) {
                is ApiResult.Success -> setBanner(
                    "Data export requested. We will notify you when ready.",
                    "تم طلب تصدير البيانات. سنخطرك عند الجاهزية."
                )
                else -> handleBackendFailure(res)
            }
        }
    }

    fun requestAccountDeactivation() {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.requestAccountDeactivation()) {
                is ApiResult.Success -> {
                    setBanner(
                        "Account deactivation request submitted.",
                        "تم إرسال طلب تعطيل الحساب."
                    )
                    logout()
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun revokeSession(sessionId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.revokeDevice(sessionId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(activeSessions = data.activeSessions.filterNot { it.id == sessionId && !it.isCurrent })
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Session signed out.",
                            lastBannerMessageAr = "تم إنهاء الجلسة.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun revokeAllOtherSessions() {
        val service = requireBackendService() ?: return
        val otherSessions = _uiState.value.data.activeSessions.filterNot { it.isCurrent }
        if (otherSessions.isEmpty()) return
        viewModelScope.launch {
            var lastError: ApiResult<Unit>? = null
            val revokedIds = mutableSetOf<String>()
            for (session in otherSessions) {
                when (val res = service.revokeDevice(session.id)) {
                    is ApiResult.Success -> revokedIds += session.id
                    else -> lastError = res
                }
            }
            if (revokedIds.isNotEmpty()) {
                val snap = repository.update { data ->
                    data.copy(activeSessions = data.activeSessions.filterNot { it.id in revokedIds })
                }
                _uiState.update { it.copy(data = snap) }
            }
            if (lastError != null) {
                handleBackendFailure(lastError)
            } else {
                setBanner("Signed out of all other devices.", "تم تسجيل الخروج من جميع الأجهزة الأخرى.")
            }
        }
    }

    // ========================================================================
    // Module D – Courses, Assignments, Attendance & Finance
    // ========================================================================

    fun enrollInCourse(courseId: String) {
        val service = requireBackendService() ?: return
        val state = _uiState.value
        val target = state.data.courses.firstOrNull { it.id == courseId } ?: return
        if (target.isEnrolled) return
        val offeringId = target.offeringId.ifBlank { target.id }
        viewModelScope.launch {
            when (
                val res = service.enrollInCourse(
                    institutionId = state.data.institutionId,
                    studentId = state.currentUser.id,
                    courseOfferingId = offeringId
                )
            ) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(
                            courses = data.courses.map {
                                if (it.id == courseId) it.copy(isEnrolled = true, enrolledCount = it.enrolledCount + 1) else it
                            },
                            enrollmentRecords = listOf(created) + data.enrollmentRecords
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Course added to your schedule.",
                            lastBannerMessageAr = "تم تسجيل المقرر في جدولك.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun dropCourse(courseId: String) {
        val service = requireBackendService() ?: return
        val state = _uiState.value
        val enrollment = state.data.enrollmentRecords.firstOrNull { it.courseId == courseId }
        val enrollmentId = enrollment?.id ?: courseId
        viewModelScope.launch {
            when (val res = service.dropEnrollment(enrollmentId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            courses = data.courses.map {
                                if (it.id == courseId && it.isEnrolled) {
                                    it.copy(isEnrolled = false, enrolledCount = (it.enrolledCount - 1).coerceAtLeast(0))
                                } else it
                            },
                            enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId || it.courseId == courseId }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Course dropped.",
                            lastBannerMessageAr = "تم حذف المقرر.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun submitAssignment(
        assignmentId: String,
        note: String,
        mediaPublicId: String? = null,
        attachmentName: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        val user = _uiState.value.currentUser
        _uiState.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (
                val res = service.submitAssignment(
                    assignmentPublicId = assignmentId,
                    studentId = user.id,
                    mediaPublicId = mediaPublicId,
                    notes = note.trim().takeIf { it.isNotBlank() }
                )
            ) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            assignments = data.assignments.map {
                                if (it.id == assignmentId) {
                                    it.copy(
                                        status = AssignmentStatus.SUBMITTED,
                                        submissionNote = note.trim().ifBlank { null },
                                        attachmentName = attachmentName ?: it.attachmentName,
                                        submittedAt = "Just now"
                                    )
                                } else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            data = snap,
                            lastBannerMessageEn = "Assignment submitted.",
                            lastBannerMessageAr = "تم تسليم الواجب بنجاح.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    _uiState.update { it.copy(isLoading = false) }
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun submitAttendanceExcuse(
        attendanceRecordId: String?,
        reason: String,
        mediaPublicId: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            when (val res = service.submitAttendanceExcuse(attendanceRecordId, reason, mediaPublicId)) {
                is ApiResult.Success -> {
                    setBanner("Attendance excuse submitted.", "تم تقديم عذر الغياب.")
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun createPaymentIntent(
        assessmentId: String,
        amount: Double,
        currency: String = "EGP",
        onResult: (PaymentIntentDto?) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        viewModelScope.launch {
            when (val res = service.createPaymentIntent(assessmentId, amount, currency)) {
                is ApiResult.Success -> {
                    setBanner("Payment intent created.", "تم إنشاء طلب الدفع.")
                    onResult(res.data)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun gradeAssignment(
        assignmentId: String,
        score: Int,
        feedbackEn: String,
        feedbackAr: String
    ) {
        setBanner(
            en = "Assignment submission grading endpoint is not available on the backend.",
            ar = "نقطة ربط تقييم الواجبات غير متاحة في الخادم.",
            isError = true
        )
    }

    fun markStudentAttendance(
        courseId: String,
        studentId: String,
        status: AttendanceStatus
    ) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canManageGrades) {
            setBanner("Permission denied.", "غير مصرح لك بهذا الإجراء.", isError = true)
            return
        }
        val service = requireBackendService() ?: return
        val sessionId = _uiState.value.data.timetable.firstOrNull { it.courseId == courseId }?.id ?: courseId
        viewModelScope.launch {
            when (val res = service.createAttendanceRecord(sessionId, studentId, status.name.lowercase())) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        val updatedRoster = data.courseStudents.map { student ->
                            if (student.id == studentId || student.universityId == studentId) {
                                student.copy(attendanceStatus = status)
                            } else student
                        }
                        data.copy(
                            courseStudents = updatedRoster,
                            attendanceRecords = listOf(created) + data.attendanceRecords
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Attendance recorded.",
                            lastBannerMessageAr = "تم تسجيل الحضور.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module E – Grades Workflow (Draft -> Submitted -> Approved -> Published)
    // ========================================================================

    fun createGrade(
        courseId: String,
        studentId: String,
        numericScore: Double,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canManageGrades) {
            setBanner("Permission denied.", "غير مصرح لك بهذا الإجراء.", isError = true)
            onComplete(false)
            return
        }
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        val data = _uiState.value.data
        val course = data.courses.firstOrNull { it.id == courseId }
        val offeringId = course?.offeringId?.ifBlank { course.id } ?: courseId
        val enrollmentId = data.enrollmentRecords
            .firstOrNull { it.courseId == courseId && it.studentId == studentId }
            ?.id ?: offeringId
        val letter = CampusRepository.scoreToLetterGrade(numericScore.coerceIn(0.0, 100.0))
        viewModelScope.launch {
            when (val res = service.createGrade(enrollmentId, offeringId, studentId, numericScore, letter)) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { snapData ->
                        snapData.copy(grades = listOf(created) + snapData.grades)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Grade recorded ($letter).",
                            lastBannerMessageAr = "تم رصد الدرجة ($letter).",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun submitGradeForApproval(gradeId: String) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canManageGrades) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.submitGrade(gradeId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Grade submitted for Department Head approval.",
                            lastBannerMessageAr = "تم إرسال الدرجة لاعتماد رئيس القسم.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun approveGrade(gradeId: String) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canApproveGrades) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.approveGrade(gradeId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Grade approved and queued for publishing.",
                            lastBannerMessageAr = "تم اعتماد الدرجة وجاهزة للنشر.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun rejectGradeToDraft(gradeId: String, reason: String) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canApproveGrades) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.rejectGrade(gradeId, reason.trim())) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT) else it }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Grade returned to Draft.",
                            lastBannerMessageAr = "تمت إعادة الدرجة إلى مسودة.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun publishGrade(gradeId: String) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canPublishGrades) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.publishGrade(gradeId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Grade published to student record.",
                            lastBannerMessageAr = "تم نشر الدرجة في سجل الطالب.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module G – Announcements (Create, Edit, Delete)
    // ========================================================================

    fun createAnnouncement(
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        courseId: String? = null,
        priority: String = "normal",
        onComplete: (Boolean) -> Unit = {}
    ) {
        val actor = _uiState.value.currentUser
        if (!actor.role.canPostOfficialAnnouncements) {
            onComplete(false)
            return
        }
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            when (
                val res = service.createAnnouncement(
                    title = titleEn.trim().ifBlank { titleAr.trim() },
                    body = bodyEn.trim().ifBlank { bodyAr.trim() },
                    priority = priority,
                    scope = scope.name.lowercase(),
                    courseId = courseId?.takeIf { it.isNotBlank() }
                )
            ) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(announcements = listOf(created) + data.announcements)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Announcement published.",
                            lastBannerMessageAr = "تم نشر الإعلان.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun editAnnouncement(
        announcementId: String,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) {
            onComplete(false)
            return
        }
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            when (
                val res = service.editAnnouncement(
                    id = announcementId,
                    title = titleEn.trim().ifBlank { titleAr.trim() },
                    body = bodyEn.trim().ifBlank { bodyAr.trim() },
                    priority = "normal",
                    scope = scope.name.lowercase(),
                    courseId = null
                )
            ) {
                is ApiResult.Success -> {
                    val updated = res.data
                    val snap = repository.update { data ->
                        data.copy(announcements = data.announcements.map { if (it.id == announcementId) updated else it })
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Announcement updated.",
                            lastBannerMessageAr = "تم تحديث الإعلان.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteAnnouncement(announcementId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(announcements = data.announcements.filterNot { it.id == announcementId })
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Announcement deleted.",
                            lastBannerMessageAr = "تم حذف الإعلان.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module H – Campus Events (RSVP, Check-In, Feedback)
    // ========================================================================

    fun toggleEventRsvp(eventId: String) {
        val service = requireBackendService() ?: return
        val event = _uiState.value.data.campusEvents.firstOrNull { it.id == eventId } ?: return
        val targetRegistered = !event.isRegistered
        viewModelScope.launch {
            val res = if (targetRegistered) {
                service.registerEvent(eventId)
            } else {
                service.unregisterEvent(eventId)
            }
            when (res) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            campusEvents = data.campusEvents.map { ev ->
                                if (ev.id == eventId) {
                                    ev.copy(
                                        isRegistered = targetRegistered,
                                        attendeesCount = if (targetRegistered) ev.attendeesCount + 1 else (ev.attendeesCount - 1).coerceAtLeast(0)
                                    )
                                } else ev
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = if (targetRegistered) "RSVP confirmed. Digital pass ready." else "Registration cancelled.",
                            lastBannerMessageAr = if (targetRegistered) "تم تأكيد التسجيل والتذكرة الرقمية جاهزة." else "تم إلغاء التسجيل.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun checkInEvent(eventId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.checkInEvent(eventId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            campusEvents = data.campusEvents.map {
                                if (it.id == eventId) it.copy(isRegistered = true, isCheckedIn = true) else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Checked in to event.",
                            lastBannerMessageAr = "تم تسجيل الحضور للفعالية.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun submitEventFeedback(
        eventId: String,
        rating: Int,
        commentEn: String,
        commentAr: String,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        val user = _uiState.value.currentUser
        val body = commentEn.trim().ifBlank { commentAr.trim() }
        viewModelScope.launch {
            when (val res = service.submitEventFeedback(eventId, rating.coerceIn(1, 5), body)) {
                is ApiResult.Success -> {
                    val feedback = EventFeedback(
                        id = "${eventId}-${System.currentTimeMillis()}",
                        eventId = eventId,
                        authorNameEn = user.nameEn,
                        authorNameAr = user.nameAr,
                        rating = rating.coerceIn(1, 5),
                        commentEn = body,
                        commentAr = body,
                        timestamp = "Just now"
                    )
                    val snap = repository.update { data ->
                        data.copy(eventFeedbacks = listOf(feedback) + data.eventFeedbacks)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Thank you for your event feedback.",
                            lastBannerMessageAr = "شكراً لمشاركة تقييمك للفعالية.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    // ========================================================================
    // Module I – Chat Messaging
    // ========================================================================

    fun loadConversationMessages(conversationId: String) {
        val service = requireBackendService() ?: return
        val user = _uiState.value.currentUser
        val usersById = _uiState.value.data.users.associateBy { it.id }
        viewModelScope.launch {
            when (val res = service.getConversationMessages(conversationId, user, usersById)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            conversations = data.conversations.map {
                                if (it.id == conversationId) it.copy(unreadCount = 0) else it
                            },
                            chatMessages = BackendMapper.upsertById(data.chatMessages, res.data) { it.id }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        mediaPublicId: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && mediaPublicId.isNullOrBlank()) {
            onComplete(false)
            return
        }
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        val user = _uiState.value.currentUser
        viewModelScope.launch {
            when (val res = service.sendConversationMessage(conversationId, trimmed, mediaPublicId, user)) {
                is ApiResult.Success -> {
                    val confirmed = res.data
                    val snap = repository.update { data ->
                        data.copy(
                            conversations = data.conversations.map { conv ->
                                if (conv.id == conversationId) {
                                    conv.copy(
                                        lastMessageEn = confirmed.textEn,
                                        lastMessageAr = confirmed.textAr,
                                        timestamp = confirmed.timestamp,
                                        unreadCount = 0
                                    )
                                } else conv
                            },
                            chatMessages = BackendMapper.upsertById(data.chatMessages, listOf(confirmed)) { it.id }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun startNewConversation(
        targetUserId: String,
        initialMessage: String,
        onResult: (String?) -> Unit = {}
    ) {
        val existing = repository.current().conversations.firstOrNull { it.participantId == targetUserId }
        if (existing != null) {
            if (initialMessage.isNotBlank()) {
                sendMessage(existing.id, initialMessage)
            }
            onResult(existing.id)
            return
        }
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val usersById = _uiState.value.data.users.associateBy { it.id }
        viewModelScope.launch {
            when (val res = service.createConversation(targetUserId, initialMessage.takeIf { it.isNotBlank() }, usersById)) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(conversations = listOf(created) + data.conversations)
                    }
                    _uiState.update { it.copy(data = snap) }
                    onResult(created.id)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    // ========================================================================
    // Module J – University Services & Administrative Requests
    // ========================================================================

    fun submitServiceRequest(
        serviceId: String,
        notes: String,
        onResult: (AdminRequest?) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val user = _uiState.value.currentUser
        viewModelScope.launch {
            when (val res = service.createServiceRequest(serviceId, notes.trim().takeIf { it.isNotBlank() }, user)) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(adminRequests = listOf(created) + data.adminRequests)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Request ${created.id} submitted.",
                            lastBannerMessageAr = "تم تقديم الطلب رقم ${created.id}.",
                            isBannerError = false
                        )
                    }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun updateRequestStatus(
        requestId: String,
        newStatus: RequestStatus,
        note: String? = null
    ) {
        val actor = _uiState.value.currentUser
        if (!actor.role.isStaff && actor.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.updateServiceRequestStatus(requestId, newStatus.name.lowercase(), note)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            adminRequests = data.adminRequests.map { req ->
                                if (req.id == requestId) {
                                    req.copy(
                                        status = newStatus,
                                        updatedAt = "Just now",
                                        staffNoteEn = note ?: req.staffNoteEn,
                                        staffNoteAr = note ?: req.staffNoteAr
                                    )
                                } else req
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Request updated to ${newStatus.labelEn}.",
                            lastBannerMessageAr = "تم تحديث الطلب إلى ${newStatus.labelAr}.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module K – Complaints & Campus IT Support
    // ========================================================================

    fun submitComplaint(
        subject: String,
        category: String,
        description: String,
        isAnonymous: Boolean,
        onResult: (ComplaintItem?) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        viewModelScope.launch {
            when (
                val res = service.createComplaint(
                    category = category.trim().lowercase().replace(' ', '_').ifBlank { "general" },
                    subject = subject.trim(),
                    description = description.trim(),
                    isAnonymous = isAnonymous
                )
            ) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(complaints = listOf(created) + data.complaints)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Complaint ${created.id} recorded.",
                            lastBannerMessageAr = "تم تسجيل الشكوى رقم ${created.id}.",
                            isBannerError = false
                        )
                    }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun updateComplaintStatus(
        complaintId: String,
        status: RequestStatus,
        note: String?
    ) {
        val actor = _uiState.value.currentUser
        if (!actor.role.isStaff && actor.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.updateComplaintStatus(complaintId, status.name.lowercase(), note)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            complaints = data.complaints.map {
                                if (it.id == complaintId) {
                                    it.copy(
                                        status = status,
                                        updatedAt = "Just now",
                                        resolutionNoteEn = note,
                                        resolutionNoteAr = note
                                    )
                                } else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Complaint updated.",
                            lastBannerMessageAr = "تم تحديث الشكوى.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun createSupportTicket(
        subject: String,
        category: String,
        description: String,
        priority: TicketPriority,
        onResult: (SupportTicket?) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val user = _uiState.value.currentUser
        viewModelScope.launch {
            when (
                val res = service.createSupportTicket(
                    category = category.trim().lowercase().replace(' ', '_').ifBlank { "technical" },
                    subject = subject.trim(),
                    description = description.trim(),
                    priority = priority.name.lowercase(),
                    currentUser = user
                )
            ) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(supportTickets = listOf(created) + data.supportTickets)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Support ticket ${created.id} opened.",
                            lastBannerMessageAr = "تم فتح تذكرة الدعم رقم ${created.id}.",
                            isBannerError = false
                        )
                    }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun replyToSupportTicket(ticketId: String, messageText: String) {
        val trimmed = messageText.trim()
        if (trimmed.isEmpty()) return
        val service = requireBackendService() ?: return
        val user = _uiState.value.currentUser
        viewModelScope.launch {
            when (val res = service.replySupportTicket(ticketId, trimmed)) {
                is ApiResult.Success -> {
                    val msg = SupportMessage(
                        id = "${ticketId}-${System.currentTimeMillis()}",
                        ticketId = ticketId,
                        senderNameEn = user.nameEn,
                        senderNameAr = user.nameAr,
                        isStaff = user.role == UserRole.STAFF_SUPPORT || user.role == UserRole.ADMIN,
                        bodyEn = trimmed,
                        bodyAr = trimmed,
                        timestamp = "Just now"
                    )
                    val snap = repository.update { data ->
                        data.copy(
                            supportTickets = data.supportTickets.map { tkt ->
                                if (tkt.id == ticketId) {
                                    tkt.copy(
                                        status = if (tkt.status == TicketStatus.OPEN && msg.isStaff) TicketStatus.IN_PROGRESS else tkt.status,
                                        updatedAt = "Just now",
                                        messages = tkt.messages + msg
                                    )
                                } else tkt
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun updateTicketStatus(ticketId: String, status: TicketStatus) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.updateTicketStatus(ticketId, status.name.lowercase())) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            supportTickets = data.supportTickets.map {
                                if (it.id == ticketId) it.copy(status = status, updatedAt = "Just now") else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Ticket updated to ${status.labelEn}.",
                            lastBannerMessageAr = "تم تحديث التذكرة إلى ${status.labelAr}.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun rateSupportTicket(ticketId: String, rating: Int, feedback: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.rateSupportTicket(ticketId, rating.coerceIn(1, 5), feedback.trim().takeIf { it.isNotBlank() })) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            supportTickets = data.supportTickets.map {
                                if (it.id == ticketId) {
                                    it.copy(
                                        rating = rating.coerceIn(1, 5),
                                        ratingFeedbackEn = feedback.trim(),
                                        ratingFeedbackAr = feedback.trim()
                                    )
                                } else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Support rating saved.",
                            lastBannerMessageAr = "تم حفظ تقييم الدعم الفني.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun toggleFaqHelpful(faqId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.toggleFaqHelpful(faqId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            faqs = data.faqs.map { faq ->
                                if (faq.id == faqId) {
                                    val next = !faq.isMarkedHelpful
                                    faq.copy(
                                        isMarkedHelpful = next,
                                        helpfulCount = if (next) faq.helpfulCount + 1 else (faq.helpfulCount - 1).coerceAtLeast(0)
                                    )
                                } else faq
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module L – Community Feed, Groups & Clubs
    // ========================================================================

    fun createSocialPost(
        content: String,
        groupId: String? = null,
        mediaPublicId: String? = null,
        onComplete: (Boolean) -> Unit = {}
    ) {
        if (content.isBlank()) {
            onComplete(false)
            return
        }
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            when (val res = service.createCommunityPost(content.trim(), groupId, "public", mediaPublicId)) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(socialPosts = listOf(created) + data.socialPosts)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Post shared with campus community.",
                            lastBannerMessageAr = "تم نشر المنشور في مجتمع الجامعة.",
                            isBannerError = false
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun togglePostLike(postId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.togglePostLike(postId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            socialPosts = data.socialPosts.map { post ->
                                if (post.id == postId) {
                                    val liked = !post.isLiked
                                    post.copy(
                                        isLiked = liked,
                                        likesCount = if (liked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                                    )
                                } else post
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun addPostComment(postId: String, text: String, onComplete: (Boolean) -> Unit = {}) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            onComplete(false)
            return
        }
        val service = requireBackendService() ?: run {
            onComplete(false)
            return
        }
        val user = _uiState.value.currentUser
        viewModelScope.launch {
            when (val res = service.addPostComment(postId, trimmed)) {
                is ApiResult.Success -> {
                    val comment = PostComment(
                        id = "${postId}-${System.currentTimeMillis()}",
                        postId = postId,
                        authorNameEn = user.nameEn,
                        authorNameAr = user.nameAr,
                        authorRole = user.role,
                        authorAvatarInitials = user.avatarInitials,
                        textEn = trimmed,
                        textAr = trimmed,
                        timestamp = "Just now"
                    )
                    val snap = repository.update { data ->
                        data.copy(
                            socialPosts = data.socialPosts.map { post ->
                                if (post.id == postId) {
                                    post.copy(comments = post.comments + comment, commentsCount = post.commentsCount + 1)
                                } else post
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                    onComplete(true)
                }
                else -> {
                    handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun deleteSocialPost(postId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteSocialPost(postId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(socialPosts = data.socialPosts.filterNot { it.id == postId })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun toggleJoinGroup(groupId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.toggleJoinGroup(groupId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            studentGroups = data.studentGroups.map { grp ->
                                if (grp.id == groupId) {
                                    val joined = !grp.isJoined
                                    grp.copy(
                                        isJoined = joined,
                                        membersCount = if (joined) grp.membersCount + 1 else (grp.membersCount - 1).coerceAtLeast(0)
                                    )
                                } else grp
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun toggleJoinClub(clubId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.toggleJoinClub(clubId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            universityClubs = data.universityClubs.map { club ->
                                if (club.id == clubId) {
                                    val joined = !club.isMember
                                    club.copy(
                                        isMember = joined,
                                        membersCount = if (joined) club.membersCount + 1 else (club.membersCount - 1).coerceAtLeast(0)
                                    )
                                } else club
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module M – Campus Library
    // ========================================================================

    fun borrowBook(bookId: String) {
        val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        if (!book.isAvailable || book.borrowedByMe) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.borrowBook(bookId)) {
                is ApiResult.Success -> {
                    val loan = res.data
                    val snap = repository.update { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) {
                                    val remaining = (it.copiesAvailable - 1).coerceAtLeast(0)
                                    it.copy(
                                        borrowedByMe = true,
                                        copiesAvailable = remaining,
                                        isAvailable = remaining > 0,
                                        dueDate = loan.due_at
                                    )
                                } else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Borrowed \"${book.titleEn}\".",
                            lastBannerMessageAr = "تمت استعارة \"${book.titleAr}\".",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun returnBook(bookId: String) {
        val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        if (!book.borrowedByMe) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.returnBook(bookId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) {
                                    it.copy(
                                        borrowedByMe = false,
                                        copiesAvailable = (it.copiesAvailable + 1).coerceAtMost(it.totalCopies),
                                        isAvailable = true,
                                        dueDate = null
                                    )
                                } else it
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Returned \"${book.titleEn}\".",
                            lastBannerMessageAr = "تم إرجاع \"${book.titleAr}\".",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun reserveBook(bookId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.reserveBook(bookId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) it.copy(isReserved = !it.isReserved) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module N – Notifications Center
    // ========================================================================

    fun markNotificationRead(notificationId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.markNotificationRead(notificationId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            notifications = data.notifications.map {
                                if (it.id == notificationId) it.copy(isRead = true) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun markAllNotificationsRead() {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.markAllNotificationsRead()) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(notifications = data.notifications.map { it.copy(isRead = true) })
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "All notifications marked as read.",
                            lastBannerMessageAr = "تم تحديد جميع الإشعارات كمقروءة.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun deleteNotification(notificationId: String) {
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteNotification(notificationId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(notifications = data.notifications.filterNot { it.id == notificationId })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    // ========================================================================
    // Module P – System Administration CRUD & Governance
    // ========================================================================

    fun adminCreateUser(
        name: String,
        email: String,
        password: String,
        role: UserRole,
        onResult: (User?) -> Unit = {}
    ) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) {
            onResult(null)
            return
        }
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val institutionId = _uiState.value.data.institutionId.takeIf { it.isNotBlank() }
        val roleSlug = when (role) {
            UserRole.ADMIN -> "university_admin"
            UserRole.TEACHING_ASSISTANT -> "instructor"
            UserRole.STAFF_ACADEMIC_AFFAIRS -> "academic_affairs"
            UserRole.STAFF_STUDENT_AFFAIRS -> "student_affairs"
            UserRole.STAFF_DEPT_HEAD -> "dept_head"
            UserRole.STAFF_SUPPORT -> "support_agent"
            UserRole.STUDENT -> "student"
        }
        viewModelScope.launch {
            when (val res = service.createUser(name.trim(), email.trim(), password, roleSlug, institutionId)) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(users = listOf(created) + data.users)
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "User ${created.nameEn} created.",
                            lastBannerMessageAr = "تم إنشاء حساب ${created.nameAr}.",
                            isBannerError = false
                        )
                    }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun adminUpdateUserRole(userId: String, newRole: UserRole) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        val roleSlug = when (newRole) {
            UserRole.ADMIN -> "university_admin"
            UserRole.TEACHING_ASSISTANT -> "instructor"
            UserRole.STAFF_ACADEMIC_AFFAIRS -> "academic_affairs"
            UserRole.STAFF_STUDENT_AFFAIRS -> "student_affairs"
            UserRole.STAFF_DEPT_HEAD -> "dept_head"
            UserRole.STAFF_SUPPORT -> "support_agent"
            UserRole.STUDENT -> "student"
        }
        viewModelScope.launch {
            when (val res = service.updateUserRole(userId, roleSlug)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(users = data.users.map { if (it.id == userId) it.copy(role = newRole) else it })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminToggleUserActive(userId: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val target = repository.current().users.firstOrNull { it.id == userId } ?: return
        val service = requireBackendService() ?: return
        val nextActive = !target.isActive
        viewModelScope.launch {
            when (val res = service.toggleUserActive(userId, nextActive)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(users = data.users.map { if (it.id == userId) it.copy(isActive = nextActive) else it })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminDeleteUser(userId: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        if (userId == _uiState.value.currentUser.id) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteUser(userId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(users = data.users.filterNot { it.id == userId })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminCreateFaculty(
        code: String,
        name: String,
        onResult: (FacultyItem?) -> Unit = {}
    ) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) {
            onResult(null)
            return
        }
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val institutionId = _uiState.value.data.institutionId
        viewModelScope.launch {
            when (val res = service.createFaculty(institutionId, name.trim(), code.uppercase().trim())) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(faculties = listOf(created) + data.faculties)
                    }
                    _uiState.update { it.copy(data = snap) }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun adminDeleteFaculty(facultyId: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteFaculty(facultyId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            faculties = data.faculties.filterNot { it.id == facultyId },
                            departments = data.departments.filterNot { it.facultyId == facultyId }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminCreateDepartment(
        facultyId: String,
        code: String,
        name: String,
        onResult: (DepartmentItem?) -> Unit = {}
    ) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) {
            onResult(null)
            return
        }
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val institutionId = _uiState.value.data.institutionId
        viewModelScope.launch {
            when (val res = service.createDepartment(institutionId, facultyId, name.trim(), code.uppercase().trim())) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(
                            departments = listOf(created) + data.departments,
                            faculties = data.faculties.map {
                                if (it.id == facultyId) it.copy(departmentsCount = it.departmentsCount + 1) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun adminDeleteDepartment(departmentId: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteDepartment(departmentId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(departments = data.departments.filterNot { it.id == departmentId })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminCreateCourse(
        departmentId: String,
        code: String,
        title: String,
        credits: Int,
        onResult: (Course?) -> Unit = {}
    ) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) {
            onResult(null)
            return
        }
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val institutionId = _uiState.value.data.institutionId
        viewModelScope.launch {
            when (val res = service.createCourse(institutionId, departmentId, code.uppercase().trim(), title.trim(), credits.coerceIn(1, 6))) {
                is ApiResult.Success -> {
                    val created = res.data
                    val snap = repository.update { data ->
                        data.copy(courses = listOf(created) + data.courses)
                    }
                    _uiState.update { it.copy(data = snap) }
                    onResult(created)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun adminDeleteCourse(courseId: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.deleteCourse(courseId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(courses = data.courses.filterNot { it.id == courseId })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminCreateEnrollment(
        courseId: String,
        studentId: String,
        onResult: (EnrollmentRecord?) -> Unit = {}
    ) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) {
            onResult(null)
            return
        }
        val service = requireBackendService() ?: run {
            onResult(null)
            return
        }
        val state = _uiState.value
        val course = state.data.courses.firstOrNull { it.id == courseId } ?: run {
            onResult(null)
            return
        }
        val offeringId = course.offeringId.ifBlank { course.id }
        viewModelScope.launch {
            when (val res = service.enrollInCourse(state.data.institutionId, studentId, offeringId)) {
                is ApiResult.Success -> {
                    val record = res.data
                    val snap = repository.update { data ->
                        data.copy(
                            enrollmentRecords = listOf(record) + data.enrollmentRecords,
                            courses = data.courses.map {
                                if (it.id == courseId) it.copy(enrolledCount = it.enrolledCount + 1) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                    onResult(record)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun adminRemoveEnrollment(enrollmentId: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.dropEnrollment(enrollmentId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId })
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun adminToggleRolePermission(permissionId: String, field: String) {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return
        val perm = repository.current().rolePermissions.firstOrNull { it.id == permissionId } ?: return
        val nextEnabled = when (field.lowercase()) {
            "view" -> !perm.canView
            "create" -> !perm.canCreate
            "edit" -> !perm.canEdit
            "approve" -> !perm.canApprove
            "delete" -> !perm.canDelete
            else -> return
        }
        val service = requireBackendService() ?: return
        viewModelScope.launch {
            when (val res = service.toggleRolePermission(permissionId, field, nextEnabled)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            rolePermissions = data.rolePermissions.map { item ->
                                if (item.id == permissionId) {
                                    when (field.lowercase()) {
                                        "view" -> item.copy(canView = nextEnabled)
                                        "create" -> item.copy(canCreate = nextEnabled)
                                        "edit" -> item.copy(canEdit = nextEnabled)
                                        "approve" -> item.copy(canApprove = nextEnabled)
                                        "delete" -> item.copy(canDelete = nextEnabled)
                                        else -> item
                                    }
                                } else item
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }
}
