package com.sgu.app.state

import androidx.lifecycle.*
import com.sgu.app.core.data.*
import com.sgu.app.core.di.SessionExpiryNotifier
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import com.sgu.app.core.notifications.SguServerUpdateBus
import com.sgu.app.navigation.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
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
    internal val timetableCache: TimetableCache? = null,
) : ViewModel() {

    @Inject
    constructor(
        repository: SguRepository,
        syncService: SguRemoteSyncService,
        appPreferences: AppPreferencesStorage,
        sessionExpiryNotifier: SessionExpiryNotifier,
        userSessionStore: UserSessionStore,
        timetableCache: TimetableCache,
    ) : this(
        repository = repository,
        syncService = syncService,
        appPreferences = appPreferences,
        initialDeviceId = null,
        userSessionStore = userSessionStore,
        timetableCache = timetableCache,
    ) {
        viewModelScope.launch {
            sessionExpiryNotifier.events.collect {
                onSessionExpired()
            }
        }
    }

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
            timetableCache?.let { cache ->
                viewModelScope.launch(Dispatchers.IO) {
                    runCatching { cache.replaceTimetable(emptyList()) }
                }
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
            if (authSessionGeneration.get() == opGeneration) {
                runCatching { timetableCache?.replaceTimetable(snapshot.timetable) }
            }
        }
    }

    internal val sessionLoadedRouteKeys = mutableSetOf<String>()
    private val initialHasToken = syncService?.hasSavedSession() == true
    private val initialCachedUser = if (initialHasToken) loadCachedUser() else null
    init {
        if (initialCachedUser != null) {
            val rawSnapshot = appPreferences.getCachedSnapshotJson()
            if (!rawSnapshot.isNullOrBlank()) {
                val decoded = SguSnapshotCacheCodec.decode(rawSnapshot)
                if (decoded != null) {
                    repository.update { decoded }
                } else {
                    // Corrupt disk cache: remove immediately so we don't re-fail on every launch.
                    appPreferences.setCachedSnapshotJson(null)
                }
            }
        }
    }
    init {
        // Restore the weekly timetable from the Room cache so it stays available
        // offline even when the encrypted JSON snapshot is missing or corrupt.
        val cache = timetableCache
        if (initialCachedUser != null && cache != null) {
            viewModelScope.launch(Dispatchers.IO) {
                val cachedSlots = runCatching { cache.loadTimetable() }.getOrDefault(emptyList())
                if (cachedSlots.isNotEmpty()) {
                    repository.update { snapshot ->
                        if (snapshot.timetable.isEmpty()) snapshot.copy(timetable = cachedSlots) else snapshot
                    }
                }
            }
        }
    }
    private val initialHome = initialCachedUser?.let { homeRouteForRole(it.role) }

    internal val _uiState = MutableStateFlow(
        SguUiState(
            isAuthenticated = initialCachedUser != null,
            currentUser = initialCachedUser ?: User.empty(),
            data = repository.current(),
            currentRoute = initialHome ?: SguRoute.Splash,
            backStack = listOf(initialHome ?: SguRoute.Splash),
            isArabic = appPreferences.getIsArabic() ?: false,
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
                    if (s.currentUser == session.currentUser) {
                        s
                    } else {
                        s.copy(currentUser = session.currentUser)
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
                }
            }
        }
        viewModelScope.launch {
            userSessionStore.signals.collect { signal ->
                if (signal.authGeneration != authSessionGeneration.get()) return@collect
                when (signal) {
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
                        persistCachedUser(nextUser, expectedGeneration = opGen)
                        userSessionStore.update {
                            it.copy(
                                isAuthenticated = true,
                                currentUser = nextUser,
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
                                    currentUser = nextUser,
                                    data = snap,
                                    syncWarnings = signal.syncWarnings,
                                    currentRoute = home ?: ui.currentRoute,
                                    backStack = if (home != null) listOf(home) else ui.backStack,
                                    permissionDeniedRoute = if (home != null) null else ui.permissionDeniedRoute,
                                    authError = if (signal.navigateToHome) null else ui.authError,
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
                SguServerUpdateBus.updates.collect { _ ->
                    if (_uiState.value.isAuthenticated && !_uiState.value.isOffline) {
                        refreshCurrentScreen(silent = true)
                    }
                }
            }
        }
    }

    // ========================================================================
    // RBAC & Navigation
    // ========================================================================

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
                lastBannerMessageEn = null,
                lastBannerMessageAr = null,
                isBannerError = false,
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
                lastBannerMessageEn = null,
                lastBannerMessageAr = null,
                isBannerError = false,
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
                lastBannerMessageEn = null,
                lastBannerMessageAr = null,
                isBannerError = false,
            )
        }
        return true
    }

    fun clearPermissionDenied() {
        _uiState.update { it.copy(permissionDeniedRoute = null) }
    }

    fun setRoleManageTab(tabIndex: Int) {
        _uiState.update { it.copy(roleManageTab = tabIndex.coerceAtLeast(0)) }
    }

    fun openRoleManageTab(tabIndex: Int): Boolean {
        _uiState.update { it.copy(roleManageTab = tabIndex.coerceAtLeast(0)) }
        return selectBottomTab(SguRoute.RoleManage)
    }

    // ========================================================================
    // Locale
    // ========================================================================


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

    internal fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(
                lastBannerMessageEn = en,
                lastBannerMessageAr = ar,
                isBannerError = isError
            )
        }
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
     * slice (notifications, announcements, courses, grades, timetable, events)
     * instead of firing every endpoint, while Home/Role dashboards run a full
     * role-scoped refresh.
     */
    internal fun routeDomainKey(route: SguRoute): String? = when (route) {
        SguRoute.NotificationsCenter -> "notifications"
        SguRoute.AnnouncementsFeed -> "announcements"
        SguRoute.CoursesList,
        is SguRoute.CourseDetail -> "courses"
        SguRoute.GradesOverview,
        is SguRoute.CourseGradesDetail -> "grades"
        SguRoute.Timetable -> "timetable"
        SguRoute.EventsList,
        is SguRoute.EventDetail -> "events"
        SguRoute.AdminDashboard -> "admin_home"
        SguRoute.AdminUsers,
        SguRoute.AdminCourses,
        SguRoute.AdminEnrollments -> "role_manage"
        SguRoute.InstructorHome -> "instructor_home"
        SguRoute.InstructorCourses,
        SguRoute.InstructorGrades -> "role_manage"
        SguRoute.RoleManage -> "role_manage"
        else -> null
    }

    internal fun isRouteDataEmpty(
        route: SguRoute,
        data: SguDataSnapshot,
        role: UserRole = _uiState.value.currentUser.role,
    ): Boolean = when (route) {
        SguRoute.NotificationsCenter -> data.notifications.isEmpty()
        SguRoute.AnnouncementsFeed -> data.announcements.isEmpty()
        SguRoute.CoursesList,
        is SguRoute.CourseDetail -> data.courses.isEmpty()
        SguRoute.GradesOverview,
        is SguRoute.CourseGradesDetail -> data.grades.isEmpty()
        SguRoute.Timetable -> data.timetable.isEmpty()
        SguRoute.EventsList,
        is SguRoute.EventDetail -> data.events.isEmpty()
        SguRoute.AdminDashboard -> data.analyticsSummary == null && data.faculties.isEmpty()
        SguRoute.AdminUsers -> data.users.isEmpty()
        SguRoute.AdminCourses -> data.courses.isEmpty()
        SguRoute.AdminEnrollments -> data.enrollmentRecords.isEmpty()
        SguRoute.InstructorHome -> data.courses.isEmpty() && data.studentGradeRows.isEmpty()
        SguRoute.InstructorCourses -> data.courses.isEmpty()
        SguRoute.InstructorGrades -> data.courses.isEmpty() && data.studentGradeRows.isEmpty()
        SguRoute.RoleManage -> when (role) {
            UserRole.ADMIN -> data.users.isEmpty() && data.faculties.isEmpty() && data.announcements.isEmpty()
            UserRole.TEACHING_ASSISTANT -> data.courses.isEmpty() && data.studentGradeRows.isEmpty()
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
            notifications = if (failed("/notifications")) incoming.notifications.ifEmpty { existing.notifications } else incoming.notifications,
            timetable = if (failed("/class-sessions")) incoming.timetable.ifEmpty { existing.timetable } else incoming.timetable,
            faculties = if (failed("/faculties")) incoming.faculties.ifEmpty { existing.faculties } else incoming.faculties,
            departments = if (failed("/departments")) incoming.departments.ifEmpty { existing.departments } else incoming.departments,
            courseMaterials = if (failed("/courses")) incoming.courseMaterials.ifEmpty { existing.courseMaterials } else incoming.courseMaterials,
            studentGradeRows = if (failed("/grades")) incoming.studentGradeRows.ifEmpty { existing.studentGradeRows } else incoming.studentGradeRows,
            analyticsSummary = incoming.analyticsSummary ?: if (failed("/analytics")) existing.analyticsSummary else null,
        )
    }
}

