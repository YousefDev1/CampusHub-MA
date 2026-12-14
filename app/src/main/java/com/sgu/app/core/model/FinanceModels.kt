package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

enum class FinanceAssessmentStatus(val labelEn: String, val labelAr: String) {
    UNPAID("Unpaid", "غير مدفوع"),
    PARTIALLY_PAID("Partially Paid", "مدفوع جزئياً"),
    PAID("Paid", "مدفوع"),
    OVERDUE("Overdue", "متأخر"),
    WAIVED("Waived", "معفى"),
    UNKNOWN("Pending", "قيد المعالجة");

    companion object {
        fun fromRaw(raw: String?): FinanceAssessmentStatus = when (raw?.trim()?.lowercase()) {
            "unpaid", "open", "pending", "due" -> UNPAID
            "partial", "partially_paid" -> PARTIALLY_PAID
            "paid", "settled", "completed" -> PAID
            "overdue", "past_due", "delinquent" -> OVERDUE
            "waived", "exempt", "cancelled" -> WAIVED
            else -> UNKNOWN
        }
    }
}

enum class PaymentTransactionStatus(val labelEn: String, val labelAr: String) {
    PENDING("Pending", "قيد التنفيذ"),
    SUCCEEDED("Succeeded", "ناجح"),
    FAILED("Failed", "فشل"),
    REFUNDED("Refunded", "مسترد"),
    PARTIALLY_REFUNDED("Partially Refunded", "مسترد جزئياً"),
    CANCELLED("Cancelled", "ملغى"),
    UNKNOWN("Unknown", "غير معروف");

    companion object {
        fun fromRaw(raw: String?): PaymentTransactionStatus = when (raw?.trim()?.lowercase()) {
            "pending", "processing", "requires_action" -> PENDING
            "succeeded", "success", "paid", "completed", "captured" -> SUCCEEDED
            "failed", "declined", "error" -> FAILED
            "refunded" -> REFUNDED
            "partially_refunded" -> PARTIALLY_REFUNDED
            "cancelled", "canceled", "voided" -> CANCELLED
            else -> UNKNOWN
        }
    }
}

@Immutable
data class FinanceAssessment(
    val id: String,
    val studentId: String? = null,
    val termId: String? = null,
    val feeTypeCode: String? = null,
    val title: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val currency: String = "EGP",
    val status: String = "",
    val dueAt: String? = null,
    val createdAt: String? = null,
) {
    val remainingAmount: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
    val statusEnum: FinanceAssessmentStatus get() = FinanceAssessmentStatus.fromRaw(status)
    val isPayable: Boolean get() = remainingAmount > 0.0 && statusEnum != FinanceAssessmentStatus.PAID && statusEnum != FinanceAssessmentStatus.WAIVED
}

@Immutable
data class PaymentTransactionItem(
    val id: String,
    val assessmentId: String = "",
    val paymentIntentId: String? = null,
    val providerTransactionId: String? = null,
    val amount: Double,
    val currency: String = "EGP",
    val type: String = "charge",
    val status: String = "",
    val provider: String = "",
    val createdAt: String = "",
) {
    val statusEnum: PaymentTransactionStatus get() = PaymentTransactionStatus.fromRaw(status)
    val isRefundEligible: Boolean
        get() = statusEnum == PaymentTransactionStatus.SUCCEEDED &&
            !type.equals("refund", ignoreCase = true) &&
            amount > 0.0
}

@Immutable
data class PaymentIntentSummary(
    val id: String,
    val assessmentId: String = "",
    val provider: String = "stripe",
    val providerIntentId: String? = null,
    val clientSecret: String = "",
    val amount: Double = 0.0,
    val currency: String = "EGP",
    val status: String = "",
    val createdAt: String = "",
)
