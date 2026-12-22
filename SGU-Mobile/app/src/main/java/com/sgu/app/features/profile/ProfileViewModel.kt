package com.sgu.app.features.profile

import androidx.compose.runtime.Immutable
import androidx.lifecycle.*
import com.sgu.app.core.data.*
import com.sgu.app.core.model.User
import com.sgu.app.core.network.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/** Immutable UI state for the Profile feature. */
@Immutable
data class ProfileUiState(
    val user: User = User.empty(),
    val isSavingProfile: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)

/** Focused feature ViewModel sharing ProfileUiState and UserSessionStore. */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService,
    private val snapshotStore: SguSnapshotStore,
    private val appPreferences: AppPreferencesStorage,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val inFlightActionKeys = ConcurrentHashMap.newKeySet<String>()

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            user = userSessionStore.state.value.currentUser,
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
                            isOffline = session.isOffline,
                        )
                    } else {
                        current.copy(
                            user = session.currentUser,
                            isOffline = session.isOffline,
                        )
                    }
                }
            }
        }
    }

    private fun isOffline(): Boolean =
        userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    /** Clears the current profile feedback banner (used by auto-dismiss timer). */
    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun persistCachedUser(user: User?, expectedGeneration: Long? = null) {
        userSessionStore.persistCachedUser(appPreferences, user, expectedGeneration)
    }

    private fun formatErrorMessage(res: ApiResult<*>, fallbackEn: String, fallbackAr: String): Pair<String, String> =
        when (res) {
            is ApiResult.HttpError -> ApiResult.sanitizeUserMessage(res.message, fallback = fallbackEn) to fallbackAr
            is ApiResult.NetworkError -> "Network error. Please check your connection." to "Network error. Please check your connection."
            is ApiResult.Success -> fallbackEn to fallbackAr
        }

    /** Updates name, phone, and bio via PUT /users/me and syncs local session cache. */
    fun updateProfile(
        nameEn: String,
        nameAr: String,
        phone: String,
        bioEn: String,
        bioAr: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (isOffline()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }
        if (!inFlightActionKeys.add("update_profile")) {
            onComplete(false)
            return
        }

        val current = _uiState.value.user
        val opGeneration = userSessionStore.currentGeneration()
        val cleanName = nameEn.trim().ifBlank { current.nameEn }
        val cleanNameAr = nameAr.trim().ifBlank { cleanName }
        // Empty string (not null) so the server actually clears a removed bio.
        val cleanBioEn = bioEn.trim().ifBlank { bioAr.trim() }
        val cleanBioAr = bioAr.trim()

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingProfile = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                when (
                    val res = syncService.updateProfile(
                        name = cleanName,
                        nameAr = cleanNameAr,
                        phone = phone.trim(),
                        bio = cleanBioEn,
                        bioAr = cleanBioAr,
                        timezone = current.timezone.takeIf { it.isNotBlank() },
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val serverUser = res.data.copy(
                            bioAr = cleanBioAr,
                            gpa = res.data.gpa ?: current.gpa,
                            facultyId = res.data.facultyId.ifBlank { current.facultyId },
                            departmentId = res.data.departmentId.ifBlank { current.departmentId },
                            employeeNumericId = res.data.employeeNumericId.ifBlank { current.employeeNumericId },
                            facultyEn = res.data.facultyEn.ifBlank { current.facultyEn },
                            facultyAr = res.data.facultyAr.ifBlank { current.facultyAr },
                            departmentEn = res.data.departmentEn.ifBlank { current.departmentEn },
                            departmentAr = res.data.departmentAr.ifBlank { current.departmentAr },
                            universityId = res.data.universityId.ifBlank { current.universityId },
                            completedCredits = if (res.data.completedCredits > 0) res.data.completedCredits else current.completedCredits,
                            totalRequiredCredits = if (res.data.totalRequiredCredits > 0) res.data.totalRequiredCredits else current.totalRequiredCredits,
                            avatarLocalPath = current.avatarLocalPath,
                            avatarUrl = res.data.avatarUrl ?: current.avatarUrl,
                            preferredLocale = current.preferredLocale,
                            institutionNumericId = current.institutionNumericId,
                            studentNumericId = current.studentNumericId.ifBlank { res.data.studentNumericId },
                        )
                        persistCachedUser(serverUser, expectedGeneration = opGeneration)
                        snapshotStore.update { data ->
                            data.copy(users = data.users.map { if (it.id == serverUser.id) serverUser else it })
                        }
                        userSessionStore.update { it.copy(currentUser = serverUser) }
                        _uiState.update {
                            it.copy(
                                user = serverUser,
                                isSavingProfile = false,
                                bannerMessageEn = "Profile saved on server.",
                                bannerMessageAr = "",
                                isBannerError = false,
                            )
                        }
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(res, "Failed to update profile.", "Failed to update profile.")
                            _uiState.update {
                                it.copy(
                                    isSavingProfile = false,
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
                inFlightActionKeys.remove("update_profile")
                _uiState.update { it.copy(isSavingProfile = false) }
            }
        }
    }

    /** Uploads a compressed avatar image to /media and links it to the user profile. */
    fun updateProfileAvatar(
        localPath: String,
        bytes: ByteArray?,
        filename: String = "avatar.jpg",
        mimeType: String = "image/jpeg",
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (bytes == null || bytes.isEmpty()) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "Could not read selected image file.",
                    bannerMessageAr = "",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }
        if (isOffline()) {
            runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
            _uiState.update {
                it.copy(
                    bannerMessageEn = "No internet connection. Please reconnect and try again.",
                    bannerMessageAr = "",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }
        if (!inFlightActionKeys.add("update_avatar")) {
            runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
            onComplete(false)
            return
        }

        val current = _uiState.value.user
        val opGeneration = userSessionStore.currentGeneration()

        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingAvatar = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                val uploadRes = syncService.uploadMediaToR2(filename, mimeType, bytes, category = "avatars")
                val confirmed = when (uploadRes) {
                    is ApiResult.Success -> uploadRes.data
                    else -> {
                        runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(uploadRes, "Failed to upload profile photo.", "Failed to upload profile photo.")
                            _uiState.update {
                                it.copy(
                                    isUploadingAvatar = false,
                                    bannerMessageEn = en,
                                    bannerMessageAr = ar,
                                    isBannerError = true,
                                )
                            }
                        }
                        onComplete(false)
                        return@launch
                    }
                }

                if (userSessionStore.currentGeneration() != opGeneration) {
                    runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                    onComplete(false)
                    return@launch
                }

                val mediaId = confirmed.effectiveMediaId.takeIf { it.isNotBlank() }
                val resolvedUrl = mediaId?.let { id ->
                    (syncService.getMediaDownloadUrl(id) as? ApiResult.Success)?.data
                }

                when (
                    val profileRes = syncService.updateProfile(
                        name = current.nameEn.takeIf { it.isNotBlank() },
                        nameAr = current.nameAr.takeIf { it.isNotBlank() },
                        phone = current.phone.takeIf { it.isNotBlank() },
                        bio = current.bioEn.takeIf { it.isNotBlank() },
                        bioAr = current.bioAr.takeIf { it.isNotBlank() },
                        avatarMediaId = mediaId,
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                            onComplete(false)
                            return@launch
                        }
                        val oldAvatarPath = current.avatarLocalPath
                        if (!oldAvatarPath.isNullOrBlank() && oldAvatarPath != localPath) {
                            runCatching { File(oldAvatarPath).delete() }
                        }
                        val serverUser = profileRes.data
                        val updatedUser = serverUser.copy(
                            avatarLocalPath = localPath.ifBlank { serverUser.avatarLocalPath ?: current.avatarLocalPath },
                            avatarUrl = resolvedUrl ?: serverUser.avatarUrl ?: current.avatarUrl,
                            gpa = serverUser.gpa ?: current.gpa,
                            completedCredits = if (serverUser.completedCredits > 0) serverUser.completedCredits else current.completedCredits,
                            totalRequiredCredits = if (serverUser.totalRequiredCredits > 0) serverUser.totalRequiredCredits else current.totalRequiredCredits,
                            preferredLocale = current.preferredLocale,
                            institutionNumericId = current.institutionNumericId,
                            studentNumericId = current.studentNumericId,
                            facultyId = serverUser.facultyId.ifBlank { current.facultyId },
                            departmentId = serverUser.departmentId.ifBlank { current.departmentId },
                            employeeNumericId = serverUser.employeeNumericId.ifBlank { current.employeeNumericId },
                            facultyEn = serverUser.facultyEn.ifBlank { current.facultyEn },
                            facultyAr = serverUser.facultyAr.ifBlank { current.facultyAr },
                            departmentEn = serverUser.departmentEn.ifBlank { current.departmentEn },
                            departmentAr = serverUser.departmentAr.ifBlank { current.departmentAr },
                        )
                        persistCachedUser(updatedUser, expectedGeneration = opGeneration)
                        snapshotStore.update { data ->
                            data.copy(users = data.users.map { if (it.id == updatedUser.id) updatedUser else it })
                        }
                        userSessionStore.update { it.copy(currentUser = updatedUser) }
                        _uiState.update {
                            it.copy(
                                user = updatedUser,
                                isUploadingAvatar = false,
                                bannerMessageEn = "Profile photo updated.",
                                bannerMessageAr = "",
                                isBannerError = false,
                            )
                        }
                        onComplete(true)
                    }
                    else -> {
                        runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val (en, ar) = formatErrorMessage(profileRes, "Failed to save profile photo.", "Failed to save profile photo.")
                            _uiState.update {
                                it.copy(
                                    isUploadingAvatar = false,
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
                inFlightActionKeys.remove("update_avatar")
                _uiState.update { it.copy(isUploadingAvatar = false) }
            }
        }
    }
}
