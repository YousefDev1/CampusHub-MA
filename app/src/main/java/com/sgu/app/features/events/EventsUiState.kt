package com.sgu.app.features.events

import androidx.compose.runtime.Immutable

@Immutable
data class EventsUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
