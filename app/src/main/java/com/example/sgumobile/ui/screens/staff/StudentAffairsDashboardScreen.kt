package com.example.sgumobile.ui.screens.staff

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
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.window.Dialog
import com.example.sgumobile.model.AdminRequest
import com.example.sgumobile.model.ComplaintItem
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDestructiveButton
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.EmptyStateView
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

/**
 * Module P / O – Student Affairs Officer Operational Desk:
 * Pending student service requests, complaints queue, event approvals, SLA deadlines, KPI cards, one-tap review actions.
 */
@Composable
fun StudentAffairsDashboardScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var approveRequestTarget by remember { mutableStateOf<AdminRequest?>(null) }
    var rejectRequestTarget by remember { mutableStateOf<AdminRequest?>(null) }
    var infoRequestTarget by remember { mutableStateOf<AdminRequest?>(null) }
    var resolveComplaintTarget by remember { mutableStateOf<ComplaintItem?>(null) }

    val allRequests = uiState.data.adminRequests
    val activeRequests = allRequests.filter {
        it.status == RequestStatus.PENDING ||
            it.status == RequestStatus.IN_REVIEW ||
            it.status == RequestStatus.INFO_REQUESTED
    }
    val openComplaints = uiState.data.complaints.filter {
        it.status != RequestStatus.COMPLETED && it.status != RequestStatus.REJECTED
    }
    val events = uiState.data.campusEvents

    StaffRoleGuard(
        allowedRole = UserRole.STAFF_STUDENT_AFFAIRS,
        title = bi("Student Affairs desk", "مكتب شؤون الطلاب"),
        subtitle = bi(
            uiState.currentUser.officeLocationEn ?: "Student Services Building, Window 3",
            uiState.currentUser.officeLocationAr ?: "مبنى خدمات الطلاب، شباك ٣"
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
                    contentDescription = bi("Create announcement", "إنشاء إعلان")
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

                // SLA Pulse Strip
                item {
                    val urgentReq = activeRequests.firstOrNull()
                    StaffHeroPulseCard(
                        badgeText = bi("SLA deadline monitor", "متابعة مهلة الإنجاز SLA"),
                        title = if (urgentReq != null) {
                            "${urgentReq.id} · ${bi(urgentReq.titleEn, urgentReq.titleAr)}"
                        } else {
                            bi("All student requests within SLA", "جميع طلبات الطلاب ضمن المهلة المحددة")
                        },
                        subtitle = if (urgentReq != null) {
                            bi(
                                "Requested by ${urgentReq.requesterNameEn} · Target SLA: 2 business days",
                                "مُقدّم من ${urgentReq.requesterNameAr} · المهلة المستهدفة: يومان عمل"
                            )
                        } else {
                            bi("Average turnaround: 1.8 business days", "متوسط الإنجاز: ١.٨ يوم عمل")
                        },
                        timeWindow = bi("${activeRequests.size} open", "${activeRequests.size} مفتوح"),
                        actionLabel = if (urgentReq != null) bi("Inspect request", "فحص الطلب") else bi("All requests", "كل الطلبات"),
                        onAction = {
                            if (urgentReq != null) {
                                appState.navigateTo(CampusRoute.RequestDetail(urgentReq.id))
                            } else {
                                appState.navigateTo(CampusRoute.MyRequests)
                            }
                        }
                    )
                }

                // KPI Cards
                item {
                    val extended = CampusTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Pending requests", "طلبات معلقة"),
                                value = activeRequests.size.toString(),
                                supporting = bi("Certificates & letters", "شهادات وخطابات"),
                                icon = Icons.AutoMirrored.Filled.Assignment,
                                accentColor = extended.warning,
                                onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Complaints queue", "قائمة الشكاوى"),
                                value = openComplaints.size.toString(),
                                supporting = bi("${uiState.data.complaints.size} total logged", "${uiState.data.complaints.size} إجمالي"),
                                icon = Icons.Filled.ReportProblem,
                                accentColor = MaterialTheme.colorScheme.error,
                                onClick = { appState.navigateTo(CampusRoute.ComplaintsList) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Campus events", "فعاليات الحرم"),
                                value = events.size.toString(),
                                supporting = bi("RSVP & check-in active", "التسجيل والحضور نشط"),
                                icon = Icons.Filled.Event,
                                accentColor = MaterialTheme.colorScheme.secondary,
                                onClick = { appState.navigateTo(CampusRoute.EventsList) },
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Avg SLA turnaround", "متوسط الإنجاز"),
                                value = "1.8d",
                                supporting = bi("Target <= 2.0 days", "الهدف <= ٢.٠ يوم"),
                                icon = Icons.Filled.Schedule,
                                accentColor = extended.success,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Pending Student Service Requests Queue
                item {
                    StaffSectionHeader(
                        title = bi("Student service requests queue", "طلبات الخدمات الطلابية"),
                        actionLabel = bi("View all", "عرض الكل"),
                        onAction = { appState.navigateTo(CampusRoute.MyRequests) }
                    )
                }
                if (activeRequests.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = bi("Service queue clear", "لا توجد طلبات معلقة"),
                            description = bi("All student requests have been processed.", "تمت معالجة جميع طلبات الطلاب."),
                            icon = Icons.AutoMirrored.Filled.Assignment
                        )
                    }
                } else {
                    items(activeRequests, key = { it.id }) { request ->
                        CampusCard(
                            variant = CampusCardVariant.Outlined,
                            onClick = { appState.navigateTo(CampusRoute.RequestDetail(request.id)) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusTagChip(text = request.id)
                                    Text(
                                        text = request.createdAt,
                                        style = CampusTextStyles.tabularLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                RequestStatusPill(status = request.status)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = bi(request.titleEn, request.titleAr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${bi(request.requesterNameEn, request.requesterNameAr)} (${request.requesterId}) · ${bi(request.assignedOfficeEn, request.assignedOfficeAr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusPrimaryButton(
                                    text = bi("Approve", "موافقة"),
                                    onClick = { approveRequestTarget = request },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = bi("Request info", "استكمال"),
                                    onClick = { infoRequestTarget = request },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = bi("Reject", "رفض"),
                                    onClick = { rejectRequestTarget = request },
                                    modifier = Modifier.weight(0.85f)
                                )
                            }
                        }
                    }
                }

                // Complaints Queue
                item {
                    StaffSectionHeader(
                        title = bi("Student complaints queue", "قائمة شكاوى الطلاب"),
                        actionLabel = bi("All complaints", "كل الشكاوى"),
                        onAction = { appState.navigateTo(CampusRoute.ComplaintsList) }
                    )
                }
                items(uiState.data.complaints, key = { it.id }) { complaint ->
                    CampusCard(variant = CampusCardVariant.Outlined) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CampusTagChip(text = complaint.id)
                                if (complaint.isAnonymous) {
                                    Icon(
                                        imageVector = Icons.Filled.VisibilityOff,
                                        contentDescription = bi("Anonymous complaint", "شكوى مجهولة الهوية"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            RequestStatusPill(status = complaint.status)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = bi(complaint.subjectEn, complaint.subjectAr),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${bi(complaint.targetDepartmentEn, complaint.targetDepartmentAr)} · ${complaint.submittedAt}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (complaint.status != RequestStatus.COMPLETED) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusOutlinedButton(
                                    text = bi("Mark in review", "قيد المراجعة"),
                                    onClick = {
                                        appState.updateComplaintStatus(
                                            complaint.id,
                                            RequestStatus.IN_REVIEW,
                                            "Assigned to Student Affairs investigator.",
                                            "تمت الإحالة لمراجع شؤون الطلاب."
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusPrimaryButton(
                                    text = bi("Resolve", "إغلاق وحل"),
                                    onClick = { resolveComplaintTarget = complaint },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Event Approvals & Operations
                item {
                    StaffSectionHeader(
                        title = bi("Event approvals & check-in", "اعتماد الفعاليات وتسجيل الحضور"),
                        actionLabel = bi("Events hub", "مركز الفعاليات"),
                        onAction = { appState.navigateTo(CampusRoute.EventsList) }
                    )
                }
                items(events, key = { it.id }) { event ->
                    CampusCard(
                        variant = CampusCardVariant.Outlined,
                        onClick = { appState.navigateTo(CampusRoute.EventDetail(event.id)) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTagChip(text = bi(event.categoryEn, event.categoryAr))
                            Text(
                                text = "${event.attendeesCount}/${event.capacity} · ${event.date}",
                                style = CampusTextStyles.tabularLabel,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = bi(event.titleEn, event.titleAr),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${bi(event.locationEn, event.locationAr)} · ${bi(event.organizerEn, event.organizerAr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CampusOutlinedButton(
                                text = bi("Approve venue", "اعتماد القاعة"),
                                onClick = {
                                    appState.logAudit(
                                        actionEn = "Approved venue & logistics for ${event.titleEn}",
                                        actionAr = "اعتماد قاعة وتجهيزات فعالية ${event.titleAr}",
                                        targetEn = event.id,
                                        targetAr = event.id
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CampusPrimaryButton(
                                text = bi("Check-in desk", "تسجيل الحضور"),
                                onClick = { appState.navigateTo(CampusRoute.EventCheckIn(event.id)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    approveRequestTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Approve request ${target.id}?", "الموافقة على الطلب ${target.id}؟"),
            message = bi(
                "Approve \"${target.titleEn}\" for ${target.requesterNameEn}. The student will be notified immediately.",
                "الموافقة على \"${target.titleAr}\" للطالب ${target.requesterNameAr} وإرسال إشعار فوري."
            ),
            confirmLabel = bi("Approve request", "الموافقة على الطلب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.updateRequestStatus(
                    requestId = target.id,
                    newStatus = RequestStatus.APPROVED,
                    noteEn = "Verified and approved by Student Affairs Directorate.",
                    noteAr = "تمت المراجعة والموافقة من إدارة شؤون الطلاب."
                )
                approveRequestTarget = null
            },
            onDismiss = { approveRequestTarget = null }
        )
    }

    infoRequestTarget?.let { target ->
        StaffNoteActionDialog(
            title = bi("Request additional information", "طلب استكمال بيانات"),
            message = bi(
                "Specify what documents or details ${target.requesterNameEn} must provide for ${target.id}.",
                "وضح المستندات أو البيانات المطلوبة من ${target.requesterNameAr} للطلب ${target.id}."
            ),
            confirmLabel = bi("Send request", "إرسال الطلب"),
            isDestructive = false,
            isArabic = uiState.isArabic,
            onDismiss = { infoRequestTarget = null },
            onConfirm = { note ->
                appState.updateRequestStatus(target.id, RequestStatus.INFO_REQUESTED, note, note)
                infoRequestTarget = null
            }
        )
    }

    rejectRequestTarget?.let { target ->
        StaffNoteActionDialog(
            title = bi("Reject request ${target.id}?", "رفض الطلب ${target.id}؟"),
            message = bi(
                "Provide a clear rejection reason for ${target.requesterNameEn}.",
                "اذكر سبب الرفض بوضوح للطالب ${target.requesterNameAr}."
            ),
            confirmLabel = bi("Reject request", "رفض الطلب"),
            isDestructive = true,
            isArabic = uiState.isArabic,
            onDismiss = { rejectRequestTarget = null },
            onConfirm = { reason ->
                appState.updateRequestStatus(target.id, RequestStatus.REJECTED, reason, reason)
                rejectRequestTarget = null
            }
        )
    }

    resolveComplaintTarget?.let { target ->
        StaffNoteActionDialog(
            title = bi("Resolve complaint ${target.id}", "حل وإغلاق الشكوى ${target.id}"),
            message = bi(
                "Record the corrective action taken for \"${target.subjectEn}\".",
                "سجّل الإجراء التصحيحي المتخذ بشأن \"${target.subjectAr}\"."
            ),
            confirmLabel = bi("Mark resolved", "تحديد كمحلولة"),
            isDestructive = false,
            isArabic = uiState.isArabic,
            onDismiss = { resolveComplaintTarget = null },
            onConfirm = { resolution ->
                appState.updateComplaintStatus(target.id, RequestStatus.COMPLETED, resolution, resolution)
                resolveComplaintTarget = null
            }
        )
    }
}

@Composable
internal fun StaffNoteActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val glassColors = GlassTheme.colors

    Dialog(onDismissRequest = onDismiss) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            intensity = GlassIntensity.Thick,
            shape = GlassShapes.dialog,
            elevation = GlassElevation.modal,
            accentGlow = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = glassColors.textPrimary
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textSecondary
                )
                CampusTextField(
                    value = note,
                    onValueChange = { note = it; error = null },
                    label = bi("Official note / reason", "ملاحظة رسمية / السبب"),
                    errorText = error,
                    singleLine = false,
                    maxLines = 3
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CampusOutlinedButton(
                        text = bi("Cancel", "إلغاء"),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    val action = {
                        if (note.trim().length < 3) {
                            error = bi("Enter a brief note before continuing.", "أدخل ملاحظة مختصرة قبل المتابعة.", isArabic)
                        } else {
                            onConfirm(note.trim())
                        }
                    }
                    if (isDestructive) {
                        CampusDestructiveButton(
                            text = confirmLabel,
                            onClick = action,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        CampusPrimaryButton(
                            text = confirmLabel,
                            onClick = action,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
