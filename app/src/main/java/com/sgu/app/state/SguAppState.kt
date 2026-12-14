package com.sgu.app.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.SessionLifecycleSignal
import com.sgu.app.core.data.SguSnapshotCacheCodec
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.di.SessionExpiryNotifier
import com.sgu.app.core.model.*
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.AppPreferencesStorage
import com.sgu.app.core.network.InMemoryAppPreferences
import com.sgu.app.core.network.PusherChatClient
import com.sgu.app.core.notifications.SguServerUpdateBus
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import com.sgu.app.navigation.homeRouteForRole
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject

internal const val NOTIFICATIONS_PAGE_SIZE = 50

/**
 * Single source of truth reactive state holder (ViewModel) for SGU.
 * Pure-JVM friendly (no Android Context required) so unit tests run directly on JUnit.
 */
@HiltViewModel
class SguAppState @JvmOverloads constructor(
    internal val repository: SguRepository = SguRepository(),
    internal val syncService: SguRemoteSyncService? = null,
    internal val appPreferences: AppPreferencesStorage = InMemoryAppPreferences(),
    initialDeviceId: String? = null,
    internal val userSessionStore: UserSessionStore = UserSessionStore(initialDeviceId),
) : ViewModel() {

    @Inject
    constructor(
        repository: SguRepository,
        syncService: SguRemoteSyncService,
        appPreferences: AppPreferencesStorage,
        sessionExpiryNotifier: SessionExpiryNotifier,
        userSessionStore: UserSessionStore,
    ) : this(
        repository = repository,
        syncService = syncService,
        appPreferences = appPreferences,
        initialDeviceId = null,
        userSessionStore = userSessionStore,
    ) {
        viewModelScope.launch {
            sessionExpiryNotifier.events.collect {
                onSessionExpired()
            }
        }
    }
    internal val pusherChatClient = PusherChatClient(
        isNetworkAvailable = { !isCurrentlyOffline() },
        tokenProvider = { syncService?.currentAccessToken() },
        refreshAccessToken = { syncService?.tryRefreshAccessTokenForRealtime() },
    )

    @PublishedApi
    internal val snapshotLock = Any()

    @PublishedApi
    internal val authSessionGeneration: AtomicLong
        get() = userSessionStore.authSessionGeneration

    @Volatile
    internal var isHardwareOffline: Boolean = false

    @PublishedApi
    internal val inFlightActionKeys = ConcurrentHashMap.newKeySet<String>()

    @PublishedApi
    internal val activeMutationCount = AtomicInteger(0)

    @PublishedApi
    internal val activeSyncCount = AtomicInteger(0)

    @Volatile
    internal var pendingLogoutJob: Job? = null

    internal var sessionDeviceId: String
        get() = userSessionStore.sessionDeviceId
        internal set(value) { userSessionStore.sessionDeviceId = value }

    private fun loadCachedUser(): User? = userSessionStore.loadCachedUser(appPreferences)

    internal fun persistCachedUser(user: User?, expectedGeneration: Long? = null) =
        userSessionStore.persistCachedUser(appPreferences, user, expectedGeneration)

    private val snapshotPersistLock: Any
        get() = userSessionStore.persistLock

    @Volatile
    private var pendingSnapshotPersistJob: Job? = null

    internal fun persistCachedSnapshot(
        snapshot: SguDataSnapshot?,
        expectedGeneration: Long? = null,
    ) {
        if (snapshot == null) {
            pendingSnapshotPersistJob?.cancel()
            pendingSnapshotPersistJob = null
            synchronized(snapshotPersistLock) {
                appPreferences.setCachedSnapshotJson(null)
            }
            return
        }
        val opGeneration = expectedGeneration ?: authSessionGeneration.get()
        if (authSessionGeneration.get() != opGeneration) return
        pendingSnapshotPersistJob?.cancel()
        pendingSnapshotPersistJob = viewModelScope.launch(Dispatchers.IO) {
            delay(300L)
            if (authSessionGeneration.get() != opGeneration) return@launch
            val encoded = SguSnapshotCacheCodec.encode(snapshot) ?: return@launch
            synchronized(snapshotPersistLock) {
                if (authSessionGeneration.get() == opGeneration) {
                    appPreferences.setCachedSnapshotJson(encoded)
                }
            }
        }
    }

    internal val sessionLoadedRouteKeys = mutableSetOf<String>()
    private val initialHasToken = syncService?.hasSavedSession() == true
    private val initialCachedUser = if (initialHasToken) loadCachedUser() else null
    private val initialCachedSnapshot = if (initialCachedUser != null) {
        val rawSnapshot = appPreferences.getCachedSnapshotJson()
        if (rawSnapshot.isNullOrBlank()) {
            null
        } else {
            SguSnapshotCacheCodec.decode(rawSnapshot)?.also { snap ->
                repository.update { snap }
            } ?: run {
                // Corrupt disk cache: remove immediately so we don't re-fail on every launch.
                appPreferences.setCachedSnapshotJson(null)
                null
            }
        }
    } else null
    private val initialHome = initialCachedUser?.let { homeRouteForRole(it.role) }

    internal val _uiState = MutableStateFlow(
        SguUiState(
            isAuthenticated = initialCachedUser != null,
            hasCompletedOnboarding = initialCachedUser != null || appPreferences.getHasCompletedOnboarding(),
            currentUser = initialCachedUser ?: User.empty(),
            data = repository.current(),
            currentRoute = initialHome ?: SguRoute.Splash,
            backStack = listOf(initialHome ?: SguRoute.Splash),
            isArabic = appPreferences.getIsArabic() ?: false,
            isDarkTheme = appPreferences.getIsDarkTheme() ?: false,
            isRestoringSession = initialHasToken && initialCachedUser == null,
            isLoading = initialHasToken && initialCachedUser == null,
            isSyncing = initialCachedUser != null
        )
    )
    val uiState: StateFlow<SguUiState> = _uiState.asStateFlow()

    init {
        userSessionStore.update {
            val s = _uiState.value
            it.copy(
                isAuthenticated = s.isAuthenticated,
                currentUser = s.currentUser,
                notificationPreferences = s.notificationPreferences,
                privacySettings = s.privacySettings,
                pendingTwoFactorSetup = s.pendingTwoFactorSetup,
                isOffline = s.isOffline,
            )
        }
        viewModelScope.launch {
            _uiState.map { it.isOffline }.distinctUntilChanged().collect { offline ->
                userSessionStore.update { it.copy(isOffline = offline) }
            }
        }
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                _uiState.update { s ->
                    if (s.currentUser == session.currentUser &&
                        s.notificationPreferences == session.notificationPreferences &&
                        s.privacySettings == session.privacySettings &&
                        s.pendingTwoFactorSetup == session.pendingTwoFactorSetup
                    ) {
                        s
                    } else {
                        s.copy(
                            currentUser = session.currentUser,
                            notificationPreferences = session.notificationPreferences,
                            privacySettings = session.privacySettings,
                            pendingTwoFactorSetup = session.pendingTwoFactorSetup,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.snapshotFlow.collect { snap ->
                val wasSame = _uiState.value.data === snap
                if (!wasSame) {
                    _uiState.update { s -> if (s.data === snap) s else s.copy(data = snap) }
                    if (_uiState.value.isAuthenticated) {
                        persistCachedSnapshot(snap)
                    }
                    val pusherKey = snap.platformPolicy.pusherAppKey
                    if (!pusherKey.isNullOrBlank()) {
                        pusherChatClient.updateConfig(
                            appKey = pusherKey,
                            cluster = snap.platformPolicy.pusherCluster ?: "eu",
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            userSessionStore.signals.collect { signal ->
                if (signal.authGeneration != authSessionGeneration.get()) return@collect
                when (signal) {
                    is SessionLifecycleSignal.RequireTwoFactorChallenge ->
                        clearLocalSessionForTwoFactorChallenge(signal.challengeToken)
                    is SessionLifecycleSignal.RequestLogout -> {
                        logout(signal.allDevices)
                        if (signal.bannerEn != null && signal.bannerAr != null) {
                            setBanner(signal.bannerEn, signal.bannerAr, isError = signal.isError)
                        }
                    }
                    is SessionLifecycleSignal.UserBanner ->
                        setBanner(signal.messageEn, signal.messageAr, isError = signal.isError)
                    is SessionLifecycleSignal.RefreshFullSnapshot -> {
                        val opGen = signal.authGeneration
                        val currentUser = _uiState.value.currentUser
                        val nextUser = if (
                            signal.user.avatarLocalPath.isNullOrBlank() &&
                            currentUser.id == signal.user.id &&
                            !currentUser.avatarLocalPath.isNullOrBlank()
                        ) {
                            signal.user.copy(avatarLocalPath = currentUser.avatarLocalPath)
                        } else {
                            signal.user
                        }
                        if (signal.navigateToHome) {
                            appPreferences.setHasCompletedOnboarding(true)
                        }
                        persistCachedUser(nextUser, expectedGeneration = opGen)
                        userSessionStore.update {
                            it.copy(
                                isAuthenticated = true,
                                currentUser = nextUser,
                                privacySettings = signal.privacySettings,
                                notificationPreferences = signal.notificationPreferences,
                                pendingTwoFactorSetup = null,
                                isOffline = false,
                            )
                        }
                        val home = if (signal.navigateToHome) homeRouteForRole(nextUser.role) else null
                        val merged = updateDataSnapshot(
                            updateUi = { ui, snap ->
                                ui.copy(
                                    isAuthenticated = true,
                                    isSyncing = false,
                                    isLoading = false,
                                    isRestoringSession = false,
                                    hasCompletedOnboarding = if (signal.navigateToHome) true else ui.hasCompletedOnboarding,
                                    currentUser = nextUser,
                                    data = snap,
                                    privacySettings = signal.privacySettings,
                                    notificationPreferences = signal.notificationPreferences,
                                    syncWarnings = signal.syncWarnings,
                                    currentRoute = home ?: ui.currentRoute,
                                    backStack = if (home != null) listOf(home) else ui.backStack,
                                    permissionDeniedRoute = if (home != null) null else ui.permissionDeniedRoute,
                                    authError = if (signal.navigateToHome) null else ui.authError,
                                    pendingTwoFactorChallengeToken = if (signal.navigateToHome) null else ui.pendingTwoFactorChallengeToken,
                                    pendingTwoFactorSetup = null,
                                    isOffline = false,
                                    screenErrorEn = null,
                                    screenErrorAr = null,
                                )
                            }
                        ) { current ->
                            mergePreservingLoadedData(current, signal.snapshot, signal.syncWarnings)
                        }
                        persistCachedSnapshot(merged, expectedGeneration = opGen)
                    }
                }
            }
        }
        if (syncService != null) {
            restoreSession()
            viewModelScope.launch {
                SguServerUpdateBus.updates.collect { eventType ->
                    if (_uiState.value.isAuthenticated && !_uiState.value.isOffline) {
                        runDeltaSync(silent = true)
                        if (eventType.contains("notif", ignoreCase = true) &&
                            _uiState.value.currentRoute == SguRoute.NotificationsCenter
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

    fun canAccessRoute(role: UserRole, route: SguRoute): Boolean =
        SguRbac.canAccessRoute(role, route)

    fun navigateTo(route: SguRoute): Boolean {
        val state = _uiState.value
        if (!state.isAuthenticated && !SguRbac.isAuthRoute(route)) {
            setBanner(
                en = "Please sign in first to access SGU.",
                ar = "يرجى تسجيل الدخول أولاً للوصول إلى التطبيق.",
                isError = true
            )
            _uiState.update {
                it.copy(
                    currentRoute = SguRoute.Welcome,
                    backStack = listOf(SguRoute.Welcome),
                    permissionDeniedRoute = null
                )
            }
            return false
        }
        if (!SguRbac.canAccessRoute(state.currentUser.role, route)) {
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
                permissionDeniedRoute = null,
                screenErrorEn = null,
                screenErrorAr = null,
            )
        }
        ensureRouteDataLoaded(route)
        return true
    }

    fun selectBottomTab(route: SguRoute): Boolean {
        val state = _uiState.value
        if (!state.isAuthenticated && !SguRbac.isAuthRoute(route)) {
            setBanner(
                en = "Please sign in first.",
                ar = "يرجى تسجيل الدخول أولاً.",
                isError = true
            )
            _uiState.update {
                it.copy(
                    currentRoute = SguRoute.Welcome,
                    backStack = listOf(SguRoute.Welcome),
                    permissionDeniedRoute = null
                )
            }
            return false
        }
        if (!SguRbac.canAccessRoute(state.currentUser.role, route)) {
            _uiState.update { it.copy(permissionDeniedRoute = route) }
            return false
        }
        _uiState.update {
            it.copy(
                currentRoute = route,
                backStack = listOf(route),
                permissionDeniedRoute = null,
                screenErrorEn = null,
                screenErrorAr = null,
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
                permissionDeniedRoute = null,
                screenErrorEn = null,
                screenErrorAr = null,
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
        appPreferences.setIsArabic(isArabic)
        val locale = if (isArabic) "ar" else "en"
        val opGen = authSessionGeneration.get()
        val current = _uiState.value.currentUser
        val updatedUser = if (current.id.isNotBlank()) current.copy(preferredLocale = locale) else current
        if (current.id.isNotBlank()) {
            persistCachedUser(updatedUser, expectedGeneration = opGen)
            userSessionStore.update { s ->
                if (s.currentUser.id.isNotBlank()) {
                    s.copy(currentUser = s.currentUser.copy(preferredLocale = locale))
                } else {
                    s
                }
            }
        }
        _uiState.update {
            it.copy(
                isArabic = isArabic,
                currentUser = updatedUser,
            )
        }
    }

    fun toggleLanguage() {
        setArabic(!_uiState.value.isArabic)
    }

    internal fun isCurrentlyOffline(): Boolean =
        isHardwareOffline || (syncService?.isNetworkAvailable() == false)

    fun updateNetworkStatus(isOnline: Boolean) {
        val wasOffline = isHardwareOffline || _uiState.value.isOffline
        if (!isOnline) {
            isHardwareOffline = true
            if (!_uiState.value.isOffline) {
                _uiState.update {
                    it.copy(
                        isOffline = true,
                        isLoading = if (activeMutationCount.get() == 0) false else it.isLoading,
                        isSyncing = if (activeSyncCount.get() == 0) false else it.isSyncing,
                    )
                }
            }
        } else {
            isHardwareOffline = false
            if (wasOffline) {
                pusherChatClient.onNetworkRestored()
                if (_uiState.value.isAuthenticated && syncService != null) {
                    _uiState.update {
                        it.copy(
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null,
                            lastBannerMessageEn = "Back online — syncing latest data...",
                            lastBannerMessageAr = "عاد الاتصال بالإنترنت — جارٍ تحديث البيانات...",
                            isBannerError = false,
                        )
                    }
                    runDeltaSync(silent = true)
                    refreshCurrentScreen(silent = true)
                } else {
                    _uiState.update {
                        it.copy(
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null,
                        )
                    }
                }
            }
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



    /**
     * Atomically updates [repository] and [_uiState] snapshot together so they never diverge.
     */
    internal inline fun updateDataSnapshot(
        bannerEn: String? = null,
        bannerAr: String? = null,
        isBannerError: Boolean = false,
        crossinline updateUi: (SguUiState, SguDataSnapshot) -> SguUiState = { s, snap -> s.copy(data = snap) },
        crossinline transform: (SguDataSnapshot) -> SguDataSnapshot,
    ): SguDataSnapshot = synchronized(snapshotLock) {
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
     * Guarded backend action launcher: enforces pre-flight offline check, prevents rapid double-tap
     * duplicate execution via [actionKey], optionally tracks [SguUiState.isLoading], and passes
     * the captured [authSessionGeneration] so stale responses after logout never mutate state.
     */
    internal inline fun launchGuardedAction(
        actionKey: String,
        showLoading: Boolean = true,
        crossinline onRejected: () -> Unit = {},
        crossinline block: suspend (SguRemoteSyncService, Long) -> Unit,
    ) {
        val service = requireBackendService() ?: run {
            onRejected()
            return
        }
        if (isCurrentlyOffline()) {
            setBanner(
                en = "No internet connection. Check your network and try again.",
                ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                isError = true,
            )
            _uiState.update { it.copy(isOffline = true) }
            onRejected()
            return
        }
        if (!inFlightActionKeys.add(actionKey)) {
            return
        }
        val opGeneration = authSessionGeneration.get()
        if (showLoading) {
            activeMutationCount.incrementAndGet()
            _uiState.update { it.copy(isLoading = true) }
        }
        viewModelScope.launch {
            try {
                block(service, opGeneration)
            } finally {
                inFlightActionKeys.remove(actionKey)
                if (showLoading && activeMutationCount.decrementAndGet() <= 0) {
                    activeMutationCount.set(0)
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    /**
     * Reusable backend mutation executor: enforces offline/in-flight guards, checks
     * [ApiResult.Success], updates [repository] + [_uiState] atomically, optionally sets a
     * success banner, and routes any failure through [handleBackendFailure].
     */
    internal inline fun <T> executeMutation(
        actionKey: String? = null,
        showLoading: Boolean = true,
        crossinline call: suspend () -> ApiResult<T>,
        crossinline reduce: (SguDataSnapshot, T) -> SguDataSnapshot,
        successEn: String? = null,
        successAr: String? = null,
        crossinline onComplete: (Boolean) -> Unit = {},
    ) {
        val resolvedKey = actionKey ?: "mutation_${UUID.randomUUID()}"
        launchGuardedAction(
            actionKey = resolvedKey,
            showLoading = showLoading,
            onRejected = { onComplete(false) },
        ) { _, opGeneration ->
            when (val res = call()) {
                is ApiResult.Success -> {
                    if (authSessionGeneration.get() != opGeneration) {
                        onComplete(false)
                        return@launchGuardedAction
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


    internal fun requirePermission(permission: SguPermission): Boolean {
        val role = _uiState.value.currentUser.role
        if (!SguRbac.canPerform(role, permission)) {
            setBanner(
                en = "Permission denied: your role (${role.displayNameEn}) cannot perform this action.",
                ar = "صلاحية مرفوضة: دورك الحالي (${role.displayNameAr}) لا يملك صلاحية تنفيذ هذا الإجراء.",
                isError = true
            )
            return false
        }
        return true
    }

    internal fun requireBackendService(): SguRemoteSyncService? {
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


    /**
     * Route-scoped manual Pull-to-Refresh: refreshes only the active screen's
     * endpoints on Chat, Notifications, and Community (1 request, < 1s) instead
     * of firing all 35+ endpoints, while Home/Role dashboards run a full
     * role-scoped refresh.
     */
    internal fun routeDomainKey(route: SguRoute): String? = when (route) {
        SguRoute.ChatList -> "chat"
        SguRoute.NotificationsCenter -> "notifications"
        SguRoute.AnnouncementsFeed -> "announcements"
        SguRoute.CommunityFeed -> "community"
        SguRoute.CoursesList,
        is SguRoute.CourseDetail,
        SguRoute.CourseRegistration -> "courses"
        SguRoute.GradesOverview,
        is SguRoute.CourseGradesDetail,
        SguRoute.TranscriptView -> "grades"
        SguRoute.Timetable,
        SguRoute.ExamsSchedule -> "timetable"
        is SguRoute.ExamDetail -> "exams"
        SguRoute.AttendanceOverview -> "attendance"
        SguRoute.InstructorAttendance -> "instructor_attendance"
        SguRoute.FinanceHub,
        SguRoute.FinanceTransactions -> "finance"
        SguRoute.EventsList,
        is SguRoute.EventDetail -> "events"
        SguRoute.LibraryCatalog,
        SguRoute.MyBorrowedBooks,
        is SguRoute.BookDetail -> "library"
        SguRoute.ServiceCatalog,
        SguRoute.MyRequests,
        is SguRoute.RequestDetail -> "services"
        SguRoute.SupportHome,
        SguRoute.SupportTickets,
        SguRoute.ComplaintsList -> "support"
        SguRoute.ActiveSessions -> "sessions"
        SguRoute.AdminDashboard,
        SguRoute.AdminHome -> "admin_home"
        SguRoute.InstructorHome -> "instructor_home"
        SguRoute.StaffHome -> "staff_home"
        SguRoute.RoleManage -> "role_manage"
        else -> null
    }

    internal fun isRouteDataEmpty(
        route: SguRoute,
        data: SguDataSnapshot,
        role: UserRole = _uiState.value.currentUser.role,
    ): Boolean = when (route) {
        SguRoute.ChatList -> data.conversations.isEmpty()
        SguRoute.NotificationsCenter -> data.notifications.isEmpty()
        SguRoute.AnnouncementsFeed -> data.announcements.isEmpty()
        SguRoute.CommunityFeed -> data.socialPosts.isEmpty()
        SguRoute.CoursesList,
        is SguRoute.CourseDetail,
        SguRoute.CourseRegistration -> data.courses.isEmpty()
        SguRoute.GradesOverview,
        is SguRoute.CourseGradesDetail,
        SguRoute.TranscriptView -> data.grades.isEmpty()
        SguRoute.Timetable,
        SguRoute.ExamsSchedule -> data.timetable.isEmpty() && data.exams.isEmpty()
        is SguRoute.ExamDetail -> data.exams.isEmpty()
        SguRoute.AttendanceOverview -> data.attendanceRecords.isEmpty()
        SguRoute.InstructorAttendance -> data.timetable.isEmpty() && data.attendanceExcuses.isEmpty()
        SguRoute.FinanceHub,
        SguRoute.FinanceTransactions -> data.financeAssessments.isEmpty() && data.paymentTransactions.isEmpty()
        SguRoute.EventsList,
        is SguRoute.EventDetail -> data.events.isEmpty()
        SguRoute.LibraryCatalog,
        SguRoute.MyBorrowedBooks,
        is SguRoute.BookDetail -> data.libraryBooks.isEmpty()
        SguRoute.ServiceCatalog,
        SguRoute.MyRequests,
        is SguRoute.RequestDetail -> data.universityServices.isEmpty() && data.adminRequests.isEmpty()
        SguRoute.SupportHome,
        SguRoute.SupportTickets,
        SguRoute.ComplaintsList -> data.supportTickets.isEmpty() && data.complaints.isEmpty()
        SguRoute.ActiveSessions -> data.activeSessions.isEmpty()
        SguRoute.AdminDashboard,
        SguRoute.AdminHome -> data.analyticsSummary == null && data.faculties.isEmpty()
        SguRoute.InstructorHome -> data.courses.isEmpty() && data.studentGradeRows.isEmpty()
        SguRoute.StaffHome,
        SguRoute.RoleManage -> when (role) {
            UserRole.ADMIN -> data.users.isEmpty() && data.faculties.isEmpty() && data.announcements.isEmpty()
            UserRole.TEACHING_ASSISTANT,
            UserRole.STAFF_DEPT_HEAD,
            UserRole.STAFF_ACADEMIC_AFFAIRS -> data.courses.isEmpty() && data.studentGradeRows.isEmpty()
            UserRole.STAFF_STUDENT_AFFAIRS -> data.adminRequests.isEmpty() && data.complaints.isEmpty()
            UserRole.STAFF_SUPPORT -> data.supportTickets.isEmpty() && data.complaints.isEmpty()
            UserRole.STAFF_FINANCE -> data.financeAssessments.isEmpty() && data.paymentTransactions.isEmpty()
            UserRole.STAFF_GENERAL -> data.announcements.isEmpty() && data.departments.isEmpty()
            UserRole.STUDENT -> false
        }
        else -> false
    }

    /**
     * Silently loads a screen's own endpoints on first visit (or when its cached
     * slice is empty) so users never have to manually pull-to-refresh after opening
     * a screen. Never shows the pull-to-refresh spinner.
     */
    internal fun ensureRouteDataLoaded(route: SguRoute) {
        val state = _uiState.value
        if (!state.isAuthenticated || isCurrentlyOffline()) return
        val key = routeDomainKey(route) ?: return
        val needsLoad = isRouteDataEmpty(route, state.data) || key !in sessionLoadedRouteKeys
        if (!needsLoad) return
        sessionLoadedRouteKeys.add(key)
        refreshCurrentScreen(silent = true)
    }

    internal fun beginSync(showManualSpinner: Boolean) {
        activeSyncCount.incrementAndGet()
        _uiState.update {
            it.copy(
                isSyncing = true,
                isManualRefreshing = it.isManualRefreshing || showManualSpinner,
            )
        }
    }

    internal fun finishSync(showManualSpinner: Boolean) {
        val remaining = activeSyncCount.decrementAndGet().coerceAtLeast(0)
        if (remaining == 0) activeSyncCount.set(0)
        _uiState.update {
            it.copy(
                isSyncing = remaining > 0,
                isManualRefreshing = if (remaining == 0) false else if (showManualSpinner) false else it.isManualRefreshing,
            )
        }
    }

    fun refreshCurrentScreen(silent: Boolean = false) = execRefreshCurrentScreen(silent)
    fun refreshFromBackend() = execRefreshFromBackend()
    fun syncDelta() = execSyncDelta()


    override fun onCleared() {
        super.onCleared()
        pusherChatClient.close()
    }

    /**
     * Prevents transient partial-refresh endpoint failures from wiping out previously loaded data,
     * while still allowing genuine `200 OK []` empty responses to clear stale items.
     */
    internal fun mergePreservingLoadedData(
        existing: SguDataSnapshot,
        incoming: SguDataSnapshot,
        syncWarnings: List<String>,
    ): SguDataSnapshot {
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
            events = if (failed("/events")) incoming.events.ifEmpty { existing.events } else incoming.events,
            libraryBooks = if (failed("/library/books")) incoming.libraryBooks.ifEmpty { existing.libraryBooks } else incoming.libraryBooks,
            socialPosts = if (failed("/community/posts")) incoming.socialPosts.ifEmpty { existing.socialPosts } else incoming.socialPosts,
            conversations = if (failed("/conversations")) incoming.conversations.ifEmpty { existing.conversations } else incoming.conversations,
            notifications = if (failed("/notifications")) incoming.notifications.ifEmpty { existing.notifications } else incoming.notifications,
            timetable = if (failed("/class-sessions")) incoming.timetable.ifEmpty { existing.timetable } else incoming.timetable,
            exams = if (failed("/exam-sessions")) incoming.exams.ifEmpty { existing.exams } else incoming.exams,
            attendanceRecords = if (failed("/attendance")) incoming.attendanceRecords.ifEmpty { existing.attendanceRecords } else incoming.attendanceRecords,
            attendanceExcuses = if (failed("/attendance/excuses")) incoming.attendanceExcuses.ifEmpty { existing.attendanceExcuses } else incoming.attendanceExcuses,
            financeAssessments = if (failed("/finance/assessments")) incoming.financeAssessments.ifEmpty { existing.financeAssessments } else incoming.financeAssessments,
            paymentTransactions = if (failed("/finance/transactions")) incoming.paymentTransactions.ifEmpty { existing.paymentTransactions } else incoming.paymentTransactions,
            adminRequests = if (failed("/service-requests")) incoming.adminRequests.ifEmpty { existing.adminRequests } else incoming.adminRequests,
            supportTickets = if (failed("/support-tickets")) incoming.supportTickets.ifEmpty { existing.supportTickets } else incoming.supportTickets,
            complaints = if (failed("/complaints")) incoming.complaints.ifEmpty { existing.complaints } else incoming.complaints,
            faculties = if (failed("/faculties")) incoming.faculties.ifEmpty { existing.faculties } else incoming.faculties,
            departments = if (failed("/departments")) incoming.departments.ifEmpty { existing.departments } else incoming.departments,
            departmentContacts = if (failed("/departments/contacts", "/departments")) incoming.departmentContacts.ifEmpty { existing.departmentContacts } else incoming.departmentContacts,
            courseMaterials = if (failed("/courses")) incoming.courseMaterials.ifEmpty { existing.courseMaterials } else incoming.courseMaterials,
            studentGradeRows = if (failed("/grades")) incoming.studentGradeRows.ifEmpty { existing.studentGradeRows } else incoming.studentGradeRows,
            analyticsSummary = incoming.analyticsSummary ?: if (failed("/analytics")) existing.analyticsSummary else null,
            platformPolicy = if (failed("/platform/settings")) existing.platformPolicy else incoming.platformPolicy,
        )
    }
}
