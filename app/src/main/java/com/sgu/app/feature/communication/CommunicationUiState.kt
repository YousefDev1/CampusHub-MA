package com.sgu.app.feature.communication

import androidx.compose.runtime.Immutable

@Immutable
data class CommunicationUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val notificationsPage: Int = 1,
    val notificationsHasMore: Boolean = true,
    val isLoadingMoreNotifications: Boolean = false,
    val announcementsPage: Int = 1,
    val announcementsHasMore: Boolean = true,
    val isLoadingMoreAnnouncements: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
