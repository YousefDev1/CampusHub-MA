package com.sgu.app.features.library

import androidx.compose.runtime.Immutable

@Immutable
data class LibraryUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
