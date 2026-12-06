package com.sgu.app.features.chat

import androidx.compose.runtime.Immutable

@Immutable
data class ChatUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
    val loadingConversationIds: Set<String> = emptySet(),
)
