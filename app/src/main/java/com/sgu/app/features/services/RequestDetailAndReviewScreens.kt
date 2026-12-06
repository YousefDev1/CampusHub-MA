package com.sgu.app.features.services

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.features.services.ServicesViewModel

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.AdminRequest
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.buttons.SguDestructiveButton
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.cards.SguTimeline
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.PermissionDeniedView
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.cards.TimelineItemData
import com.sgu.app.core.designsystem.components.cards.TimelineStepState
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.bi

@Composable
fun RequestDetailScreen(
    requestId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN
    val request = uiState.data.adminRequests.firstOrNull { it.id == requestId }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Request details", "تفاصيل الطلب"),
                subtitle = request?.id,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (request == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (request == null) {
            EmptyStateView(
                icon = Icons.AutoMirrored.Filled.Assignment,
                title = bi("Request not found", "الطلب غير موجود"),
                description = bi(
                    "This administrative request record could not be found.",
                    "تعذر العثور على سجل هذا الطلب الإداري."
                ),
                actionLabel = bi("Back to requests", "العودة للطلبات"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val timelineItems = remember(request.timeline, request.status, isArabic) {
                request.timeline.map { step ->
                    val stepState = when {
                        step.isCurrent && request.status == RequestStatus.REJECTED -> TimelineStepState.Error
                        step.isCompleted -> TimelineStepState.Completed
                        step.isCurrent -> TimelineStepState.Current
                        else -> TimelineStepState.Upcoming
                    }
                    TimelineItemData(
                        title = bi(step.titleEn, step.titleAr, isArabic),
                        subtitle = step.noteEn?.let { bi(it, step.noteAr ?: it, isArabic) },
                        timestamp = step.timestamp,
                        actor = bi(step.actorEn, step.actorAr, isArabic),
                        state = stepState
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                if (!bannerText.isNullOrBlank()) {
                    ServiceInlineBanner(
                        message = bannerText,
                        dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                        onDismiss = { appState.clearBannerMessage() },
                        isError = uiState.isBannerError
                    )
                }

                // Request Header Card
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SguTagChip(text = request.id)
                        RequestStatusPill(status = request.status)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bi(request.titleEn, request.titleAr),
                        style = MaterialTheme.typography.titleLarge,
                        color = SguSurfaceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(request.descriptionEn, request.descriptionAr),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SguSurfaceTheme.colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Business,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = SguSurfaceTheme.colors.iconAccent
                        )
                        Text(
                            text = bi(request.assignedOfficeEn, request.assignedOfficeAr),
                            style = MaterialTheme.typography.labelMedium,
                            color = SguSurfaceTheme.colors.textPrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = SguSurfaceTheme.colors.textSecondary
                        )
                        Text(
                            text = "${bi(request.requesterNameEn, request.requesterNameAr)} · ${request.requesterId}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = SguSurfaceTheme.colors.textSecondary
                        )
                    }
                }

                // Additional Information Request Response Card (when staff requests extra info)
                if (request.status == RequestStatus.INFO_REQUESTED) {
                    val extended = SguTheme.extendedColors
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = extended.warningContainer,
                        contentColor = extended.onWarningContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = null,
                                    tint = extended.onWarningContainer
                                )
                                Text(
                                    text = bi("Additional information requested", "مطلوب بيانات إضافية"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = extended.onWarningContainer
                                )
                            }
                            if (!request.staffNoteEn.isNullOrBlank()) {
                                Text(
                                    text = bi(request.staffNoteEn, request.staffNoteAr ?: request.staffNoteEn),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extended.onWarningContainer
                                )
                            }
                            var additionalResponse by rememberSaveable(request.id) { mutableStateOf("") }
                            SguTextField(
                                value = additionalResponse,
                                onValueChange = { additionalResponse = it },
                                label = bi("Provide additional information", "إضافة البيانات المطلوبة"),
                                placeholder = bi("Enter clarification or details...", "اكتب التوضيح أو التفاصيل المطلوبة..."),
                                singleLine = false,
                                maxLines = 3
                            )
                            SguPrimaryButton(
                                text = bi("Send response", "إرسال الاستكمال"),
                                enabled = additionalResponse.trim().length >= 3,
                                onClick = {
                                    servicesViewModel.updateServiceRequestInfo(
                                        requestId = request.id,
                                        notes = additionalResponse.trim()
                                    )
                                    additionalResponse = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Vertical Request Timeline
                SguSectionContainer(
                    title = bi("Request timeline", "المسار الزمني للطلب"),
                    subtitle = bi(
                        "Live audit trail across university offices",
                        "سجل فوري لجميع خطوات المراجعة والموافقة"
                    )
                ) {
                    SguTimeline(items = timelineItems)
                }

                // Attachments
                if (request.attachments.isNotEmpty()) {
                    SguSectionContainer(
                        title = bi("Submitted documents", "المستندات المرفقة")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            request.attachments.forEach { file ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AttachFile,
                                        contentDescription = null,
                                        tint = SguSurfaceTheme.colors.iconAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = file,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SguSurfaceTheme.colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Staff Review Gate
                if (isStaffReviewer) {
                    SguPrimaryButton(
                        text = bi("Open staff review actions", "فتح إجراءات مراجعة الموظف"),
                        onClick = { appState.navigateTo(SguRoute.StaffRequestReview(request.id)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RateReview,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }
}

@Composable
fun StaffRequestReviewScreen(
    requestId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN

    if (!isStaffReviewer) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Staff request review", "مراجعة الطلب"),
                    onBack = { appState.navigateBack() },
                    backContentDescription = bi("Navigate back", "العودة")
                )
            }
        ) { innerPadding ->
            PermissionDeniedView(
                title = bi("Staff authorization required", "صلاحية الموظفين مطلوبة"),
                description = bi(
                    "Only university staff and administrators can approve, reject, or request additional information on service requests.",
                    "يُسمح فقط لموظفي الجامعة ومديري النظام بالموافقة أو الرفض أو طلب بيانات إضافية للطلبات الإدارية."
                ),
                actionLabel = bi("Back to request", "العودة للطلب"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
        return
    }

    val request = uiState.data.adminRequests.firstOrNull { it.id == requestId }
    var staffNote by rememberSaveable(requestId) { mutableStateOf("") }
    var noteValidationError by rememberSaveable(requestId) { mutableStateOf<String?>(null) }
    var showRejectDialog by rememberSaveable { mutableStateOf(false) }
    var showApproveDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Staff request review", "مراجعة الطلب الإداري"),
                subtitle = request?.id,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (request == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (request == null) {
            EmptyStateView(
                icon = Icons.AutoMirrored.Filled.Assignment,
                title = bi("Request not found", "الطلب غير موجود"),
                description = bi("Return to the queue to review another request.", "عد إلى القائمة لمراجعة طلب آخر."),
                actionLabel = bi("Back", "رجوع"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val nextApproveStatus = if (request.status == RequestStatus.APPROVED) {
                RequestStatus.COMPLETED
            } else {
                RequestStatus.APPROVED
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SguTagChip(text = request.id)
                        RequestStatusPill(status = request.status)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bi(request.titleEn, request.titleAr),
                        style = MaterialTheme.typography.titleLarge,
                        color = SguSurfaceTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${bi("Requester:", "مقدم الطلب:")} ${bi(request.requesterNameEn, request.requesterNameAr)} (${request.requesterId})",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = bi(request.descriptionEn, request.descriptionAr),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SguSurfaceTheme.colors.textSecondary
                    )
                }

                SguSectionContainer(
                    title = bi("Reviewer decision & note", "قرار المراجع والملاحظات"),
                    subtitle = bi(
                        "A clear note is required when requesting more info or rejecting",
                        "يلزم توضيح السبب عند طلب استكمال بيانات أو رفض الطلب"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SguTextField(
                            value = staffNote,
                            onValueChange = {
                                staffNote = it
                                noteValidationError = null
                            },
                            label = bi("Official note / reason", "ملاحظة المراجع / السبب"),
                            placeholder = bi(
                                "e.g. Verified tuition clearance; ready for pickup at Window 3",
                                "مثال: تم التحقق من سداد المصروفات والوثيقة جاهزة للاستلام"
                            ),
                            singleLine = false,
                            maxLines = 4,
                            errorText = noteValidationError
                        )

                        SguPrimaryButton(
                            text = if (nextApproveStatus == RequestStatus.COMPLETED) {
                                bi("Mark request completed", "تحديد الطلب كمكتمل")
                            } else {
                                bi("Approve request", "الموافقة على الطلب")
                            },
                            onClick = { showApproveDialog = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        SguSecondaryButton(
                            text = bi("Request additional info", "طلب استكمال بيانات"),
                            onClick = {
                                if (staffNote.trim().length < 5) {
                                    noteValidationError = if (isArabic) {
                                        "يرجى كتابة البيانات المطلوبة من الطالب (٥ أحرف على الأقل)."
                                    } else {
                                        "Specify what extra information the student needs to provide."
                                    }
                                } else {
                                    servicesViewModel.updateRequestStatus(
                                        requestId = request.id,
                                        newStatus = RequestStatus.INFO_REQUESTED,
                                        note = staffNote.trim()
                                    )
                                    appState.navigateBack()
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        SguDestructiveButton(
                            text = bi("Reject request", "رفض الطلب"),
                            onClick = {
                                if (staffNote.trim().length < 5) {
                                    noteValidationError = if (isArabic) {
                                        "يرجى كتابة سبب رفض الطلب (٥ أحرف على الأقل)."
                                    } else {
                                        "Enter a clear reason before rejecting this request."
                                    }
                                } else {
                                    showRejectDialog = true
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Cancel,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }

            if (showApproveDialog) {
                SguConfirmationDialog(
                    title = if (nextApproveStatus == RequestStatus.COMPLETED) {
                        bi("Complete request ${request.id}?", "إكمال الطلب ${request.id}؟")
                    } else {
                        bi("Approve request ${request.id}?", "الموافقة على الطلب ${request.id}؟")
                    },
                    message = bi(
                        "The student will be notified immediately and the timeline will record your decision.",
                        "سيتم إشعار الطالب فوراً وتسجيل قرارك في المسار الزمني للطلب."
                    ),
                    confirmLabel = if (nextApproveStatus == RequestStatus.COMPLETED) {
                        bi("Mark completed", "تحديد كمكتمل")
                    } else {
                        bi("Approve request", "اعتماد الطلب")
                    },
                    dismissLabel = bi("Cancel", "إلغاء"),
                    onConfirm = {
                        servicesViewModel.updateRequestStatus(
                            requestId = request.id,
                            newStatus = nextApproveStatus,
                            note = staffNote.trim().ifBlank { null }
                        )
                        showApproveDialog = false
                        appState.navigateBack()
                    },
                    onDismiss = { showApproveDialog = false }
                )
            }

            if (showRejectDialog) {
                SguConfirmationDialog(
                    title = bi("Reject request ${request.id}?", "رفض الطلب ${request.id}؟"),
                    message = bi(
                        "This marks the request as Rejected and sends your reason to ${request.requesterNameEn}.",
                        "سيتم تحديث حالة الطلب إلى مرفوض وإرسال السبب إلى ${request.requesterNameAr}."
                    ),
                    confirmLabel = bi("Reject request", "رفض الطلب"),
                    dismissLabel = bi("Cancel", "إلغاء"),
                    isDestructive = true,
                    onConfirm = {
                        servicesViewModel.updateRequestStatus(
                            requestId = request.id,
                            newStatus = RequestStatus.REJECTED,
                            note = staffNote.trim()
                        )
                        showRejectDialog = false
                        appState.navigateBack()
                    },
                    onDismiss = { showRejectDialog = false }
                )
            }
        }
    }
}

@Composable
internal fun RequestStatusPill(status: RequestStatus) {
    val extended = SguTheme.extendedColors
    val bg: Color
    val fg: Color
    val icon: ImageVector
    when (status) {
        RequestStatus.PENDING -> {
            bg = extended.warningContainer
            fg = extended.onWarningContainer
            icon = Icons.Filled.Schedule
        }
        RequestStatus.IN_REVIEW -> {
            bg = extended.infoContainer
            fg = extended.onInfoContainer
            icon = Icons.Filled.Visibility
        }
        RequestStatus.INFO_REQUESTED -> {
            bg = extended.warningContainer
            fg = extended.onWarningContainer
            icon = Icons.AutoMirrored.Filled.HelpOutline
        }
        RequestStatus.APPROVED -> {
            bg = extended.successContainer
            fg = extended.onSuccessContainer
            icon = Icons.Filled.CheckCircle
        }
        RequestStatus.REJECTED -> {
            bg = MaterialTheme.colorScheme.errorContainer
            fg = MaterialTheme.colorScheme.onErrorContainer
            icon = Icons.Filled.Cancel
        }
        RequestStatus.COMPLETED -> {
            bg = extended.successContainer
            fg = extended.onSuccessContainer
            icon = Icons.Filled.TaskAlt
        }
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = bi(status.labelEn, status.labelAr),
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}
