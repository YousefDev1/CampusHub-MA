package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.features.services.TicketPriorityPill
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import java.util.Locale

@Composable
internal fun StudentAffairsViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    val semantic = SguTheme.extendedColors

    val filteredRequests = remember(uiState.data.adminRequests, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.adminRequests.filter { req ->
            val stOk = when (statusFilter) {
                1 -> req.status == RequestStatus.PENDING || req.status == RequestStatus.IN_REVIEW
                2 -> req.status == RequestStatus.APPROVED || req.status == RequestStatus.COMPLETED || req.status == RequestStatus.REJECTED
                else -> true
            }
            val qOk = q.isEmpty() ||
                req.titleEn.lowercase().contains(q) ||
                req.titleAr.contains(trimmed) ||
                req.requesterNameEn.lowercase().contains(q) ||
                req.requesterNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    val filteredComplaints = remember(uiState.data.complaints, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.complaints.filter { comp ->
            val stOk = when (statusFilter) {
                1 -> comp.status != RequestStatus.COMPLETED && comp.status != RequestStatus.REJECTED
                2 -> comp.status == RequestStatus.COMPLETED || comp.status == RequestStatus.REJECTED
                else -> true
            }
            val qOk = q.isEmpty() ||
                comp.subjectEn.lowercase().contains(q) ||
                comp.subjectAr.contains(trimmed) ||
                comp.descriptionEn.lowercase().contains(q)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Student Affairs Queue", "طلبات وشكاوى الطلاب"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "tabs") {
            SguFilterChipRow(
                options = listOf(
                    bi("Requests (${uiState.data.adminRequests.size})", "الطلبات (${uiState.data.adminRequests.size})"),
                    bi("Complaints (${uiState.data.complaints.size})", "الشكاوى (${uiState.data.complaints.size})"),
                ),
                selectedIndex = selectedTab,
                onSelected = { selectedTab = it; query = "" },
            )
        }
        item(key = "status_filter") {
            SguFilterChipRow(
                options = listOf(bi("All", "الكل"), bi("Active", "قيد المتابعة"), bi("Closed", "مكتملة")),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search requests or complaints...", "ابحث في الطلبات أو الشكاوى..."),
            )
        }

        if (selectedTab == 0) {
            if (filteredRequests.isEmpty()) {
                item(key = "empty_req") {
                    when {
                        uiState.data.adminRequests.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                        uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                        else -> EmptyStateView(
                            title = bi("No requests found", "لا توجد طلبات"),
                            description = bi("Pull down to refresh requests.", "اسحب للأسفل لتحديث الطلبات."),
                        )
                    }
                }
            } else {
                items(filteredRequests, key = { it.id }) { req ->
                    SguEntityCard(
                        title = if (uiState.isArabic) req.titleAr else req.titleEn,
                        subtitle = if (uiState.isArabic) req.requesterNameAr else req.requesterNameEn,
                        onClick = { appState.navigateTo(SguRoute.RequestDetail(req.id)) },
                        trailing = { SguTagChip(text = bi(req.status.labelEn, req.status.labelAr)) },
                    )
                }
            }
        } else {
            if (filteredComplaints.isEmpty()) {
                item(key = "empty_comp") {
                    when {
                        uiState.data.complaints.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                        uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                        else -> EmptyStateView(
                            title = bi("No complaints found", "لا توجد شكاوى"),
                            description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                        )
                    }
                }
            } else {
                items(filteredComplaints, key = { it.id }) { comp ->
                    SguEntityCard(
                        title = if (uiState.isArabic) comp.subjectAr else comp.subjectEn,
                        subtitle = if (uiState.isArabic) comp.descriptionAr else comp.descriptionEn,
                        trailing = {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (comp.isAnonymous) {
                                    SguTagChip(
                                        text = bi("Anon", "مجهول"),
                                        containerColor = semantic.neutralContainer,
                                        contentColor = semantic.onNeutralContainer,
                                    )
                                }
                                SguTagChip(text = bi(comp.status.labelEn, comp.status.labelAr))
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AcademicAffairsViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(uiState.data.studentGradeRows, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.studentGradeRows.filter { row ->
            val stOk = when (statusFilter) {
                0 -> row.status == GradeStatus.APPROVED
                1 -> row.status == GradeStatus.PUBLISHED
                else -> row.status == GradeStatus.APPROVED || row.status == GradeStatus.PUBLISHED
            }
            val qOk = q.isEmpty() ||
                row.courseCode.lowercase().contains(q) ||
                row.studentNameEn.lowercase().contains(q) ||
                row.studentNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bi("Academic Records", "السجلات الأكاديمية"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = { appState.navigateTo(SguRoute.MyRequests) }) {
                    Text(bi("Requests Queue", "طلبات التسجيل"))
                }
            }
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Approved (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})", "معتمدة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})"),
                    bi("Published (${uiState.data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }})", "منشورة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }})"),
                    bi("All", "الكل"),
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search course or student...", "ابحث بالمقرر أو الطالب..."),
            )
        }
        if (filtered.isEmpty()) {
            item(key = "empty_pub") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No grade records", "لا توجد سجلات درجات"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                )
            }
        }
    }
}

@Composable
internal fun DeptHeadViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val queue = remember(uiState.data.studentGradeRows, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.studentGradeRows.filter { row ->
            val stOk = when (statusFilter) {
                0 -> row.status == GradeStatus.SUBMITTED
                1 -> row.status == GradeStatus.APPROVED
                else -> row.status == GradeStatus.SUBMITTED || row.status == GradeStatus.APPROVED
            }
            val qOk = q.isEmpty() ||
                row.courseCode.lowercase().contains(q) ||
                row.studentNameEn.lowercase().contains(q) ||
                row.studentNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Department Grades", "درجات القسم"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Submitted (${uiState.data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }})", "مرسلة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }})"),
                    bi("Approved (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})", "معتمدة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})"),
                    bi("All", "الكل"),
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search course or student...", "ابحث بالمقرر أو الطالب..."),
            )
        }
        if (queue.isEmpty()) {
            item(key = "empty_app") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No grade records", "لا توجد سجلات درجات"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            }
        } else {
            items(queue, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                )
            }
        }
    }
}

