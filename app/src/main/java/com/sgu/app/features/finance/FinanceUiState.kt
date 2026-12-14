package com.sgu.app.features.finance

import androidx.compose.runtime.Immutable
import com.sgu.app.core.model.PaymentIntentSummary

@Immutable
data class FinanceUiState(
    val isLoadingFinance: Boolean = false,
    val isMutating: Boolean = false,
    val lastPaymentIntent: PaymentIntentSummary? = null,
    val pendingIdempotencyKey: String? = null,
    val pendingIntentFingerprint: String? = null,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
