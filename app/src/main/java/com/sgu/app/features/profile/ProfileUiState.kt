package com.sgu.app.features.profile

import androidx.compose.runtime.Immutable
import com.sgu.app.core.model.User

/**
 * Immutable UI state for the Profile feature.
 * Never holds passwords, access tokens, or refresh tokens.
 */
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
