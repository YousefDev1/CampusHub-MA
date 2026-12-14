package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.mapPaymentTransaction
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.model.FinanceAssessment
import com.sgu.app.core.model.PaymentIntentSummary
import com.sgu.app.core.model.PaymentTransactionItem
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.CreatePaymentIntentRequest
import com.sgu.app.core.network.RefundRequest
import com.sgu.app.core.network.createPaymentIntent
import com.sgu.app.core.network.getFinanceAssessments
import com.sgu.app.core.network.getFinanceTransactions
import com.sgu.app.core.network.requestRefund
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

internal data class FinanceBundleResult(
    val assessments: List<FinanceAssessment>?,
    val transactions: List<PaymentTransactionItem>?,
)

internal suspend fun SguRemoteSyncService.fetchFinanceBundleOnly(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<FinanceBundleResult> = coroutineScope {
    val assessmentsD = async { apiClient.getFinanceAssessments(page = page, perPage = perPage) }
    val transactionsD = async { apiClient.getFinanceTransactions(page = page, perPage = perPage) }
    val assessmentsRes = assessmentsD.await()
    val transactionsRes = transactionsD.await()

    if (assessmentsRes !is ApiResult.Success && transactionsRes !is ApiResult.Success) {
        return@coroutineScope when (assessmentsRes) {
            is ApiResult.HttpError -> assessmentsRes
            is ApiResult.NetworkError -> assessmentsRes
            is ApiResult.Success -> error("Unreachable")
        }
    }

    val mappedAssessments = (assessmentsRes as? ApiResult.Success)?.data?.data?.map { it.toDomain() }
    val mappedTransactions = (transactionsRes as? ApiResult.Success)?.data?.data?.map {
        SguBackendMapper.mapPaymentTransaction(it)
    }
    ApiResult.Success(
        FinanceBundleResult(
            assessments = mappedAssessments,
            transactions = mappedTransactions,
        )
    )
}

suspend fun SguRemoteSyncService.createPaymentIntent(
    assessmentId: String,
    provider: String = "stripe",
    amount: Double? = null,
    currency: String? = null,
    idempotencyKey: String,
): ApiResult<PaymentIntentSummary> = apiClient.createPaymentIntent(
    request = CreatePaymentIntentRequest(
        assessment_id = assessmentId,
        provider = provider,
        amount = amount,
        currency = currency,
    ),
    idempotencyKey = idempotencyKey,
).map { it.toDomain() }

suspend fun SguRemoteSyncService.requestRefund(
    transactionId: String,
    amount: Double? = null,
    reason: String,
): ApiResult<Unit> = apiClient.requestRefund(
    request = RefundRequest(
        payment_transaction_id = transactionId,
        amount = amount,
        reason = reason.trim(),
    ),
)
