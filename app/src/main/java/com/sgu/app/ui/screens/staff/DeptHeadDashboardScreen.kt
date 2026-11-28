package com.sgu.app.ui.screens.staff

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sgu.app.model.AnnouncementScope
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.StudentGradeRow
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.AnnouncementCard
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.screens.instructor.WorkflowGradeBadge
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTextStyles
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi
import java.util.Locale

/**
 * Module P / O – Department Head Operational Desk:
 * Submitted course grades awaiting approval, department courses overview, faculty roster, departmental announcements.
 */
@Composable
fun DeptHeadDashboardScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var approveGradeTarget by remember { mutableStateOf<StudentGradeRow?>(null) }
    var returnGradeTarget by remember { mutableStateOf<StudentGradeRow?>(null) }

    val submittedGrades = uiState.data.studentGradeRows.filter { it.status == GradeStatus.SUBMITTED }
    val deptCourses = uiState.data.courses
    val facultyRoster = remember(uiState.data.users) {
        uiState.data.users.filter {
            it.role == UserRole.TEACHING_ASSISTANT ||
                it.role == UserRole.STAFF_DEPT_HEAD ||
                it.role == UserRole.STAFF_ACADEMIC_AFFAIRS
        }
    }
    val deptAnnouncements = uiState.data.announcements.filter {
        it.scope == AnnouncementScope.DEPARTMENT || it.scope == AnnouncementScope.FACULTY
    }
    val deptPetitions = uiState.data.adminRequests.filter {
        it.typeEn.contains("Petition", ignoreCase = true) ||
            it.assignedOfficeEn.contains("Department", ignoreCase = true)
    }

    StaffRoleGuard(
        allowedRole = UserRole.STAFF_DEPT_HEAD,
        title = bi("Department Head desk", "مكتب رئيس القسم"),
        subtitle = bi(uiState.currentUser.departmentEn, uiState.currentUser.departmentAr),
        appState = appState,
        uiState = uiState,
        actions = {
            IconButton(
                onClick = { appState.navigateTo(CampusRoute.CreateAnnouncement()) },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = bi("Create departmental announcement", "إنشاء إعلان للقسم")
                )
            }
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
            isLoading = uiState.isLoading && deptCourses.isEmpty() && submittedGrades.isEmpty(),
            isOffline = uiState.isOffline && deptCourses.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = deptCourses.isEmpty() && submittedGrades.isEmpty() && deptAnnouncements.isEmpty(),
            modifier = contentModifier.then(modifier),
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
                    StaffBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Department Approval Pulse
                item {
                    val termText = uiState.data.currentTermLabel.ifBlank {
                        bi("Active term", "الفصل الحالي")
                    }
                    StaffHeroPulseCard(
                        badgeText = bi("Department governance gate", "بوابة اعتماد رئيس القسم"),
                        title = if (submittedGrades.isNotEmpty()) {
                            bi(
                                "${submittedGrades.size} submitted grade(s) awaiting approval",
                                "${submittedGrades.size} درجة مُرسلة بانتظار الاعتماد"
                            )
                        } else {
                            bi("All department grades reviewed", "تمت مراجعة جميع درجات القسم")
                        },
                        subtitle = bi(
                            "${uiState.currentUser.nameEn} · ${uiState.currentUser.departmentEn}",
                            "${uiState.currentUser.nameAr} · ${uiState.currentUser.departmentAr}"
                        ),
                        timeWindow = termText,
                        actionLabel = bi("Open approval queue", "فتح قائمة الاعتماد"),
                        onAction = { appState.navigateTo(CampusRoute.GradeApprovalQueue) }
                    )
                }

                // 2x2 KPI Cards
                item {
                    val extended = CampusTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Awaiting approval", "بانتظار الاعتماد"),
                                value = submittedGrades.size.toString(),
                                supporting = bi("Submitted by TAs", "مُرسلة من المعيدين"),
                                icon = Icons.Filled.Verified,
                                accentColor = extended.info,
                                onClick = { appState.navigateTo(CampusRoute.GradeApprovalQueue) },
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Dept courses", "مقررات القسم"),
                                value = deptCourses.size.toString(),
                                supporting = bi("Active courses", "مقررات نشطة"),
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = { appState.navigateTo(CampusRoute.CoursesList) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Faculty & TAs", "هيئة التدريس"),
                                value = facultyRoster.size.toString(),
                                supporting = bi("Active staff roster", "قائمة نشطة"),
                                icon = Icons.Filled.Groups,
                                accentColor = extended.success,
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Academic petitions", "التماسات أكاديمية"),
                                value = deptPetitions.size.toString(),
                                supporting = bi("Overload & waivers", "عبء دراسي واستثناءات"),
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                accentColor = extended.warning,
                                onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Submitted Course Grades Awaiting Approval
                item {
                    StaffSectionHeader(
                        title = bi("Submitted grades awaiting approval", "الدرجات المُرسلة بانتظار الاعتماد"),
                        actionLabel = bi("Full queue", "القائمة الكاملة"),
                        onAction = { appState.navigateTo(CampusRoute.GradeApprovalQueue) }
                    )
                }
                if (submittedGrades.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = bi("Approval queue clear", "لا توجد درجات بانتظار الاعتماد"),
                            description = bi(
                                "Submitted course grades from instructors will appear here.",
                                "ستظهر الدرجات المُرسلة من المحاضرين هنا."
                            ),
                            icon = Icons.Filled.Verified
                        )
                    }
                } else {
                    items(submittedGrades, key = { it.id }) { row ->
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampusTagChip(text = row.courseCode)
                                WorkflowGradeBadge(status = row.status)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${bi(row.studentNameEn, row.studentNameAr)} · ${row.studentId}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = bi(
                                            "Submitted by ${row.lastModifiedByEn} · ${row.updatedAt}",
                                            "مُرسلة بواسطة ${row.lastModifiedByAr} · ${row.updatedAt}"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", row.totalScore)} (${row.letterGrade})",
                                    style = CampusTextStyles.tabularBody,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusOutlinedButton(
                                    text = bi("Return to draft", "إعادة لمسودة"),
                                    onClick = { returnGradeTarget = row },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusPrimaryButton(
                                    text = bi("Approve", "اعتماد"),
                                    onClick = { approveGradeTarget = row },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Department Courses Overview
                item {
                    StaffSectionHeader(
                        title = bi("Department courses overview", "نظرة عامة على مقررات القسم"),
                        actionLabel = bi("Gradebook", "سجل الدرجات"),
                        onAction = { appState.navigateTo(CampusRoute.GradeManagement) }
                    )
                }
                items(deptCourses, key = { it.id }) { course ->
                    CampusCard(
                        variant = CampusCardVariant.Outlined,
                        onClick = { appState.navigateTo(CampusRoute.GradeEntry(course.id)) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTagChip(text = course.code)
                            Text(
                                text = "${course.enrolledCount}/${course.capacity} · ${(course.progress * 100).toInt()}%",
                                style = CampusTextStyles.tabularLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = bi(course.nameEn, course.nameAr),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bi(course.instructorEn, course.instructorAr),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { course.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Faculty & TA Roster
                item {
                    StaffSectionHeader(title = bi("Faculty & TA roster", "قائمة أعضاء التدريس والمعيدين"))
                }
                items(facultyRoster, key = { it.id }) { member ->
                    CampusCard(variant = CampusCardVariant.Outlined) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CampusAvatar(
                                initials = member.avatarInitials,
                                size = 44.dp,
                                isOnline = member.isActive,
                                avatarRes = member.avatarRes,
                                avatarPath = member.avatarLocalPath,
                                avatarUrl = member.avatarUrl
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi(member.nameEn, member.nameAr),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val officeHours = bi(
                                    member.officeHoursEn.orEmpty(),
                                    member.officeHoursAr.orEmpty()
                                )
                                Text(
                                    text = if (officeHours.isNotBlank()) {
                                        "${member.role.displayName(uiState.isArabic)} · $officeHours"
                                    } else {
                                        member.role.displayName(uiState.isArabic)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    appState.startNewConversation(member.id, "") { convId ->
                                        if (!convId.isNullOrBlank()) {
                                            appState.navigateTo(CampusRoute.ChatRoom(convId))
                                        }
                                    }
                                },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = bi("Message ${member.nameEn}", "مراسلة ${member.nameAr}"),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                }

                // Departmental Announcements
                item {
                    StaffSectionHeader(
                        title = bi("Departmental announcements", "إعلانات القسم"),
                        actionLabel = bi("Create", "إعلان جديد"),
                        onAction = { appState.navigateTo(CampusRoute.CreateAnnouncement()) }
                    )
                }
                items(deptAnnouncements, key = { it.id }) { ann ->
                    AnnouncementCard(
                        scopeLabel = bi(ann.scope.labelEn, ann.scope.labelAr),
                        title = bi(ann.titleEn, ann.titleAr),
                        body = bi(ann.bodyEn, ann.bodyAr),
                        timestamp = ann.timestamp,
                        isPinned = ann.isPinned,
                        onClick = { appState.navigateTo(CampusRoute.AnnouncementDetail(ann.id)) }
                    )
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    approveGradeTarget?.let { row ->
        CampusConfirmationDialog(
            title = bi("Approve ${row.courseCode} grade?", "اعتماد درجة مقرر ${row.courseCode}؟"),
            message = bi(
                "Approve ${row.studentNameEn}'s grade (${row.letterGrade}, ${String.format(Locale.US, "%.1f", row.totalScore)}/${row.maxScore.toInt()}) and forward to Academic Affairs.",
                "اعتماد درجة ${row.studentNameAr} (${row.letterGrade}، ${String.format(Locale.US, "%.1f", row.totalScore)}/${row.maxScore.toInt()}) وإحالتها للشؤون الأكاديمية."
            ),
            confirmLabel = bi("Approve grade", "اعتماد الدرجة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.approveGrade(row.id)
                approveGradeTarget = null
            },
            onDismiss = { approveGradeTarget = null }
        )
    }

    returnGradeTarget?.let { row ->
        StaffNoteActionDialog(
            title = bi("Return grade to draft?", "إعادة الدرجة لمسودة؟"),
            message = bi(
                "Explain what needs verification for ${row.studentNameEn} (${row.courseCode}).",
                "وضح ما يحتاج لمراجعة في درجة ${row.studentNameAr} (${row.courseCode})."
            ),
            confirmLabel = bi("Return to draft", "إعادة لمسودة"),
            isDestructive = true,
            isArabic = uiState.isArabic,
            onDismiss = { returnGradeTarget = null },
            onConfirm = { reason ->
                appState.rejectGradeToDraft(row.id, reason)
                returnGradeTarget = null
            }
        )
    }
}
