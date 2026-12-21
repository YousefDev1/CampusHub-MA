package com.sgu.app.features.auth

import androidx.lifecycle.*
import com.sgu.app.core.data.*
import com.sgu.app.core.network.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Focused authentication ViewModel for SGU.
 * Coordinates credential login and registration while keeping [UserSessionStore] and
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
                    is SessionLifecycleSignal.RequestLogout -> {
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

    fun clearAuthError() {
        _uiState.update { it.copy(authError = null) }
    }

    fun loadPublicCatalogIfNeeded() {
        val service = syncService ?: return
        if (snapshotStore.current().faculties.isNotEmpty()) return
        viewModelScope.launch {
            val res = service.fetchPublicOrganizationCatalog()
            if (res is ApiResult.Success) {
                val (facs, deps) = res.data
                snapshotStore.update { data ->
                    data.copy(
                        faculties = facs.ifEmpty { data.faculties },
                        departments = deps.ifEmpty { data.departments },
                    )
                }
            }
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
                            when (val restored = service.restoreSession()) {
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

        userSessionStore.persistCachedUser(appPreferences, userWithAvatar, expectedGeneration = opGeneration)
        snapshotStore.update { hydration.snapshot }
        userSessionStore.update {
            it.copy(
                isAuthenticated = true,
                currentUser = userWithAvatar,
                isOffline = false,
            )
        }
        userSessionStore.emitSignal(
            SessionLifecycleSignal.RefreshFullSnapshot(
                user = userWithAvatar,
                snapshot = hydration.snapshot,
                syncWarnings = hydration.syncWarnings,
                navigateToHome = true,
                authGeneration = opGeneration,
            )
        )
        _uiState.update {
            it.copy(
                isLoading = false,
                isOffline = false,
                authError = null,
            )
        }
    }
}
