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
 * Focused feature ViewModel (PersonalDossierViewModel) sharing ProfileUiState and UserSessionStore.
 *
 * Shares [UserSessionStore] and [CampusSnapshotStore] as the single source of truth with
 * [com.sgu.app.state.CampusAppState], eliminating split-brain state across screens.
 */
@HiltViewModel
class PersonalDossierViewModel @Inject constructor(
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


    fun loadPersonalDetails(onResult: (ApiResult<StudentPersonalDetailsDto?>) -> Unit = {}) {
        if (!inFlightActionKeys.add("load_personal_details")) {
            onResult(ApiResult.NetworkError(IllegalStateException("Load already in progress")))
            return
        }
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoadingPersonalDetails = true, personalDetailsErrorEn = null, personalDetailsErrorAr = null)
            }
            try {
                val res = syncService.getPersonalDetails()
                if (userSessionStore.currentGeneration() != opGeneration) {
                    onResult(ApiResult.NetworkError(IllegalStateException("Session changed")))
                    return@launch
                }
                if (res is ApiResult.Success) {
                    _uiState.update { it.copy(personalDetails = res.data, isLoadingPersonalDetails = false) }
                } else {
                    val (en, ar) = formatErrorMessage(res, "Failed to load personal details.", "تعذر تحميل البيانات الشخصية.")
                    _uiState.update {
                        it.copy(isLoadingPersonalDetails = false, personalDetailsErrorEn = en, personalDetailsErrorAr = ar)
                    }
                }
                onResult(res)
            } finally {
                inFlightActionKeys.remove("load_personal_details")
                _uiState.update { it.copy(isLoadingPersonalDetails = false) }
            }
        }
    }

    fun savePersonalDetails(
        request: UpsertStudentPersonalDetailsRequest,
        onResult: (ApiResult<StudentPersonalDetailsDto?>) -> Unit = {},
    ) {
        if (isOffline()) {
            val err = ApiResult.NetworkError(IllegalStateException("Offline"))
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "لا يوجد اتصال بالإنترنت. يرجى إعادة المحاولة.",
                    isBannerError = true,
                )
            }
            onResult(err)
            return
        }
        if (!inFlightActionKeys.add("save_personal_details")) {
            onResult(ApiResult.NetworkError(IllegalStateException("Save already in progress")))
            return
        }
        val opGeneration = userSessionStore.currentGeneration()
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingPersonalDetails = true) }
            try {
                val res = syncService.upsertPersonalDetails(request)
                if (userSessionStore.currentGeneration() != opGeneration) {
                    onResult(ApiResult.NetworkError(IllegalStateException("Session changed")))
                    return@launch
                }
                if (res is ApiResult.Success) {
                    _uiState.update { it.copy(personalDetails = res.data, isSavingPersonalDetails = false) }
                } else {
                    _uiState.update { it.copy(isSavingPersonalDetails = false) }
                }
                onResult(res)
            } finally {
                inFlightActionKeys.remove("save_personal_details")
                _uiState.update { it.copy(isSavingPersonalDetails = false) }
            }
        }
    }
}
