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
fun MyRequestsScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN
    val requests = uiState.data.adminRequests

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStatusIndex by rememberSaveable { mutableIntStateOf(0) }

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
            SguTopBar(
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
                onClick = { appState.navigateTo(SguRoute.SubmitServiceRequest(null)) },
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
                    isError = uiState.isBannerError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.sm
                    )
                )
            }

            val reqError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            when {
                uiState.isInitialOrRouteLoading && requests.isEmpty() -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(SguSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && requests.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Status updates will sync when reconnected.",
                                "أنت غير متصل. ستتحدث حالة الطلبات فور عودة الاتصال."
                            ),
                            modifier = Modifier.padding(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("Requests unavailable offline", "الطلبات غير متاحة دون اتصال"),
                            description = bi(
                                "Reconnect to track live approvals and submit documents.",
                                "أعد الاتصال لمتابعة الموافقات وإرسال المستندات."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                !reqError.isNullOrBlank() && requests.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load requests", "تعذر تحميل الطلبات"),
                        description = reqError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                requests.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        title = bi("No service requests yet", "لا توجد طلبات حالياً"),
                        description = bi(
                            "Request official enrollment letters, transcripts, or petitions online.",
                            "قدّم طلبات شهادات القيد وبيانات الدرجات والالتماسات إلكترونياً."
                        ),
                        actionLabel = bi("Browse services", "تصفح الخدمات"),
                        onAction = { appState.navigateTo(SguRoute.ServiceCatalog) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = SguSpacing.screenHorizontal,
                                end = SguSpacing.screenHorizontal,
                                top = SguSpacing.md,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                        ) {
                            item(key = "search_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                    SguSearchBar(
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
                                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                    ) {
                                        statusFilters.forEachIndexed { idx, st ->
                                            val label = st?.let { bi(it.labelEn, it.labelAr) } ?: bi("All", "الكل")
                                            FilterChip(
                                                selected = selectedStatusIndex == idx,
                                                onClick = { selectedStatusIndex = idx },
                                                border = null,
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                    labelColor = SguSurfaceTheme.colors.textPrimary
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
                                        onOpenDetail = { appState.navigateTo(SguRoute.RequestDetail(req.id)) },
                                        onOpenStaffReview = { appState.navigateTo(SguRoute.StaffRequestReview(req.id)) }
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
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = if (request.status == RequestStatus.INFO_REQUESTED) SguCardVariant.Tonal else SguCardVariant.Outlined,
        onClick = onOpenDetail
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val shortRef = if (request.id.length > 14) "#${request.id.takeLast(8)}" else request.id
            Text(
                text = shortRef,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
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

        val officeText = bi(request.assignedOfficeEn, request.assignedOfficeAr).trim()
        val requesterText = bi(request.requesterNameEn, request.requesterNameAr).trim()
        val metaLine = listOf(officeText, requesterText).filter { it.isNotBlank() }.joinToString(" · ")
        if (metaLine.isNotBlank()) {
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (request.status == RequestStatus.INFO_REQUESTED && !request.staffNoteEn.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                color = SguTheme.extendedColors.warningContainer,
                contentColor = SguTheme.extendedColors.onWarningContainer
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
            val stepsSuffix = if (request.timeline.isNotEmpty()) {
                " · ${request.timeline.size} ${bi("steps", "خطوات")}"
            } else ""
            Text(
                text = "${bi("Updated", "تحديث")} ${request.updatedAt}$stepsSuffix",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isStaffReviewer) {
                SguSecondaryButton(
                    text = bi("Review", "مراجعة"),
                    onClick = onOpenStaffReview
                )
            }
        }
    }
}

