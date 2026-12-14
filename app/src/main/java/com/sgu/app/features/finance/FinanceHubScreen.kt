package com.sgu.app.features.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.feedback.SuccessBanner
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSegmentedControl
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.FinanceAssessment
import com.sgu.app.core.model.FinanceAssessmentStatus
import com.sgu.app.core.model.PaymentTransactionItem
import com.sgu.app.core.model.PaymentTransactionStatus
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.state.SguAppState
import java.util.Locale

@Composable
fun FinanceHubScreen(
    appState: SguAppState,
    initialTab: Int = 0,
    financeViewModel: FinanceViewModel = viewModel(),
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val financeUiState by financeViewModel.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    val isArabic = uiState.isArabic
    val canManageFinance = SguRbac.canPerform(uiState.currentUser.role, SguPermission.MANAGE_PERSONAL_FINANCE)

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var assessmentFilter by rememberSaveable { mutableStateOf("ALL") }
    var payingAssessment by remember { mutableStateOf<FinanceAssessment?>(null) }
    var refundingTransaction by remember { mutableStateOf<PaymentTransactionItem?>(null) }

    val assessments = uiState.data.financeAssessments
    val transactions = uiState.data.paymentTransactions

    val totalBilled = remember(assessments) { assessments.sumOf { it.totalAmount } }
    val totalPaid = remember(assessments) { assessments.sumOf { it.paidAmount } }
    val totalRemaining = remember(assessments) { assessments.sumOf { it.remainingAmount } }
    val hasOverdue = remember(assessments) { assessments.any { it.statusEnum == FinanceAssessmentStatus.OVERDUE } }
    val currency = assessments.firstOrNull()?.currency ?: transactions.firstOrNull()?.currency ?: "EGP"

    val filteredAssessments = remember(assessments, assessmentFilter) {
        when (assessmentFilter) {
            "UNPAID" -> assessments.filter { it.statusEnum == FinanceAssessmentStatus.UNPAID || it.statusEnum == FinanceAssessmentStatus.OVERDUE }
            "PARTIAL" -> assessments.filter { it.statusEnum == FinanceAssessmentStatus.PARTIALLY_PAID }
            "PAID" -> assessments.filter { it.statusEnum == FinanceAssessmentStatus.PAID || it.statusEnum == FinanceAssessmentStatus.WAIVED }
            else -> assessments
        }
    }

    val assessmentTitlesById = remember(assessments) {
        assessments.associate { it.id to it.title }
    }

    Scaffold(
        topBar = {
            SguTopBar(
                title = bi("Tuition & Finance", "الرسوم والمالية"),
                onBack = { appState.navigateBack() },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = (uiState.isLoading || financeUiState.isLoadingFinance) && assessments.isEmpty() && transactions.isEmpty(),
            isEmpty = false,
            isOffline = uiState.isOffline,
            errorMessage = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn,
            onRetry = { appState.refreshCurrentScreen(silent = false) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SguPullToRefreshBox(
                isRefreshing = uiState.isManualRefreshing || financeUiState.isLoadingFinance,
                onRefresh = {
                    appState.refreshCurrentScreen(silent = false)
                    financeViewModel.refreshFinance(silent = false)
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = SguTheme.spacing.screenHorizontal,
                        vertical = 12.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    financeUiState.bannerMessageEn?.let { en ->
                        val msg = if (isArabic) financeUiState.bannerMessageAr ?: en else en
                        item(key = "finance_banner") {
                            if (financeUiState.isBannerError) {
                                ErrorBanner(message = msg)
                            } else {
                                SuccessBanner(message = msg)
                            }
                        }
                    }

                    item(key = "finance_kpi") {
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Hero,
                            accentGlow = if (hasOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = bi("Remaining balance", "الرصيد المتبقي"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = surfaceColors.textSecondary,
                                    )
                                    Text(
                                        text = "${formatMoney(totalRemaining)} $currency",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = surfaceColors.textPrimary,
                                    )
                                }
                                StatusBadge(
                                    status = when {
                                        hasOverdue -> SguStatus.Rejected
                                        totalRemaining <= 0.0 -> SguStatus.Approved
                                        else -> SguStatus.Pending
                                    },
                                    label = when {
                                        hasOverdue -> bi("Overdue", "متأخر")
                                        totalRemaining <= 0.0 -> bi("Settled", "مسدد")
                                        else -> bi("Balance due", "مستحق")
                                    },
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = bi("Billed: ${formatMoney(totalBilled)} $currency", "الإجمالي: ${formatMoney(totalBilled)} $currency"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = surfaceColors.textSecondary,
                                )
                                Text(
                                    text = bi("Paid: ${formatMoney(totalPaid)} $currency", "المدفوع: ${formatMoney(totalPaid)} $currency"),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = SguTheme.extendedColors.success,
                                )
                            }
                        }
                    }

                    item(key = "finance_tabs") {
                        SguSegmentedControl(
                            options = listOf(
                                bi("Assessments (${assessments.size})", "الرسوم (${assessments.size})"),
                                bi("Transactions (${transactions.size})", "المدفوعات (${transactions.size})"),
                            ),
                            selectedIndex = selectedTab,
                            onOptionSelected = { selectedTab = it },
                        )
                    }

                    if (selectedTab == 0) {
                        item(key = "assessment_filters") {
                            val filters = listOf(
                                "ALL" to bi("All", "الكل"),
                                "UNPAID" to bi("Unpaid", "غير مدفوع"),
                                "PARTIAL" to bi("Partial", "جزئي"),
                                "PAID" to bi("Paid", "مدفوع"),
                            )
                            SguFilterChipRow(
                                options = filters.map { it.second },
                                selectedIndex = filters.indexOfFirst { it.first == assessmentFilter }.coerceAtLeast(0),
                                onSelected = { idx -> assessmentFilter = filters[idx].first },
                            )
                        }

                        if (filteredAssessments.isEmpty()) {
                            item(key = "empty_assessments") {
                                SguCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = bi("No fee assessments found.", "لا توجد رسوم دراسية حالياً."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = surfaceColors.textSecondary,
                                    )
                                }
                            }
                        } else {
                            items(filteredAssessments, key = { it.id }) { assessment ->
                                FinanceAssessmentCard(
                                    assessment = assessment,
                                    isArabic = isArabic,
                                    canManageFinance = canManageFinance,
                                    isMutating = financeUiState.isMutating,
                                    onPayClick = {
                                        financeViewModel.resetPaymentDraft()
                                        payingAssessment = assessment
                                    },
                                )
                            }
                        }
                    } else {
                        if (transactions.isEmpty()) {
                            item(key = "empty_transactions") {
                                SguCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = bi("No payment transactions recorded yet.", "لا توجد معاملات دفع مسجلة حتى الآن."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = surfaceColors.textSecondary,
                                    )
                                }
                            }
                        } else {
                            items(transactions, key = { it.id }) { tx ->
                                FinanceTransactionCard(
                                    tx = tx,
                                    assessmentTitle = assessmentTitlesById[tx.assessmentId].orEmpty(),
                                    isArabic = isArabic,
                                    canManageFinance = canManageFinance,
                                    isMutating = financeUiState.isMutating,
                                    onRefundClick = { refundingTransaction = tx },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    payingAssessment?.let { target ->
        PaymentIntentSheet(
            assessment = target,
            uiState = financeUiState,
            isArabic = isArabic,
            onDismiss = {
                payingAssessment = null
                financeViewModel.resetPaymentDraft()
            },
            onSubmit = { provider, amount ->
                financeViewModel.createPaymentIntent(
                    assessmentId = target.id,
                    provider = provider,
                    amount = amount,
                    currency = target.currency,
                )
            },
        )
    }

    refundingTransaction?.let { target ->
        RefundRequestSheet(
            transaction = target,
            isMutating = financeUiState.isMutating,
            isArabic = isArabic,
            onDismiss = { refundingTransaction = null },
            onSubmit = { amount, reason ->
                financeViewModel.requestRefund(
                    transactionId = target.id,
                    amount = amount,
                    reason = reason,
                ) { ok ->
                    if (ok) refundingTransaction = null
                }
            },
        )
    }
}

@Composable
private fun FinanceAssessmentCard(
    assessment: FinanceAssessment,
    isArabic: Boolean,
    canManageFinance: Boolean,
    isMutating: Boolean,
    onPayClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val progress = if (assessment.totalAmount > 0.0) {
        (assessment.paidAmount / assessment.totalAmount).toFloat().coerceIn(0f, 1f)
    } else 0f

    SguCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = assessment.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            StatusBadge(
                status = when (assessment.statusEnum) {
                    FinanceAssessmentStatus.PAID, FinanceAssessmentStatus.WAIVED -> SguStatus.Approved
                    FinanceAssessmentStatus.OVERDUE -> SguStatus.Rejected
                    else -> SguStatus.Pending
                },
                label = if (isArabic) assessment.statusEnum.labelAr else assessment.statusEnum.labelEn,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        assessment.dueAt?.takeIf { it.isNotBlank() }?.let { due ->
            Text(
                text = bi("Due: $due", "تاريخ الاستحقاق: $due"),
                style = MaterialTheme.typography.labelSmall,
                color = surfaceColors.textSecondary,
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = bi(
                    "Paid ${formatMoney(assessment.paidAmount)} / ${formatMoney(assessment.totalAmount)} ${assessment.currency}",
                    "مدفوع ${formatMoney(assessment.paidAmount)} / ${formatMoney(assessment.totalAmount)} ${assessment.currency}"
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = surfaceColors.textSecondary,
            )
            Text(
                text = bi(
                    "Due: ${formatMoney(assessment.remainingAmount)} ${assessment.currency}",
                    "المتبقي: ${formatMoney(assessment.remainingAmount)} ${assessment.currency}"
                ),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = surfaceColors.textPrimary,
            )
        }
        if (canManageFinance && assessment.isPayable) {
            Spacer(modifier = Modifier.height(10.dp))
            SguPrimaryButton(
                text = bi("Pay now", "دفع الآن"),
                onClick = onPayClick,
                enabled = !isMutating,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun FinanceTransactionCard(
    tx: PaymentTransactionItem,
    assessmentTitle: String,
    isArabic: Boolean,
    canManageFinance: Boolean,
    isMutating: Boolean,
    onRefundClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = assessmentTitle.ifBlank { tx.provider.uppercase(Locale.US) },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                )
                Text(
                    text = "${tx.provider.uppercase(Locale.US)} · ${tx.type} · ${tx.createdAt}",
                    style = MaterialTheme.typography.labelSmall,
                    color = surfaceColors.textSecondary,
                )
            }
            StatusBadge(
                status = when (tx.statusEnum) {
                    PaymentTransactionStatus.SUCCEEDED -> SguStatus.Approved
                    PaymentTransactionStatus.FAILED, PaymentTransactionStatus.CANCELLED -> SguStatus.Rejected
                    else -> SguStatus.Pending
                },
                label = if (isArabic) tx.statusEnum.labelAr else tx.statusEnum.labelEn,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${formatMoney(tx.amount)} ${tx.currency}",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = surfaceColors.textPrimary,
        )
        if (canManageFinance && tx.isRefundEligible) {
            Spacer(modifier = Modifier.height(10.dp))
            SguOutlinedButton(
                text = bi("Request refund", "طلب استرداد"),
                onClick = onRefundClick,
                enabled = !isMutating,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

internal fun formatMoney(amount: Double): String = String.format(Locale.US, "%,.2f", amount)
