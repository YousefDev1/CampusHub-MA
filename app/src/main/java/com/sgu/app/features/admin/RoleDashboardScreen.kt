package com.sgu.app.features.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*

private data class RoleKpiMetric(
    val labelEn: String,
    val labelAr: String,
    val value: String,
    val icon: ImageVector,
    val tint: Color,
    val onClick: (() -> Unit)? = null,
)

private data class QuickDestination(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val onClick: () -> Unit,
)

/**
 * Clean KPI-focused Home Dashboard shared by Admin and Instructor roles
 * with direct 1-tap navigation to every core tool.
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
                RoleKpiMetric("Active Courses", "المقررات النشطة", totalCourses.toString(), Icons.Filled.School, semantic.success) { appState.selectBottomTab(SguRoute.AdminCourses) },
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

    val destinations = when (role) {
        UserRole.ADMIN -> listOf(
            QuickDestination(
                titleEn = "Timetable Management",
                titleAr = "إدارة الجدول الدراسي",
                subtitleEn = "Schedule slots by faculty & detect room/time conflicts",
                subtitleAr = "إضافة وتعديل وحذف المواعيد حسب الكلية مع فحص التعارضات",
                onClick = { appState.navigateTo(SguRoute.Timetable) },
            ),
            QuickDestination(
                titleEn = "Courses & Archive",
                titleAr = "المقررات والأرشيف",
                subtitleEn = "Add, edit, soft-delete or restore archived courses (${data.archivedCourses.size})",
                subtitleAr = "إدارة المقررات النشطة واستعادة المقررات المؤرشفة (${data.archivedCourses.size})",
                onClick = { appState.selectBottomTab(SguRoute.AdminCourses) },
            ),
            QuickDestination(
                titleEn = "Student Enrollments",
                titleAr = "تسجيل الطلاب بالمقررات",
                subtitleEn = "Enroll or drop students per course & faculty",
                subtitleAr = "إضافة وإزالة الطلاب حسب المقرر والكلية",
                onClick = { appState.selectBottomTab(SguRoute.AdminEnrollments) },
            ),
            QuickDestination(
                titleEn = "Users & Access",
                titleAr = "المستخدمون والصلاحيات",
                subtitleEn = "Manage students, instructors, and suspend/activate accounts",
                subtitleAr = "إدارة الطلاب والمعيدين وإيقاف أو تفعيل الحسابات",
                onClick = { appState.selectBottomTab(SguRoute.AdminUsers) },
            ),
            QuickDestination(
                titleEn = "Announcements",
                titleAr = "الإعلانات",
                subtitleEn = "Publish, pin & filter announcements",
                subtitleAr = "نشر وتثبيت وتصفية الإعلانات",
                onClick = { appState.navigateTo(SguRoute.AnnouncementsFeed) },
            ),
            QuickDestination(
                titleEn = "Campus Events",
                titleAr = "الفعاليات الجامعية",
                subtitleEn = "Create & manage events and RSVPs",
                subtitleAr = "إنشاء وإدارة الفعاليات والحضور",
                onClick = { appState.navigateTo(SguRoute.EventsList) },
            ),
        )
        UserRole.TEACHING_ASSISTANT -> listOf(
            QuickDestination(
                titleEn = "My Courses & Materials",
                titleAr = "مقرراتي والمحتوى",
                subtitleEn = "Upload files, links & manage assigned courses",
                subtitleAr = "رفع الملفات والروابط وإدارة المقررات المسندة",
                onClick = { appState.selectBottomTab(SguRoute.InstructorCourses) },
            ),
            QuickDestination(
                titleEn = "Coursework Grades",
                titleAr = "رصد أعمال السنة",
                subtitleEn = "Enter coursework scores (0–40) & publish",
                subtitleAr = "إدخال درجات أعمال السنة (0–40) ونشرها",
                onClick = { appState.selectBottomTab(SguRoute.InstructorGrades) },
            ),
            QuickDestination(
                titleEn = "Teaching Timetable",
                titleAr = "جدول المحاضرات",
                subtitleEn = "View your weekly teaching schedule offline",
                subtitleAr = "عرض جدولك الأسبوعي بدون إنترنت",
                onClick = { appState.navigateTo(SguRoute.Timetable) },
            ),
            QuickDestination(
                titleEn = "Announcements",
                titleAr = "الإعلانات",
                subtitleEn = "Post notices for your courses, department or faculty",
                subtitleAr = "نشر إعلانات لمقرراتك أو قسمك أو كليتك",
                onClick = { appState.selectBottomTab(SguRoute.AnnouncementsFeed) },
            ),
            QuickDestination(
                titleEn = "Campus Events",
                titleAr = "الفعاليات الجامعية",
                subtitleEn = "Browse or create campus events",
                subtitleAr = "تصفح أو إنشاء الفعاليات الجامعية",
                onClick = { appState.navigateTo(SguRoute.EventsList) },
            ),
        )
        UserRole.STUDENT -> emptyList()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = user.displayName(uiState.isArabic),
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
                text = bi("Overview", "نظرة عامة"),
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
            if (!isInitialLoading && kpis.size == 3) {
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

        item(key = "quick_nav_title") {
            Text(
                text = bi("Quick Navigation", "الوصول السريع للأقسام"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        items(destinations.size, key = { destinations[it].titleEn }) { index ->
            val dest = destinations[index]
            SguEntityCard(
                title = bi(dest.titleEn, dest.titleAr),
                subtitle = bi(dest.subtitleEn, dest.subtitleAr),
                onClick = dest.onClick,
            )
        }
    }
    }
    }
}
