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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.Assignment
import com.example.sgumobile.model.AssignmentStatus
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.TimetableCard
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

/**
 * Module O – Instructor & Teaching Assistant personalized dashboard.
 */
@Composable
fun InstructorHomeScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val role = uiState.currentUser.role
    val isAllowed = role == UserRole.TEACHING_ASSISTANT ||
        role == UserRole.STAFF_DEPT_HEAD ||
        role == UserRole.ADMIN

    var reviewAssignment by remember { mutableStateOf<Assignment?>(null) }

    val teachingCourses = remember(uiState.data.courses, uiState.currentUser, role) {
        if (role == UserRole.ADMIN) {
            uiState.data.courses
        } else {
            val matching = uiState.data.courses.filter {
                it.instructorEn.equals(uiState.currentUser.nameEn, ignoreCase = true) ||
                    it.instructorAr.equals(uiState.currentUser.nameAr, ignoreCase = true)
            }
            matching.ifEmpty { uiState.data.courses }
        }
    }
    val primaryCourse = teachingCourses.firstOrNull()

    val teachingSessions = remember(uiState.data.timetable, uiState.currentUser, role) {
        if (role == UserRole.ADMIN) {
            uiState.data.timetable
        } else {
            uiState.data.timetable.filter {
                it.instructorEn.equals(uiState.currentUser.nameEn, ignoreCase = true)
            }
        }
    }
    val nextSession = teachingSessions.firstOrNull()

    val pendingSubmissions = remember(uiState.data.assignments) {
        uiState.data.assignments.filter { it.status == AssignmentStatus.SUBMITTED }
    }
    val draftGradesCount = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows.count { it.status == GradeStatus.DRAFT }
    }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Instructor desk", "مكتب المحاضر"),
        subtitle = bi(uiState.currentUser.departmentEn, uiState.currentUser.departmentAr),
        appState = appState,
        uiState = uiState,
        showBack = false,
        actions = {
            IconButton(
                onClick = { appState.navigateTo(CampusRoute.NotificationsCenter) },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Notifications,
                    contentDescription = bi("Open notifications", "فتح الإشعارات")
                )
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.courses.isEmpty() && uiState.data.timetable.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.courses.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = uiState.data.courses.isEmpty() && uiState.data.timetable.isEmpty() && uiState.data.assignments.isEmpty(),
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No teaching sections assigned", "لا توجد مقررات مسندة حالياً"),
            emptyDescription = bi(
                "Assigned labs, rosters, and grading queues will appear here once scheduled.",
                "ستظهر المعامل وقوائم الطلاب ومهام رصد الدرجات هنا فور جدولتها."
            ),
            onRetry = { appState.refreshFromBackend() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = CampusSpacing.screenVertical + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                item {
                    InlineBannerFeedback(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Instructor Identity Greeting
                item {
                    val glassColors = GlassTheme.colors
                    GlassCard(
                        intensity = GlassIntensity.Hero,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CampusAvatar(
                                initials = uiState.currentUser.avatarInitials,
                                size = 48.dp,
                                isOnline = true,
                                avatarRes = uiState.currentUser.avatarRes,
                                avatarPath = uiState.currentUser.avatarLocalPath
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi(
                                        "Welcome back, ${uiState.currentUser.nameEn}",
                                        "مرحباً بعودتك، ${uiState.currentUser.nameAr}"
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glassColors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = bi(
                                        uiState.currentUser.officeHoursEn ?: "Office hours: Sun & Tue 2:00 – 4:00 PM",
                                        uiState.currentUser.officeHoursAr ?: "الساعات المكتبية: الأحد والثلاثاء ٢:٠٠ – ٤:٠٠ عصراً"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary
                                )
                            }
                            CampusTagChip(text = uiState.currentUser.role.displayName(uiState.isArabic))
                        }
                    }
                }

                // Signature Element: Haze Academic Pulse Strip (Next Teaching Section / Lab)
                if (nextSession != null) {
                    item {
                        InstructorHeroPulseCard(
                            badgeText = bi("Next teaching section", "الجلسة التدريسية القادمة"),
                            title = "${nextSession.courseCode} · ${bi(nextSession.courseNameEn, nextSession.courseNameAr)}",
                            subtitle = "${bi(nextSession.typeEn, nextSession.typeAr)} · ${nextSession.room} · ${bi(nextSession.buildingEn, nextSession.buildingAr)}",
                            timeWindow = "${bi(nextSession.dayOfWeekEn, nextSession.dayOfWeekAr)} ${nextSession.startTime} – ${nextSession.endTime}",
                            actionLabel = bi("Mark attendance", "تسجيل الحضور"),
                            onAction = {
                                appState.navigateTo(CampusRoute.MarkAttendance(nextSession.courseId))
                            }
                        )
                    }
                }

                // Quick Stats (2x2 Tabular KPI Grid)
                item {
                    val extended = CampusTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InstructorStatTile(
                                label = bi("Courses taught", "المقررات المُدرَّسة"),
                                value = teachingCourses.size.toString(),
                                supporting = bi(
                                    uiState.data.currentTermLabel.ifBlank { "Assigned courses" },
                                    uiState.data.currentTermLabel.ifBlank { "المقررات المسندة" }
                                ),
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = { appState.navigateTo(CampusRoute.CoursesList) },
                                modifier = Modifier.weight(1f)
                            )
                            InstructorStatTile(
                                label = bi("Pending submissions", "تسليمات للمراجعة"),
                                value = pendingSubmissions.size.toString(),
                                supporting = bi("Needs grading", "بانتظار التقييم"),
                                accentColor = extended.warning,
                                onClick = {
                                    primaryCourse?.let {
                                        appState.navigateTo(CampusRoute.CourseAssignments(it.id))
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InstructorStatTile(
                                label = bi("Draft grades", "درجات قيد المسودة"),
                                value = draftGradesCount.toString(),
                                supporting = bi("Ready to submit", "جاهزة للإرسال"),
                                accentColor = extended.info,
                                onClick = { appState.navigateTo(CampusRoute.GradeManagement) },
                                modifier = Modifier.weight(1f)
                            )
                            InstructorStatTile(
                                label = bi("Unread messages", "رسائل غير مقروءة"),
                                value = uiState.unreadMessagesCount.toString(),
                                supporting = bi("Student threads", "محادثات الطلاب"),
                                accentColor = extended.success,
                                onClick = { appState.navigateTo(CampusRoute.ChatList) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Quick Actions Strip
                item {
                    InstructorSectionHeader(title = bi("Quick actions", "إجراءات سريعة"))
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            InstructorQuickActionTile(
                                icon = Icons.AutoMirrored.Filled.FactCheck,
                                label = bi("Mark attendance", "تسجيل الحضور"),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = {
                                    primaryCourse?.let {
                                        appState.navigateTo(CampusRoute.MarkAttendance(it.id))
                                    }
                                }
                            )
                        }
                        item {
                            InstructorQuickActionTile(
                                icon = Icons.Filled.Grade,
                                label = bi("Enter grades", "رصد الدرجات"),
                                containerColor = CampusTheme.extendedColors.infoContainer,
                                contentColor = CampusTheme.extendedColors.onInfoContainer,
                                onClick = { appState.navigateTo(CampusRoute.GradeManagement) }
                            )
                        }
                        item {
                            InstructorQuickActionTile(
                                icon = Icons.Filled.UploadFile,
                                label = bi("Upload material", "رفع محتوى"),
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = {
                                    primaryCourse?.let {
                                        appState.navigateTo(CampusRoute.CourseMaterials(it.id))
                                    }
                                }
                            )
                        }
                        item {
                            InstructorQuickActionTile(
                                icon = Icons.Filled.Campaign,
                                label = bi("New announcement", "إعلان جديد"),
                                containerColor = CampusTheme.extendedColors.warningContainer,
                                contentColor = CampusTheme.extendedColors.onWarningContainer,
                                onClick = { appState.navigateTo(CampusRoute.CreateAnnouncement()) }
                            )
                        }
                        item {
                            InstructorQuickActionTile(
                                icon = Icons.AutoMirrored.Filled.Chat,
                                label = bi("Student messages", "رسائل الطلاب"),
                                containerColor = CampusTheme.extendedColors.successContainer,
                                contentColor = CampusTheme.extendedColors.onSuccessContainer,
                                onClick = { appState.navigateTo(CampusRoute.ChatList) }
                            )
                        }
                        if (role.canApproveGrades) {
                            item {
                                InstructorQuickActionTile(
                                    icon = Icons.Filled.Verified,
                                    label = bi("Grade approvals", "اعتماد الدرجات"),
                                    containerColor = CampusTheme.extendedColors.successContainer,
                                    contentColor = CampusTheme.extendedColors.onSuccessContainer,
                                    onClick = { appState.navigateTo(CampusRoute.GradeApprovalQueue) }
                                )
                            }
                        }
                        if (role.canPublishGrades) {
                            item {
                                InstructorQuickActionTile(
                                    icon = Icons.Filled.Publish,
                                    label = bi("Publish grades", "نشر الدرجات"),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    onClick = { appState.navigateTo(CampusRoute.GradePublishing) }
                                )
                            }
                        }
                    }
                }

                // Today's Teaching Schedule
                item {
                    InstructorSectionHeader(
                        title = bi("Teaching schedule", "الجدول التدريسي"),
                        actionLabel = bi("Full timetable", "الجدول الكامل"),
                        onAction = { appState.navigateTo(CampusRoute.Timetable) }
                    )
                }
                items(teachingSessions, key = { it.id }) { session ->
                    TimetableCard(
                        timeRange = "${session.startTime} – ${session.endTime}",
                        courseCode = session.courseCode,
                        courseTitle = bi(session.courseNameEn, session.courseNameAr),
                        room = "${session.room} · ${bi(session.dayOfWeekEn, session.dayOfWeekAr)}",
                        instructor = bi(session.typeEn, session.typeAr),
                        onClick = { appState.navigateTo(CampusRoute.CourseRoster(session.courseId)) }
                    )
                }

                // Pending Submission Review Queue
                item {
                    InstructorSectionHeader(
                        title = bi("Pending submission review", "التسليمات بانتظار المراجعة"),
                        actionLabel = bi("Manage all", "إدارة الكل"),
                        onAction = {
                            primaryCourse?.let {
                                appState.navigateTo(CampusRoute.CourseAssignments(it.id))
                            }
                        }
                    )
                }
                if (pendingSubmissions.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = bi("Submission queue cleared", "لا توجد تسليمات معلقة"),
                            description = bi(
                                "All submitted assignments have been graded and returned.",
                                "تم تقييم جميع الواجبات المُسلَّمة وإرسال الملاحظات للطلاب."
                            ),
                            icon = Icons.AutoMirrored.Filled.Assignment
                        )
                    }
                } else {
                    items(pendingSubmissions, key = { it.id }) { assignment ->
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusTagChip(text = assignment.courseCode)
                                    Text(
                                        text = assignment.submittedAt ?: assignment.dueDate,
                                        style = CampusTextStyles.tabularLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AssignmentStatusPill(status = assignment.status)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = bi(assignment.titleEn, assignment.titleAr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (!assignment.submissionNote.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = assignment.submissionNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!assignment.attachmentName.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bi("Attachment: ${assignment.attachmentName}", "المرفق: ${assignment.attachmentName}"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusPrimaryButton(
                                    text = bi("Review & grade", "مراجعة وتقييم"),
                                    onClick = { reviewAssignment = assignment },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = bi("Course roster", "قائمة الطلاب"),
                                    onClick = { appState.navigateTo(CampusRoute.CourseRoster(assignment.courseId)) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // My Teaching Courses Quick Hub
                item {
                    InstructorSectionHeader(
                        title = bi("Assigned courses", "المقررات المسندة"),
                        actionLabel = bi("Gradebook", "سجل الدرجات"),
                        onAction = { appState.navigateTo(CampusRoute.GradeManagement) }
                    )
                }
                items(teachingCourses, key = { it.id }) { course ->
                    CampusCard(
                        variant = CampusCardVariant.Outlined,
                        onClick = { appState.navigateTo(CampusRoute.CourseRoster(course.id)) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTagChip(text = course.code)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Groups,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${course.enrolledCount}/${course.capacity}",
                                    style = CampusTextStyles.tabularLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bi(course.nameEn, course.nameAr),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bi(course.scheduleSummaryEn, course.scheduleSummaryAr),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CampusOutlinedButton(
                                text = bi("Attendance", "الحضور"),
                                onClick = { appState.navigateTo(CampusRoute.MarkAttendance(course.id)) },
                                modifier = Modifier.weight(1f)
                            )
                            CampusPrimaryButton(
                                text = bi("Grades", "الدرجات"),
                                onClick = { appState.navigateTo(CampusRoute.GradeEntry(course.id)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    reviewAssignment?.let { target ->
        SubmissionReviewModalSheet(
            assignment = target,
            isArabic = uiState.isArabic,
            onDismiss = { reviewAssignment = null },
            onSubmitGrade = { score, fbEn, fbAr ->
                appState.gradeAssignment(target.id, score, fbEn, fbAr)
                reviewAssignment = null
            }
        )
    }
}

@Composable
private fun InstructorStatTile(
    label: String,
    value: String,
    supporting: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = GlassTheme.colors
    GlassCard(
        modifier = modifier,
        intensity = GlassIntensity.Regular,
        accentGlow = accentColor,
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = CampusTextStyles.tabularDisplay,
            color = accentColor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = supporting,
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InstructorQuickActionTile(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = containerColor,
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.30f)),
        modifier = Modifier
            .width(126.dp)
            .defaultMinSize(minHeight = 84.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
