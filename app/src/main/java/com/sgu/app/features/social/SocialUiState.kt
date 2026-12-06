package com.sgu.app.features.social

import androidx.compose.runtime.Immutable

@Immutable
data class SocialUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
