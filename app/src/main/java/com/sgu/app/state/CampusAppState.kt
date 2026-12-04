package com.sgu.app.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.SessionLifecycleSignal
import com.sgu.app.data.SnapshotDiskCacheCodec
import com.sgu.app.data.UserSessionStore
import com.sgu.app.di.SessionExpiryNotifier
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

internal const val NOTIFICATIONS_PAGE_SIZE = 50

/**
 * Single source of truth reactive state holder (ViewModel) for SGU.
 * Pure-JVM friendly (no Android Context required) so unit tests run directly on JUnit.
 */
@HiltViewModel
class CampusAppState @JvmOverloads constructor(
    internal val repository: CampusRepository = CampusRepository(),
    internal val syncService: RemoteCampusSyncService? = null,
    internal val appPreferences: AppPreferencesStorage = InMemoryAppPreferences(),
    initialDeviceId: String? = null,
    internal val userSessionStore: UserSessionStore = UserSessionStore(initialDeviceId),
) : ViewModel() {

    @Inject
    constructor(
        repository: CampusRepository,
        syncService: RemoteCampusSyncService,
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
    private val pusherChatClient = PusherChatClient(
        isNetworkAvailable = { !isCurrentlyOffline() }
    )

    @PublishedApi
    internal val snapshotLock = Any()

    @PublishedApi
    internal val authSessionGeneration: AtomicLong
        get() = userSessionStore.authSessionGeneration

    @Volatile
    private var isHardwareOffline: Boolean = false

    @PublishedApi
    internal val inFlightActionKeys = ConcurrentHashMap.newKeySet<String>()

    @PublishedApi
    internal val activeMutationCount = AtomicInteger(0)

    @PublishedApi
    internal val activeSyncCount = AtomicInteger(0)

    @Volatile
    private var pendingLogoutJob: Job? = null

    internal var sessionDeviceId: String
        get() = userSessionStore.sessionDeviceId
        private set(value) { userSessionStore.sessionDeviceId = value }

    private fun loadCachedUser(): User? = userSessionStore.loadCachedUser(appPreferences)

    internal fun persistCachedUser(user: User?, expectedGeneration: Long? = null) =
        userSessionStore.persistCachedUser(appPreferences, user, expectedGeneration)

    private val snapshotPersistLock: Any
        get() = userSessionStore.persistLock

    @Volatile
    private var pendingSnapshotPersistJob: Job? = null

    internal fun persistCachedSnapshot(
        snapshot: CampusDataSnapshot?,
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
            val encoded = SnapshotDiskCacheCodec.encode(snapshot) ?: return@launch
            synchronized(snapshotPersistLock) {
                if (authSessionGeneration.get() == opGeneration) {
                    appPreferences.setCachedSnapshotJson(encoded)
                }
            }
        }
    }

    private val sessionLoadedRouteKeys = mutableSetOf<String>()
    private val initialHasToken = syncService?.hasSavedSession() == true
    private val initialCachedUser = if (initialHasToken) loadCachedUser() else null
    private val initialCachedSnapshot = if (initialCachedUser != null) {
        val rawSnapshot = appPreferences.getCachedSnapshotJson()
        if (rawSnapshot.isNullOrBlank()) {
            null
        } else {
            SnapshotDiskCacheCodec.decode(rawSnapshot)?.also { snap ->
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
        CampusUiState(
            isAuthenticated = initialCachedUser != null,
            hasCompletedOnboarding = initialCachedUser != null || appPreferences.getHasCompletedOnboarding(),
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
                _uiState.update { s -> if (s.data === snap) s else s.copy(data = snap) }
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
                                privacySettings = signal.privacySettings,
                                notificationPreferences = signal.notificationPreferences,
                                pendingTwoFactorSetup = null,
                                isOffline = false,
                            )
                        }
                        val merged = updateDataSnapshot(
                            updateUi = { ui, snap ->
                                ui.copy(
                                    isAuthenticated = true,
                                    currentUser = nextUser,
                                    data = snap,
                                    privacySettings = signal.privacySettings,
                                    notificationPreferences = signal.notificationPreferences,
                                    syncWarnings = signal.syncWarnings,
                                    isOffline = false,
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

    fun setSimulationMode(mode: UiSimulationMode) {
        _uiState.update { it.copy(simulationMode = mode) }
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
     * Guarded backend action launcher: enforces pre-flight offline check, prevents rapid double-tap
     * duplicate execution via [actionKey], optionally tracks [CampusUiState.isLoading], and passes
     * the captured [authSessionGeneration] so stale responses after logout never mutate state.
     */
    internal inline fun launchGuardedAction(
        actionKey: String,
        showLoading: Boolean = true,
        crossinline onRejected: () -> Unit = {},
        crossinline block: suspend (RemoteCampusSyncService, Long) -> Unit,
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
        crossinline reduce: (CampusDataSnapshot, T) -> CampusDataSnapshot,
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
        CampusRoute.Timetable,
        CampusRoute.ExamsSchedule -> "timetable"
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
        CampusRoute.Timetable,
        CampusRoute.ExamsSchedule -> data.timetable.isEmpty() && data.exams.isEmpty()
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
    fun onSessionExpired() {
        val current = _uiState.value
        if (!current.isAuthenticated &&
            (current.currentRoute == CampusRoute.Welcome || current.currentRoute == CampusRoute.Login)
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
        appPreferences.setHasCompletedOnboarding(true)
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

    fun requestPasswordReset(email: String, onSuccess: () -> Unit = {}) {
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
                            currentRoute = CampusRoute.OtpVerification,
                            backStack = it.backStack + CampusRoute.OtpVerification,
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

    fun verifyOtp(code: String, onSuccess: () -> Unit = {}) {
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
                            currentRoute = CampusRoute.ResetPassword,
                            backStack = it.backStack + CampusRoute.ResetPassword,
                            isBannerError = false
                        )
                    }
                    onSuccess()
                }
                else -> if (opGeneration == authSessionGeneration.get()) handleBackendFailure(res)
            }
        }
    }

    fun resetPassword(newPassword: String, onSuccess: () -> Unit = {}) {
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
                            currentRoute = CampusRoute.Login,
                            backStack = listOf(CampusRoute.Welcome, CampusRoute.Login),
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

    fun logout(allDevices: Boolean = false) {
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

    override fun onCleared() {
        super.onCleared()
        pusherChatClient.close()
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
        if (isCurrentlyOffline()) {
            setBanner(
                en = "No internet connection. Check your network and try again.",
                ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                isError = true,
            )
            _uiState.update { it.copy(isOffline = true) }
            onResult(ApiResult.NetworkError(java.io.IOException("No internet connection.")))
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


    // Compatibility bridges for legacy integration tests (UI callers migrated to ProfileViewModel)
    // Domain Action Delegates (SRP coordinators in state/*Actions.kt)
    internal fun clearLocalSessionForTwoFactorChallenge(challengeToken: String) {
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
            .replace(ISO_FRACTION_REGEX, "")
            .replace(' ', 'T')
            .let { s ->
                when {
                    s.endsWith("Z", ignoreCase = true) -> s.dropLast(1) + "+0000"
                    ISO_TZ_OFFSET_REGEX.matches(s) -> s.dropLast(3) + s.takeLast(2)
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
                    val service = syncService
                    val user = _uiState.value.currentUser
                    val usersById = _uiState.value.data.users.associateBy { it.id }
                    val res = service?.getConversationMessages(mapped.conversationId, user, usersById)
                    if (res is ApiResult.Success) {
                        updateDataSnapshot { d ->
                            d.copy(chatMessages = d.chatMessages.filterNot { it.conversationId == mapped.conversationId } + res.data)
                        }
                    }
                }
            }
        }
    }

    fun unsubscribeConversationRealtime(conversationId: String? = null) {
        if (!conversationId.isNullOrBlank()) {
            pusherChatClient.unsubscribe(conversationId)
        } else {
            pusherChatClient.disconnect()
        }
    }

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
                is ApiResult.Success -> {
                    val mappedCurrent = BackendMapper.mapDeviceToSession(res.data, resolvedUuid)
                    updateDataSnapshot(
                        updateUi = { ui, merged -> ui.copy(data = merged) }
                    ) { data ->
                        val updated = BackendMapper.upsertById(
                            existing = data.activeSessions,
                            incoming = listOf(mappedCurrent),
                            prependNew = true,
                        ) { it.id }.sortedWith(compareByDescending<ActiveSession> { it.isCurrent })
                        data.copy(activeSessions = updated)
                    }
                    android.util.Log.d("SGU_FCM", "Registered FCM device on /devices: ${res.data.public_id ?: res.data.id}")
                }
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
        if (isCurrentlyOffline()) {
            setBanner(
                en = "No internet connection. Check your network and try again.",
                ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                isError = true,
            )
            _uiState.update { it.copy(isOffline = true) }
            return
        }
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

    private companion object {
        val ISO_FRACTION_REGEX = Regex("\\.\\d+")
        val ISO_TZ_OFFSET_REGEX = Regex(".*[+-]\\d{2}:\\d{2}$")
    }
}