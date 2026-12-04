package com.sgu.app.ui.screens.roles

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.AnnouncementsEventsViewModel

import com.sgu.app.feature.services.ServicesViewModel
import com.sgu.app.feature.admin.AdminViewModel

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.academic.AcademicViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.sgu.app.ui.components.inputs.SguTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.RequestStatus
import com.sgu.app.model.TicketStatus
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.buttons.SguPrimaryButton
import com.sgu.app.ui.components.cards.SguSurfaceCard
import com.sgu.app.ui.components.cards.SguCardVariant
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.feedback.SguInputDialog
import com.sgu.app.ui.components.inputs.SguFilterChipRow
import com.sgu.app.ui.components.feedback.SguConfirmDialog
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.inputs.SguSearchBar
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

@Composable
internal fun StudentAffairsSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Requests, 1=Complaints
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Student Affairs Queue", "طلبات وشكاوى الطلاب"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        item(key = "tabs") {
            SguFilterChipRow(
                    options = listOf(
                    bi("Requests (${uiState.data.adminRequests.size})", "الطلبات (${uiState.data.adminRequests.size})"),
                    bi("Complaints (${uiState.data.complaints.size})", "الشكاوى (${uiState.data.complaints.size})")
                ),
                selectedIndex = selectedTab,
                onSelected = { selectedTab = it }
            )
        }
        if (selectedTab == 0) {
            if (uiState.data.adminRequests.isEmpty()) {
                item(key = "empty_req") {
                    if (uiState.isOffline) {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    } else {
                        EmptyStateView(
                            title = bi("No requests", "لا توجد طلبات"),
                            description = bi("Pull down to refresh requests.", "اسحب لتحت لتحديث الطلبات.")
                        )
                    }
                }
            } else {
                items(uiState.data.adminRequests, key = { it.id }) { req ->
                    SguSurfaceCard(variant = SguCardVariant.Outlined) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SguSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (uiState.isArabic) req.titleAr else req.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                SguTagChip(text = bi(req.status.labelEn, req.status.labelAr))
                            }
                            Text(
                                text = if (uiState.isArabic) req.requesterNameAr else req.requesterNameEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)) {
                                if (req.status == RequestStatus.PENDING || req.status == RequestStatus.IN_REVIEW) {
                                    TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.APPROVED) }) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" " + bi("Approve", "قبول"))
                                    }
                                    TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.REJECTED) }) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" " + bi("Reject", "رفض"))
                                    }
                                } else if (req.status == RequestStatus.APPROVED) {
                                    TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.COMPLETED) }) {
                                        Text(bi("Mark Completed", "إكمال الطلب"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (uiState.data.complaints.isEmpty()) {
                item(key = "empty_comp") {
                    if (uiState.isOffline) {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    } else {
                        EmptyStateView(
                            title = bi("No complaints", "لا توجد شكاوى"),
                            description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                        )
                    }
                }
            } else {
                items(uiState.data.complaints, key = { it.id }) { comp ->
                    SguSurfaceCard(variant = SguCardVariant.Outlined) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SguSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (uiState.isArabic) comp.subjectAr else comp.subjectEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                SguTagChip(text = bi(comp.status.labelEn, comp.status.labelAr))
                            }
                            if (comp.status != RequestStatus.COMPLETED && comp.status != RequestStatus.REJECTED) {
                                Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)) {
                                    TextButton(onClick = { servicesViewModel.updateComplaintStatus(comp.id, RequestStatus.COMPLETED, null) }) {
                                        Text(bi("Resolve", "تم الحل"))
                                    }
                                    TextButton(onClick = { servicesViewModel.updateComplaintStatus(comp.id, RequestStatus.REJECTED, null) }) {
                                        Text(bi("Reject", "رفض"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------
// 4. ACADEMIC AFFAIRS: Publish Approved Grades
// ----------------------------------------------------------------------------
@Composable
internal fun AcademicAffairsSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    val publishable = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows.filter { it.status == GradeStatus.APPROVED || it.status == GradeStatus.PUBLISHED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Grade Publishing", "نشر الدرجات"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        if (publishable.isEmpty()) {
            item(key = "empty_pub") {
                if (uiState.isOffline) {
                    OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                } else {
                    EmptyStateView(
                        title = bi("No grades ready to publish", "لا توجد درجات جاهزة للنشر"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(publishable, key = { it.id }) { row ->
                SguSurfaceCard(variant = SguCardVariant.Outlined) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SguSpacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${row.totalScore.toInt()} (${row.letterGrade}) • ${bi(row.status.labelEn, row.status.labelAr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (row.status == GradeStatus.APPROVED) {
                            TextButton(onClick = { academicViewModel.publishGrade(row.id) }) {
                                Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" " + bi("Publish", "نشر"))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------
// 5. DEPT HEAD: Approve or Return Submitted Grades
// ----------------------------------------------------------------------------
@Composable
internal fun DeptHeadSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    val queue = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows.filter { it.status == GradeStatus.SUBMITTED || it.status == GradeStatus.APPROVED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Grade Approvals", "اعتماد الدرجات"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        if (queue.isEmpty()) {
            item(key = "empty_app") {
                if (uiState.isOffline) {
                    OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                } else {
                    EmptyStateView(
                        title = bi("No pending grade approvals", "لا توجد درجات بانتظار الاعتماد"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(queue, key = { it.id }) { row ->
                SguSurfaceCard(variant = SguCardVariant.Outlined) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SguSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.xs)
                    ) {
                        Text(
                            text = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${row.totalScore.toInt()} (${row.letterGrade}) • ${bi(row.status.labelEn, row.status.labelAr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (row.status == GradeStatus.SUBMITTED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)) {
                                TextButton(onClick = { academicViewModel.approveGrade(row.id) }) {
                                    Text(bi("Approve", "اعتماد"))
                                }
                                TextButton(onClick = { academicViewModel.rejectGradeToDraft(row.id, "Returned for review") }) {
                                    Text(bi("Return", "إرجاع"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------
// 6. SUPPORT AGENT: Support Tickets Reply & Status CRUD
// ----------------------------------------------------------------------------
@Composable
internal fun SupportSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var replyTicketId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Support Tickets", "تذاكر الدعم الفني"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        if (uiState.data.supportTickets.isEmpty()) {
            item(key = "empty_tkt") {
                if (uiState.isOffline) {
                    OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                } else {
                    EmptyStateView(
                        title = bi("No support tickets", "لا توجد تذاكر دعم"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(uiState.data.supportTickets, key = { it.id }) { ticket ->
                SguSurfaceCard(variant = SguCardVariant.Outlined) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SguSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (uiState.isArabic) ticket.subjectAr else ticket.subjectEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            SguTagChip(text = bi(ticket.status.labelEn, ticket.status.labelAr))
                        }
                        Text(
                            text = if (uiState.isArabic) ticket.requesterNameAr else ticket.requesterNameEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)) {
                            TextButton(onClick = { replyTicketId = ticket.id }) {
                                Icon(Icons.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" " + bi("Reply", "رد"))
                            }
                            if (ticket.status == TicketStatus.OPEN) {
                                TextButton(onClick = { servicesViewModel.updateTicketStatus(ticket.id, TicketStatus.IN_PROGRESS) }) {
                                    Text(bi("In Progress", "قيد المعالجة"))
                                }
                            }
                            if (ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED) {
                                TextButton(onClick = { servicesViewModel.updateTicketStatus(ticket.id, TicketStatus.RESOLVED) }) {
                                    Text(bi("Resolve", "تم الحل"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    replyTicketId?.let { tid ->
        var replyText by remember { mutableStateOf("") }
        SguInputDialog(
            title = bi("Reply to Ticket", "الرد على التذكرة"),
            value = replyText,
            onValueChange = { replyText = it },
            label = bi("Your reply", "اكتب ردك"),
            confirmLabel = bi("Send", "إرسال"),
            onConfirm = {
                servicesViewModel.replyToSupportTicket(tid, replyText.trim())
                replyTicketId = null
            },
            onDismiss = { replyTicketId = null }
        )
    }
}
