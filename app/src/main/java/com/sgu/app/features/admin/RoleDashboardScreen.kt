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
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguStatTileCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.feedback.SkeletonBox
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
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
 * Lightweight, KPI-focused Home Dashboard shared by Admin and Instructor roles.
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
            val publishedNotices = stats?.announcementsPublished?.takeIf { it > 0 } ?: data.announcements.size
            val totalEnrollments = stats?.totalEnrollments ?: data.enrollmentRecords.size
            listOf(
                RoleKpiMetric("Total Users", "إجمالي المستخدمين", totalUsers.toString(), Icons.Filled.ManageAccounts, primary) { appState.selectBottomTab(SguRoute.AdminUsers) },
                RoleKpiMetric("Courses", "المقررات", totalCourses.toString(), Icons.Filled.School, semantic.success) { appState.selectBottomTab(SguRoute.AdminCourses) },
                RoleKpiMetric("Enrollments", "التسجيلات", totalEnrollments.toString(), Icons.AutoMirrored.Filled.FactCheck, primary) { appState.selectBottomTab(SguRoute.AdminEnrollments) },
                RoleKpiMetric("Announcements", "الإعلانات", publishedNotices.toString(), Icons.Filled.Campaign, primary) { appState.navigateTo(SguRoute.AnnouncementsFeed) }
            )
        }
        UserRole.TEACHING_ASSISTANT -> listOf(
            RoleKpiMetric("My Courses", "مقرراتي", data.courses.size.toString(), Icons.Filled.School, primary) { appState.selectBottomTab(SguRoute.InstructorCourses) },
            RoleKpiMetric("Grade Entry", "رصد الدرجات", data.studentGradeRows.size.toString(), Icons.Filled.Grade, semantic.success) { appState.selectBottomTab(SguRoute.InstructorGrades) },
            RoleKpiMetric("Announcements", "الإعلانات", data.announcements.size.toString(), Icons.Filled.Campaign, primary) { appState.selectBottomTab(SguRoute.AnnouncementsFeed) }
        )
        UserRole.STUDENT -> emptyList()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Welcome, ${user.nameEn}", "مرحباً، ${user.displayName(true)}"),
                subtitle = bi(role.displayNameEn, role.displayNameAr),
                actions = {
                    IconButton(onClick = { appState.refreshCurrentScreen() }) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = bi("Refresh data", "تحديث البيانات"),
                            tint = SguSurfaceTheme.colors.iconAccent
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
    SguPullToRefreshBox(
        isRefreshing = uiState.isManualRefreshing,
        onRefresh = { appState.refreshCurrentScreen() },
        modifier = Modifier.fillMaxSize().padding(innerPadding)
    ) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.sm,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
    ) {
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
            data.studentGradeRows.isEmpty()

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
            } else if (kpis.size == 3) {
            Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                ) {
                    kpis.take(2).forEach { metric ->
                        SguStatTileCard(
                            icon = metric.icon,
                            value = metric.value,
                            label = bi(metric.labelEn, metric.labelAr),
                            tint = metric.tint,
                            modifier = Modifier.weight(1f),
                            onClick = metric.onClick
                        )
                    }
                }
                val third = kpis[2]
                SguStatTileCard(
                    icon = third.icon,
                    value = third.value,
                    label = bi(third.labelEn, third.labelAr),
                    tint = third.tint,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = third.onClick
                )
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
                        text = if (role == UserRole.ADMIN) {
                            bi("Manage Users", "إدارة المستخدمين")
                        } else {
                            bi("Open Gradebook", "فتح سجل الدرجات")
                        },
                        onClick = {
                            if (role == UserRole.ADMIN) {
                                appState.selectBottomTab(SguRoute.AdminUsers)
                            } else {
                                appState.selectBottomTab(SguRoute.InstructorGrades)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    }
    }
}
