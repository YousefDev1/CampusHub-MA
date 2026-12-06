package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.features.services.ServicesViewModel
import com.sgu.app.core.model.ComplaintItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmDialog
import com.sgu.app.core.designsystem.components.feedback.SguInputDialog
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.features.services.TicketPriorityPill
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi

// ----------------------------------------------------------------------------
// 3. STUDENT AFFAIRS: Requests & Complaints Queue CRUD
// ----------------------------------------------------------------------------
@Composable
internal fun StudentAffairsSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    servicesViewModel: ServicesViewModel,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Requests, 1=Complaints
    var statusFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Open/Pending, 2=Done
    var query by remember { mutableStateOf("") }
    var rejectRequestId by remember { mutableStateOf<String?>(null) }
    var complaintAction by remember { mutableStateOf<Pair<ComplaintItem, RequestStatus>?>(null) }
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
            item(key = "offline_banner") { OfflineBanner() }
        }
        item(key = "tabs") {
            SguFilterChipRow(
                options = listOf(
                    bi("Requests (${uiState.data.adminRequests.size})", "الطلبات (${uiState.data.adminRequests.size})"),
                    bi("Complaints (${uiState.data.complaints.size})", "الشكاوى (${uiState.data.complaints.size})")
                ),
                selectedIndex = selectedTab,
                onSelected = { selectedTab = it; query = "" }
            )
        }
        item(key = "status_filter") {
            SguFilterChipRow(
                options = listOf(
                    bi("All", "الكل"),
                    bi("Active", "قيد المتابعة"),
                    bi("Closed", "مكتملة")
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it }
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search requests or complaints...", "ابحث في الطلبات أو الشكاوى...")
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
                            description = bi("Pull down to refresh requests.", "اسحب لتحت لتحديث الطلبات.")
                        )
                    }
                }
            } else {
                items(filteredRequests, key = { it.id }) { req ->
                    SguEntityCard(
                        title = if (uiState.isArabic) req.titleAr else req.titleEn,
                        subtitle = if (uiState.isArabic) req.requesterNameAr else req.requesterNameEn,
                        onClick = { appState.navigateTo(SguRoute.StaffRequestReview(req.id)) },
                        trailing = { SguTagChip(text = bi(req.status.labelEn, req.status.labelAr)) },
                        actions = {
                            if (req.status == RequestStatus.PENDING || req.status == RequestStatus.IN_REVIEW) {
                                TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.APPROVED) }) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" " + bi("Approve", "قبول"))
                                }
                                TextButton(onClick = { rejectRequestId = req.id }) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" " + bi("Reject", "رفض"))
                                }
                            } else if (req.status == RequestStatus.APPROVED) {
                                TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.COMPLETED) }) {
                                    Text(bi("Mark Completed", "إكمال الطلب"))
                                }
                            }
                            TextButton(onClick = { appState.navigateTo(SguRoute.StaffRequestReview(req.id)) }) {
                                Text(bi("Details", "التفاصيل"))
                            }
                        }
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
                            description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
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
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (comp.isAnonymous) {
                                    SguTagChip(
                                        text = bi("Anon", "مجهول"),
                                        containerColor = semantic.neutralContainer,
                                        contentColor = semantic.onNeutralContainer
                                    )
                                }
                                SguTagChip(text = bi(comp.status.labelEn, comp.status.labelAr))
                            }
                        },
                        actions = if (comp.status != RequestStatus.COMPLETED && comp.status != RequestStatus.REJECTED) {
                            {
                                TextButton(onClick = { complaintAction = comp to RequestStatus.COMPLETED }) {
                                    Text(bi("Resolve", "تم الحل"))
                                }
                                TextButton(onClick = { complaintAction = comp to RequestStatus.REJECTED }) {
                                    Text(bi("Dismiss", "رفض"))
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }

    rejectRequestId?.let { rid ->
        var note by remember { mutableStateOf("") }
        SguInputDialog(
            title = bi("Reject Request", "رفض الطلب"),
            value = note,
            onValueChange = { note = it },
            label = bi("Rejection reason", "سبب الرفض"),
            confirmLabel = bi("Reject", "رفض"),
            onConfirm = {
                servicesViewModel.updateRequestStatus(rid, RequestStatus.REJECTED, note.trim())
                rejectRequestId = null
            },
            onDismiss = { rejectRequestId = null }
        )
    }

    complaintAction?.let { (comp, nextStatus) ->
        var note by remember { mutableStateOf("") }
        val isResolve = nextStatus == RequestStatus.COMPLETED
        SguInputDialog(
            title = if (isResolve) bi("Resolve Complaint", "حل الشكوى") else bi("Dismiss Complaint", "إغلاق الشكوى"),
            value = note,
            onValueChange = { note = it },
            label = bi("Resolution note", "ملاحظة المعالجة"),
            confirmLabel = if (isResolve) bi("Resolve", "تم الحل") else bi("Dismiss", "إغلاق"),
            confirmEnabled = note.isNotBlank(),
            onConfirm = {
                servicesViewModel.updateComplaintStatus(comp.id, nextStatus, note.trim())
                complaintAction = null
            },
            onDismiss = { complaintAction = null }
        )
    }
}

// ----------------------------------------------------------------------------
// 4. ACADEMIC AFFAIRS: Publish Approved Grades & Requests
// ----------------------------------------------------------------------------
@Composable
internal fun AcademicAffairsSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    academicViewModel: AcademicViewModel,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) } // 0=Approved, 1=Published, 2=All
    var query by remember { mutableStateOf("") }
    var publishRow by remember { mutableStateOf<StudentGradeRow?>(null) }
    var batchCourse by remember { mutableStateOf<Pair<String, String>?>(null) }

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
    val publishableCoursePair = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows
            .firstOrNull { it.status == GradeStatus.APPROVED }
            ?.let { it.courseId to it.courseCode }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("Grade Publishing", "نشر الدرجات"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { appState.navigateTo(SguRoute.MyRequests) }) {
                    Text(bi("Requests Queue", "طلبات التسجيل"))
                }
            }
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") { OfflineBanner() }
        }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Ready (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})", "جاهزة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})"),
                    bi("Published (${uiState.data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }})", "منشورة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }})"),
                    bi("All", "الكل")
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it }
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search course or student...", "ابحث بالمقرر أو الطالب...")
            )
        }
        if (publishableCoursePair != null && statusFilter != 1) {
            item(key = "batch_publish") {
                val (cid, cCode) = publishableCoursePair
                SguOutlinedButton(
                    text = bi("Publish All $cCode Approved Grades", "نشر كل الدرجات المعتمدة لـ $cCode"),
                    onClick = { batchCourse = cid to cCode },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (filtered.isEmpty()) {
            item(key = "empty_pub") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No grades ready to publish", "لا توجد درجات جاهزة للنشر"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                    actions = if (row.status == GradeStatus.APPROVED) {
                        {
                            TextButton(onClick = { publishRow = row }) {
                                Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" " + bi("Publish", "نشر"))
                            }
                        }
                    } else null
                )
            }
        }
    }

    publishRow?.let { row ->
        SguConfirmDialog(
            title = bi("Publish Grade", "نشر الدرجة"),
            message = bi(
                "Publish ${row.letterGrade} for ${row.studentNameEn} (${row.courseCode}) to student transcript?",
                "نشر تقدير ${row.letterGrade} للطالب ${row.studentNameAr} (${row.courseCode})؟"
            ),
            confirmLabel = bi("Publish", "نشر"),
            onConfirm = {
                academicViewModel.publishGrade(row.id)
                publishRow = null
            },
            onDismiss = { publishRow = null }
        )
    }

    batchCourse?.let { (cid, cCode) ->
        SguConfirmDialog(
            title = bi("Batch Publish Grades", "نشر جماعي للدرجات"),
            message = bi(
                "Publish all approved grades for $cCode to student transcripts?",
                "نشر جميع الدرجات المعتمدة لمقرر $cCode؟"
            ),
            confirmLabel = bi("Publish All", "نشر الكل"),
            onConfirm = {
                academicViewModel.batchUpdateGrades(cid, GradeStatus.PUBLISHED)
                batchCourse = null
            },
            onDismiss = { batchCourse = null }
        )
    }
}

