package com.example.sgumobile.ui.screens.admin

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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

private data class AdminModuleTile(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val icon: ImageVector,
    val route: CampusRoute
)

/**
 * Module N / P – System Administrator Executive Dashboard.
 */
@Composable
fun AdminDashboardScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val data = uiState.data
    val totalStudents = data.faculties.sumOf { it.studentsCount }.coerceAtLeast(
        data.users.count { it.role == UserRole.STUDENT }
    )
    val activeFacultyStaff = data.users.count { it.role != UserRole.STUDENT && it.isActive }
    val enrolledCourses = data.courses.size
    val openRequests = data.adminRequests.count {
        it.status == RequestStatus.PENDING ||
            it.status == RequestStatus.IN_REVIEW ||
            it.status == RequestStatus.INFO_REQUESTED
    }
    val pendingGradeApprovals = data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }
    val pendingGradePublishing = data.studentGradeRows.count { it.status == GradeStatus.APPROVED }

    val managementModules = listOf(
        AdminModuleTile("Users", "المستخدمون", "${data.users.size} accounts", "${data.users.size} حساب", Icons.Filled.ManageAccounts, CampusRoute.UserManagement),
        AdminModuleTile("Roles & RBAC", "الأدوار والصلاحيات", "7 institutional roles", "٧ أدوار مؤسسية", Icons.Filled.AdminPanelSettings, CampusRoute.RolesPermissions),
        AdminModuleTile("Faculties", "الكليات", "${data.faculties.size} faculties", "${data.faculties.size} كليات", Icons.Filled.AccountBalance, CampusRoute.FacultyManagement),
        AdminModuleTile("Departments", "الأقسام", "${data.departments.size} departments", "${data.departments.size} أقسام", Icons.Filled.Apartment, CampusRoute.DepartmentManagement),
        AdminModuleTile("Courses", "المقررات", "${data.courses.size} active", "${data.courses.size} نشط", Icons.AutoMirrored.Filled.MenuBook, CampusRoute.CourseManagementAdmin),
        AdminModuleTile("Enrollments", "التسجيلات", "${data.enrollmentRecords.size} records", "${data.enrollmentRecords.size} سجل", Icons.Filled.HowToReg, CampusRoute.EnrollmentManagement),
        AdminModuleTile("Analytics", "التقارير والتحليلات", "Charts & SLA", "الرسوم والأداء", Icons.Filled.Analytics, CampusRoute.SystemAnalytics),
        AdminModuleTile("Audit logs", "سجلات التدقيق", "${data.auditLogs.size} events", "${data.auditLogs.size} حدث", Icons.Filled.History, CampusRoute.AuditLogs),
        AdminModuleTile("Grade approvals", "اعتماد الدرجات", "$pendingGradeApprovals submitted", "$pendingGradeApprovals مُرسل", Icons.Filled.Verified, CampusRoute.GradeApprovalQueue),
        AdminModuleTile("Grade publishing", "نشر الدرجات", "$pendingGradePublishing approved", "$pendingGradePublishing مُعتمد", Icons.Filled.Publish, CampusRoute.GradePublishing),
        AdminModuleTile("Announcements", "الإعلانات", "${data.announcements.size} notices", "${data.announcements.size} إعلان", Icons.Filled.Campaign, CampusRoute.AnnouncementsFeed),
        AdminModuleTile("Events", "الفعاليات", "${data.campusEvents.size} campus events", "${data.campusEvents.size} فعاليات", Icons.Filled.Event, CampusRoute.EventsList),
        AdminModuleTile("Admin requests", "الطلبات الإدارية", "$openRequests open", "$openRequests مفتوح", Icons.AutoMirrored.Filled.Assignment, CampusRoute.MyRequests),
        AdminModuleTile("System settings", "إعدادات النظام", "Term & banners", "الفصل والصيانة", Icons.Filled.Settings, CampusRoute.SystemSettings)
    )

    val termLabel = data.currentTermLabel.ifBlank {
        bi("Live directory", "الدليل المباشر")
    }
    AdminRoleGuard(
        title = bi("Admin governance", "إدارة وحوكمة النظام"),
        subtitle = bi("El Saleheya El Gadida University", "جامعة الصالحية الجديدة"),
        appState = appState,
        uiState = uiState,
        showBack = false,
        actions = {
            IconButton(
                onClick = { appState.navigateTo(CampusRoute.SystemSettings) },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Settings,
                    contentDescription = bi("Open system settings", "فتح إعدادات النظام")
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
            isLoading = uiState.isLoading && data.users.isEmpty() && data.courses.isEmpty(),
            isOffline = uiState.isOffline && data.users.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = data.users.isEmpty() && data.courses.isEmpty() && data.faculties.isEmpty(),
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No system telemetry available", "لا تتوفر بيانات للنظام حالياً"),
            emptyDescription = bi(
                "Institutional metrics and audit logs will populate automatically.",
                "ستظهر مؤشرات الأداء وسجلات التدقيق تلقائياً."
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
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Signature Executive Institutional Pulse
                item {
                    AdminHeroPulseCard(
                        badgeText = bi("System directory synced", "تمت مزامنة دليل النظام"),
                        title = bi("SGU Governance", "مركز حوكمة جامعة SGU"),
                        subtitle = bi(
                            "${uiState.currentUser.nameEn} · ${data.users.size} account(s) · ${data.auditLogs.size} audit event(s)",
                            "${uiState.currentUser.nameAr} · ${data.users.size} حساب · ${data.auditLogs.size} سجل تدقيق"
                        ),
                        timeWindow = termLabel,
                        actionLabel = bi("Open analytics", "عرض التحليلات"),
                        onAction = { appState.navigateTo(CampusRoute.SystemAnalytics) }
                    )
                }

                // Pending Approvals Governance Alert
                if (pendingGradeApprovals > 0 || pendingGradePublishing > 0 || openRequests > 0) {
                    item {
                        val extended = CampusTheme.extendedColors
                        val glassColors = GlassTheme.colors
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Thick,
                            shape = GlassShapes.card,
                            elevation = GlassElevation.card,
                            accentGlow = extended.warning
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = extended.warning,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = bi("Pending institutional actions", "إجراءات حوكمة بانتظار المراجعة"),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = glassColors.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = bi(
                                        "$pendingGradeApprovals grade(s) awaiting approval · $pendingGradePublishing ready to publish · $openRequests open student request(s).",
                                        "$pendingGradeApprovals درجة بانتظار الاعتماد · $pendingGradePublishing جاهزة للنشر · $openRequests طلبات طلاب مفتوحة."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusPrimaryButton(
                                        text = bi("Review grades", "مراجعة الدرجات"),
                                        onClick = { appState.navigateTo(CampusRoute.GradeApprovalQueue) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    CampusOutlinedButton(
                                        text = bi("Requests", "الطلبات"),
                                        onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // KPI Statistics Cards (2x2 + Full-width System Health)
                item {
                    val extended = CampusTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminKpiTile(
                                label = bi("Total students", "إجمالي الطلاب"),
                                value = "%,d".format(totalStudents),
                                supporting = bi("Across ${data.faculties.size} faculties", "عبر ${data.faculties.size} كليات"),
                                icon = Icons.Filled.School,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = { appState.navigateTo(CampusRoute.UserManagement) },
                                modifier = Modifier.weight(1f)
                            )
                            AdminKpiTile(
                                label = bi("Active faculty & staff", "أعضاء التدريس والموظفون"),
                                value = activeFacultyStaff.toString(),
                                supporting = bi("Verified directory", "الدليل الموثق"),
                                icon = Icons.Filled.Groups,
                                accentColor = extended.info,
                                onClick = { appState.navigateTo(CampusRoute.UserManagement) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AdminKpiTile(
                                label = bi("Enrolled courses", "المقررات النشطة"),
                                value = enrolledCourses.toString(),
                                supporting = bi("${data.enrollmentRecords.size} enrollments", "${data.enrollmentRecords.size} سجل تسجيل"),
                                icon = Icons.AutoMirrored.Filled.MenuBook,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                onClick = { appState.navigateTo(CampusRoute.CourseManagementAdmin) },
                                modifier = Modifier.weight(1f)
                            )
                            AdminKpiTile(
                                label = bi("Open requests", "الطلبات المفتوحة"),
                                value = openRequests.toString(),
                                supporting = bi("Awaiting review", "بانتظار المراجعة"),
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                accentColor = extended.warning,
                                onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        AdminKpiTile(
                            label = bi("Audit & compliance", "التدقيق والامتثال"),
                            value = data.auditLogs.size.toString(),
                            supporting = bi(
                                "${data.auditLogs.size} synced governance events",
                                "${data.auditLogs.size} سجل تدقيق مزامن"
                            ),
                            icon = Icons.Filled.HealthAndSafety,
                            accentColor = extended.success,
                            onClick = { appState.navigateTo(CampusRoute.AuditLogs) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Quick Management Grid (Links to every Module N/P screen)
                item {
                    AdminSectionHeader(
                        title = bi("Administration modules", "وحدات إدارة النظام")
                    )
                }
                items(managementModules.chunked(2)) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { module ->
                            AdminModuleGridCard(
                                module = module,
                                onClick = { appState.navigateTo(module.route) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // Recent System Activity Feed
                item {
                    AdminSectionHeader(
                        title = bi("Recent system activity", "أحدث نشاط النظام"),
                        actionLabel = bi("Audit logs", "سجلات التدقيق"),
                        onAction = { appState.navigateTo(CampusRoute.AuditLogs) }
                    )
                }
                items(data.systemActivities.take(4), key = { it.id }) { activity ->
                    val isPositive = !activity.metricDelta.startsWith("-")
                    val extended = CampusTheme.extendedColors
                    CampusCard(variant = CampusCardVariant.Outlined) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi(activity.titleEn, activity.titleAr),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = bi(activity.subtitleEn, activity.subtitleAr),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = activity.metricValue,
                                    style = CampusTextStyles.tabularMetric.copy(fontSize = 18.sp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isPositive) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                        contentDescription = null,
                                        tint = if (isPositive) extended.success else extended.info,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activity.metricDelta,
                                        style = CampusTextStyles.tabularLabel,
                                        color = if (isPositive) extended.success else extended.info
                                    )
                                }
                            }
                        }
                    }
                }

                // Latest Audit Log Preview
                items(data.auditLogs.take(3), key = { it.id }) { entry ->
                    CampusCard(
                        variant = CampusCardVariant.Outlined,
                        onClick = { appState.navigateTo(CampusRoute.AuditLogs) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTagChip(text = entry.actorRole.displayName(uiState.isArabic))
                            AuditSeverityBadge(severity = entry.severity)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = bi(entry.actionEn, entry.actionAr),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${bi(entry.actorNameEn, entry.actorNameAr)} · ${entry.ipAddress} · ${entry.timestamp}",
                            style = CampusTextStyles.tabularLabel,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun AdminModuleGridCard(
    module: AdminModuleTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glassColors = GlassTheme.colors
    GlassCard(
        modifier = modifier.defaultMinSize(minHeight = 96.dp),
        intensity = GlassIntensity.Regular,
        accentGlow = MaterialTheme.colorScheme.secondary,
        onClick = onClick
    ) {
        Icon(
            imageVector = module.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = bi(module.titleEn, module.titleAr),
            style = MaterialTheme.typography.titleSmall,
            color = glassColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = bi(module.subtitleEn, module.subtitleAr),
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
