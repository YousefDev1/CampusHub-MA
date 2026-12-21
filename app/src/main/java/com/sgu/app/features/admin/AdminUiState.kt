package com.sgu.app.features.admin

import androidx.compose.runtime.Immutable

@Immutable
data class AdminUiState(
    val isMutating: Boolean = false,
    val usersPage: Int = 1,
    val usersHasMore: Boolean = true,
    val isLoadingMoreUsers: Boolean = false,
    val enrollmentsPage: Int = 1,
    val enrollmentsHasMore: Boolean = true,
    val isLoadingMoreEnrollments: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
