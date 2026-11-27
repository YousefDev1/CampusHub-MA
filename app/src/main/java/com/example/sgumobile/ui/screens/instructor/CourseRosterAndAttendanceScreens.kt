package com.example.sgumobile.ui.screens.instructor

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sgumobile.model.AttendanceStatus
import com.example.sgumobile.model.CourseStudent
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.SearchNoResultsView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi
import java.util.Locale

/**
 * Module O – Course Roster (Student List per course with attendance %, current score, quick message button).
 */
@Composable
fun CourseRosterScreen(
    courseId: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val isAllowed = uiState.currentUser.role.canManageGrades
    val course = remember(courseId, uiState.data.courses) {
        uiState.data.courses.firstOrNull { it.id == courseId }
    }
    var query by remember { mutableStateOf("") }
    var filterIndex by remember { mutableIntStateOf(0) }

    val filterLabels = listOf(
        bi("All students", "جميع الطلاب"),
        bi("At risk (<85%)", "بحاجة لمتابعة (<85%)"),
        bi("Present", "حاضر"),
        bi("Absent / late", "غائب / متأخر")
    )

    val students = uiState.data.courseStudents
    val filteredStudents = remember(students, query, filterIndex) {
        students.filter { student ->
            val matchesQuery = query.isBlank() ||
                student.nameEn.contains(query, ignoreCase = true) ||
                student.nameAr.contains(query, ignoreCase = true) ||
                student.universityId.contains(query, ignoreCase = true) ||
                student.email.contains(query, ignoreCase = true)
            val matchesFilter = when (filterIndex) {
                1 -> student.attendanceRate < 85
                2 -> student.attendanceStatus == AttendanceStatus.PRESENT
                3 -> student.attendanceStatus == AttendanceStatus.ABSENT ||
                    student.attendanceStatus == AttendanceStatus.LATE
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val avgAttendance = if (students.isNotEmpty()) students.map { it.attendanceRate }.average().toInt() else 0
    val avgScore = if (students.isNotEmpty()) students.map { it.currentScore }.average() else 0.0

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Course roster", "قائمة طلاب المقرر"),
        subtitle = course?.let { "${it.code} · ${bi(it.nameEn, it.nameAr)}" },
        appState = appState,
        uiState = uiState,
        actions = {
            if (course != null) {
                IconButton(
                    onClick = { appState.navigateTo(CampusRoute.MarkAttendance(course.id)) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.FactCheck,
                        contentDescription = bi("Mark attendance", "تسجيل الحضور")
                    )
                }
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && students.isEmpty(),
            isOffline = uiState.isOffline && students.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = students.isEmpty(),
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No enrolled students", "لا يوجد طلاب مسجلون"),
            emptyDescription = bi(
                "Students enrolled in this section will appear here.",
                "سيظهر الطلاب المسجلون في هذه الشعبة هنا."
            ),
            onRetry = { appState.refreshFromBackend() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.screenVertical
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    InlineBannerFeedback(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Course Roster KPI Strip
                item {
                    GlassCard(
                        intensity = GlassIntensity.Hero,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            RosterKpiColumn(
                                label = bi("Enrolled", "المسجلون"),
                                value = "${students.size}",
                                modifier = Modifier.weight(1f)
                            )
                            RosterKpiColumn(
                                label = bi("Avg attendance", "متوسط الحضور"),
                                value = "$avgAttendance%",
                                modifier = Modifier.weight(1f)
                            )
                            RosterKpiColumn(
                                label = bi("Avg score", "متوسط الدرجات"),
                                value = String.format(Locale.US, "%.1f%%", avgScore),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (course != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusPrimaryButton(
                                    text = bi("Mark attendance", "تسجيل الحضور"),
                                    onClick = { appState.navigateTo(CampusRoute.MarkAttendance(course.id)) },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = bi("Enter grades", "رصد الدرجات"),
                                    onClick = { appState.navigateTo(CampusRoute.GradeEntry(course.id)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Search & Filters
                item {
                    CampusSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = bi("Search by name, ID, or email...", "ابحث بالاسم أو الرقم الجامعي...")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = filterLabels,
                        selectedIndex = filterIndex,
                        onSelected = { filterIndex = it }
                    )
                }

                if (filteredStudents.isEmpty()) {
                    item {
                        SearchNoResultsView(
                            query = query.ifBlank { filterLabels[filterIndex] },
                            onClearSearch = {
                                query = ""
                                filterIndex = 0
                            }
                        )
                    }
                } else {
                    items(filteredStudents, key = { it.id }) { student ->
                        RosterStudentRowCard(
                            student = student,
                            onMessageClick = {
                                appState.startNewConversation(student.id, "") { convId ->
                                    if (!convId.isNullOrBlank()) {
                                        appState.navigateTo(CampusRoute.ChatRoom(convId))
                                    }
                                }
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun RosterKpiColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            style = CampusTextStyles.tabularMetric,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun RosterStudentRowCard(
    student: CourseStudent,
    onMessageClick: () -> Unit
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val isAtRisk = student.attendanceRate < 80
    val attendanceColor = when {
        student.attendanceRate >= 85 -> extended.success
        student.attendanceRate >= 75 -> extended.warning
        else -> scheme.error
    }
    val attendanceIcon = when {
        student.attendanceRate >= 85 -> Icons.Filled.CheckCircle
        student.attendanceRate >= 75 -> Icons.Filled.Schedule
        else -> Icons.Filled.Warning
    }

    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampusAvatar(initials = student.avatarInitials, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(student.nameEn, student.nameAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${student.universityId} · ${student.email}",
                    style = CampusTextStyles.tabularLabel,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onMessageClick,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Chat,
                    contentDescription = bi("Message ${student.nameEn}", "مراسلة ${student.nameAr}"),
                    tint = scheme.secondary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = scheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = attendanceIcon,
                    contentDescription = null,
                    tint = attendanceColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = bi("Attendance ${student.attendanceRate}%", "الحضور ${student.attendanceRate}%"),
                    style = CampusTextStyles.tabularBody.copy(
                        fontWeight = if (isAtRisk) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = attendanceColor
                )
            }
            Text(
                text = bi(
                    "Score ${String.format(Locale.US, "%.1f", student.currentScore)}",
                    "الدرجة ${String.format(Locale.US, "%.1f", student.currentScore)}"
                ),
                style = CampusTextStyles.tabularBody,
                color = scheme.onSurface
            )
            AttendanceStatusPill(status = student.attendanceStatus)
        }
    }
}

/**
 * Module O – Attendance Management (select session date/topic, tap per-student status chip,
 * bulk "Mark all present", Save session via appState.saveAttendanceSession).
 */
@Composable
fun MarkAttendanceScreen(
    courseId: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val isAllowed = uiState.currentUser.role.canManageGrades
    val course = remember(courseId, uiState.data.courses) {
        uiState.data.courses.firstOrNull { it.id == courseId }
    }
    val effectiveCourseId = course?.id ?: courseId

    val isAr = uiState.isArabic
    val dateOptions = remember(isAr) {
        val locale = if (isAr) java.util.Locale("ar") else java.util.Locale.US
        val fmt = java.text.SimpleDateFormat("MMM dd, yyyy", locale)
        val cal = java.util.Calendar.getInstance()
        val today = fmt.format(cal.time)
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val minus1 = fmt.format(cal.time)
        cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        val minus2 = fmt.format(cal.time)
        listOf(
            if (isAr) "$today (اليوم)" else "$today (Today)",
            minus1,
            minus2
        )
    }
    var selectedDateIndex by remember { mutableIntStateOf(0) }
    var sessionTopic by remember { mutableStateOf("") }
    var topicError by remember { mutableStateOf<String?>(null) }

    val roster = uiState.data.courseStudents
    val presentCount = roster.count { it.attendanceStatus == AttendanceStatus.PRESENT }
    val absentCount = roster.count { it.attendanceStatus == AttendanceStatus.ABSENT }
    val lateCount = roster.count { it.attendanceStatus == AttendanceStatus.LATE }
    val excusedCount = roster.count { it.attendanceStatus == AttendanceStatus.EXCUSED }

    val courseSessions = remember(uiState.data.attendanceRecords, effectiveCourseId) {
        uiState.data.attendanceRecords.filter { it.courseId == effectiveCourseId }
    }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Mark attendance", "تسجيل الحضور"),
        subtitle = course?.let { "${it.code} · ${bi(it.nameEn, it.nameAr)}" },
        appState = appState,
        uiState = uiState,
        actions = {
            if (course != null) {
                IconButton(
                    onClick = { appState.navigateTo(CampusRoute.GradeEntry(course.id)) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Grade,
                        contentDescription = bi("Open course grades", "فتح درجات المقرر")
                    )
                }
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && roster.isEmpty(),
            isOffline = uiState.isOffline && roster.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = roster.isEmpty(),
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No students in section", "لا يوجد طلاب في الشعبة"),
            emptyDescription = bi(
                "Roster records will appear here once enrollment closes.",
                "ستظهر سجلات الطلاب هنا عند اكتمال التسجيل."
            ),
            onRetry = { appState.refreshFromBackend() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.screenVertical
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    InlineBannerFeedback(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Session Date & Topic Card
                item {
                    val glassColors = GlassTheme.colors
                    GlassCard(
                        intensity = GlassIntensity.Regular,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = bi("Session details", "بيانات الجلسة"),
                            style = MaterialTheme.typography.titleMedium,
                            color = glassColors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = bi("Session date", "تاريخ الجلسة"),
                            style = MaterialTheme.typography.labelMedium,
                            color = glassColors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        CampusFilterChipRow(
                            options = dateOptions,
                            selectedIndex = selectedDateIndex,
                            onSelected = { selectedDateIndex = it }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CampusTextField(
                            value = sessionTopic,
                            onValueChange = {
                                sessionTopic = it
                                topicError = null
                            },
                            label = bi("Session topic", "موضوع الجلسة"),
                            placeholder = bi("e.g., Lab 07 – Compose Testing", "مثال: معمل ٠٧ – اختبار الواجهات"),
                            errorText = topicError
                        )
                    }
                }

                // Live Count Summary + Bulk Mark All Present
                item {
                    val extended = CampusTheme.extendedColors
                    val scheme = MaterialTheme.colorScheme
                    GlassCard(
                        intensity = GlassIntensity.Hero,
                        accentGlow = scheme.secondary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AttendanceCountChip(
                                label = bi("Present", "حاضر"),
                                count = presentCount,
                                icon = Icons.Filled.CheckCircle,
                                tint = extended.success
                            )
                            AttendanceCountChip(
                                label = bi("Late", "متأخر"),
                                count = lateCount,
                                icon = Icons.Filled.Schedule,
                                tint = extended.warning
                            )
                            AttendanceCountChip(
                                label = bi("Excused", "بعذر"),
                                count = excusedCount,
                                icon = Icons.Filled.EventAvailable,
                                tint = extended.info
                            )
                            AttendanceCountChip(
                                label = bi("Absent", "غائب"),
                                count = absentCount,
                                icon = Icons.Filled.Cancel,
                                tint = scheme.error
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        CampusSecondaryButton(
                            text = bi("Mark all present", "تحديد الجميع كحاضر"),
                            onClick = {
                                roster.forEach { student ->
                                    appState.markStudentAttendance(
                                        courseId = effectiveCourseId,
                                        studentId = student.id,
                                        status = AttendanceStatus.PRESENT
                                    )
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Student Attendance Rows
                item {
                    InstructorSectionHeader(
                        title = bi("Students (${roster.size})", "الطلاب (${roster.size})")
                    )
                }

                items(roster, key = { it.id }) { student ->
                    AttendanceStudentCard(
                        student = student,
                        onSelectStatus = { status ->
                            appState.markStudentAttendance(
                                courseId = effectiveCourseId,
                                studentId = student.id,
                                status = status
                            )
                        }
                    )
                }

                // Save Session Action
                item {
                    GlassSurface(
                        intensity = GlassIntensity.Thick,
                        shape = GlassShapes.card,
                        elevation = GlassElevation.card,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = bi(
                                    "$presentCount present · $lateCount late · $excusedCount excused · $absentCount absent",
                                    "$presentCount حاضر · $lateCount متأخر · $excusedCount بعذر · $absentCount غائب"
                                ),
                                style = CampusTextStyles.tabularLabel,
                                color = GlassTheme.colors.textSecondary
                            )
                            CampusPrimaryButton(
                                text = bi("Save attendance session", "حفظ جلسة الحضور"),
                                onClick = {
                                    if (sessionTopic.isBlank()) {
                                        topicError = bi(
                                            "Enter a session topic before saving.",
                                            "يرجى إدخال موضوع الجلسة قبل الحفظ.",
                                            uiState.isArabic
                                        )
                                    } else {
                                        roster.forEach { student ->
                                            appState.markStudentAttendance(
                                                courseId = effectiveCourseId,
                                                studentId = student.id,
                                                status = student.attendanceStatus
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Recent Saved Sessions for this Course
                if (courseSessions.isNotEmpty()) {
                    item {
                        InstructorSectionHeader(
                            title = bi("Recent saved sessions", "الجلسات المحفوظة مؤخراً")
                        )
                    }
                    items(courseSessions, key = { it.id }) { record ->
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = bi(record.sessionTitleEn, record.sessionTitleAr),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${record.date} · ${record.attendedSessions}/${record.totalSessions}",
                                            style = CampusTextStyles.tabularLabel,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                AttendanceStatusPill(status = record.status)
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun AttendanceCountChip(
    label: String,
    count: Int,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = count.toString(),
                style = CampusTextStyles.tabularMetric.copy(fontSize = 18.sp),
                color = tint
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AttendanceStudentCard(
    student: CourseStudent,
    onSelectStatus: (AttendanceStatus) -> Unit
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusAvatar(initials = student.avatarInitials, size = 40.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(student.nameEn, student.nameAr),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${student.universityId} · ${bi("Rate ${student.attendanceRate}%", "النسبة ${student.attendanceRate}%")}",
                    style = CampusTextStyles.tabularLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AttendanceStatusPill(status = student.attendanceStatus)
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AttendanceStatus.entries.forEach { status ->
                val selected = student.attendanceStatus == status
                val icon = when (status) {
                    AttendanceStatus.PRESENT -> Icons.Filled.CheckCircle
                    AttendanceStatus.ABSENT -> Icons.Filled.Cancel
                    AttendanceStatus.EXCUSED -> Icons.Filled.EventAvailable
                    AttendanceStatus.LATE -> Icons.Filled.Schedule
                }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectStatus(status) },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp),
                    label = {
                        Text(
                            text = bi(status.labelEn, status.labelAr),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else null
                )
            }
        }
    }
}
