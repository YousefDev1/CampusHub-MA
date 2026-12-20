package com.sgu.app.features.notifications

import androidx.compose.runtime.Immutable
import com.sgu.app.core.common.SguFeatureUiState

@Immutable
data class NotificationsUiState(
    override val isMutating: Boolean = false,
    override val isOffline: Boolean = false,
    val notificationsPage: Int = 1,
    val notificationsHasMore: Boolean = true,
    val isLoadingMoreNotifications: Boolean = false,
    override val bannerMessageEn: String? = null,
    override val bannerMessageAr: String? = null,
    override val isBannerError: Boolean = false,
) : SguFeatureUiState<NotificationsUiState> {
    override fun reset(isOffline: Boolean) = NotificationsUiState(isOffline = isOffline)
    override fun withOffline(isOffline: Boolean) = copy(isOffline = isOffline)
    override fun withBanner(en: String?, ar: String?, isError: Boolean) =
        copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
    override fun withMutating(isMutating: Boolean) = copy(isMutating = isMutating)
}
