package com.sgu.app.ui.screens.roles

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.RequestStatus
import com.sgu.app.model.TicketStatus
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusStatTileCard
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.feedback.SkeletonBox
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

private data class RoleKpiMetric(
    val labelEn: String,
    val labelAr: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color
)

/**
 * Lightweight, KPI-focused Home Dashboard shared by all non-student roles
 * (Admin, Instructor/TA, Student Affairs, Academic Affairs, Dept Head, Support).
 *
 * Displays only essential live numbers from the backend and quick entry points
 * into simple CRUD actions — no heavy sub-systems or background polling.
 */
@Composable
fun RoleDashboardScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val user = uiState.currentUser
    val role = user.role
    val data = uiState.data
    val semantic = CampusTheme.extendedColors
    val primary = MaterialTheme.colorScheme.primary
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.lg

    val kpis = when (role) {
        UserRole.ADMIN -> {
            val stats = data.analyticsSummary
            val totalUsers = stats?.totalUsers?.takeIf { it > 0 } ?: data.users.size
            val totalCourses = stats?.totalCourses?.takeIf { it > 0 } ?: data.courses.size
            val openTickets = stats?.openSupportTickets ?: data.supportTickets.count {
                it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS
            }
            val publishedNotices = stats?.announcementsPublished?.takeIf { it > 0 } ?: data.announcements.size
            val totalEnrollments = stats?.totalEnrollments ?: data.enrollmentRecords.size
            listOf(
                RoleKpiMetric("Total Users", "إجمالي المستخدمين", totalUsers.toString(), Icons.Filled.ManageAccounts, primary),
                RoleKpiMetric("Faculties", "الكليات", data.faculties.size.toString(), Icons.Filled.AccountBalance, semantic.info),
                RoleKpiMetric("Courses", "المقررات", totalCourses.toString(), Icons.Filled.School, semantic.success),
                RoleKpiMetric("Open Tickets", "تذاكر مفتوحة", openTickets.toString(), Icons.Filled.SupportAgent, semantic.warning),
                RoleKpiMetric("Enrollments", "التسجيلات", totalEnrollments.toString(), Icons.Filled.FactCheck, primary),
                RoleKpiMetric("Announcements", "الإعلانات", publishedNotices.toString(), Icons.Filled.Campaign, semantic.info)
            )
        }
        UserRole.TEACHING_ASSISTANT -> listOf(
            RoleKpiMetric("Courses", "المقررات", data.courses.size.toString(), Icons.Filled.School, primary),
            RoleKpiMetric("Grade Records", "سجلات الدرجات", data.studentGradeRows.size.toString(), Icons.Filled.Grade, semantic.success),
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, semantic.info),
            RoleKpiMetric("Unread Chats", "رسائل غير مقروءة", uiState.data.conversations.sumOf { it.unreadCount }.toString(), Icons.Filled.ChatBubble, semantic.warning)
        )
        UserRole.STAFF_STUDENT_AFFAIRS -> listOf(
            RoleKpiMetric(
                "Pending Requests",
                "طلبات قيد الانتظار",
                data.adminRequests.count { it.status == RequestStatus.PENDING }.toString(),
                Icons.AutoMirrored.Filled.Assignment,
                semantic.warning
            ),
            RoleKpiMetric(
                "In Review",
                "قيد المراجعة",
                data.adminRequests.count { it.status == RequestStatus.IN_REVIEW }.toString(),
                Icons.Filled.FactCheck,
                semantic.info
            ),
            RoleKpiMetric(
                "Open Complaints",
                "شكاوى مفتوحة",
                data.complaints.count { it.status == RequestStatus.PENDING || it.status == RequestStatus.IN_REVIEW }.toString(),
                Icons.Filled.ReportProblem,
                MaterialTheme.colorScheme.error
            ),
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary)
        )
        UserRole.STAFF_ACADEMIC_AFFAIRS -> listOf(
            RoleKpiMetric(
                "Ready to Publish",
                "درجات جاهزة للنشر",
                data.studentGradeRows.count { it.status == GradeStatus.APPROVED }.toString(),
                Icons.Filled.Grade,
                semantic.success
            ),
            RoleKpiMetric(
                "Published Grades",
                "درجات منشورة",
                data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }.toString(),
                Icons.Filled.FactCheck,
                primary
            ),
            RoleKpiMetric(
                "Pending Requests",
                "طلبات معلّقة",
                data.adminRequests.count { it.status == RequestStatus.PENDING || it.status == RequestStatus.IN_REVIEW }.toString(),
                Icons.AutoMirrored.Filled.Assignment,
                semantic.warning
            ),
            RoleKpiMetric("Courses", "المقررات", data.courses.size.toString(), Icons.Filled.School, semantic.info)
        )
        UserRole.STAFF_DEPT_HEAD -> listOf(
            RoleKpiMetric(
                "Awaiting Approval",
                "درجات بانتظار الاعتماد",
                data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }.toString(),
                Icons.Filled.FactCheck,
                semantic.warning
            ),
            RoleKpiMetric(
                "Approved Grades",
                "درجات معتمدة",
                data.studentGradeRows.count { it.status == GradeStatus.APPROVED || it.status == GradeStatus.PUBLISHED }.toString(),
                Icons.Filled.Grade,
                semantic.success
            ),
            RoleKpiMetric("Courses", "المقررات", data.courses.size.toString(), Icons.Filled.School, primary),
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, semantic.info)
        )
        UserRole.STAFF_SUPPORT -> listOf(
            RoleKpiMetric(
                "Open Tickets",
                "تذاكر مفتوحة",
                data.supportTickets.count { it.status == TicketStatus.OPEN }.toString(),
                Icons.Filled.SupportAgent,
                MaterialTheme.colorScheme.error
            ),
            RoleKpiMetric(
                "In Progress",
                "قيد المعالجة",
                data.supportTickets.count { it.status == TicketStatus.IN_PROGRESS }.toString(),
                Icons.Filled.FactCheck,
                semantic.warning
            ),
            RoleKpiMetric(
                "Resolved",
                "تم حلها",
                data.supportTickets.count { it.status == TicketStatus.RESOLVED || it.status == TicketStatus.CLOSED }.toString(),
                Icons.AutoMirrored.Filled.Assignment,
                semantic.success
            ),
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary)
        )
        UserRole.STUDENT -> emptyList()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = CampusSpacing.md,
            end = CampusSpacing.md,
            top = CampusSpacing.lg,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = bi("Welcome, ${user.nameEn}", "مرحباً، ${user.displayName(true)}"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    CampusTagChip(
                        text = bi(role.displayNameEn, role.displayNameAr),
                        containerColor = primary.copy(alpha = 0.14f),
                        contentColor = primary
                    )
                }
                IconButton(onClick = { appState.refreshCurrentScreen() }) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = bi("Refresh data", "تحديث البيانات")
                    )
                }
            }
        }

        item(key = "kpi_title") {
            Text(
                text = bi("Key Statistics", "أهم الإحصائيات"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        val isInitialLoading = (uiState.isLoading || uiState.isSyncing) &&
            data.analyticsSummary == null &&
            data.users.isEmpty() &&
            data.courses.isEmpty() &&
            data.studentGradeRows.isEmpty() &&
            data.adminRequests.isEmpty() &&
            data.supportTickets.isEmpty()

        item(key = "kpi_grid") {
            if (isInitialLoading) {
                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                    repeat(2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            repeat(2) {
                                CampusCard(
                                    modifier = Modifier.weight(1f),
                                    variant = CampusCardVariant.Elevated
                                ) {
                                    SkeletonBox(modifier = Modifier.size(24.dp), height = 24.dp)
                                    Spacer(modifier = Modifier.height(CampusSpacing.xs))
                                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 28.dp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.75f), height = 14.dp)
                                }
                            }
                        }
                    }
                }
            } else {
            Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                kpis.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                    ) {
                        rowItems.forEach { metric ->
                            CampusStatTileCard(
                                icon = metric.icon,
                                value = metric.value,
                                label = bi(metric.labelEn, metric.labelAr),
                                tint = metric.tint,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            }
        }

        item(key = "quick_actions") {
            CampusCard(variant = CampusCardVariant.Outlined) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(CampusSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                ) {
                    Text(
                        text = bi("Quick Operations", "عمليات سريعة"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = bi(
                            "Pull down anywhere to refresh data manually from the server.",
                            "اسحب الشاشة لتحت في أي وقت لتحديث البيانات يدوياً من الخادم."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    CampusPrimaryButton(
                        text = bi("Open Management & CRUD", "فتح الإدارة والعمليات"),
                        onClick = { appState.navigateTo(CampusRoute.RoleManage) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (role.canPostOfficialAnnouncements) {
                        CampusOutlinedButton(
                            text = bi("Publish New Announcement", "نشر إعلان جديد"),
                            onClick = { appState.navigateTo(CampusRoute.CreateAnnouncement()) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    CampusOutlinedButton(
                        text = bi("Messages", "المحادثات"),
                        onClick = { appState.navigateTo(CampusRoute.ChatList) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
