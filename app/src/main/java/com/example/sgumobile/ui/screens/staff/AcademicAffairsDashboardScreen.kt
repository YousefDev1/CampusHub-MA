package com.example.sgumobile.ui.screens.staff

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
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.AdminRequest
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.screens.instructor.WorkflowGradeBadge
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

/**
 * Module P / O – Academic Affairs Officer Operational Desk:
 * Approved grades ready to publish, enrollment change requests, transcript verifications, exam hall conflicts.
 */
@Composable
fun AcademicAffairsDashboardScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var publishCoursePair by remember { mutableStateOf<Pair<String, String>?>(null) }
    var approveRequestTarget by remember { mutableStateOf<AdminRequest?>(null) }

    val approvedGrades = uiState.data.studentGradeRows.filter { it.status == GradeStatus.APPROVED }
    val approvedByCourse = remember(approvedGrades) { approvedGrades.groupBy { it.courseId } }

    val academicRequests = uiState.data.adminRequests.filter {
        it.assignedOfficeEn.contains("Academic", ignoreCase = true) ||
            it.typeEn.contains("Academic", ignoreCase = true) ||
            it.titleEn.contains("Transcript", ignoreCase = true) ||
            it.titleEn.contains("Overload", ignoreCase = true)
    }

    // Detect shared exam hall utilization (e.g., Hall A shared across finals)
    val examsByHall = remember(uiState.data.exams) { uiState.data.exams.groupBy { it.hall } }
    val flaggedHalls = examsByHall.filterValues { it.size > 1 }

    StaffRoleGuard(
        allowedRole = UserRole.STAFF_ACADEMIC_AFFAIRS,
        title = bi("Academic Affairs desk", "مكتب الشؤون الأكاديمية"),
        subtitle = bi(
            uiState.currentUser.officeLocationEn ?: "Administration Tower, Office 214",
            uiState.currentUser.officeLocationAr ?: "برج الإدارة، مكتب ٢١٤"
        ),
        appState = appState,
        uiState = uiState,
        actions = {
            IconButton(
                onClick = { appState.navigateTo(CampusRoute.CreateAnnouncement()) },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Campaign,
                    contentDescription = bi("Publish academic notice", "نشر إعلان أكاديمي")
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
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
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

                // Registrar Pulse Strip
                item {
                    StaffHeroPulseCard(
                        badgeText = bi("Registrar publishing gate", "بوابة النشر الرسمي للدرجات"),
                        title = if (approvedGrades.isNotEmpty()) {
                            bi(
                                "${approvedGrades.size} approved grade record(s) ready to publish",
                                "${approvedGrades.size} سجل درجات معتمد جاهز للنشر"
                            )
                        } else {
                            bi("All approved grade batches published", "تم نشر جميع دفعات الدرجات المعتمدة")
                        },
                        subtitle = bi(
                            "Fall 2026 official transcripts & Spring 2027 early registration prep",
                            "كشوف درجات خريف ٢٠٢٦ وتجهيز التسجيل المبكر لربيع ٢٠٢٧"
                        ),
                        timeWindow = bi("${approvedByCourse.size} course(s)", "${approvedByCourse.size} مقرر"),
                        actionLabel = bi("Open grade publishing", "فتح نشر الدرجات"),
                        onAction = { appState.navigateTo(CampusRoute.GradePublishing) }
                    )
                }

                // 2x2 Registrar KPI Cards
                item {
                    val extended = CampusTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Ready to publish", "جاهزة للنشر"),
                                value = approvedGrades.size.toString(),
                                supporting = bi("Dept-approved rows", "معتمدة من الأقسام"),
                                icon = Icons.Filled.Publish,
                                accentColor = MaterialTheme.colorScheme.primary,
                                onClick = { appState.navigateTo(CampusRoute.GradePublishing) },
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Transcript & petitions", "كشوف والالتماسات"),
                                value = academicRequests.count { it.status != RequestStatus.COMPLETED && it.status != RequestStatus.APPROVED }.toString(),
                                supporting = bi("Verification queue", "بانتظار التحقق"),
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                accentColor = extended.info,
                                onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Enrollment records", "سجلات التسجيل"),
                                value = uiState.data.enrollmentRecords.size.toString(),
                                supporting = bi("Fall 2026 verified", "موثقة لخريف ٢٠٢٦"),
                                icon = Icons.Filled.HowToReg,
                                accentColor = extended.success,
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Exam hall alerts", "تنبيهات قاعات الامتحان"),
                                value = flaggedHalls.size.toString(),
                                supporting = bi("Shared hall checks", "مراجعة القاعات المشتركة"),
                                icon = Icons.Filled.EventBusy,
                                accentColor = extended.warning,
                                onClick = { appState.navigateTo(CampusRoute.ExamsSchedule) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Approved Grades Ready to Publish
                item {
                    StaffSectionHeader(
                        title = bi("Approved grades ready to publish", "الدرجات المعتمدة الجاهزة للنشر"),
                        actionLabel = bi("Publishing center", "مركز النشر"),
                        onAction = { appState.navigateTo(CampusRoute.GradePublishing) }
                    )
                }
                if (approvedByCourse.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = bi("Publishing queue clear", "لا توجد درجات بانتظار النشر"),
                            description = bi(
                                "New batches appear here once Department Heads approve submitted grades.",
                                "تظهر الدفعات الجديدة هنا فور اعتمادها من رؤساء الأقسام."
                            ),
                            icon = Icons.Filled.Publish
                        )
                    }
                } else {
                    approvedByCourse.forEach { (cId, rows) ->
                        val code = rows.first().courseCode
                        val course = uiState.data.courses.firstOrNull { it.id == cId }
                        item(key = "aa-pub-$cId") {
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CampusTagChip(text = code)
                                    WorkflowGradeBadge(status = GradeStatus.APPROVED)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = course?.let { bi(it.nameEn, it.nameAr) } ?: code,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = bi(
                                        "${rows.size} approved student grade(s) · Approved by ${rows.first().lastModifiedByEn}",
                                        "${rows.size} درجة معتمدة · معتمدة بواسطة ${rows.first().lastModifiedByAr}"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                CampusPrimaryButton(
                                    text = bi("Publish course batch (${rows.size})", "نشر الدفعة رسمياً (${rows.size})"),
                                    onClick = { publishCoursePair = cId to code },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Enrollment Changes & Transcript Verifications
                item {
                    StaffSectionHeader(
                        title = bi("Transcripts & enrollment requests", "كشوف الدرجات وطلبات التسجيل"),
                        actionLabel = bi("All requests", "كل الطلبات"),
                        onAction = { appState.navigateTo(CampusRoute.MyRequests) }
                    )
                }
                items(academicRequests, key = { it.id }) { req ->
                    CampusCard(
                        variant = CampusCardVariant.Outlined,
                        onClick = { appState.navigateTo(CampusRoute.RequestDetail(req.id)) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTagChip(text = req.id)
                            RequestStatusPill(status = req.status)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = bi(req.titleEn, req.titleAr),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${bi(req.requesterNameEn, req.requesterNameAr)} (${req.requesterId}) · ${req.createdAt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (req.status != RequestStatus.COMPLETED && req.status != RequestStatus.APPROVED) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusPrimaryButton(
                                    text = bi("Verify & approve", "تحقق واعتماد"),
                                    onClick = { approveRequestTarget = req },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = bi("Details", "التفاصيل"),
                                    onClick = { appState.navigateTo(CampusRoute.RequestDetail(req.id)) },
                                    modifier = Modifier.weight(0.8f)
                                )
                            }
                        }
                    }
                }

                // Exam Hall Conflicts & Schedule Oversight
                item {
                    StaffSectionHeader(
                        title = bi("Exam hall allocation & checks", "مراجعة قاعات وجدول الامتحانات"),
                        actionLabel = bi("Full schedule", "جدول الامتحانات"),
                        onAction = { appState.navigateTo(CampusRoute.ExamsSchedule) }
                    )
                }
                if (flaggedHalls.isNotEmpty()) {
                    flaggedHalls.forEach { (hallName, hallExams) ->
                        item(key = "hall-$hallName") {
                            val extended = CampusTheme.extendedColors
                            val glassColors = GlassTheme.colors
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                intensity = GlassIntensity.Thick,
                                shape = GlassShapes.card,
                                elevation = GlassElevation.card,
                                accentGlow = extended.warning
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Warning,
                                            contentDescription = null,
                                            tint = extended.warning,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = bi(
                                                "Multi-session hall check: $hallName (${hallExams.size} finals)",
                                                "مراجعة قاعة متعددة الجلسات: $hallName (${hallExams.size} امتحانات)"
                                            ),
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = glassColors.textPrimary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = hallExams.joinToString(" · ") { "${it.courseCode} (${it.date}, ${it.time})" },
                                        style = CampusTextStyles.tabularLabel,
                                        color = glassColors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    CampusOutlinedButton(
                                        text = bi("Verify seating chart", "مراجعة مخطط المقاعد"),
                                        onClick = { appState.navigateTo(CampusRoute.ExamsSchedule) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    publishCoursePair?.let { (cId, code) ->
        val count = approvedGrades.count { it.courseId == cId }
        CampusConfirmationDialog(
            title = bi("Publish $code grades officially?", "نشر درجات $code رسمياً؟"),
            message = bi(
                "Release $count approved grade record(s) to student transcripts and trigger student notifications.",
                "سيتم نشر $count سجل درجات معتمد في كشوف الطلاب وإرسال إشعارات فورية."
            ),
            confirmLabel = bi("Publish grades", "نشر الدرجات"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.publishCourseGradesBatch(cId)
                publishCoursePair = null
            },
            onDismiss = { publishCoursePair = null }
        )
    }

    approveRequestTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Verify & approve ${target.id}?", "التحقق واعتماد الطلب ${target.id}؟"),
            message = bi(
                "Confirm academic verification for \"${target.titleEn}\" (${target.requesterNameEn}).",
                "تأكيد التحقق الأكاديمي والموافقة على \"${target.titleAr}\" للطالب ${target.requesterNameAr}."
            ),
            confirmLabel = bi("Verify & approve", "اعتماد الطلب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.updateRequestStatus(
                    target.id,
                    RequestStatus.APPROVED,
                    "Verified by Academic Affairs Registrar.",
                    "تم التحقق والاعتماد من مكتب الشؤون الأكاديمية."
                )
                approveRequestTarget = null
            },
            onDismiss = { approveRequestTarget = null }
        )
    }
}
