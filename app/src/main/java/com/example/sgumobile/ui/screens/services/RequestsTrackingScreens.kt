package com.example.sgumobile.ui.screens.services

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.AdminRequest
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDestructiveButton
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusPullToRefreshBox
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTimeline
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.PermissionDeniedView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.components.TimelineItemData
import com.example.sgumobile.ui.components.TimelineStepState
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MyRequestsScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN
    val requests = uiState.data.adminRequests

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStatusIndex by rememberSaveable { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val statusFilters: List<RequestStatus?> = listOf(
        null,
        RequestStatus.PENDING,
        RequestStatus.IN_REVIEW,
        RequestStatus.INFO_REQUESTED,
        RequestStatus.APPROVED,
        RequestStatus.REJECTED,
        RequestStatus.COMPLETED
    )
    val activeStatus = statusFilters.getOrNull(selectedStatusIndex)

    val filtered = remember(requests, searchQuery, activeStatus) {
        val q = searchQuery.trim().lowercase()
        requests.filter { req ->
            val matchesStatus = activeStatus == null || req.status == activeStatus
            val matchesQuery = q.isEmpty() ||
                req.id.lowercase().contains(q) ||
                req.titleEn.lowercase().contains(q) ||
                req.titleAr.lowercase().contains(q) ||
                req.requesterNameEn.lowercase().contains(q) ||
                req.requesterNameAr.lowercase().contains(q) ||
                req.assignedOfficeEn.lowercase().contains(q) ||
                req.assignedOfficeAr.lowercase().contains(q)
            matchesStatus && matchesQuery
        }
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = if (isStaffReviewer) {
                    bi("Administrative requests", "الطلبات الإدارية")
                } else {
                    bi("My requests", "طلباتي")
                },
                subtitle = bi(
                    "${requests.size} total · ${requests.count { it.status == RequestStatus.INFO_REQUESTED }} need response",
                    "إجمالي ${requests.size} · ${requests.count { it.status == RequestStatus.INFO_REQUESTED }} بانتظار استكمال"
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة")
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { appState.navigateTo(CampusRoute.SubmitServiceRequest(null)) },
                modifier = Modifier.padding(bottom = LocalBottomBarHeight.current),
                icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                text = {
                    Text(
                        text = bi("New request", "طلب جديد"),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!bannerText.isNullOrBlank()) {
                ServiceInlineBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                    onDismiss = { appState.clearBannerMessage() },
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.EMPTY -> {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        title = bi("No service requests yet", "لا توجد طلبات حالياً"),
                        description = bi(
                            "Request official enrollment letters, transcripts, or petitions online.",
                            "قدّم طلبات شهادات القيد وبيانات الدرجات والالتماسات إلكترونياً."
                        ),
                        actionLabel = bi("Browse services", "تصفح الخدمات"),
                        onAction = { appState.navigateTo(CampusRoute.ServiceCatalog) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load requests", "تعذر تحميل الطلبات"),
                        description = bi(
                            "Check your connection and try reloading your request history.",
                            "تحقق من الاتصال بالشبكة وأعد محاولة تحميل الطلبات."
                        ),
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                UiSimulationMode.OFFLINE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Status updates will sync when reconnected.",
                                "أنت غير متصل. ستتحدث حالة الطلبات فور عودة الاتصال."
                            ),
                            modifier = Modifier.padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("Requests unavailable offline", "الطلبات غير متاحة دون اتصال"),
                            description = bi(
                                "Reconnect to track live approvals and submit documents.",
                                "أعد الاتصال لمتابعة الموافقات وإرسال المستندات."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                UiSimulationMode.NORMAL -> {
                    CampusPullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            coroutineScope.launch {
                                isRefreshing = true
                                delay(450)
                                isRefreshing = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.md,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                        ) {
                            item(key = "search_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                    CampusSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi(
                                            "Search by request ID, title, or office...",
                                            "ابحث برقم الطلب أو العنوان أو المكتب..."
                                        )
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                    ) {
                                        statusFilters.forEachIndexed { idx, st ->
                                            val label = st?.let { bi(it.labelEn, it.labelAr) } ?: bi("All", "الكل")
                                            FilterChip(
                                                selected = selectedStatusIndex == idx,
                                                onClick = { selectedStatusIndex = idx },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = GlassTheme.colors.fillUltraThin,
                                                    labelColor = GlassTheme.colors.textPrimary
                                                ),
                                                label = {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (filtered.isEmpty()) {
                                item(key = "no_requests_match") {
                                    EmptyStateView(
                                        icon = Icons.Filled.SearchOff,
                                        title = if (searchQuery.isNotBlank()) {
                                            bi("No results for \"$searchQuery\"", "لا توجد نتائج لـ \"$searchQuery\"")
                                        } else {
                                            bi("No requests with this status", "لا توجد طلبات بهذه الحالة")
                                        },
                                        description = bi(
                                            "Clear your filters or submit a new university service request.",
                                            "امسح عوامل التصفية أو قدم طلب خدمة جامعية جديداً."
                                        ),
                                        actionLabel = bi("Clear filters", "مسح التصفية"),
                                        onAction = {
                                            searchQuery = ""
                                            selectedStatusIndex = 0
                                        }
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { req ->
                                    AdminRequestCard(
                                        request = req,
                                        isStaffReviewer = isStaffReviewer,
                                        onOpenDetail = { appState.navigateTo(CampusRoute.RequestDetail(req.id)) },
                                        onOpenStaffReview = { appState.navigateTo(CampusRoute.StaffRequestReview(req.id)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminRequestCard(
    request: AdminRequest,
    isStaffReviewer: Boolean,
    onOpenDetail: () -> Unit,
    onOpenStaffReview: () -> Unit
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = if (request.status == RequestStatus.INFO_REQUESTED) CampusCardVariant.Tonal else CampusCardVariant.Outlined,
        onClick = onOpenDetail
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = request.id,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
            RequestStatusPill(status = request.status)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = bi(request.titleEn, request.titleAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "${bi(request.assignedOfficeEn, request.assignedOfficeAr)} · ${bi(request.requesterNameEn, request.requesterNameAr)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (request.status == RequestStatus.INFO_REQUESTED && !request.staffNoteEn.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = CampusTheme.extendedColors.warningContainer,
                contentColor = CampusTheme.extendedColors.onWarningContainer
            ) {
                Text(
                    text = "${bi("Action needed:", "مطلوب إجراء:")} ${bi(request.staffNoteEn, request.staffNoteAr ?: request.staffNoteEn)}",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${bi("Updated", "تحديث")} ${request.updatedAt} · ${request.timeline.size} ${bi("steps", "خطوات")}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isStaffReviewer) {
                CampusSecondaryButton(
                    text = bi("Review", "مراجعة"),
                    onClick = onOpenStaffReview
                )
            }
        }
    }
}

@Composable
fun RequestDetailScreen(
    requestId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN
    val request = uiState.data.adminRequests.firstOrNull { it.id == requestId }

    var infoResponse by rememberSaveable(requestId) { mutableStateOf("") }
    var attachSupportingDoc by rememberSaveable(requestId) { mutableStateOf(true) }
    var attemptedInfoSubmit by rememberSaveable(requestId) { mutableStateOf(false) }

    val responseError = if (attemptedInfoSubmit && infoResponse.trim().length < 5) {
        bi("Enter the requested details (at least 5 characters).", "أدخل البيانات المطلوبة (٥ أحرف على الأقل).")
    } else null

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Request details", "تفاصيل الطلب"),
                subtitle = request?.id,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (request == null) {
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
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                if (!bannerText.isNullOrBlank()) {
                    ServiceInlineBanner(
                        message = bannerText,
                        dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Request Header Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CampusTagChip(text = request.id)
                        RequestStatusPill(status = request.status)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bi(request.titleEn, request.titleAr),
                        style = MaterialTheme.typography.titleLarge,
                        color = GlassTheme.colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(request.descriptionEn, request.descriptionAr),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassTheme.colors.textSecondary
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
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = bi(request.assignedOfficeEn, request.assignedOfficeAr),
                            style = MaterialTheme.typography.labelMedium,
                            color = GlassTheme.colors.textPrimary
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
                            tint = GlassTheme.colors.textSecondary
                        )
                        Text(
                            text = "${bi(request.requesterNameEn, request.requesterNameAr)} · ${request.requesterId}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = GlassTheme.colors.textSecondary
                        )
                    }
                }

                // Additional Information Request Response Card (when staff requests extra info)
                if (request.status == RequestStatus.INFO_REQUESTED) {
                    val extended = CampusTheme.extendedColors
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
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CampusTextField(
                                        value = infoResponse,
                                        onValueChange = { infoResponse = it },
                                        label = bi("Your response", "ردك للمراجع"),
                                        placeholder = bi(
                                            "Enter the requested company details or clarification...",
                                            "أدخل التفاصيل أو التوضيح المطلوب..."
                                        ),
                                        singleLine = false,
                                        maxLines = 4,
                                        errorText = responseError
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = attachSupportingDoc,
                                            onCheckedChange = { attachSupportingDoc = it }
                                        )
                                        Text(
                                            text = bi(
                                                "Attach Supporting_Info_${request.id}.pdf",
                                                "إرفاق Supporting_Info_${request.id}.pdf"
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    CampusPrimaryButton(
                                        text = bi("Send requested info", "إرسال البيانات المطلوبة"),
                                        onClick = {
                                            attemptedInfoSubmit = true
                                            if (infoResponse.trim().length >= 5) {
                                                appState.provideRequestedInfo(
                                                    requestId = request.id,
                                                    responseEn = infoResponse.trim(),
                                                    responseAr = infoResponse.trim(),
                                                    attachmentName = if (attachSupportingDoc) {
                                                        "Supporting_Info_${request.id}.pdf"
                                                    } else null
                                                )
                                                infoResponse = ""
                                                attemptedInfoSubmit = false
                                            }
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // Vertical Request Timeline
                GlassContainer(
                    title = bi("Request timeline", "المسار الزمني للطلب"),
                    subtitle = bi(
                        "Live audit trail across university offices",
                        "سجل فوري لجميع خطوات المراجعة والموافقة"
                    )
                ) {
                    CampusTimeline(items = timelineItems)
                }

                // Attachments
                if (request.attachments.isNotEmpty()) {
                    GlassContainer(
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
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = file,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = GlassTheme.colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Staff Review Gate
                if (isStaffReviewer) {
                    CampusPrimaryButton(
                        text = bi("Open staff review actions", "فتح إجراءات مراجعة الموظف"),
                        onClick = { appState.navigateTo(CampusRoute.StaffRequestReview(request.id)) },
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

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }
}

@Composable
fun StaffRequestReviewScreen(
    requestId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN

    if (!isStaffReviewer) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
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
            CampusTopBar(
                title = bi("Staff request review", "مراجعة الطلب الإداري"),
                subtitle = request?.id,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (request == null) {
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
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CampusTagChip(text = request.id)
                        RequestStatusPill(status = request.status)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bi(request.titleEn, request.titleAr),
                        style = MaterialTheme.typography.titleLarge,
                        color = GlassTheme.colors.textPrimary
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
                        color = GlassTheme.colors.textSecondary
                    )
                }

                GlassContainer(
                    title = bi("Reviewer decision & note", "قرار المراجع والملاحظات"),
                    subtitle = bi(
                        "A clear note is required when requesting more info or rejecting",
                        "يلزم توضيح السبب عند طلب استكمال بيانات أو رفض الطلب"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CampusTextField(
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

                        CampusPrimaryButton(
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

                        CampusSecondaryButton(
                            text = bi("Request additional info", "طلب استكمال بيانات"),
                            onClick = {
                                if (staffNote.trim().length < 5) {
                                    noteValidationError = if (isArabic) {
                                        "يرجى كتابة البيانات المطلوبة من الطالب (٥ أحرف على الأقل)."
                                    } else {
                                        "Specify what extra information the student needs to provide."
                                    }
                                } else {
                                    appState.updateRequestStatus(
                                        requestId = request.id,
                                        newStatus = RequestStatus.INFO_REQUESTED,
                                        noteEn = staffNote.trim(),
                                        noteAr = staffNote.trim()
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

                        CampusDestructiveButton(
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

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }

            if (showApproveDialog) {
                CampusConfirmationDialog(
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
                        appState.updateRequestStatus(
                            requestId = request.id,
                            newStatus = nextApproveStatus,
                            noteEn = staffNote.trim().ifBlank { null },
                            noteAr = staffNote.trim().ifBlank { null }
                        )
                        showApproveDialog = false
                        appState.navigateBack()
                    },
                    onDismiss = { showApproveDialog = false }
                )
            }

            if (showRejectDialog) {
                CampusConfirmationDialog(
                    title = bi("Reject request ${request.id}?", "رفض الطلب ${request.id}؟"),
                    message = bi(
                        "This marks the request as Rejected and sends your reason to ${request.requesterNameEn}.",
                        "سيتم تحديث حالة الطلب إلى مرفوض وإرسال السبب إلى ${request.requesterNameAr}."
                    ),
                    confirmLabel = bi("Reject request", "رفض الطلب"),
                    dismissLabel = bi("Cancel", "إلغاء"),
                    isDestructive = true,
                    onConfirm = {
                        appState.updateRequestStatus(
                            requestId = request.id,
                            newStatus = RequestStatus.REJECTED,
                            noteEn = staffNote.trim(),
                            noteAr = staffNote.trim()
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
    val extended = CampusTheme.extendedColors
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
