package com.sgu.app.features.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.common.SguPermissionHelper
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.createPaymentIntent
import com.sgu.app.core.data.fetchFinanceBundleOnly
import com.sgu.app.core.data.requestRefund
import com.sgu.app.core.network.ApiResult
import com.sgu.app.navigation.SguPermission
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class FinanceViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FinanceUiState())
    val uiState: StateFlow<FinanceUiState> = _uiState.asStateFlow()

    private val mutationExecutor = GuardedMutationExecutor()
    private var observedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                if (session.authGeneration != observedGeneration || !session.isAuthenticated) {
                    observedGeneration = session.authGeneration
                    _uiState.value = FinanceUiState(isOffline = session.isOffline)
                } else {
                    _uiState.update { it.copy(isOffline = session.isOffline) }
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    fun resetPaymentDraft() {
        _uiState.update {
            it.copy(
                lastPaymentIntent = null,
                pendingIdempotencyKey = null,
                pendingIntentFingerprint = null,
            )
        }
    }

    fun refreshFinance(silent: Boolean = false) {
        val service = syncService ?: return
        if (userSessionStore.state.value.isOffline) {
            if (!silent) setOfflineBanner()
            return
        }
        val opGeneration = userSessionStore.currentGeneration()
        if (!silent) _uiState.update { it.copy(isLoadingFinance = true) }
        viewModelScope.launch {
            try {
                val res = service.withCacheBypass { service.fetchFinanceBundleOnly() }
                if (userSessionStore.currentGeneration() != opGeneration) return@launch
                when (res) {
                    is ApiResult.Success -> {
                        snapshotStore.update { data ->
                            data.copy(
                                financeAssessments = res.data.assessments ?: data.financeAssessments,
                                paymentTransactions = res.data.transactions ?: data.paymentTransactions,
                            )
                        }
                    }
                    else -> if (!silent) {
                        val (en, ar) = SguErrorFormatter.formatFailure(res)
                            ?: ("Unable to refresh finance records." to "تعذر تحديث السجلات المالية.")
                        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                    }
                }
            } finally {
                if (userSessionStore.currentGeneration() == opGeneration) {
                    _uiState.update { it.copy(isLoadingFinance = false) }
                }
            }
        }
    }

    fun createPaymentIntent(
        assessmentId: String,
        provider: String = "stripe",
        amount: Double? = null,
        currency: String = "EGP",
        onComplete: (Boolean) -> Unit = {},
    ) {
        val service = syncService ?: run { onComplete(false); return }
        val role = userSessionStore.state.value.currentUser.role
        val allowed = SguPermissionHelper.checkPermission(role, SguPermission.MANAGE_PERSONAL_FINANCE) { en, ar ->
            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
        }
        if (!allowed) {
            onComplete(false)
            return
        }
        if (userSessionStore.state.value.isOffline) {
            setOfflineBanner()
            onComplete(false)
            return
        }

        val normalizedProvider = provider.trim().lowercase().ifBlank { "stripe" }
        val normalizedCurrency = currency.trim().uppercase().ifBlank { "EGP" }
        val fingerprint = "$assessmentId|$normalizedProvider|${amount ?: "full"}|$normalizedCurrency"
        val current = _uiState.value
        val idempotencyKey = if (current.pendingIntentFingerprint == fingerprint && !current.pendingIdempotencyKey.isNullOrBlank()) {
            current.pendingIdempotencyKey
        } else {
            UUID.randomUUID().toString()
        }

        _uiState.update {
            it.copy(
                pendingIdempotencyKey = idempotencyKey,
                pendingIntentFingerprint = fingerprint,
            )
        }

        val started = mutationExecutor.launch(
            scope = viewModelScope,
            actionKey = "pay_intent_$assessmentId",
            isOffline = { userSessionStore.state.value.isOffline },
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {
                setOfflineBanner()
                onComplete(false)
            },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            var success = false
            try {
                val res = service.createPaymentIntent(
                    assessmentId = assessmentId,
                    provider = normalizedProvider,
                    amount = amount,
                    currency = normalizedCurrency,
                    idempotencyKey = idempotencyKey,
                )
                if (userSessionStore.currentGeneration() != opGeneration) return@launch
                when (res) {
                    is ApiResult.Success -> {
                        _uiState.update {
                            it.copy(
                                lastPaymentIntent = res.data,
                                pendingIdempotencyKey = null,
                                pendingIntentFingerprint = null,
                                bannerMessageEn = "Payment intent created successfully.",
                                bannerMessageAr = "تم إنشاء طلب الدفع بنجاح.",
                                isBannerError = false,
                            )
                        }
                        refreshFinance(silent = true)
                        success = true
                    }
                    else -> {
                        val (en, ar) = SguErrorFormatter.formatFailure(res)
                            ?: ("Unable to create payment intent." to "تعذر إنشاء طلب الدفع.")
                        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                    }
                }
            } finally {
                if (userSessionStore.currentGeneration() == opGeneration) {
                    _uiState.update { it.copy(isMutating = false) }
                }
                onComplete(success)
            }
        }
        if (!started) return
    }

    fun requestRefund(
        transactionId: String,
        amount: Double? = null,
        reason: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val service = syncService ?: run { onComplete(false); return }
        val role = userSessionStore.state.value.currentUser.role
        val allowed = SguPermissionHelper.checkPermission(role, SguPermission.MANAGE_PERSONAL_FINANCE) { en, ar ->
            _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
        }
        if (!allowed) {
            onComplete(false)
            return
        }
        if (userSessionStore.state.value.isOffline) {
            setOfflineBanner()
            onComplete(false)
            return
        }
        val cleanReason = reason.trim()
        if (cleanReason.length < 5) {
            _uiState.update {
                it.copy(
                    bannerMessageEn = "Please enter a refund reason (at least 5 characters).",
                    bannerMessageAr = "يرجى إدخال سبب الاسترداد (٥ أحرف على الأقل).",
                    isBannerError = true,
                )
            }
            onComplete(false)
            return
        }

        val started = mutationExecutor.launch(
            scope = viewModelScope,
            actionKey = "refund_$transactionId",
            isOffline = { userSessionStore.state.value.isOffline },
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {
                setOfflineBanner()
                onComplete(false)
            },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            var success = false
            try {
                val res = service.requestRefund(
                    transactionId = transactionId,
                    amount = amount,
                    reason = cleanReason,
                )
                if (userSessionStore.currentGeneration() != opGeneration) return@launch
                when (res) {
                    is ApiResult.Success -> {
                        _uiState.update {
                            it.copy(
                                bannerMessageEn = "Refund request submitted.",
                                bannerMessageAr = "تم إرسال طلب الاسترداد بنجاح.",
                                isBannerError = false,
                            )
                        }
                        refreshFinance(silent = true)
                        success = true
                    }
                    else -> {
                        val (en, ar) = SguErrorFormatter.formatFailure(res)
                            ?: ("Unable to submit refund request." to "تعذر إرسال طلب الاسترداد.")
                        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = true) }
                    }
                }
            } finally {
                if (userSessionStore.currentGeneration() == opGeneration) {
                    _uiState.update { it.copy(isMutating = false) }
                }
                onComplete(success)
            }
        }
        if (!started) return
    }

    private fun setOfflineBanner() {
        _uiState.update {
            it.copy(
                bannerMessageEn = "No internet connection. Check your network and try again.",
                bannerMessageAr = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                isBannerError = true,
            )
        }
    }
}