// ----------------------------------------------------------------------------
// 5. DEPT HEAD: Approve or Return Submitted Grades
// ----------------------------------------------------------------------------
@Composable
internal fun DeptHeadSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    academicViewModel: AcademicViewModel,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) } // 0=Submitted, 1=Approved, 2=All
    var query by remember { mutableStateOf("") }
    var approveRow by remember { mutableStateOf<StudentGradeRow?>(null) }
    var returnRow by remember { mutableStateOf<StudentGradeRow?>(null) }
    var batchApproveCourse by remember { mutableStateOf<Pair<String, String>?>(null) }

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
    val submittableCoursePair = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows
            .firstOrNull { it.status == GradeStatus.SUBMITTED }
            ?.let { it.courseId to it.courseCode }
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
            item(key = "offline_banner") { OfflineBanner() }
        }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Pending (${uiState.data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }})", "بانتظار الاعتماد (${uiState.data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }})"),
                    bi("Approved (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})", "معتمدة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})"),
                    bi("All", "الكل")
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it }
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search course or student...", "ابحث بالمقرر أو الطالب...")
            )
        }
        if (submittableCoursePair != null && statusFilter != 1) {
            item(key = "batch_approve") {
                val (cid, cCode) = submittableCoursePair
                SguOutlinedButton(
                    text = bi("Approve All $cCode Submitted Grades", "اعتماد كل درجات $cCode المرسلة"),
                    onClick = { batchApproveCourse = cid to cCode },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (queue.isEmpty()) {
            item(key = "empty_app") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No pending grade approvals", "لا توجد درجات بانتظار الاعتماد"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(queue, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                    actions = if (row.status == GradeStatus.SUBMITTED) {
                        {
                            TextButton(onClick = { approveRow = row }) {
                                Text(bi("Approve", "اعتماد"))
                            }
                            TextButton(onClick = { returnRow = row }) {
                                Text(bi("Return", "إرجاع"))
                            }
                        }
                    } else null
                )
            }
        }
    }

    approveRow?.let { row ->
        SguConfirmDialog(
            title = bi("Approve Grade", "اعتماد الدرجة"),
            message = bi(
                "Approve ${row.letterGrade} for ${row.studentNameEn} (${row.courseCode})?",
                "اعتماد تقدير ${row.letterGrade} للطالب ${row.studentNameAr} (${row.courseCode})؟"
            ),
            confirmLabel = bi("Approve", "اعتماد"),
            onConfirm = {
                academicViewModel.approveGrade(row.id)
                approveRow = null
            },
            onDismiss = { approveRow = null }
        )
    }

    returnRow?.let { row ->
        var reason by remember(row.id) { mutableStateOf("") }
        SguInputDialog(
            title = bi("Return Grade to Instructor", "إرجاع الدرجة للمحاضر"),
            value = reason,
            onValueChange = { reason = it },
            label = bi("Return reason", "سبب الإرجاع"),
            confirmLabel = bi("Return", "إرجاع"),
            onConfirm = {
                academicViewModel.rejectGradeToDraft(row.id, reason.trim())
                returnRow = null
            },
            onDismiss = { returnRow = null }
        )
    }

    batchApproveCourse?.let { (cid, cCode) ->
        SguConfirmDialog(
            title = bi("Batch Approve Grades", "اعتماد جماعي للدرجات"),
            message = bi(
                "Approve all submitted grades for $cCode?",
                "اعتماد جميع الدرجات المرسلة لمقرر $cCode؟"
            ),
            confirmLabel = bi("Approve All", "اعتماد الكل"),
            onConfirm = {
                academicViewModel.batchUpdateGrades(cid, GradeStatus.APPROVED)
                batchApproveCourse = null
            },
            onDismiss = { batchApproveCourse = null }
        )
    }
}

