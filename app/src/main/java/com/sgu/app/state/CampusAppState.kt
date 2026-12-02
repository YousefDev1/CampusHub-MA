package com.sgu.app.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.SnapshotDiskCacheCodec
import com.sgu.app.model.*
import com.sgu.app.navigation.CampusPermission
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.navigation.CampusRoute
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
import java.util.concurrent.atomic.AtomicLong

internal const val NOTIFICATIONS_PAGE_SIZE = 50

/**
 * Single source of truth reactive state holder (ViewModel) for SGU.
 * Pure-JVM friendly (no Android Context required) so unit tests run directly on JUnit.
 */
class CampusAppState @JvmOverloads constructor(
    internal val repository: CampusRepository = CampusRepository(),
    internal val syncService: RemoteCampusSyncService? = null,
    internal val appPreferences: AppPreferencesStorage = InMemoryAppPreferences(),
    initialDeviceId: String? = null,
) : ViewModel() {
    private val pusherChatClient = PusherChatClient()

    @PublishedApi
    internal val snapshotLock = Any()

    @PublishedApi
    internal val authSessionGeneration = AtomicLong(0L)

    @Volatile
    private var pendingLogoutJob: Job? = null

    @Volatile
    internal var sessionDeviceId: String = initialDeviceId?.takeIf { it.isNotBlank() } ?: "android-${UUID.randomUUID()}"
        private set

    @Serializable
    private data class CachedUserProfile(
        val id: String,
        val nameEn: String,
        val nameAr: String,
        val email: String,
        val roleName: String,
        val universityId: String,
        val facultyEn: String,
        val facultyAr: String,
        val departmentEn: String,
        val departmentAr: String,
        val avatarInitials: String,
        val gpa: Double? = null,
        val completedCredits: Int = 0,
        val totalRequiredCredits: Int = 0,
        val avatarUrl: String? = null,
        val avatarMediaId: String? = null,
        val twoFactorEnabled: Boolean = false,
        val institutionNumericId: String = "",
        val studentNumericId: String = "",
    )

    private val cachedUserJsonCodec = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun loadCachedUser(): User? {
        val raw = appPreferences.getCachedUserJson() ?: return null
        return runCatching {
            val c = cachedUserJsonCodec.decodeFromString(CachedUserProfile.serializer(), raw)
            val role = UserRole.entries.firstOrNull { it.name == c.roleName } ?: UserRole.STUDENT
            User(
                id = c.id,
                nameEn = c.nameEn,
                nameAr = c.nameAr,
                email = c.email,
                role = role,
                universityId = c.universityId,
                facultyEn = c.facultyEn,
                facultyAr = c.facultyAr,
                departmentEn = c.departmentEn,
                departmentAr = c.departmentAr,
                avatarInitials = c.avatarInitials,
                gpa = c.gpa,
                completedCredits = c.completedCredits,
                totalRequiredCredits = c.totalRequiredCredits,
                avatarUrl = c.avatarUrl,
                avatarMediaId = c.avatarMediaId,
                twoFactorEnabled = c.twoFactorEnabled,
                isActive = true,
                institutionNumericId = c.institutionNumericId,
                studentNumericId = c.studentNumericId,
            )
        }.getOrNull()
    }

    internal fun persistCachedUser(user: User?) {
        if (user == null || user.id.isBlank()) {
            appPreferences.setCachedUserJson(null)
            return
        }
        val payload = CachedUserProfile(
            id = user.id,
            nameEn = user.nameEn,
            nameAr = user.nameAr,
            email = user.email,
            roleName = user.role.name,
            universityId = user.universityId,
            facultyEn = user.facultyEn,
            facultyAr = user.facultyAr,
            departmentEn = user.departmentEn,
            departmentAr = user.departmentAr,
            avatarInitials = user.avatarInitials,
            gpa = user.gpa,
            completedCredits = user.completedCredits,
            totalRequiredCredits = user.totalRequiredCredits,
            avatarUrl = user.avatarUrl,
            avatarMediaId = user.avatarMediaId,
            twoFactorEnabled = user.twoFactorEnabled,
            institutionNumericId = user.institutionNumericId,
            studentNumericId = user.studentNumericId,
        )
        runCatching {
            appPreferences.setCachedUserJson(
                cachedUserJsonCodec.encodeToString(CachedUserProfile.serializer(), payload)
            )
        }
    }

    internal fun persistCachedSnapshot(snapshot: CampusDataSnapshot?) {
        if (snapshot == null) {
            appPreferences.setCachedSnapshotJson(null)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            SnapshotDiskCacheCodec.encode(snapshot)?.let { encoded ->
                appPreferences.setCachedSnapshotJson(encoded)
            }
        }
    }

    private val sessionLoadedRouteKeys = mutableSetOf<String>()
    private val initialHasToken = syncService?.hasSavedSession() == true
    private val initialCachedUser = if (initialHasToken) loadCachedUser() else null
    private val initialCachedSnapshot = if (initialCachedUser != null) {
        SnapshotDiskCacheCodec.decode(appPreferences.getCachedSnapshotJson())?.also { snap ->
            repository.update { snap }
        }
    } else null
    private val initialHome = initialCachedUser?.let { homeRouteForRole(it.role) }

    internal val _uiState = MutableStateFlow(
        CampusUiState(
            isAuthenticated = initialCachedUser != null,
            hasCompletedOnboarding = initialCachedUser != null,
            currentUser = initialCachedUser ?: User.empty(),
            data = repository.current(),
            currentRoute = initialHome ?: CampusRoute.Splash,
            backStack = listOf(initialHome ?: CampusRoute.Splash),
            isArabic = appPreferences.getIsArabic() ?: false,
            isDarkTheme = appPreferences.getIsDarkTheme() ?: false,
            isRestoringSession = initialHasToken && initialCachedUser == null,
            isLoading = initialHasToken && initialCachedUser == null,
            isSyncing = initialCachedUser != null
        )
    )
    val uiState: StateFlow<CampusUiState> = _uiState.asStateFlow()

    init {
        if (syncService != null) {
            restoreSession()
            viewModelScope.launch {
                SguServerUpdateBus.updates.collect { eventType ->
                    if (_uiState.value.isAuthenticated && !_uiState.value.isOffline) {
                        runDeltaSync(silent = true)
                        if (eventType.contains("notif", ignoreCase = true) &&
                            _uiState.value.currentRoute == CampusRoute.NotificationsCenter
                        ) {
                            refreshCurrentScreen(silent = true)
                        }
                    }
                }
            }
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
        ensureRouteDataLoaded(route)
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
        ensureRouteDataLoaded(route)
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
        appPreferences.setIsDarkTheme(enabled)
        _uiState.update { it.copy(isDarkTheme = enabled) }
    }

    fun toggleDarkTheme() {
        val next = !_uiState.value.isDarkTheme
        appPreferences.setIsDarkTheme(next)
        _uiState.update { it.copy(isDarkTheme = next) }
    }

    fun setArabic(isArabic: Boolean) {
        val service = syncService
        if (!_uiState.value.isAuthenticated || service == null) {
            // Pre-login (or unit test without backend): apply & save locally
            appPreferences.setIsArabic(isArabic)
            _uiState.update { it.copy(isArabic = isArabic) }
            return
        }
        val locale = if (isArabic) "ar" else "en"
        viewModelScope.launch {
            when (
                val res = service.updateProfile(
                    name = null,
                    nameAr = null,
                    phone = null,
                    bio = null,
                    preferredLocale = locale,
                    timezone = null,
                )
            ) {
                is ApiResult.Success -> {
                    appPreferences.setIsArabic(isArabic)
                    val updatedUser = _uiState.value.currentUser.copy(preferredLocale = locale)
                    persistCachedUser(updatedUser)
                    _uiState.update {
                        it.copy(
                            isArabic = isArabic,
                            currentUser = updatedUser,
                            lastBannerMessageEn = "Language saved.",
                            lastBannerMessageAr = "تم حفظ اللغة بنجاح.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun toggleLanguage() {
        setArabic(!_uiState.value.isArabic)
    }


    fun updateNetworkStatus(isOnline: Boolean) {
        val wasOffline = _uiState.value.isOffline
        if (!isOnline) {
            if (!wasOffline) {
                _uiState.update {
                    it.copy(
                        isOffline = true,
                        isLoading = false,
                        isSyncing = false,
                    )
                }
            }
        } else if (wasOffline) {
            _uiState.update {
                it.copy(
                    isOffline = false,
                    lastBannerMessageEn = "Back online — syncing latest data...",
                    lastBannerMessageAr = "عاد الاتصال بالإنترنت — جارٍ تحديث البيانات...",
                    isBannerError = false,
                )
            }
            // Manual pull-to-refresh only — no automatic background sync on reconnect
        }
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

    fun cancelTwoFactorChallenge() {
        _uiState.update {
            it.copy(
                pendingTwoFactorChallengeToken = null,
                authError = null,
                isLoading = false
            )
        }
    }

    fun submitTwoFactorLoginCode(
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
            val opGeneration = authSessionGeneration.get()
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
                    persistCachedUser(userWithAvatar)
                    val home = homeRouteForRole(userWithAvatar.role)
                    val merged = updateDataSnapshot(
                        updateUi = { it, mergedSnap ->
                            val shouldNavigateHome = it.currentRoute == CampusRoute.Splash || CampusRbac.isAuthRoute(it.currentRoute)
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
                    persistCachedSnapshot(merged)
                }
                is ApiResult.HttpError -> {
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

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    /**
     * Atomically updates [repository] and [_uiState] snapshot together so they never diverge.
     */
    internal inline fun updateDataSnapshot(
        bannerEn: String? = null,
        bannerAr: String? = null,
        isBannerError: Boolean = false,
        crossinline updateUi: (CampusUiState, CampusDataSnapshot) -> CampusUiState = { s, snap -> s.copy(data = snap) },
        crossinline transform: (CampusDataSnapshot) -> CampusDataSnapshot,
    ): CampusDataSnapshot = synchronized(snapshotLock) {
        val snap = repository.update { transform(it) }
        _uiState.update { state ->
            val updated = updateUi(state, snap)
            if (bannerEn != null && bannerAr != null) {
                updated.copy(
                    lastBannerMessageEn = bannerEn,
                    lastBannerMessageAr = bannerAr,
                    isBannerError = isBannerError
                )
            } else {
                updated
            }
        }
        snap
    }

    /**
     * Reusable backend mutation executor: launches on [viewModelScope], checks
     * [ApiResult.Success], updates [repository] + [_uiState] atomically, optionally sets a
     * success banner, and routes any failure through [handleBackendFailure].
     */
    internal inline fun <T> executeMutation(
        crossinline call: suspend () -> ApiResult<T>,
        crossinline reduce: (CampusDataSnapshot, T) -> CampusDataSnapshot,
        successEn: String? = null,
        successAr: String? = null,
        crossinline onComplete: (Boolean) -> Unit = {},
    ) {
        val opGeneration = authSessionGeneration.get()
        viewModelScope.launch {
            when (val res = call()) {
                is ApiResult.Success -> {
                    if (authSessionGeneration.get() != opGeneration) {
                        onComplete(false)
                        return@launch
                    }
                    updateDataSnapshot(
                        bannerEn = successEn,
                        bannerAr = successAr,
                        isBannerError = false,
                    ) { data -> reduce(data, res.data) }
                    onComplete(true)
                }
                else -> {
                    if (authSessionGeneration.get() == opGeneration) {
                        handleBackendFailure(res)
                    }
                    onComplete(false)
                }
            }
        }
    }

    internal fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(
                lastBannerMessageEn = en,
                lastBannerMessageAr = ar,
                isBannerError = isError
            )
        }
    }


    internal fun requirePermission(permission: CampusPermission): Boolean {
        val role = _uiState.value.currentUser.role
        if (!CampusRbac.canPerform(role, permission)) {
            setBanner(
                en = "Permission denied: your role (${role.displayNameEn}) cannot perform this action.",
                ar = "صلاحية مرفوضة: دورك الحالي (${role.displayNameAr}) لا يملك صلاحية تنفيذ هذا الإجراء.",
                isError = true
            )
            return false
        }
        return true
    }

    internal fun requireBackendService(): RemoteCampusSyncService? {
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

    internal fun handleBackendFailure(result: ApiResult<*>) {
        val isNetErr = result is ApiResult.NetworkError
        val msgEn = when (result) {
            is ApiResult.HttpError -> ApiResult.sanitizeUserMessage(result.message, "Request failed (${result.statusCode}).")
            is ApiResult.NetworkError -> ApiResult.sanitizeUserMessage(result.message, "Unable to connect. Please check your internet connection.")
            is ApiResult.Success -> return
        }
        val msgAr = when (result) {
            is ApiResult.HttpError -> ApiResult.sanitizeUserMessage(result.message, "تعذر تنفيذ الطلب (${result.statusCode}).")
            is ApiResult.NetworkError -> "تعذر الاتصال بالخادم. يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى."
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

    internal fun resolveInstitutionNumericId(): String {
        val snap = _uiState.value.data
        return snap.institutionNumericId
            .ifBlank { _uiState.value.currentUser.institutionNumericId }
            .ifBlank { snap.institutionId }
    }

    internal fun resolveStudentNumericId(fallback: String = _uiState.value.currentUser.id): String {
        val state = _uiState.value
        return state.currentUser.studentNumericId
            .ifBlank { state.data.studentNumericId }
            .ifBlank { fallback }
    }

    // ========================================================================
    // Module A – Authentication & Session Restoration
    // ========================================================================

    fun restoreSession() {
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
                    currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                    backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack
                )
            }
            return
        }
        val hasInstantSession = _uiState.value.isAuthenticated && _uiState.value.currentUser.id.isNotBlank()
        viewModelScope.launch {
            pendingLogoutJob?.join()
            val opGeneration = authSessionGeneration.get()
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
                        currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                        backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack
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
                    persistCachedUser(userWithAvatar)
                    val home = homeRouteForRole(userWithAvatar.role)
                    val merged = updateDataSnapshot(
                        updateUi = { it, mergedSnap ->
                            val shouldNavigateHome = it.currentRoute == CampusRoute.Splash || CampusRbac.isAuthRoute(it.currentRoute)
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
                    persistCachedSnapshot(merged)
                }
                is ApiResult.HttpError -> {
                    if (authSessionGeneration.get() != opGeneration) return@launch
                    val unauthorized = result.statusCode == 401 || result.statusCode == 403
                    if (unauthorized) {
                        sessionLoadedRouteKeys.clear()
                        persistCachedUser(null)
                        persistCachedSnapshot(null)
                        synchronized(snapshotLock) {
                            repository.clear()
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    isRestoringSession = false,
                                    isAuthenticated = false,
                                    currentUser = User.empty(),
                                    data = CampusDataSnapshot(),
                                    currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                                    backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack,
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
                                currentRoute = if (it.currentRoute == CampusRoute.Splash) CampusRoute.Welcome else it.currentRoute,
                                backStack = if (it.currentRoute == CampusRoute.Splash) listOf(CampusRoute.Welcome) else it.backStack,
                                screenErrorEn = result.message,
                                screenErrorAr = result.message,
                                authError = result.message
                            )
                        }
                    }
                }
                is ApiResult.NetworkError -> {
                    val msg = result.message.ifBlank { "Network error. Please check your connection." }
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isSyncing = false,
                            isRestoringSession = false,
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

    /**
     * Route-scoped manual Pull-to-Refresh: refreshes only the active screen's
     * endpoints on Chat, Notifications, and Community (1 request, < 1s) instead
     * of firing all 35+ endpoints, while Home/Role dashboards run a full
     * role-scoped refresh.
     */
    private fun routeDomainKey(route: CampusRoute): String? = when (route) {
        CampusRoute.ChatList -> "chat"
        CampusRoute.NotificationsCenter -> "notifications"
        CampusRoute.AnnouncementsFeed -> "announcements"
        CampusRoute.CommunityFeed,
        CampusRoute.StudentGroups,
        CampusRoute.UniversityClubs -> "community"
        CampusRoute.CoursesList,
        is CampusRoute.CourseDetail,
        CampusRoute.CourseRegistration -> "courses"
        CampusRoute.GradesOverview,
        is CampusRoute.CourseGradesDetail,
        CampusRoute.TranscriptView -> "grades"
        CampusRoute.Timetable -> "timetable"
        CampusRoute.ExamsSchedule,
        is CampusRoute.ExamDetail -> "exams"
        CampusRoute.AttendanceOverview -> "attendance"
        CampusRoute.EventsList,
        is CampusRoute.EventDetail -> "events"
        CampusRoute.LibraryCatalog,
        CampusRoute.MyBorrowedBooks,
        is CampusRoute.BookDetail -> "library"
        CampusRoute.ServiceCatalog,
        CampusRoute.MyRequests,
        is CampusRoute.RequestDetail -> "services"
        CampusRoute.SupportHome,
        CampusRoute.SupportTickets,
        CampusRoute.ComplaintsList -> "support"
        CampusRoute.ActiveSessions -> "sessions"
        CampusRoute.RoleManage -> "role_manage"
        else -> null
    }

    private fun isRouteDataEmpty(route: CampusRoute, data: CampusDataSnapshot): Boolean = when (route) {
        CampusRoute.ChatList -> data.conversations.isEmpty()
        CampusRoute.NotificationsCenter -> data.notifications.isEmpty()
        CampusRoute.AnnouncementsFeed -> data.announcements.isEmpty()
        CampusRoute.CommunityFeed,
        CampusRoute.StudentGroups,
        CampusRoute.UniversityClubs -> data.socialPosts.isEmpty()
        CampusRoute.CoursesList,
        is CampusRoute.CourseDetail,
        CampusRoute.CourseRegistration -> data.courses.isEmpty()
        CampusRoute.GradesOverview,
        is CampusRoute.CourseGradesDetail,
        CampusRoute.TranscriptView -> data.grades.isEmpty()
        CampusRoute.Timetable -> data.timetable.isEmpty()
        CampusRoute.ExamsSchedule,
        is CampusRoute.ExamDetail -> data.exams.isEmpty()
        CampusRoute.AttendanceOverview -> data.attendanceRecords.isEmpty()
        CampusRoute.EventsList,
        is CampusRoute.EventDetail -> data.campusEvents.isEmpty()
        CampusRoute.LibraryCatalog,
        CampusRoute.MyBorrowedBooks,
        is CampusRoute.BookDetail -> data.libraryBooks.isEmpty()
        CampusRoute.ServiceCatalog,
        CampusRoute.MyRequests,
        is CampusRoute.RequestDetail -> data.universityServices.isEmpty() && data.adminRequests.isEmpty()
        CampusRoute.SupportHome,
        CampusRoute.SupportTickets,
        CampusRoute.ComplaintsList -> data.supportTickets.isEmpty() && data.complaints.isEmpty()
        CampusRoute.ActiveSessions -> data.activeSessions.isEmpty()
        CampusRoute.RoleManage -> data.users.isEmpty() && data.announcements.isEmpty()
        else -> false
    }

    /**
     * Silently loads a screen's own endpoints on first visit (or when its cached
     * slice is empty) so users never have to manually pull-to-refresh after opening
     * a screen. Never shows the pull-to-refresh spinner.
     */
    private fun ensureRouteDataLoaded(route: CampusRoute) {
        val state = _uiState.value
        if (!state.isAuthenticated || state.isOffline) return
        val key = routeDomainKey(route) ?: return
        val needsLoad = isRouteDataEmpty(route, state.data) || key !in sessionLoadedRouteKeys
        if (!needsLoad) return
        sessionLoadedRouteKeys.add(key)
        refreshCurrentScreen(silent = true)
    }

    fun refreshCurrentScreen(silent: Boolean = false) {
        if (!silent && _uiState.value.isSyncing) return
        val service = requireBackendService() ?: return
        val route = _uiState.value.currentRoute
        val role = _uiState.value.currentUser.role
        if (!silent) {
            service.clearCache()
        }
        val showManualSpinner = !silent
        val opGeneration = authSessionGeneration.get()

        when (route) {
            CampusRoute.StudentHome -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    val user = _uiState.value.currentUser
                    val usersById = _uiState.value.data.users.associateBy { it.id }
                    when (val res = service.fetchStudentHomeSummary(user, usersById)) {
                        is ApiResult.Success -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val summary = res.data
                            val nextUser = summary.updatedUser ?: user
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(
                                        currentUser = nextUser,
                                        data = mergedSnap,
                                        isSyncing = false, isManualRefreshing = false,
                                        isOffline = false
                                    )
                                }
                            ) { data ->
                                data.copy(
                                    timetable = summary.timetable,
                                    conversations = summary.conversations,
                                    notifications = summary.notifications
                                )
                            }
                            persistCachedUser(nextUser)
                            persistCachedSnapshot(snap)
                        }
                        else -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                            handleBackendFailure(res)
                        }
                    }
                }
            }
            CampusRoute.AdminDashboard,
            CampusRoute.AdminHome -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    when (val res = service.fetchAdminDashboardSummary()) {
                        is ApiResult.Success -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val (analytics, faculties) = res.data
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                }
                            ) { data ->
                                data.copy(
                                    analyticsSummary = analytics ?: data.analyticsSummary,
                                    faculties = faculties
                                )
                            }
                            persistCachedSnapshot(snap)
                        }
                        else -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                            handleBackendFailure(res)
                        }
                    }
                }
            }
            CampusRoute.RoleManage -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    when (role) {
                        UserRole.ADMIN -> {
                            val (users, facs, anns) = service.fetchAdminManageBundle()
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(data = mergedSnap, usersPage = 1, announcementsPage = 1, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                }
                            ) { data ->
                                data.copy(
                                    users = users,
                                    faculties = facs,
                                    announcements = anns
                                )
                            }
                            persistCachedSnapshot(snap)
                        }
                        UserRole.TEACHING_ASSISTANT,
                        UserRole.STAFF_DEPT_HEAD,
                        UserRole.STAFF_ACADEMIC_AFFAIRS -> {
                            val res = service.fetchGradesOnly(_uiState.value.currentUser)
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            if (res is ApiResult.Success) {
                                val (items, rows) = res.data
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                    }
                                ) { it.copy(grades = items, studentGradeRows = rows) }
                                persistCachedSnapshot(snap)
                            } else {
                                _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                                handleBackendFailure(res)
                            }
                        }
                        UserRole.STAFF_STUDENT_AFFAIRS -> {
                            val res = service.fetchServicesOnly(_uiState.value.currentUser)
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            if (res is ApiResult.Success) {
                                val (svcs, reqs) = res.data
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                    }
                                ) { it.copy(universityServices = svcs, adminRequests = reqs) }
                                persistCachedSnapshot(snap)
                            } else {
                                _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                                handleBackendFailure(res)
                            }
                        }
                        UserRole.STAFF_SUPPORT -> {
                            val res = service.fetchSupportOnly(_uiState.value.currentUser)
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            if (res is ApiResult.Success) {
                                val (tkts, cmps) = res.data
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                    }
                                ) { it.copy(supportTickets = tkts, complaints = cmps) }
                                persistCachedSnapshot(snap)
                            } else {
                                _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                                handleBackendFailure(res)
                            }
                        }
                        UserRole.STUDENT -> _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                    }
                }
            }
            CampusRoute.ChatList -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    val user = _uiState.value.currentUser
                    val usersById = _uiState.value.data.users.associateBy { it.id }
                    when (val res = service.getConversations(user, usersById)) {
                        is ApiResult.Success -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                }
                            ) { it.copy(conversations = res.data) }
                            persistCachedSnapshot(snap)
                        }
                        else -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                            handleBackendFailure(res)
                        }
                    }
                }
            }
            CampusRoute.NotificationsCenter -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    when (val res = service.getNotificationsPage(page = 1, perPage = NOTIFICATIONS_PAGE_SIZE)) {
                        is ApiResult.Success -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(
                                        data = mergedSnap,
                                        notificationsPage = 1,
                                        notificationsHasMore = res.data.hasMore && res.data.items.isNotEmpty(),
                                        isSyncing = false, isManualRefreshing = false,
                                        isOffline = false
                                    )
                                }
                            ) { it.copy(notifications = res.data.items) }
                            persistCachedSnapshot(snap)
                        }
                        else -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                            handleBackendFailure(res)
                        }
                    }
                }
            }
            CampusRoute.AnnouncementsFeed -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    when (val res = service.getAnnouncementsPage(page = 1, perPage = 25)) {
                        is ApiResult.Success -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val (items, hasMore) = res.data
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(
                                        data = mergedSnap,
                                        announcementsPage = 1,
                                        announcementsHasMore = hasMore,
                                        isSyncing = false, isManualRefreshing = false,
                                        isOffline = false
                                    )
                                }
                            ) { it.copy(announcements = items) }
                            persistCachedSnapshot(snap)
                        }
                        else -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                            handleBackendFailure(res)
                        }
                    }
                }
            }
            CampusRoute.CommunityFeed,
            CampusRoute.StudentGroups,
            CampusRoute.UniversityClubs -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(isSyncing = true, isManualRefreshing = showManualSpinner) }
                    val usersById = _uiState.value.data.users.associateBy { it.id }
                    val savedIds = _uiState.value.data.savedPostIds
                    when (val res = service.getCommunityPostsMapped(usersById, savedIds)) {
                        is ApiResult.Success -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            val snap = updateDataSnapshot(
                                updateUi = { it, mergedSnap ->
                                    it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                                }
                            ) { it.copy(socialPosts = res.data) }
                            persistCachedSnapshot(snap)
                        }
                        else -> {
                            if (authSessionGeneration.get() != opGeneration) return@launch
                            _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                            handleBackendFailure(res)
                        }
                    }
                }
            }
            CampusRoute.CoursesList,
            is CampusRoute.CourseDetail,
            CampusRoute.CourseRegistration -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchCourseRegistrationBundle(_uiState.value.currentUser) },
                    reduce = { data, (courses, enrollments) ->
                        data.copy(courses = courses, enrollmentRecords = enrollments)
                    }
                )
            }
            CampusRoute.GradesOverview,
            is CampusRoute.CourseGradesDetail,
            CampusRoute.TranscriptView -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchGradesOnly(_uiState.value.currentUser) },
                    reduce = { data, (grades, rows) -> data.copy(grades = grades, studentGradeRows = rows) }
                )
            }
            CampusRoute.Timetable -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchTimetableOnly() },
                    reduce = { data, entries -> data.copy(timetable = entries) }
                )
            }
            CampusRoute.ExamsSchedule,
            is CampusRoute.ExamDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchExamsOnly() },
                    reduce = { data, exams -> data.copy(exams = exams) }
                )
            }
            CampusRoute.AttendanceOverview -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchAttendanceOnly() },
                    reduce = { data, att -> data.copy(attendanceRecords = att) }
                )
            }
            CampusRoute.EventsList,
            is CampusRoute.EventDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchEventsOnly(_uiState.value.currentUser) },
                    reduce = { data, events -> data.copy(campusEvents = events) }
                )
            }
            CampusRoute.LibraryCatalog,
            CampusRoute.MyBorrowedBooks,
            is CampusRoute.BookDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchLibraryBooksOnly() },
                    reduce = { data, books -> data.copy(libraryBooks = books) }
                )
            }
            CampusRoute.ServiceCatalog,
            CampusRoute.MyRequests,
            is CampusRoute.RequestDetail -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchServicesOnly(_uiState.value.currentUser) },
                    reduce = { data, (svcs, reqs) ->
                        data.copy(universityServices = svcs, adminRequests = reqs)
                    }
                )
            }
            CampusRoute.SupportHome,
            CampusRoute.SupportTickets,
            CampusRoute.ComplaintsList -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchSupportOnly(_uiState.value.currentUser) },
                    reduce = { data, (tkts, cmps) -> data.copy(supportTickets = tkts, complaints = cmps) }
                )
            }
            CampusRoute.ActiveSessions -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchSessionsOnly(sessionDeviceId) },
                    reduce = { data, sessions -> data.copy(activeSessions = sessions) }
                )
            }
            else -> refreshFromBackend()
        }
    }

    private inline fun <T> executeScopedRefresh(
        silent: Boolean = false,
        crossinline call: suspend () -> ApiResult<T>,
        crossinline reduce: (CampusDataSnapshot, T) -> CampusDataSnapshot,
    ) {
        val opGeneration = authSessionGeneration.get()
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, isManualRefreshing = !silent) }
            when (val res = call()) {
                is ApiResult.Success -> {
                    if (authSessionGeneration.get() != opGeneration) return@launch
                    val snap = updateDataSnapshot(
                        updateUi = { it, mergedSnap ->
                            it.copy(data = mergedSnap, isSyncing = false, isManualRefreshing = false, isOffline = false)
                        }
                    ) { data -> reduce(data, res.data) }
                    persistCachedSnapshot(snap)
                }
                else -> {
                    if (authSessionGeneration.get() != opGeneration) return@launch
                    _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                    handleBackendFailure(res)
                }
            }
        }
    }
    fun refreshFromBackend() {
        if (_uiState.value.isSyncing) return
        val service = requireBackendService() ?: return
        service.clearCache()
        val opGeneration = authSessionGeneration.get()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true, isManualRefreshing = true,
                    screenErrorEn = null,
                    screenErrorAr = null,
                    isOffline = false
                )
            }
            when (val result = service.restoreSession(sessionDeviceId)) {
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
                    val mergedSnapshot = updateDataSnapshot(
                        updateUi = { it, mergedSnap ->
                            it.copy(
                                currentUser = userWithAvatar,
                                data = mergedSnap,
                                privacySettings = hydration.privacySettings,
                                notificationPreferences = hydration.notificationPreferences,
                                syncWarnings = hydration.syncWarnings,
                                isSyncing = false, isManualRefreshing = false,
                                isOffline = false,
                                screenErrorEn = null,
                                screenErrorAr = null
                            )
                        }
                    ) { existing ->
                        mergePreservingLoadedData(
                            existing = existing,
                            incoming = hydration.snapshot,
                            syncWarnings = hydration.syncWarnings
                        )
                    }
                    persistCachedUser(userWithAvatar)
                    persistCachedSnapshot(mergedSnapshot)
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                    handleBackendFailure(result)
                }
                null -> {
                    _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                    onSessionExpired()
                }
            }
        }
    }

    fun syncDelta() {
        runDeltaSync(silent = false)
    }

    private fun runDeltaSync(silent: Boolean) {
        val service = if (silent) (syncService ?: return) else (requireBackendService() ?: return)
        val opGeneration = authSessionGeneration.get()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncing = true,
                    isManualRefreshing = !silent,
                    screenErrorEn = if (silent) it.screenErrorEn else null,
                    screenErrorAr = if (silent) it.screenErrorAr else null
                )
            }
            when (val result = service.syncDelta(repository.current())) {
                is ApiResult.Success -> {
                    if (authSessionGeneration.get() != opGeneration) return@launch
                    val snap = updateDataSnapshot(
                        updateUi = { it, mergedSnap ->
                            it.copy(
                                data = mergedSnap,
                                isSyncing = false,
                                isManualRefreshing = false,
                                isOffline = false,
                                screenErrorEn = null,
                                screenErrorAr = null
                            )
                        }
                    ) { result.data }
                    persistCachedSnapshot(snap)
                }
                is ApiResult.HttpError, is ApiResult.NetworkError -> {
                    _uiState.update { it.copy(isSyncing = false, isManualRefreshing = false) }
                    if (!silent) {
                        handleBackendFailure(result)
                    }
                }
            }
        }
    }

    fun onSessionExpired() {
        val current = _uiState.value
        if (!current.isAuthenticated &&
            (current.currentRoute == CampusRoute.Welcome || current.currentRoute == CampusRoute.Login)
        ) {
            return
        }
        authSessionGeneration.incrementAndGet()
        pusherChatClient.disconnect()
        persistCachedUser(null)
        sessionLoadedRouteKeys.clear()
        persistCachedSnapshot(null)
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
                    data = CampusDataSnapshot(),
                    authError = null,
                    pendingTwoFactorChallengeToken = null,
                    currentRoute = CampusRoute.Welcome,
                    backStack = listOf(CampusRoute.Welcome),
                    permissionDeniedRoute = null,
                    lastBannerMessageEn = "Your session expired. Please sign in again.",
                    lastBannerMessageAr = "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى.",
                    isBannerError = true
                )
            }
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
        if (_uiState.value.isOffline) {
            _uiState.update {
                it.copy(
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
            val opGeneration = authSessionGeneration.get()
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
                    persistCachedUser(userWithAvatar)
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
                    persistCachedSnapshot(hydration.snapshot)
                }
                is ApiResult.HttpError -> {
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
        nameAr: String? = null,
        phone: String? = null,
        onResult: (Boolean) -> Unit = {}
    ) {
        val service = requireBackendService() ?: run {
            onResult(false)
            return
        }
        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            pendingLogoutJob?.join()
            val instInt = universityId?.trim()?.toIntOrNull()
            // Note: RegisterRequest in AuthApiModels currently does not carry faculty_id or department_id.
            when (
                val res = service.register(
                    name = name.trim(),
                    nameAr = nameAr?.trim()?.takeIf { it.isNotBlank() },
                    email = email.trim(),
                    password = password,
                    phone = phone?.trim()?.takeIf { it.isNotBlank() },
                    institutionId = instInt
                )
            ) {
                is ApiResult.Success -> {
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
                    val msg = res.message.ifBlank { "Registration failed (${res.statusCode})." }
                    _uiState.update { it.copy(isLoading = false, authError = msg) }
                    handleBackendFailure(res)
                    onResult(false)
                }
                is ApiResult.NetworkError -> {
                    val msg = res.message.ifBlank { "Registration failed." }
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
                            pendingResetToken = "",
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
                            pendingResetToken = res.data.reset_token.orEmpty(),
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
        if (newPassword.length < 8) {
            setBanner("Password must be at least 8 characters.", "يجب أن تكون كلمة المرور 8 أحرف على الأقل.", isError = true)
            return
        }
        val service = requireBackendService() ?: return
        val resetToken = _uiState.value.pendingResetToken.ifBlank { _uiState.value.pendingResetOtp }
        _uiState.update { it.copy(isLoading = true, authError = null) }
        viewModelScope.launch {
            when (val res = service.resetPassword(resetToken, newPassword)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            pendingResetOtp = "",
                            pendingResetToken = "",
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
        val oldAvatarPath = _uiState.value.currentUser.avatarLocalPath
        authSessionGeneration.incrementAndGet()
        pusherChatClient.disconnect()
        sessionLoadedRouteKeys.clear()
        persistCachedUser(null)
        persistCachedSnapshot(null)
        syncService?.clearCache()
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
                    data = CampusDataSnapshot(),
                    notificationsPage = 1,
                    notificationsHasMore = true,
                    syncWarnings = emptyList(),
                    screenErrorEn = null,
                    screenErrorAr = null,
                    pendingResetToken = "",
                    pendingTwoFactorSetup = null,
                    pendingTwoFactorChallengeToken = null,
                    authError = null,
                    currentRoute = CampusRoute.Welcome,
                    backStack = listOf(CampusRoute.Welcome),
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

    fun loadPersonalDetails(onResult: (ApiResult<StudentPersonalDetailsDto?>) -> Unit) {
        val service = requireBackendService() ?: run {
            onResult(ApiResult.NetworkError(IllegalStateException("Backend connection is not configured.")))
            return
        }
        viewModelScope.launch {
            onResult(service.getPersonalDetails())
        }
    }

    fun initiateTwoFactorSetup(onResult: (TwoFactorSetupDto?) -> Unit = {}) = execInitiateTwoFactorSetup(onResult)

    override fun onCleared() {
        super.onCleared()
        pusherChatClient.close()
    }


    fun savePersonalDetails(
        request: UpsertStudentPersonalDetailsRequest,
        onResult: (ApiResult<StudentPersonalDetailsDto?>) -> Unit,
    ) {
        val service = requireBackendService() ?: run {
            onResult(ApiResult.NetworkError(IllegalStateException("Backend connection is not configured.")))
            return
        }
        viewModelScope.launch {
            onResult(service.upsertPersonalDetails(request))
        }
    }

    fun resolveMediaUrl(mediaId: String, onResult: (String?) -> Unit) {
        val service = syncService ?: run { onResult(null); return }
        if (mediaId.isBlank()) { onResult(null); return }
        viewModelScope.launch {
            val url = (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
            onResult(url?.takeIf { it.isNotBlank() })
        }
    }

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
        viewModelScope.launch {
            val result = service.uploadMediaToR2(filename, mimeType, bytes, category)
            if (result !is ApiResult.Success) {
                handleBackendFailure(result)
            }
            onResult(result)
        }
    }

    internal fun roleToBackendSlug(role: UserRole): String = when (role) {
        UserRole.ADMIN -> "university_admin"
        UserRole.TEACHING_ASSISTANT -> "instructor"
        UserRole.STAFF_ACADEMIC_AFFAIRS -> "academic_affairs"
        UserRole.STAFF_STUDENT_AFFAIRS -> "student_affairs_staff"
        UserRole.STAFF_DEPT_HEAD -> "department_head"
        UserRole.STAFF_SUPPORT -> "support_agent"
        UserRole.STUDENT -> "student"
    }


    // Domain Action Delegates (SRP coordinators in state/*Actions.kt)
    fun updateProfile(nameEn: String, nameAr: String, phone: String, bioEn: String, bioAr: String, onComplete: (Boolean) -> Unit = {}) = execUpdateProfile(nameEn, nameAr, phone, bioEn, bioAr, onComplete)
    fun updateProfileAvatar(localPath: String, bytes: ByteArray? = null, filename: String = "avatar.jpg", mimeType: String = "image/jpeg", onComplete: (Boolean) -> Unit = {}) = execUpdateProfileAvatar(localPath, bytes, filename, mimeType, onComplete)
    fun changePassword(currentPassword: String, newPassword: String, onComplete: (Boolean) -> Unit = {}) = execChangePassword(currentPassword, newPassword, onComplete)
    fun updateNotificationPreferences(preferences: NotificationPreferences) = execUpdateNotificationPreferences(preferences)
    fun updatePrivacySettings(settings: PrivacySettings) = execUpdatePrivacySettings(settings)
fun confirmTwoFactorSetup(code: String, onComplete: (Boolean) -> Unit = {}) = execConfirmTwoFactorSetup(code, onComplete)
    fun disableTwoFactor(password: String, onComplete: (Boolean) -> Unit = {}) = execDisableTwoFactor(password, onComplete)
    fun requestDataExport() = execRequestDataExport()
    fun requestAccountDeactivation(password: String = "") = execRequestAccountDeactivation(password)
    fun revokeSession(sessionId: String) = execRevokeSession(sessionId)
    fun revokeAllOtherSessions() = execRevokeAllOtherSessions()
    fun enrollInCourse(courseId: String) = execEnrollInCourse(courseId)
    fun dropCourse(courseId: String) = execDropCourse(courseId)
fun fetchCourseMaterialDownloadUrl(courseId: String, materialId: String, onResult: (String?) -> Unit) = execFetchCourseMaterialDownloadUrl(courseId, materialId, onResult)
    fun submitAssignment(assignmentId: String, note: String, mediaPublicId: String? = null, attachmentName: String? = null, onComplete: (Boolean) -> Unit = {}) = execSubmitAssignment(assignmentId, note, mediaPublicId, attachmentName, onComplete)
    fun submitAttendanceExcuse(attendanceRecordId: String?, reason: String, mediaPublicId: String? = null, onComplete: (Boolean) -> Unit = {}) = execSubmitAttendanceExcuse(attendanceRecordId, reason, mediaPublicId, onComplete)
    fun approveAttendanceExcuse(excuseId: String) = execApproveAttendanceExcuse(excuseId)
    fun rejectAttendanceExcuse(excuseId: String) = execRejectAttendanceExcuse(excuseId)
    fun saveAttendanceSession(classSessionId: String, records: List<Pair<String, AttendanceStatus>>, remarks: String? = null, onComplete: (Boolean) -> Unit = {}) = execSaveAttendanceSession(classSessionId, records, remarks, onComplete)
    fun createPaymentIntent(assessmentId: String, amount: Double, currency: String = "EGP", onResult: (PaymentIntentDto?) -> Unit = {}) = execCreatePaymentIntent(assessmentId, amount, currency, onResult)
    fun requestRefund(transactionId: String, amount: Double?, reason: String, onComplete: (Boolean) -> Unit = {}) = execRequestRefund(transactionId, amount, reason, onComplete)
    fun createGrade(courseId: String, studentId: String, numericScore: Double, onComplete: (Boolean) -> Unit = {}) = execCreateGrade(courseId, studentId, numericScore, onComplete)
    fun submitGradeForApproval(gradeId: String) = execSubmitGradeForApproval(gradeId)
    fun approveGrade(gradeId: String) = execApproveGrade(gradeId)
    fun rejectGradeToDraft(gradeId: String, reason: String) = execRejectGradeToDraft(gradeId, reason)
    fun publishGrade(gradeId: String) = execPublishGrade(gradeId)
    fun batchUpdateGrades(courseId: String, targetStatus: GradeStatus) = execBatchUpdateGrades(courseId, targetStatus)
fun createAnnouncement(titleEn: String, titleAr: String, bodyEn: String, bodyAr: String, scope: AnnouncementScope, courseId: String? = null, priority: String = "normal", onComplete: (Boolean) -> Unit = {}) = execCreateAnnouncement(titleEn, titleAr, bodyEn, bodyAr, scope, courseId, priority, onComplete)
    fun editAnnouncement(announcementId: String, titleEn: String, titleAr: String, bodyEn: String, bodyAr: String, scope: AnnouncementScope, onComplete: (Boolean) -> Unit = {}) = execEditAnnouncement(announcementId, titleEn, titleAr, bodyEn, bodyAr, scope, onComplete)
    fun deleteAnnouncement(announcementId: String) = execDeleteAnnouncement(announcementId)
    fun markAnnouncementRead(announcementId: String) = execMarkAnnouncementRead(announcementId)
    fun togglePinAnnouncement(announcementId: String) = execTogglePinAnnouncement(announcementId)
    fun toggleEventRsvp(eventId: String) = execToggleEventRsvp(eventId)
    fun checkInEvent(eventId: String, registrationOrQrCode: String? = null) = execCheckInEvent(eventId, registrationOrQrCode)
    fun submitEventFeedback(eventId: String, rating: Int, commentEn: String, commentAr: String, onComplete: (Boolean) -> Unit = {}) = execSubmitEventFeedback(eventId, rating, commentEn, commentAr, onComplete)
    internal fun clearLocalSessionForTwoFactorChallenge(challengeToken: String) {
        authSessionGeneration.incrementAndGet()
        pusherChatClient.disconnect()
        sessionLoadedRouteKeys.clear()
        persistCachedUser(null)
        persistCachedSnapshot(null)
        syncService?.clearCache()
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
                    data = CampusDataSnapshot(),
                    pendingTwoFactorChallengeToken = challengeToken,
                    pendingTwoFactorSetup = null,
                    authError = null,
                    currentRoute = CampusRoute.Login,
                    backStack = listOf(CampusRoute.Welcome, CampusRoute.Login),
                    permissionDeniedRoute = null,
                    lastBannerMessageEn = "Password updated. Enter your 2FA code to sign in.",
                    lastBannerMessageAr = "تم تحديث كلمة المرور. أدخل رمز التحقق الثنائي لإتمام الدخول.",
                    isBannerError = false
                )
            }
        }
    }

    internal suspend fun awaitPendingLogout() {
        pendingLogoutJob?.join()
    }

    internal fun currentAuthGeneration(): Long = authSessionGeneration.get()

    internal fun formatIsoToLocalTimestamp(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        val normalized = trimmed
            .replace(Regex("\\.\\d+"), "")
            .replace(' ', 'T')
            .let { s ->
                when {
                    s.endsWith("Z", ignoreCase = true) -> s.dropLast(1) + "+0000"
                    Regex(".*[+-]\\d{2}:\\d{2}$").matches(s) -> s.dropLast(3) + s.takeLast(2)
                    else -> s
                }
            }
        val parsed: Date? = run {
            val tzPatterns = listOf("yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mmZ")
            for (pattern in tzPatterns) {
                val d = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(normalized)
                }.getOrNull()
                if (d != null) return@run d
            }
            val utcPatterns = listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")
            for (pattern in utcPatterns) {
                val d = runCatching {
                    SimpleDateFormat(pattern, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }.parse(normalized)
                }.getOrNull()
                if (d != null) return@run d
            }
            null
        }
        if (parsed != null) {
            return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.format(parsed)
        }
        return BackendMapper.formatTimestamp(raw)
    }

    internal fun formatNowLocalTimestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date())

    fun subscribeConversationRealtime(conversationId: String) {
        val token = syncService?.currentAccessToken() ?: return
        val currentUserId = _uiState.value.currentUser.id
        pusherChatClient.subscribe(conversationId, token) { incoming ->
            val msgId = incoming.id.ifBlank { return@subscribe }
            val text = incoming.body.orEmpty()
            val isFromMe = incoming.sender_id.isNotBlank() && incoming.sender_id.equals(currentUserId, ignoreCase = true)
            val localTimestamp = formatIsoToLocalTimestamp(incoming.created_at).ifBlank { formatNowLocalTimestamp() }
            val mapped = ChatMessage(
                id = msgId,
                conversationId = incoming.conversation_id.ifBlank { conversationId },
                senderId = incoming.sender_id,
                senderNameEn = incoming.sender_name.orEmpty(),
                senderNameAr = incoming.sender_name.orEmpty(),
                textEn = text,
                textAr = text,
                timestamp = localTimestamp,
                isFromMe = isFromMe,
                isRead = false,
            )
            viewModelScope.launch {
                val isViewingThisChat = _uiState.value.currentRoute == CampusRoute.ChatRoom(mapped.conversationId)
                if (!isFromMe && isViewingThisChat) {
                    runCatching { syncService.markConversationRead(conversationId, msgId) }
                }
                updateDataSnapshot { data ->
                    val alreadyExists = data.chatMessages.any { it.id == mapped.id }
                    val updatedMsgs = if (alreadyExists) data.chatMessages else data.chatMessages + mapped
                    val updatedConvs = data.conversations.map { conv ->
                        if (conv.id == mapped.conversationId) {
                            val nextUnread = when {
                                isFromMe || isViewingThisChat -> 0
                                !alreadyExists -> conv.unreadCount.coerceAtLeast(0) + 1
                                else -> conv.unreadCount.coerceAtLeast(0)
                            }
                            conv.copy(
                                lastMessageEn = text.ifBlank { conv.lastMessageEn },
                                lastMessageAr = text.ifBlank { conv.lastMessageAr },
                                timestamp = mapped.timestamp.ifBlank { conv.timestamp },
                                unreadCount = nextUnread,
                            )
                        } else conv
                    }
                    data.copy(chatMessages = updatedMsgs, conversations = updatedConvs)
                }
                // Fetch full message payload when non-text (media/attachments) so attachments appear immediately.
                if (!incoming.message_type.equals("text", ignoreCase = true) || text.isBlank()) {
                    execLoadConversationMessages(mapped.conversationId, silent = true)
                }
            }
        }
    }

    fun unsubscribeConversationRealtime() {
        pusherChatClient.disconnect()
    }

    fun loadConversationMessages(conversationId: String, silent: Boolean = false) = execLoadConversationMessages(conversationId, silent)
    fun markConversationRead(conversationId: String) = execMarkConversationRead(conversationId)
    fun sendMessage(conversationId: String, text: String, mediaPublicId: String? = null, replyToMessageId: String? = null, onComplete: (Boolean) -> Unit = {}) = execSendMessage(conversationId, text, mediaPublicId, replyToMessageId, onComplete)
    fun startNewConversation(targetUserId: String, initialMessage: String, onResult: (String?) -> Unit = {}) = execStartNewConversation(targetUserId, initialMessage, onResult)
    fun createGroupConversation(title: String, memberIds: List<String>, onResult: (String?) -> Unit = {}) = execCreateGroupConversation(title, memberIds, onResult)
    fun toggleMessageReaction(messageId: String, emoji: String) = execToggleMessageReaction(messageId, emoji)
    fun editMessage(messageId: String, newBody: String) = execEditMessage(messageId, newBody)
    fun deleteMessage(messageId: String) = execDeleteMessage(messageId)
    fun blockUser(userId: String) = execBlockUser(userId)
    fun reportContent(targetType: String, targetId: String, reason: String, details: String? = null) = execReportContent(targetType, targetId, reason, details)
    fun createSocialPost(content: String, groupId: String? = null, mediaPublicId: String? = null, onComplete: (Boolean) -> Unit = {}) = execCreateSocialPost(content, groupId, mediaPublicId, onComplete)
    fun togglePostLike(postId: String) = execTogglePostLike(postId)
    fun togglePostSave(postId: String) = execTogglePostSave(postId)
    fun loadPostComments(postId: String) = execLoadPostComments(postId)
    fun addPostComment(postId: String, text: String, onComplete: (Boolean) -> Unit = {}) = execAddPostComment(postId, text, onComplete)
    fun deleteSocialPost(postId: String) = execDeleteSocialPost(postId)
    fun toggleJoinGroup(groupId: String) = execToggleJoinGroup(groupId)
    fun toggleJoinClub(clubId: String) = execToggleJoinClub(clubId)
    fun borrowBook(bookId: String) = execBorrowBook(bookId)
    fun returnBook(bookId: String) = execReturnBook(bookId)
    fun reserveBook(bookId: String) = execReserveBook(bookId)
    fun registerPushToken(pushToken: String, deviceUuid: String = sessionDeviceId, deviceName: String = "SGU Android") {
        if (deviceUuid.isNotBlank()) {
            sessionDeviceId = deviceUuid
        }
        val service = syncService ?: return
        if (!_uiState.value.isAuthenticated || pushToken.isBlank()) return
        val resolvedUuid = deviceUuid.ifBlank { sessionDeviceId }
        viewModelScope.launch {
            var res = runCatching {
                service.registerPushDevice(
                    deviceUuid = resolvedUuid,
                    deviceName = deviceName,
                    pushToken = pushToken,
                )
            }.getOrNull()
            if (res !is ApiResult.Success) {
                kotlinx.coroutines.delay(2000L)
                res = runCatching {
                    service.registerPushDevice(
                        deviceUuid = resolvedUuid,
                        deviceName = deviceName,
                        pushToken = pushToken,
                    )
                }.getOrNull()
            }
            when (res) {
                is ApiResult.Success -> android.util.Log.d("SGU_FCM", "Registered FCM device on /devices: ${res.data.public_id ?: res.data.id}")
                is ApiResult.HttpError -> android.util.Log.w("SGU_FCM", "POST /devices failed (${res.statusCode}): ${res.message}")
                is ApiResult.NetworkError -> android.util.Log.w("SGU_FCM", "POST /devices network error: ${res.message}")
                null -> Unit
            }
        }
    }

    internal inline fun <T> executePagination(
        isLoading: Boolean,
        hasMore: Boolean,
        crossinline setLoading: (CampusUiState, Boolean) -> CampusUiState,
        crossinline fetch: suspend (RemoteCampusSyncService) -> ApiResult<T>,
        crossinline reduceData: (CampusDataSnapshot, T) -> CampusDataSnapshot,
        crossinline applySuccess: (CampusUiState, CampusDataSnapshot, T) -> CampusUiState,
    ) {
        if (isLoading || !hasMore) return
        val service = requireBackendService() ?: return
        val opGeneration = authSessionGeneration.get()
        _uiState.update { setLoading(it, true) }
        viewModelScope.launch {
            when (val res = fetch(service)) {
                is ApiResult.Success -> {
                    if (authSessionGeneration.get() != opGeneration) return@launch
                    updateDataSnapshot(
                        updateUi = { s, snap -> applySuccess(s, snap, res.data) }
                    ) { data -> reduceData(data, res.data) }
                }
                else -> {
                    if (authSessionGeneration.get() != opGeneration) return@launch
                    _uiState.update { setLoading(it, false) }
                    handleBackendFailure(res)
                }
            }
        }
    }

    fun loadMoreUsers() {
        val state = _uiState.value
        if (state.currentUser.role != UserRole.ADMIN && !state.currentUser.role.isStaff) return
        val nextPage = state.usersPage + 1
        executePagination(
            isLoading = state.isLoadingMoreUsers,
            hasMore = state.usersHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreUsers = loading) },
            fetch = { it.getUsersPage(page = nextPage, perPage = 50) },
            reduceData = { data, (items, _) -> data.copy(users = BackendMapper.upsertById(data.users, items) { it.id }) },
            applySuccess = { s, snap, (_, hasMore) ->
                s.copy(data = snap, usersPage = nextPage, usersHasMore = hasMore, isLoadingMoreUsers = false)
            }
        )
    }

    fun loadMoreAnnouncements() {
        val state = _uiState.value
        val nextPage = state.announcementsPage + 1
        executePagination(
            isLoading = state.isLoadingMoreAnnouncements,
            hasMore = state.announcementsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreAnnouncements = loading) },
            fetch = { it.getAnnouncementsPage(page = nextPage, perPage = 25) },
            reduceData = { data, (items, _) -> data.copy(announcements = BackendMapper.upsertById(data.announcements, items) { it.id }) },
            applySuccess = { s, snap, (_, hasMore) ->
                s.copy(data = snap, announcementsPage = nextPage, announcementsHasMore = hasMore, isLoadingMoreAnnouncements = false)
            }
        )
    }

    fun loadMoreNotifications() = execLoadMoreNotifications()
    fun markNotificationRead(notificationId: String) = execMarkNotificationRead(notificationId)
    fun markAllNotificationsRead() = execMarkAllNotificationsRead()
    fun deleteNotification(notificationId: String) = execDeleteNotification(notificationId)
    fun submitServiceRequest(serviceId: String, notes: String, onResult: (AdminRequest?) -> Unit = {}) = execSubmitServiceRequest(serviceId, notes, onResult)
    fun updateServiceRequestInfo(requestId: String, notes: String, mediaFileId: String? = null, onComplete: (Boolean) -> Unit = {}) = execUpdateServiceRequestInfo(requestId, notes, mediaFileId, onComplete)
    fun updateRequestStatus(requestId: String, newStatus: RequestStatus, note: String? = null) = execUpdateRequestStatus(requestId, newStatus, note)
    fun submitComplaint(subject: String, category: String, description: String, isAnonymous: Boolean, onResult: (ComplaintItem?) -> Unit = {}) = execSubmitComplaint(subject, category, description, isAnonymous, onResult)
    fun updateComplaintStatus(complaintId: String, status: RequestStatus, note: String?) = execUpdateComplaintStatus(complaintId, status, note)
    fun loadSupportTicketDetail(ticketId: String) = execLoadSupportTicketDetail(ticketId)
    fun createSupportTicket(subject: String, category: String, description: String, priority: TicketPriority, onResult: (SupportTicket?) -> Unit = {}) = execCreateSupportTicket(subject, category, description, priority, onResult)
    fun replyToSupportTicket(ticketId: String, messageText: String) = execReplyToSupportTicket(ticketId, messageText)
    fun updateTicketStatus(ticketId: String, status: TicketStatus) = execUpdateTicketStatus(ticketId, status)
    fun rateSupportTicket(ticketId: String, rating: Int, feedback: String) = execRateSupportTicket(ticketId, rating, feedback)
    fun toggleFaqHelpful(faqId: String) = execToggleFaqHelpful(faqId)
    fun adminCreateUser(name: String, email: String, password: String, role: UserRole, nameAr: String? = null, phone: String? = null, onResult: (User?) -> Unit = {}) = execAdminCreateUser(name, email, password, role, nameAr, phone, onResult)
