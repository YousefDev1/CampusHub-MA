package com.sgu.app.features.admin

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
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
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
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguStatTileCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonBox
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.bi

private data class RoleKpiMetric(
    val labelEn: String,
    val labelAr: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: (() -> Unit)? = null,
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
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier
) {
    val user = uiState.currentUser
    val role = user.role
    val data = uiState.data
    val semantic = SguTheme.extendedColors
    val primary = SguSurfaceTheme.colors.iconAccent
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.lg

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
                RoleKpiMetric("Total Users", "إجمالي المستخدمين", totalUsers.toString(), Icons.Filled.ManageAccounts, primary) { appState.navigateTo(SguRoute.RoleManage) },
                RoleKpiMetric("Faculties", "الكليات", data.faculties.size.toString(), Icons.Filled.AccountBalance, primary) { appState.navigateTo(SguRoute.RoleManage) },
                RoleKpiMetric("Courses", "المقررات", totalCourses.toString(), Icons.Filled.School, semantic.success) { appState.navigateTo(SguRoute.RoleManage) },
                RoleKpiMetric("Open Tickets", "تذاكر مفتوحة", openTickets.toString(), Icons.Filled.SupportAgent, semantic.warning) { appState.navigateTo(SguRoute.SupportTickets) },
                RoleKpiMetric("Enrollments", "التسجيلات", totalEnrollments.toString(), Icons.AutoMirrored.Filled.FactCheck, primary) { appState.navigateTo(SguRoute.RoleManage) },
                RoleKpiMetric("Announcements", "الإعلانات", publishedNotices.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) }
            )
        }
        UserRole.TEACHING_ASSISTANT -> listOf(
            RoleKpiMetric("Courses", "المقررات", data.courses.size.toString(), Icons.Filled.School, primary) { appState.navigateTo(SguRoute.CoursesList) },
            RoleKpiMetric("Grade Records", "سجلات الدرجات", data.studentGradeRows.size.toString(), Icons.Filled.Grade, semantic.success) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) },
            RoleKpiMetric("Unread Chats", "رسائل غير مقروءة", uiState.data.conversations.sumOf { it.unreadCount }.toString(), Icons.Filled.ChatBubble, semantic.warning) { appState.navigateTo(SguRoute.ChatList) }
        )
        UserRole.STAFF_STUDENT_AFFAIRS -> listOf(
            RoleKpiMetric(
                "Pending Requests",
                "طلبات قيد الانتظار",
                data.adminRequests.count { it.status == RequestStatus.PENDING }.toString(),
                Icons.AutoMirrored.Filled.Assignment,
                semantic.warning
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "In Review",
                "قيد المراجعة",
                data.adminRequests.count { it.status == RequestStatus.IN_REVIEW }.toString(),
                Icons.AutoMirrored.Filled.FactCheck,
                primary
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "Open Complaints",
                "شكاوى مفتوحة",
                data.complaints.count { it.status == RequestStatus.PENDING || it.status == RequestStatus.IN_REVIEW }.toString(),
                Icons.Filled.ReportProblem,
                MaterialTheme.colorScheme.error
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) }
        )
        UserRole.STAFF_ACADEMIC_AFFAIRS -> listOf(
            RoleKpiMetric(
                "Ready to Publish",
                "درجات جاهزة للنشر",
                data.studentGradeRows.count { it.status == GradeStatus.APPROVED }.toString(),
                Icons.Filled.Grade,
                semantic.success
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "Published Grades",
                "درجات منشورة",
                data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }.toString(),
                Icons.AutoMirrored.Filled.FactCheck,
                primary
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "Pending Requests",
                "طلبات معلّقة",
                data.adminRequests.count { it.status == RequestStatus.PENDING || it.status == RequestStatus.IN_REVIEW }.toString(),
                Icons.AutoMirrored.Filled.Assignment,
                semantic.warning
            ) { appState.navigateTo(SguRoute.MyRequests) },
            RoleKpiMetric("Courses", "المقررات", data.courses.size.toString(), Icons.Filled.School, primary) { appState.navigateTo(SguRoute.CoursesList) }
        )
        UserRole.STAFF_DEPT_HEAD -> listOf(
            RoleKpiMetric(
                "Awaiting Approval",
                "درجات بانتظار الاعتماد",
                data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }.toString(),
                Icons.AutoMirrored.Filled.FactCheck,
                semantic.warning
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "Approved Grades",
                "درجات معتمدة",
                data.studentGradeRows.count { it.status == GradeStatus.APPROVED || it.status == GradeStatus.PUBLISHED }.toString(),
                Icons.Filled.Grade,
                semantic.success
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric("Courses", "المقررات", data.courses.size.toString(), Icons.Filled.School, primary) { appState.navigateTo(SguRoute.CoursesList) },
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) }
        )
        UserRole.STAFF_SUPPORT -> listOf(
            RoleKpiMetric(
                "Open Tickets",
                "تذاكر مفتوحة",
                data.supportTickets.count { it.status == TicketStatus.OPEN }.toString(),
                Icons.Filled.SupportAgent,
                MaterialTheme.colorScheme.error
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "In Progress",
                "قيد المعالجة",
                data.supportTickets.count { it.status == TicketStatus.IN_PROGRESS }.toString(),
                Icons.AutoMirrored.Filled.FactCheck,
                semantic.warning
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric(
                "Resolved",
                "تم حلها",
                data.supportTickets.count { it.status == TicketStatus.RESOLVED || it.status == TicketStatus.CLOSED }.toString(),
                Icons.AutoMirrored.Filled.Assignment,
                semantic.success
            ) { appState.navigateTo(SguRoute.RoleManage) },
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) }
        )
        UserRole.STAFF_FINANCE -> listOf(
            RoleKpiMetric("Assessments", "الرسوم", data.financeAssessments.size.toString(), Icons.Filled.AccountBalance, primary) { appState.navigateTo(SguRoute.FinanceHub) },
            RoleKpiMetric("Transactions", "المعاملات", data.paymentTransactions.size.toString(), Icons.AutoMirrored.Filled.FactCheck, semantic.success) { appState.navigateTo(SguRoute.FinanceTransactions) },
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) },
            RoleKpiMetric("Unread Chats", "رسائل غير مقروءة", data.conversations.sumOf { it.unreadCount }.toString(), Icons.Filled.ChatBubble, semantic.warning) { appState.navigateTo(SguRoute.ChatList) },
        )
        UserRole.STAFF_GENERAL -> listOf(
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) },
            RoleKpiMetric("Departments", "الأقسام", data.departments.size.toString(), Icons.Filled.AccountBalance, primary) { appState.navigateTo(SguRoute.DepartmentDirectory) },
            RoleKpiMetric("Events", "الفعاليات", data.events.size.toString(), Icons.AutoMirrored.Filled.Assignment, semantic.success) { appState.navigateTo(SguRoute.EventsList) },
            RoleKpiMetric("Unread Chats", "رسائل غير مقروءة", data.conversations.sumOf { it.unreadCount }.toString(), Icons.Filled.ChatBubble, semantic.warning) { appState.navigateTo(SguRoute.ChatList) },
        )
        UserRole.STUDENT -> emptyList()
    }

    SguPullToRefreshBox(
        isRefreshing = uiState.isManualRefreshing,
        onRefresh = { appState.refreshCurrentScreen() },
        modifier = modifier.fillMaxSize()
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.lg,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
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
                    SguTagChip(
                        text = bi(role.displayNameEn, role.displayNameAr),
                        containerColor = primary.copy(alpha = 0.14f),
                        contentColor = primary
                    )
                }
                IconButton(onClick = { appState.refreshCurrentScreen() }) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = bi("Refresh data", "تحديث البيانات"),
                        tint = SguSurfaceTheme.colors.iconAccent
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
                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                    repeat(2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                        ) {
                            repeat(2) {
                                SguSurfaceCard(
                                    modifier = Modifier.weight(1f),
                                    variant = SguCardVariant.Elevated
                                ) {
                                    SkeletonBox(modifier = Modifier.size(24.dp), height = 24.dp)
                                    Spacer(modifier = Modifier.height(SguSpacing.xs))
                                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 28.dp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.75f), height = 14.dp)
                                }
                            }
                        }
                    }
                }
            } else {
            Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                kpis.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                    ) {
                        rowItems.forEach { metric ->
                            SguStatTileCard(
                                icon = metric.icon,
                                value = metric.value,
                                label = bi(metric.labelEn, metric.labelAr),
                                tint = metric.tint,
                                modifier = Modifier.weight(1f),
                                onClick = metric.onClick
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
            SguSurfaceCard(variant = SguCardVariant.Outlined) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SguSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                ) {
                    Text(
                        text = bi("Quick Operations", "عمليات سريعة"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = bi(
                            "Pull down anywhere to refresh data manually from the server.",
                            "اسحب الشاشة للأسفل في أي وقت لتحديث البيانات يدوياً من الخادم."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    SguPrimaryButton(
                        text = bi("Open Overview", "فتح النظرة العامة"),
                        onClick = { appState.navigateTo(SguRoute.RoleManage) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (role == UserRole.TEACHING_ASSISTANT) {
                        SguOutlinedButton(
                            text = bi("Attendance & Excuses", "الحضور والأعذار"),
                            onClick = { appState.navigateTo(SguRoute.InstructorAttendance) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (role == UserRole.STAFF_FINANCE || role == UserRole.ADMIN) {
                        SguOutlinedButton(
                            text = bi("Finance Ledger", "السجل المالي"),
                            onClick = { appState.navigateTo(SguRoute.FinanceHub) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (role == UserRole.ADMIN || role == UserRole.STAFF_SUPPORT) {
                        SguOutlinedButton(
                            text = bi("Support Tickets Desk", "مكتب تذاكر الدعم"),
                            onClick = { appState.navigateTo(SguRoute.SupportTickets) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (role == UserRole.STAFF_ACADEMIC_AFFAIRS || role == UserRole.STAFF_STUDENT_AFFAIRS) {
                        SguOutlinedButton(
                            text = bi("Service Requests", "الطلبات الإدارية"),
                            onClick = { appState.navigateTo(SguRoute.MyRequests) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    SguOutlinedButton(
                        text = bi("Messages", "المحادثات"),
                        onClick = { appState.navigateTo(SguRoute.ChatList) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    }
}
