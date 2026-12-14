package com.sgu.app.core.network

import kotlinx.serialization.Serializable

@Serializable
data class FeeTypeDto(
    val id: FlexibleId? = null,
    val name: String = "",
    val code: String? = null,
    val default_amount: FlexibleDouble? = null,
)

@Serializable
data class FinanceAssessmentDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val term_id: FlexibleId? = null,
    val fee_type_id: FlexibleId? = null,
    val fee_type: FeeTypeDto? = null,
    val title: String? = null,
    val description: String? = null,
    val total_amount: FlexibleDouble? = null,
    val paid_amount: FlexibleDouble? = null,
    val total_amount_cents: Long? = null,
    val paid_amount_cents: Long? = null,
    val currency: String? = null,
    val status: String? = null,
    val due_date: String? = null,
    val due_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id?.takeIf { it.isNotBlank() } ?: id.orEmpty()
    val effectiveTitle: String
        get() = title?.takeIf { it.isNotBlank() }
            ?: fee_type?.name?.takeIf { it.isNotBlank() }
            ?: description?.takeIf { it.isNotBlank() }
            ?: ""
    val effectiveDueDate: String? get() = due_at?.takeIf { it.isNotBlank() } ?: due_date?.takeIf { it.isNotBlank() }
    val effectiveTotalAmount: Double get() = total_amount ?: ((total_amount_cents ?: 0L) / 100.0)
    val effectivePaidAmount: Double get() = paid_amount ?: ((paid_amount_cents ?: 0L) / 100.0)
}

@Serializable
data class PaymentTransactionDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val assessment_id: FlexibleId? = null,
    val student_fee_assessment_id: FlexibleId? = null,
    val payment_intent_id: FlexibleId? = null,
    val provider_transaction_id: String? = null,
    val amount: FlexibleDouble? = null,
    val amount_cents: Long? = null,
    val currency: String? = null,
    val type: String? = null,
    val status: String? = null,
    val provider: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id?.takeIf { it.isNotBlank() } ?: id.orEmpty()
    val effectiveAssessmentId: String get() = (assessment_id ?: student_fee_assessment_id).orEmpty()
    val effectiveAmount: Double get() = amount ?: ((amount_cents ?: 0L) / 100.0)
}

@Serializable
data class CreatePaymentIntentRequest(
    val assessment_id: String,
    val provider: String = "stripe",
    val amount: Double? = null,
    val currency: String? = null,
)

@Serializable
data class PaymentIntentDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val payment_intent_public_id: String? = null,
    val assessment_id: FlexibleId? = null,
    val provider: String? = null,
    val provider_intent_id: String? = null,
    val client_secret: String = "",
    val amount: FlexibleDouble = 0.0,
    val amount_cents: Long? = null,
    val currency: String = "EGP",
    val status: String = "",
    val created_at: String? = null,
) {
    val effectiveId: String
        get() = public_id?.takeIf { it.isNotBlank() }
            ?: payment_intent_public_id?.takeIf { it.isNotBlank() }
            ?: id.orEmpty()
    val effectiveAmount: Double
        get() = amount.takeIf { it > 0.0 } ?: ((amount_cents ?: 0L) / 100.0)
}

@Serializable
data class RefundRequest(
    val payment_transaction_id: String,
    val amount: Double? = null,
    val reason: String,
)

@Serializable
data class RefundDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val payment_transaction_id: FlexibleId? = null,
    val amount: FlexibleDouble? = null,
    val reason: String? = null,
    val status: String? = null,
    val requested_by: FlexibleId? = null,
    val created_at: String? = null,
)