fun SguAppState.registerPushToken(
    pushToken: String,
    deviceUuid: String = sessionDeviceId,
    deviceName: String = "SGU Android",
) {
    if (deviceUuid.isNotBlank()) sessionDeviceId = deviceUuid
    val service = syncService ?: return
    if (!_uiState.value.isAuthenticated || pushToken.isBlank()) return
    val resolvedUuid = deviceUuid.ifBlank { sessionDeviceId }
    viewModelScope.launch {
        var res = runCatching {
            service.registerPushDevice(deviceUuid = resolvedUuid, deviceName = deviceName, pushToken = pushToken)
        }.getOrNull()
        if (res !is com.sgu.app.core.network.ApiResult.Success) {
            kotlinx.coroutines.delay(2000L)
            res = runCatching {
                service.registerPushDevice(deviceUuid = resolvedUuid, deviceName = deviceName, pushToken = pushToken)
            }.getOrNull()
        }
        when (res) {
            is com.sgu.app.core.network.ApiResult.Success ->
                android.util.Log.d("SGU_FCM", "Registered FCM device on /devices: ${res.data.public_id ?: res.data.id}")
            is com.sgu.app.core.network.ApiResult.HttpError ->
                android.util.Log.w("SGU_FCM", "POST /devices failed (${res.statusCode}): ${res.message}")
            is com.sgu.app.core.network.ApiResult.NetworkError ->
                android.util.Log.w("SGU_FCM", "POST /devices network error: ${res.message}")
            null -> Unit
        }
    }
}
