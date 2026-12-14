package com.sgu.app.features.academic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.AttendanceExcuse
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.CourseStudent
import com.sgu.app.core.model.ExcuseStatus
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstructorAttendanceScreen(
    isArabic: Boolean,
    timetable: List<TimetableEntry>,
    roster: List<CourseStudent>,
    excuses: List<AttendanceExcuse>,
    isLoadingRoster: Boolean,
    isMutating: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onLoadRoster: (String) -> Unit,
    onSaveSession: (classSessionId: String, records: List<Pair<String, AttendanceStatus>>, remarks: String?) -> Unit,
    onApproveExcuse: (String) -> Unit,
    onRejectExcuse: (String) -> Unit,
    onBack: () -> Unit,
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedSessionId by rememberSaveable { mutableStateOf(timetable.firstOrNull()?.id.orEmpty()) }
    var sessionRemarks by rememberSaveable { mutableStateOf("") }
    var showPendingOnly by rememberSaveable { mutableStateOf(true) }
    val statusMap = remember(selectedSessionId) { mutableStateMapOf<String, AttendanceStatus>() }

    val selectedSession = timetable.firstOrNull { it.id == selectedSessionId } ?: timetable.firstOrNull()

    LaunchedEffect(selectedSession?.offeringId, selectedSession?.courseId) {
        val targetOffering = selectedSession?.offeringId?.ifBlank { selectedSession.courseId }.orEmpty()
        if (targetOffering.isNotBlank()) {
            onLoadRoster(targetOffering)
        }
    }

    LaunchedEffect(roster) {
        roster.forEach { student ->
            if (student.id !in statusMap) {
                statusMap[student.id] = student.attendanceStatus
            }
        }
    }

    Scaffold(
        topBar = {
            SguTopBar(
                title = if (isArabic) "الحضور والأعذار" else "Attendance & Excuses",
                subtitle = if (isArabic) "تسجيل حضور الجلسات ومراجعة الأعذار" else "Take session attendance & review excuses",
                onBack = onBack,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            val pendingCount = excuses.count { it.status == ExcuseStatus.PENDING }
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = if (isArabic) "تسجيل الحضور" else "Take Attendance",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = if (isArabic) "الأعذار ($pendingCount)" else "Excuses ($pendingCount)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                )
            }

            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (selectedTab == 0) {
                    TakeAttendanceTab(
                        isArabic = isArabic,
                        timetable = timetable,
                        selectedSession = selectedSession,
                        roster = roster,
                        statusMap = statusMap,
                        remarks = sessionRemarks,
                        isLoadingRoster = isLoadingRoster,
                        isMutating = isMutating,
                        onSelectSession = { selectedSessionId = it.id },
                        onRemarksChange = { sessionRemarks = it },
                        onSetStatus = { studentId, status -> statusMap[studentId] = status },
                        onSave = {
                            val sessionId = selectedSession?.id ?: return@TakeAttendanceTab
                            val records = roster.map { s -> s.id to (statusMap[s.id] ?: AttendanceStatus.PRESENT) }
                            onSaveSession(sessionId, records, sessionRemarks.trim().takeIf { it.isNotBlank() })
                        },
                    )
                } else {
                    ExcuseReviewTab(
                        isArabic = isArabic,
                        excuses = excuses,
                        showPendingOnly = showPendingOnly,
                        isMutating = isMutating,
                        onToggleFilter = { showPendingOnly = it },
                        onApprove = onApproveExcuse,
                        onReject = onRejectExcuse,
                    )
                }
            }
        }
    }
}

