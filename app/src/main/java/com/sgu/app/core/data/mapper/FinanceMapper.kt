package com.sgu.app.core.data.mapper

import com.sgu.app.core.data.SguBackendMapper
import com.sgu.app.core.model.FinanceAssessment
import com.sgu.app.core.model.PaymentIntentSummary
import com.sgu.app.core.model.PaymentTransactionItem
import com.sgu.app.core.network.FinanceAssessmentDto
import com.sgu.app.core.network.PaymentIntentDto
import com.sgu.app.core.network.PaymentTransactionDto

fun FinanceAssessmentDto.toDomain(): FinanceAssessment {
    val resolvedId = effectiveId.ifBlank {
        MapperUtils.fallbackId("fin", effectiveTitle, effectiveDueDate ?: created_at)
    }
    return FinanceAssessment(
        id = resolvedId,
        studentId = student_id?.takeIf { it.isNotBlank() },
        termId = term_id?.takeIf { it.isNotBlank() },
        feeTypeCode = fee_type?.code?.takeIf { it.isNotBlank() },
        title = effectiveTitle.ifBlank { "Tuition Fee" },
        totalAmount = effectiveTotalAmount,
        paidAmount = effectivePaidAmount,
        currency = currency?.takeIf { it.isNotBlank() } ?: "EGP",
        status = status.orEmpty(),
        dueAt = effectiveDueDate?.let { SguBackendMapper.extractDate(it).ifBlank { it } },
        createdAt = created_at?.let { SguBackendMapper.formatTimestamp(it) },
    )
}

fun SguBackendMapper.mapPaymentTransaction(dto: PaymentTransactionDto): PaymentTransactionItem {
    val resolvedId = dto.effectiveId.ifBlank {
        fallbackId("tx", dto.effectiveAssessmentId, dto.created_at)
    }
    return PaymentTransactionItem(
        id = resolvedId,
        assessmentId = dto.effectiveAssessmentId,
        paymentIntentId = dto.payment_intent_id?.takeIf { it.isNotBlank() },
        providerTransactionId = dto.provider_transaction_id?.takeIf { it.isNotBlank() },
        amount = dto.effectiveAmount,
        currency = dto.currency?.takeIf { it.isNotBlank() } ?: "EGP",
        type = dto.type?.takeIf { it.isNotBlank() } ?: "charge",
        status = dto.status.orEmpty(),
        provider = dto.provider?.takeIf { it.isNotBlank() } ?: "stripe",
        createdAt = formatTimestamp(dto.created_at),
    )
}

fun PaymentIntentDto.toDomain(): PaymentIntentSummary = PaymentIntentSummary(
    id = effectiveId,
    assessmentId = assessment_id.orEmpty(),
    provider = provider?.takeIf { it.isNotBlank() } ?: "stripe",
    providerIntentId = provider_intent_id?.takeIf { it.isNotBlank() },
    clientSecret = client_secret,
    amount = effectiveAmount,
    currency = currency.ifBlank { "EGP" },
    status = status,
    createdAt = SguBackendMapper.formatTimestamp(created_at),
)
