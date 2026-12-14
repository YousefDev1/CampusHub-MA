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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.sgu.app.core.model.SupportTicket
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.features.chat.ChatBubble
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.bi

@Composable
fun SupportTicketsScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isSupportStaff = uiState.currentUser.role == UserRole.STAFF_SUPPORT || uiState.currentUser.role == UserRole.ADMIN
    val tickets = uiState.data.supportTickets

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStatusIdx by rememberSaveable { mutableIntStateOf(0) }

    val statusFilters: List<TicketStatus?> = listOf(
        null,
        TicketStatus.OPEN,
        TicketStatus.IN_PROGRESS,
        TicketStatus.RESOLVED,
        TicketStatus.CLOSED
    )
    val activeStatus = statusFilters.getOrNull(selectedStatusIdx)

    val filtered = remember(tickets, searchQuery, activeStatus) {
        val q = searchQuery.trim().lowercase()
        tickets.filter { t ->
            val matchesSt = activeStatus == null || t.status == activeStatus
            val matchesQ = q.isEmpty() ||
                t.id.lowercase().contains(q) ||
                t.subjectEn.lowercase().contains(q) ||
                t.subjectAr.lowercase().contains(q) ||
                t.categoryEn.lowercase().contains(q) ||
                t.categoryAr.lowercase().contains(q) ||
                t.requesterNameEn.lowercase().contains(q) ||
                t.requesterNameAr.lowercase().contains(q)
            matchesSt && matchesQ
        }
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = if (isSupportStaff) {
                    bi("Support ticket queue", "قائمة تذاكر الدعم الفني")
                } else {
                    bi("My support tickets", "تذاكر الدعم الفني")
                },
                subtitle = bi(
                    "${tickets.count { it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS }} active · ${tickets.size} total",
                    "${tickets.count { it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS }} نشطة · الإجمالي ${tickets.size}"
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة")
            )
        },
        floatingActionButton = {
            if (uiState.currentUser.role == UserRole.STUDENT) {
                ExtendedFloatingActionButton(
                    onClick = { appState.navigateTo(SguRoute.CreateTicket) },
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current),
                    icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                    text = {
                        Text(
                            text = bi("New ticket", "تذكرة جديدة"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!bannerText.isNullOrBlank()) {
                SupportInlineBanner(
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

            val ticketError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            when {
                uiState.isInitialOrRouteLoading && tickets.isEmpty() -> {
                    SkeletonCardList(modifier = Modifier.padding(SguSpacing.screenHorizontal))
                }
                uiState.isOffline && tickets.isEmpty() -> Column(modifier = Modifier.fillMaxSize()) {
                    OfflineBanner(
                        message = bi("You are offline. Reconnect to sync tickets.", "أنت غير متصل بالإنترنت."),
                        modifier = Modifier.padding(
                            horizontal = SguSpacing.screenHorizontal,
                            vertical = SguSpacing.sm
                        )
                    )
                    OfflineStateView(
                        title = bi("Tickets offline", "التذاكر غير متاحة دون اتصال"),
                        description = bi("Reconnect to message IT support.", "أعد الاتصال لمراسلة الدعم الفني."),
                        retryLabel = bi("Reconnect", "إعادة الاتصال"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.weight(1f)
                    )
                }
                !ticketError.isNullOrBlank() && tickets.isEmpty() -> ErrorStateView(
                    title = bi("Unable to load tickets", "تعذر تحميل التذاكر"),
                    description = ticketError,
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.refreshCurrentScreen() },
                    modifier = Modifier.fillMaxSize()
                )
                tickets.isEmpty() -> EmptyStateView(
                    icon = Icons.Filled.ConfirmationNumber,
                    title = bi("No support tickets yet", "لا توجد تذاكر دعم حالياً"),
                    description = bi(
                        "Report Wi-Fi issues, classroom AV faults, or campus account requests anytime.",
                        "أبلغ عن مشكلات الشبكة أو تجهيزات القاعات أو طلبات الحسابات في أي وقت."
                    ),
                    actionLabel = bi("Create support ticket", "فتح تذكرة دعم"),
                    onAction = { appState.navigateTo(SguRoute.CreateTicket) },
                    modifier = Modifier.fillMaxSize()
                )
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
                            item(key = "tkt_search_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                    SguSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi("Search by ticket ID or issue...", "ابحث برقم التذكرة أو الموضوع...")
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                    ) {
                                        statusFilters.forEachIndexed { idx, st ->
                                            FilterChip(
                                                selected = selectedStatusIdx == idx,
                                                onClick = { selectedStatusIdx = idx },
                                                border = null,
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                    labelColor = SguSurfaceTheme.colors.textPrimary
                                                ),
                                                label = {
                                                    Text(
                                                        text = st?.let { bi(it.labelEn, it.labelAr) } ?: bi("All", "الكل"),
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (filtered.isEmpty()) {
                                item(key = "tkt_empty") {
                                    EmptyStateView(
                                        icon = Icons.Filled.SearchOff,
                                        title = if (searchQuery.isNotBlank()) {
                                            bi("No tickets for \"$searchQuery\"", "لا توجد تذاكر لـ \"$searchQuery\"")
                                        } else {
                                            bi("No tickets with this status", "لا توجد تذاكر بهذه الحالة")
                                        },
                                        description = bi("Clear filters or open a new support ticket.", "امسح التصفية أو افتح تذكرة جديدة."),
                                        actionLabel = bi("Clear filters", "مسح التصفية"),
                                        onAction = {
                                            searchQuery = ""
                                            selectedStatusIdx = 0
                                        }
                                    )
                                }
                            } else {
                                items(filtered, key = { it.id }) { ticket ->
                                    SupportTicketCard(
                                        ticket = ticket,
                                        onClick = { appState.navigateTo(SguRoute.TicketDetail(ticket.id)) }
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
internal fun SupportTicketCard(
    ticket: SupportTicket,
    onClick: () -> Unit
) {
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ticket.id,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                TicketPriorityPill(priority = ticket.priority)
            }
            TicketStatusPill(status = ticket.status)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = bi(ticket.subjectEn, ticket.subjectAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = bi(ticket.descriptionEn, ticket.descriptionAr),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${bi(ticket.categoryEn, ticket.categoryAr)} · ${bi(ticket.assignedToEn, ticket.assignedToAr)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${ticket.messages.size} ${bi("replies", "ردود")} · ${ticket.updatedAt}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

