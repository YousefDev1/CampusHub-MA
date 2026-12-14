package com.sgu.app.features.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguModalBottomSheet
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.FinanceAssessment
import com.sgu.app.core.model.PaymentTransactionItem
import java.util.Locale

@Composable
internal fun PaymentIntentSheet(
    assessment: FinanceAssessment,
    uiState: FinanceUiState,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (provider: String, amount: Double?) -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val clipboard = LocalClipboardManager.current
    val providers = listOf("stripe", "paymob", "fawry")
    var selectedProvider by remember { mutableStateOf("stripe") }
    var amountText by remember(assessment.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", assessment.remainingAmount))
    }
    var copiedToken by remember { mutableStateOf(false) }

    val parsedAmount = amountText.trim().toDoubleOrNull()
    val validAmount = parsedAmount != null && parsedAmount > 0.0 && parsedAmount <= assessment.remainingAmount + 0.01
    val intent = uiState.lastPaymentIntent?.takeIf {
        it.assessmentId.isBlank() || it.assessmentId == assessment.id
    }

    SguModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Initiate payment", "بدء عملية الدفع"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = assessment.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary,
            )
            Text(
                text = bi(
                    "Remaining: ${formatMoney(assessment.remainingAmount)} ${assessment.currency}",
                    "المتبقي: ${formatMoney(assessment.remainingAmount)} ${assessment.currency}"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary,
            )

            if (intent != null) {
                StatusBadge(
                    status = SguStatus.Approved,
                    label = intent.status.ifBlank { bi("Ready", "جاهز") },
                )
                Text(
                    text = bi(
                        "Payment intent created (${intent.id}). Balance updates automatically once payment settles.",
                        "تم إنشاء طلب الدفع (${intent.id}). سيتم تحديث الرصيد تلقائياً عند تأكيد الدفع."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary,
                )
                if (intent.clientSecret.isNotBlank()) {
                    SguOutlinedButton(
                        text = if (copiedToken) {
                            bi("Client token copied", "تم نسخ رمز الدفع")
                        } else {
                            bi("Copy payment token", "نسخ رمز الدفع")
                        },
                        onClick = {
                            clipboard.setText(AnnotatedString(intent.clientSecret))
                            copiedToken = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                SguPrimaryButton(
                    text = bi("Done", "تم"),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                SguFilterChipRow(
                    options = providers.map { it.replaceFirstChar { c -> c.uppercaseChar() } },
                    selectedIndex = providers.indexOf(selectedProvider).coerceAtLeast(0),
                    onSelected = { idx -> selectedProvider = providers[idx] },
                )
                SguTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = bi("Amount (${assessment.currency})", "المبلغ (${assessment.currency})"),
                    errorText = if (amountText.isNotBlank() && !validAmount) {
                        bi("Enter a valid amount up to ${formatMoney(assessment.remainingAmount)}", "أدخل مبلغاً صحيحاً حتى ${formatMoney(assessment.remainingAmount)}")
                    } else null,
                )
                SguPrimaryButton(
                    text = if (!uiState.pendingIdempotencyKey.isNullOrBlank()) {
                        bi("Retry payment request", "إعادة محاولة طلب الدفع")
                    } else {
                        bi("Create payment intent", "إنشاء طلب الدفع")
                    },
                    onClick = { onSubmit(selectedProvider, parsedAmount) },
                    enabled = validAmount && !uiState.isMutating,
                    loading = uiState.isMutating,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun RefundRequestSheet(
    transaction: PaymentTransactionItem,
    isMutating: Boolean,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (amount: Double?, reason: String) -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    var amountText by remember(transaction.id) {
        mutableStateOf(String.format(Locale.US, "%.2f", transaction.amount))
    }
    var reasonText by remember(transaction.id) { mutableStateOf("") }

    val parsedAmount = amountText.trim().toDoubleOrNull()
    val validAmount = parsedAmount != null && parsedAmount > 0.0 && parsedAmount <= transaction.amount + 0.01
    val validReason = reasonText.trim().length >= 5

    SguModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Request refund", "طلب استرداد"),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = bi(
                    "Transaction: ${formatMoney(transaction.amount)} ${transaction.currency} (${transaction.provider})",
                    "المعاملة: ${formatMoney(transaction.amount)} ${transaction.currency} (${transaction.provider})"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary,
            )
            SguTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = bi("Refund amount (${transaction.currency})", "مبلغ الاسترداد (${transaction.currency})"),
                errorText = if (amountText.isNotBlank() && !validAmount) {
                    bi("Enter a valid amount up to ${formatMoney(transaction.amount)}", "أدخل مبلغاً صحيحاً حتى ${formatMoney(transaction.amount)}")
                } else null,
            )
            SguTextField(
                value = reasonText,
                onValueChange = { reasonText = it },
                label = bi("Reason for refund", "سبب طلب الاسترداد"),
                placeholder = bi("Explain why you are requesting a refund...", "اشرح سبب طلب الاسترداد..."),
                singleLine = false,
                maxLines = 4,
                errorText = if (reasonText.isNotBlank() && !validReason) {
                    bi("Minimum 5 characters required.", "مطلوب ٥ أحرف على الأقل.")
                } else null,
            )
            SguPrimaryButton(
                text = bi("Submit refund request", "إرسال طلب الاسترداد"),
                onClick = { onSubmit(parsedAmount, reasonText.trim()) },
                enabled = validAmount && validReason && !isMutating,
                loading = isMutating,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
