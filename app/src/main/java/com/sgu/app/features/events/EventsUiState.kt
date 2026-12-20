package com.sgu.app.features.events

import androidx.compose.runtime.Immutable
import com.sgu.app.core.common.SguFeatureUiState

@Immutable
data class EventsUiState(
    override val isMutating: Boolean = false,
    override val isOffline: Boolean = false,
    override val bannerMessageEn: String? = null,
    override val bannerMessageAr: String? = null,
    override val isBannerError: Boolean = false,
) : SguFeatureUiState<EventsUiState> {
    override fun reset(isOffline: Boolean) = EventsUiState(isOffline = isOffline)
    override fun withOffline(isOffline: Boolean) = copy(isOffline = isOffline)
    override fun withBanner(en: String?, ar: String?, isError: Boolean) =
        copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
    override fun withMutating(isMutating: Boolean) = copy(isMutating = isMutating)
}
