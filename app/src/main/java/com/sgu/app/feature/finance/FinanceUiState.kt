package com.sgu.app.feature.finance

import androidx.compose.runtime.Immutable
import com.sgu.app.network.PaymentIntentDto

@Immutable
data class FinanceUiState(
    val isMutating: Boolean = false,
    val lastPaymentIntent: PaymentIntentDto? = null,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
