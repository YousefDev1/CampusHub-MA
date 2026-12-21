package com.sgu.app.features.announcements

import androidx.compose.runtime.Immutable
import com.sgu.app.core.common.SguFeatureUiState

@Immutable
data class AnnouncementsUiState(
    override val isMutating: Boolean = false,
    override val isOffline: Boolean = false,
    val announcementsPage: Int = 1,
    val announcementsHasMore: Boolean = true,
    val isLoadingMoreAnnouncements: Boolean = false,
    val selectedCourseId: String? = null,
    override val bannerMessageEn: String? = null,
    override val bannerMessageAr: String? = null,
    override val isBannerError: Boolean = false,
) : SguFeatureUiState<AnnouncementsUiState> {
    override fun reset(isOffline: Boolean) = AnnouncementsUiState(isOffline = isOffline)
    override fun withOffline(isOffline: Boolean) = copy(isOffline = isOffline)
    override fun withBanner(en: String?, ar: String?, isError: Boolean) =
        copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
    override fun withMutating(isMutating: Boolean) = copy(isMutating = isMutating)
}