fun adminToggleUserActive(userId: String) = execAdminToggleUserActive(userId)
    fun adminDeleteUser(userId: String) = execAdminDeleteUser(userId)
    fun adminCreateFaculty(code: String, name: String, onResult: (FacultyItem?) -> Unit = {}) = execAdminCreateFaculty(code, name, onResult)
    fun adminDeleteFaculty(facultyId: String) = execAdminDeleteFaculty(facultyId)

    /**
     * Prevents transient partial-refresh endpoint failures from wiping out previously loaded data,
     * while still allowing genuine `200 OK []` empty responses to clear stale items.
     */
    internal fun mergePreservingLoadedData(
        existing: CampusDataSnapshot,
        incoming: CampusDataSnapshot,
        syncWarnings: List<String>,
    ): CampusDataSnapshot {
        if (syncWarnings.isEmpty()) return incoming
        fun failed(vararg prefixes: String): Boolean =
            syncWarnings.any { warning ->
                prefixes.any { prefix ->
                    warning.startsWith("$prefix:") || warning.startsWith("$prefix?")
                }
            }

        return incoming.copy(
            users = if (failed("/users")) incoming.users.ifEmpty { existing.users } else incoming.users,
            courses = if (failed("/courses")) incoming.courses.ifEmpty { existing.courses } else incoming.courses,
            enrollmentRecords = if (failed("/enrollments")) incoming.enrollmentRecords.ifEmpty { existing.enrollmentRecords } else incoming.enrollmentRecords,
            grades = if (failed("/grades")) incoming.grades.ifEmpty { existing.grades } else incoming.grades,
            transcriptEntries = if (failed("/grades")) incoming.transcriptEntries.ifEmpty { existing.transcriptEntries } else incoming.transcriptEntries,
            announcements = if (failed("/announcements")) incoming.announcements.ifEmpty { existing.announcements } else incoming.announcements,
            campusEvents = if (failed("/events")) incoming.campusEvents.ifEmpty { existing.campusEvents } else incoming.campusEvents,
            libraryBooks = if (failed("/library/books")) incoming.libraryBooks.ifEmpty { existing.libraryBooks } else incoming.libraryBooks,
            socialPosts = if (failed("/community/posts")) incoming.socialPosts.ifEmpty { existing.socialPosts } else incoming.socialPosts,
            studentGroups = if (failed("/community/groups")) incoming.studentGroups.ifEmpty { existing.studentGroups } else incoming.studentGroups,
            universityClubs = if (failed("/community/clubs")) incoming.universityClubs.ifEmpty { existing.universityClubs } else incoming.universityClubs,
            conversations = if (failed("/conversations")) incoming.conversations.ifEmpty { existing.conversations } else incoming.conversations,
            notifications = if (failed("/notifications")) incoming.notifications.ifEmpty { existing.notifications } else incoming.notifications,
            timetable = if (failed("/class-sessions")) incoming.timetable.ifEmpty { existing.timetable } else incoming.timetable,
            exams = if (failed("/exam-sessions")) incoming.exams.ifEmpty { existing.exams } else incoming.exams,
            attendanceRecords = if (failed("/attendance")) incoming.attendanceRecords.ifEmpty { existing.attendanceRecords } else incoming.attendanceRecords,
            adminRequests = if (failed("/service-requests")) incoming.adminRequests.ifEmpty { existing.adminRequests } else incoming.adminRequests,
            supportTickets = if (failed("/support-tickets")) incoming.supportTickets.ifEmpty { existing.supportTickets } else incoming.supportTickets,
            complaints = if (failed("/complaints")) incoming.complaints.ifEmpty { existing.complaints } else incoming.complaints,
            faculties = if (failed("/faculties")) incoming.faculties.ifEmpty { existing.faculties } else incoming.faculties,
            departments = if (failed("/departments")) incoming.departments.ifEmpty { existing.departments } else incoming.departments,
            studentGradeRows = if (failed("/grades")) incoming.studentGradeRows.ifEmpty { existing.studentGradeRows } else incoming.studentGradeRows,
            analyticsSummary = incoming.analyticsSummary ?: if (failed("/analytics")) existing.analyticsSummary else null,
        )
    }
}
