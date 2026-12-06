package com.sgu.app.features.notifications

import androidx.compose.runtime.Immutable

@Immutable
data class NotificationsUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val notificationsPage: Int = 1,
    val notificationsHasMore: Boolean = true,
    val isLoadingMoreNotifications: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