// ----------------------------------------------------------------------------
// 6. SUPPORT AGENT: Support Tickets Reply & Status CRUD
// ----------------------------------------------------------------------------
@Composable
internal fun SupportSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    servicesViewModel: ServicesViewModel,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) } // 0=Open, 1=In Progress, 2=Resolved, 3=All
    var query by remember { mutableStateOf("") }
    var replyTicketId by remember { mutableStateOf<String?>(null) }
    var resolveTicketId by remember { mutableStateOf<String?>(null) }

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
            item(key = "offline_banner") { OfflineBanner() }
        }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Open (${uiState.data.supportTickets.count { it.status == TicketStatus.OPEN }})", "مفتوحة (${uiState.data.supportTickets.count { it.status == TicketStatus.OPEN }})"),
                    bi("Active (${uiState.data.supportTickets.count { it.status == TicketStatus.IN_PROGRESS }})", "جارية (${uiState.data.supportTickets.count { it.status == TicketStatus.IN_PROGRESS }})"),
                    bi("Resolved", "تم حلها"),
                    bi("All", "الكل")
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it }
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search tickets...", "ابحث في التذاكر...")
            )
        }
        if (filteredTickets.isEmpty()) {
            item(key = "empty_tkt") {
                when {
                    uiState.data.supportTickets.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No support tickets found", "لا توجد تذاكر دعم"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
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
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TicketPriorityPill(priority = ticket.priority)
                            SguTagChip(text = bi(ticket.status.labelEn, ticket.status.labelAr))
                        }
                    },
                    actions = {
                        TextButton(onClick = { replyTicketId = ticket.id }) {
                            Icon(Icons.AutoMirrored.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(" " + bi("Reply", "رد"))
                        }
                        if (ticket.status == TicketStatus.OPEN) {
                            TextButton(onClick = { servicesViewModel.updateTicketStatus(ticket.id, TicketStatus.IN_PROGRESS) }) {
                                Text(bi("In Progress", "قيد المعالجة"))
                            }
                        }
                        if (ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED) {
                            TextButton(onClick = { resolveTicketId = ticket.id }) {
                                Text(bi("Resolve", "تم الحل"))
                            }
                        }
                    }
                )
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
            confirmEnabled = replyText.isNotBlank(),
            onConfirm = {
                servicesViewModel.replyToSupportTicket(tid, replyText.trim())
                replyTicketId = null
            },
            onDismiss = { replyTicketId = null }
        )
    }

    resolveTicketId?.let { tid ->
        SguConfirmDialog(
            title = bi("Resolve Support Ticket", "إغلاق تذكرة الدعم"),
            message = bi("Mark ticket $tid as resolved?", "هل تريد تحديد التذكرة $tid كمحلولة؟"),
            confirmLabel = bi("Resolve", "تم الحل"),
            onConfirm = {
                servicesViewModel.updateTicketStatus(tid, TicketStatus.RESOLVED)
                resolveTicketId = null
            },
            onDismiss = { resolveTicketId = null }
        )
    }
}