@Composable
private fun TakeAttendanceTab(
    isArabic: Boolean,
    timetable: List<TimetableEntry>,
    selectedSession: TimetableEntry?,
    roster: List<CourseStudent>,
    statusMap: Map<String, AttendanceStatus>,
    remarks: String,
    isLoadingRoster: Boolean,
    isMutating: Boolean,
    onSelectSession: (TimetableEntry) -> Unit,
    onRemarksChange: (String) -> Unit,
    onSetStatus: (String, AttendanceStatus) -> Unit,
    onSave: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(SguSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.md),
    ) {
        if (timetable.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.EventAvailable,
                    title = if (isArabic) "لا توجد جلسات دراسية" else "No class sessions",
                    description = if (isArabic) "اسحب للأسفل لتحديث جدول جلساتك." else "Pull down to refresh your assigned class sessions.",
                )
            }
            return@LazyColumn
        }

        item {
            Text(
                text = if (isArabic) "اختر الجلسة الدراسية" else "Select Class Session",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                items(timetable, key = { it.id }) { session ->
                    val label = buildString {
                        if (session.courseCode.isNotBlank()) append(session.courseCode).append(" · ")
                        append(if (isArabic) session.dayOfWeekAr else session.dayOfWeekEn)
                        if (session.startTime.isNotBlank()) append(" ").append(session.startTime)
                    }
                    FilterChip(
                        selected = session.id == selectedSession?.id,
                        onClick = { onSelectSession(session) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    )
                }
            }
        }

        if (isLoadingRoster) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator()
                }
            }
        } else if (roster.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.FactCheck,
                    title = if (isArabic) "قائمة الطلاب فارغة" else "No enrolled students",
                    description = if (isArabic) "لم يتم العثور على طلاب مسجلين لهذه الشعبة." else "No students were returned for this offering roster.",
                )
            }
        } else {
            items(roster, key = { it.id }) { student ->
                val currentStatus = statusMap[student.id] ?: AttendanceStatus.PRESENT
                SguCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) student.nameAr.ifBlank { student.nameEn } else student.nameEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (student.universityId.isNotBlank()) {
                                    Text(
                                        text = student.universityId,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            StatusBadge(
                                status = when (currentStatus) {
                                    AttendanceStatus.PRESENT -> SguStatus.Approved
                                    AttendanceStatus.LATE -> SguStatus.Pending
                                    AttendanceStatus.EXCUSED -> SguStatus.Submitted
                                    AttendanceStatus.ABSENT -> SguStatus.Rejected
                                },
                                label = if (isArabic) currentStatus.labelAr else currentStatus.labelEn,
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)) {
                            items(AttendanceStatus.entries, key = { it.name }) { status ->
                                FilterChip(
                                    selected = currentStatus == status,
                                    onClick = { onSetStatus(student.id, status) },
                                    label = { Text(if (isArabic) status.labelAr else status.labelEn) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = remarks,
                    onValueChange = onRemarksChange,
                    label = { Text(if (isArabic) "ملاحظات الجلسة (اختياري)" else "Session Remarks (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
            }

            item {
                Button(
                    onClick = onSave,
                    enabled = !isMutating && roster.isNotEmpty() && selectedSession != null,
                    modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(
                        text = if (isMutating) {
                            if (isArabic) "جارٍ الحفظ..." else "Saving..."
                        } else {
                            if (isArabic) "حفظ حضور الجلسة (${roster.size})" else "Save Attendance (${roster.size})"
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ExcuseReviewTab(
    isArabic: Boolean,
    excuses: List<AttendanceExcuse>,
    showPendingOnly: Boolean,
    isMutating: Boolean,
    onToggleFilter: (Boolean) -> Unit,
    onApprove: (String) -> Unit,
    onReject: (String) -> Unit,
) {
    val filtered = remember(excuses, showPendingOnly) {
        if (showPendingOnly) excuses.filter { it.status == ExcuseStatus.PENDING } else excuses
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(SguSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.md),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                FilterChip(
                    selected = showPendingOnly,
                    onClick = { onToggleFilter(true) },
                    label = { Text(if (isArabic) "قيد الانتظار" else "Pending") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
                FilterChip(
                    selected = !showPendingOnly,
                    onClick = { onToggleFilter(false) },
                    label = { Text(if (isArabic) "الكل (${excuses.size})" else "All (${excuses.size})") },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.FactCheck,
                    title = if (isArabic) "لا توجد أعذار غياب" else "No attendance excuses",
                    description = if (isArabic) "لا توجد طلبات أعذار مطابقة للفلتر الحالي." else "No excuse requests match the selected filter.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { excuse ->
                SguCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isArabic) excuse.studentNameAr.ifBlank { excuse.studentNameEn.ifBlank { excuse.studentId } }
                                    else excuse.studentNameEn.ifBlank { excuse.studentId },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                val subtitle = listOfNotNull(
                                    excuse.courseCode.takeIf { it.isNotBlank() },
                                    excuse.sessionDate.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            StatusBadge(
                                status = when (excuse.status) {
                                    ExcuseStatus.PENDING -> SguStatus.Pending
                                    ExcuseStatus.APPROVED -> SguStatus.Approved
                                    ExcuseStatus.REJECTED -> SguStatus.Rejected
                                },
                                label = if (isArabic) excuse.status.labelAr else excuse.status.labelEn,
                            )
                        }

                        if (excuse.reason.isNotBlank()) {
                            Text(
                                text = excuse.reason,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }

                        if (excuse.status == ExcuseStatus.PENDING) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                            ) {
                                OutlinedButton(
                                    onClick = { onReject(excuse.id) },
                                    enabled = !isMutating,
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = null)
                                    Text(
                                        text = if (isArabic) "رفض" else "Reject",
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                                Button(
                                    onClick = { onApprove(excuse.id) },
                                    enabled = !isMutating,
                                    colors = ButtonDefaults.buttonColors(containerColor = SguTheme.extendedColors.success),
                                    modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                                    Text(
                                        text = if (isArabic) "موافقة" else "Approve",
                                        modifier = Modifier.padding(start = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
