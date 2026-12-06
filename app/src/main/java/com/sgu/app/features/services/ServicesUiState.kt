package com.sgu.app.features.services

import androidx.compose.runtime.Immutable

@Immutable
data class ServicesUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
