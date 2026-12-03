package com.sgu.app.feature.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.common.GuardedMutationExecutor
import com.sgu.app.network.ApiResult
import com.sgu.app.network.PaymentIntentDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Authoritative feature ViewModel for Finance mutations (payment intents and refund requests).
 * Shares [UserSessionStore] for session generation ownership and offline status.
 */
@HiltViewModel
class FinanceViewModel @Inject constructor(
    private val syncService: RemoteCampusSyncService,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()

    private val _uiState = MutableStateFlow(
        FinanceUiState(isOffline = userSessionStore.state.value.isOffline)
    )
    val uiState: StateFlow<FinanceUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        FinanceUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun isOffline(): Boolean =
        userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun setOfflineBanner() {
        _uiState.update {
            it.copy(
                bannerMessageEn = "No internet connection. Check your network and try again.",
                bannerMessageAr = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                isBannerError = true,
            )
        }
    }

    fun createPaymentIntent(
        assessmentId: String,
        amount: Double,
        currency: String = "EGP",
        onResult: (PaymentIntentDto?) -> Unit = {},
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "pay_intent_$assessmentId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {
                setOfflineBanner()
                onResult(null)
            },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                when (
                    val res = syncService.createPaymentIntent(
                        assessmentId = assessmentId,
                        provider = "stripe",
                        amount = amount.takeIf { it > 0.0 },
                        currency = currency.trim().takeIf { it.isNotBlank() },
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            _uiState.update {
                                it.copy(
                                    isMutating = false,
                                    lastPaymentIntent = res.data,
                                    bannerMessageEn = "Payment intent created.",
                                    bannerMessageAr = "تم إنشاء طلب الدفع.",
                                    isBannerError = false,
                                )
                            }
                            onResult(res.data)
                        } else {
                            onResult(null)
                        }
                    }
                    is ApiResult.HttpError -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            _uiState.update {
                                it.copy(
                                    isMutating = false,
                                    bannerMessageEn = ApiResult.sanitizeUserMessage(res.message, "Payment intent failed (${res.statusCode})."),
                                    bannerMessageAr = ApiResult.sanitizeUserMessage(res.message, "تعذر إنشاء طلب الدفع (${res.statusCode})."),
                                    isBannerError = true,
                                )
                            }
                        }
                        onResult(null)
                    }
                    is ApiResult.NetworkError -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            _uiState.update {
                                it.copy(
                                    isMutating = false,
                                    bannerMessageEn = "Network error. Please check your connection.",
                                    bannerMessageAr = "خطأ في الشبكة. يرجى التحقق من الاتصال.",
                                    isBannerError = true,
                                )
                            }
                        }
                        onResult(null)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun requestRefund(
        transactionId: String,
        amount: Double? = null,
        reason: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "refund_$transactionId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {
                setOfflineBanner()
                onComplete(false)
            },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true, bannerMessageEn = null, bannerMessageAr = null) }
            try {
                when (val res = syncService.requestRefund(transactionId, amount, reason.trim())) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            _uiState.update {
                                it.copy(
                                    isMutating = false,
                                    bannerMessageEn = "Refund request submitted.",
                                    bannerMessageAr = "تم إرسال طلب الاسترداد.",
                                    isBannerError = false,
                                )
                            }
                            onComplete(true)
                        } else {
                            onComplete(false)
                        }
                    }
                    is ApiResult.HttpError -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            _uiState.update {
                                it.copy(
                                    isMutating = false,
                                    bannerMessageEn = ApiResult.sanitizeUserMessage(res.message, "Refund request failed (${res.statusCode})."),
                                    bannerMessageAr = ApiResult.sanitizeUserMessage(res.message, "تعذر إرسال طلب الاسترداد (${res.statusCode})."),
                                    isBannerError = true,
                                )
                            }
                        }
                        onComplete(false)
                    }
                    is ApiResult.NetworkError -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            _uiState.update {
                                it.copy(
                                    isMutating = false,
                                    bannerMessageEn = "Network error. Please check your connection.",
                                    bannerMessageAr = "خطأ في الشبكة. يرجى التحقق من الاتصال.",
                                    isBannerError = true,
                                )
                            }
                        }
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }
}