@Composable
internal fun SupportViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val filteredTickets = remember(uiState.data.supportTickets, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.supportTickets.filter { t ->
            val stOk = when (statusFilter) {
                0 -> t.status == TicketStatus.OPEN
                1 -> t.status == TicketStatus.IN_PROGRESS
                2 -> t.status == TicketStatus.RESOLVED || t.status == TicketStatus.CLOSED
                else -> true
            }
            val qOk = q.isEmpty() ||
                t.subjectEn.lowercase().contains(q) ||
                t.subjectAr.contains(trimmed) ||
                t.requesterNameEn.lowercase().contains(q) ||
                t.requesterNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Support Tickets", "تذاكر الدعم الفني"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Open (${uiState.data.supportTickets.count { it.status == TicketStatus.OPEN }})", "مفتوحة (${uiState.data.supportTickets.count { it.status == TicketStatus.OPEN }})"),
                    bi("Active (${uiState.data.supportTickets.count { it.status == TicketStatus.IN_PROGRESS }})", "جارية (${uiState.data.supportTickets.count { it.status == TicketStatus.IN_PROGRESS }})"),
                    bi("Resolved", "تم حلها"),
                    bi("All", "الكل"),
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search tickets...", "ابحث في التذاكر..."),
            )
        }
        if (filteredTickets.isEmpty()) {
            item(key = "empty_tkt") {
                when {
                    uiState.data.supportTickets.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No support tickets found", "لا توجد تذاكر دعم"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            }
        } else {
            items(filteredTickets, key = { it.id }) { ticket ->
                val requester = if (uiState.isArabic) ticket.requesterNameAr else ticket.requesterNameEn
                val desc = if (uiState.isArabic) ticket.descriptionAr else ticket.descriptionEn
                SguEntityCard(
                    title = if (uiState.isArabic) ticket.subjectAr else ticket.subjectEn,
                    subtitle = "$requester${if (desc.isNotBlank()) " • $desc" else ""}",
                    onClick = { appState.navigateTo(SguRoute.TicketDetail(ticket.id)) },
                    trailing = {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TicketPriorityPill(priority = ticket.priority)
                            SguTagChip(text = bi(ticket.status.labelEn, ticket.status.labelAr))
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun FinanceStaffViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var selectedTab by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Finance Overview", "نظرة عامة على المالية"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        item(key = "open_hub") {
            SguPrimaryButton(
                text = bi("Open Full Finance Ledger", "فتح سجل المالية الكامل"),
                onClick = { appState.navigateTo(SguRoute.FinanceHub) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "tabs") {
            SguFilterChipRow(
                options = listOf(
                    bi("Assessments (${uiState.data.financeAssessments.size})", "الرسوم (${uiState.data.financeAssessments.size})"),
                    bi("Transactions (${uiState.data.paymentTransactions.size})", "المعاملات (${uiState.data.paymentTransactions.size})"),
                ),
                selectedIndex = selectedTab,
                onSelected = { selectedTab = it },
            )
        }
        if (selectedTab == 0) {
            if (uiState.data.financeAssessments.isEmpty()) {
                item(key = "empty_fin") {
                    EmptyStateView(
                        title = bi("No fee assessments", "لا توجد رسوم مسجلة"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            } else {
                items(uiState.data.financeAssessments, key = { it.id }) { item ->
                    SguEntityCard(
                        title = item.title,
                        subtitle = String.format(Locale.US, "%.2f %s", item.remainingAmount, item.currency),
                        trailing = { SguTagChip(text = bi(item.statusEnum.labelEn, item.statusEnum.labelAr)) },
                    )
                }
            }
        } else {
            if (uiState.data.paymentTransactions.isEmpty()) {
                item(key = "empty_tx") {
                    EmptyStateView(
                        title = bi("No transactions", "لا توجد معاملات"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            } else {
                items(uiState.data.paymentTransactions, key = { it.id }) { tx ->
                    SguEntityCard(
                        title = tx.providerTransactionId?.ifBlank { null } ?: tx.id,
                        subtitle = String.format(Locale.US, "%.2f %s • %s", tx.amount, tx.currency, tx.createdAt),
                        trailing = { SguTagChip(text = bi(tx.statusEnum.labelEn, tx.statusEnum.labelAr)) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun GeneralStaffViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Campus Notices", "إعلانات الجامعة"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        if (uiState.data.announcements.isEmpty()) {
            item(key = "empty_gen") {
                EmptyStateView(
                    title = bi("No announcements", "لا توجد إعلانات"),
                    description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                )
            }
        } else {
            items(uiState.data.announcements, key = { it.id }) { ann ->
                SguEntityCard(
                    title = if (uiState.isArabic) ann.titleAr else ann.titleEn,
                    subtitle = ann.timestamp,
                    onClick = { appState.navigateTo(SguRoute.AnnouncementDetail(ann.id)) },
                )
            }
        }
    }
}
