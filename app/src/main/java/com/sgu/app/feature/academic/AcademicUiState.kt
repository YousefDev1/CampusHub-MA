package com.sgu.app.feature.academic

import androidx.compose.runtime.Immutable

@Immutable
data class AcademicUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
