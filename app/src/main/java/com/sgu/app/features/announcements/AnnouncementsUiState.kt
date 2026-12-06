package com.sgu.app.features.announcements

import androidx.compose.runtime.Immutable

@Immutable
data class AnnouncementsUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val announcementsPage: Int = 1,
    val announcementsHasMore: Boolean = true,
    val isLoadingMoreAnnouncements: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
