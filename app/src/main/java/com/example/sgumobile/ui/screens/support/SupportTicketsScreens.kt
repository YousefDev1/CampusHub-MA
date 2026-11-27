package com.example.sgumobile.ui.screens.support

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
import com.example.sgumobile.model.SupportTicket
import com.example.sgumobile.model.TicketPriority
import com.example.sgumobile.model.TicketStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusPullToRefreshBox
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.ChatBubble
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SupportTicketsScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isSupportStaff = uiState.currentUser.role == UserRole.STAFF_SUPPORT || uiState.currentUser.role == UserRole.ADMIN
    val tickets = uiState.data.supportTickets

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStatusIdx by rememberSaveable { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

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
            CampusTopBar(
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
            ExtendedFloatingActionButton(
                onClick = { appState.navigateTo(CampusRoute.CreateTicket) },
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
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> SkeletonCardList(modifier = Modifier.padding(CampusSpacing.screenHorizontal))
                UiSimulationMode.EMPTY -> EmptyStateView(
                    icon = Icons.Filled.ConfirmationNumber,
                    title = bi("No support tickets yet", "لا توجد تذاكر دعم حالياً"),
                    description = bi(
                        "Report Wi-Fi issues, classroom AV faults, or campus account requests anytime.",
                        "أبلغ عن مشكلات الشبكة أو تجهيزات القاعات أو طلبات الحسابات في أي وقت."
                    ),
                    actionLabel = bi("Create support ticket", "فتح تذكرة دعم"),
                    onAction = { appState.navigateTo(CampusRoute.CreateTicket) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.ERROR -> ErrorStateView(
                    title = bi("Unable to load tickets", "تعذر تحميل التذاكر"),
                    description = bi("Check your connection and retry.", "تحقق من اتصالك وأعد المحاولة."),
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.OFFLINE -> Column(modifier = Modifier.fillMaxSize()) {
                    OfflineBanner(
                        message = bi("You are offline. Replies will sync when connected.", "أنت غير متصل بالإنترنت."),
                        modifier = Modifier.padding(
                            horizontal = CampusSpacing.screenHorizontal,
                            vertical = CampusSpacing.sm
                        )
                    )
                    OfflineStateView(
                        title = bi("Tickets offline", "التذاكر غير متاحة دون اتصال"),
                        description = bi("Reconnect to message IT support.", "أعد الاتصال لمراسلة الدعم الفني."),
                        retryLabel = bi("Reconnect", "إعادة الاتصال"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.weight(1f)
                    )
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
                            item(key = "tkt_search_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                    CampusSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi("Search by ticket ID or issue...", "ابحث برقم التذكرة أو الموضوع...")
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                    ) {
                                        statusFilters.forEachIndexed { idx, st ->
                                            FilterChip(
                                                selected = selectedStatusIdx == idx,
                                                onClick = { selectedStatusIdx = idx },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = GlassTheme.colors.fillUltraThin,
                                                    labelColor = GlassTheme.colors.textPrimary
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
                                        onClick = { appState.navigateTo(CampusRoute.TicketDetail(ticket.id)) }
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
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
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

@Composable
fun TicketDetailScreen(
    ticketId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isSupportStaff = uiState.currentUser.role == UserRole.STAFF_SUPPORT || uiState.currentUser.role == UserRole.ADMIN
    val ticket = uiState.data.supportTickets.firstOrNull { it.id == ticketId }

    var replyInput by rememberSaveable(ticketId) { mutableStateOf("") }
    var ratingValue by rememberSaveable(ticketId) { mutableIntStateOf(ticket?.rating ?: 5) }
    var ratingNote by rememberSaveable(ticketId) { mutableStateOf(ticket?.ratingFeedbackEn ?: "") }
    var editingRating by rememberSaveable(ticketId) { mutableStateOf(ticket?.rating == null) }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Support ticket", "تذكرة الدعم"),
                subtitle = ticket?.id,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        },
        bottomBar = {
            if (ticket != null) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.sheet
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (ticket.status == TicketStatus.CLOSED) {
                            Text(
                                text = bi(
                                    "This ticket is closed. Open a new ticket if you need further help.",
                                    "هذه التذكرة مغلقة. افتح تذكرة جديدة إذا احتجت لمساعدة إضافية."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = GlassTheme.colors.textSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = replyInput,
                                    onValueChange = { replyInput = it },
                                    modifier = Modifier.weight(1f),
                                    placeholder = {
                                        Text(
                                            text = bi("Write a reply...", "اكتب ردك هنا..."),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    maxLines = 3,
                                    shape = MaterialTheme.shapes.extraLarge
                                )
                                Surface(
                                    onClick = {
                                        if (replyInput.trim().isNotEmpty()) {
                                            appState.replyToSupportTicket(ticket.id, replyInput.trim())
                                            replyInput = ""
                                        }
                                    },
                                    enabled = replyInput.trim().isNotEmpty(),
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = if (replyInput.trim().isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = if (replyInput.trim().isNotEmpty()) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (replyInput.trim().isNotEmpty()) {
                                                appState.replyToSupportTicket(ticket.id, replyInput.trim())
                                                replyInput = ""
                                            }
                                        },
                                        enabled = replyInput.trim().isNotEmpty(),
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = bi("Send reply", "إرسال الرد")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (ticket == null) {
            EmptyStateView(
                icon = Icons.Filled.ConfirmationNumber,
                title = bi("Ticket not found", "التذكرة غير موجودة"),
                description = bi("This support ticket could not be located.", "تعذر العثور على تذكرة الدعم هذه."),
                actionLabel = bi("Back to tickets", "العودة للتذاكر"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                if (!bannerText.isNullOrBlank()) {
                    item(key = "tkt_banner") {
                        SupportInlineBanner(
                            message = bannerText,
                            dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                            onDismiss = { appState.clearBannerMessage() }
                        )
                    }
                }

                // Metadata card
                item(key = "tkt_metadata") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        intensity = GlassIntensity.Hero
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
                                CampusTagChip(text = ticket.id)
                                TicketPriorityPill(priority = ticket.priority)
                            }
                            TicketStatusPill(status = ticket.status)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = bi(ticket.subjectEn, ticket.subjectAr),
                            style = MaterialTheme.typography.titleLarge,
                            color = GlassTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = bi(ticket.descriptionEn, ticket.descriptionAr),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GlassTheme.colors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "${bi("Category:", "التصنيف:")} ${bi(ticket.categoryEn, ticket.categoryAr)} · ${bi("Specialist:", "المختص:")} ${bi(ticket.assignedToEn, ticket.assignedToAr)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "${bi("Opened", "تاريخ الفتح")} ${ticket.createdAt} · ${bi("Updated", "آخر تحديث")} ${ticket.updatedAt}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = GlassTheme.colors.textSecondary
                        )
                    }
                }

                // Staff Status Controls (Strictly gated for Support Agent & Admin)
                if (isSupportStaff) {
                    item(key = "staff_status_controls") {
                        GlassContainer(
                            title = bi("Update ticket status", "تحديث حالة التذكرة"),
                            subtitle = bi("Staff support desk workflow controls", "أدوات إدارة حالة التذكرة للدعم الفني")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TicketStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = ticket.status == st,
                                        onClick = { appState.updateTicketStatus(ticket.id, st) },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = GlassTheme.colors.fillUltraThin,
                                            labelColor = GlassTheme.colors.textPrimary
                                        ),
                                        label = {
                                            Text(
                                                text = bi(st.labelEn, st.labelAr),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Rate Support Experience (when resolved or closed)
                if (ticket.status == TicketStatus.RESOLVED || ticket.status == TicketStatus.CLOSED) {
                    item(key = "rate_support") {
                        GlassContainer(
                            title = bi("Rate support experience", "قيّم تجربة الدعم الفني"),
                            subtitle = bi(
                                "Share how well this issue was resolved",
                                "شارك تقييمك لمدى سرعة وجودة الحل"
                            ),
                            intensity = GlassIntensity.Hero
                        ) {
                            if (ticket.rating != null && !editingRating) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        repeat(ticket.rating) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = CampusTheme.extendedColors.warning,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Text(
                                            text = "${ticket.rating}/5",
                                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    CampusOutlinedButton(
                                        text = bi("Edit rating", "تعديل"),
                                        onClick = { editingRating = true }
                                    )
                                }
                                if (!ticket.ratingFeedbackEn.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = bi(
                                            ticket.ratingFeedbackEn,
                                            ticket.ratingFeedbackAr ?: ticket.ratingFeedbackEn
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        for (star in 1..5) {
                                            IconButton(
                                                onClick = { ratingValue = star },
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (star <= ratingValue) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                                    contentDescription = bi(
                                                        "Rate support $star out of 5 stars",
                                                        "تقييم الدعم $star من ٥ نجوم"
                                                    ),
                                                    tint = if (star <= ratingValue) CampusTheme.extendedColors.warning else MaterialTheme.colorScheme.outline,
                                                    modifier = Modifier.size(30.dp)
                                                )
                                            }
                                        }
                                    }
                                    CampusTextField(
                                        value = ratingNote,
                                        onValueChange = { ratingNote = it },
                                        label = bi("Feedback note (optional)", "ملاحظاتك (اختياري)"),
                                        placeholder = bi("e.g. Fast and helpful Wi-Fi fix", "مثال: حل سريع ومفيد للمشكلة"),
                                        singleLine = false,
                                        maxLines = 3
                                    )
                                    CampusPrimaryButton(
                                        text = bi("Save rating", "حفظ التقييم"),
                                        onClick = {
                                            appState.rateSupportTicket(
                                                ticketId = ticket.id,
                                                rating = ratingValue,
                                                feedbackEn = ratingNote.trim(),
                                                feedbackAr = ratingNote.trim()
                                            )
                                            editingRating = false
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // Conversation heading
                item(key = "conv_header") {
                    Text(
                        text = bi(
                            "Support conversation (${ticket.messages.size})",
                            "محادثة الدعم (${ticket.messages.size})"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (ticket.messages.isEmpty()) {
                    item(key = "conv_empty") {
                        Text(
                            text = bi(
                                "No replies yet. Send a message below to add details for the IT support specialist.",
                                "لا توجد ردود بعد. أرسل رسالة أدناه لإضافة تفاصيل لأخصائي الدعم."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(ticket.messages, key = { it.id }) { msg ->
                        val isMine = if (isSupportStaff) msg.isStaff else !msg.isStaff
                        ChatBubble(
                            message = bi(msg.bodyEn, msg.bodyAr),
                            timestamp = msg.timestamp,
                            isFromMe = isMine,
                            senderName = buildString {
                                append(bi(msg.senderNameEn, msg.senderNameAr))
                                if (msg.isStaff) {
                                    append(" · ")
                                    append(bi("IT Support", "الدعم الفني"))
                                }
                            },
                            isRead = true
                        )
                    }
                }

                item(key = "conv_spacer") {
                    Spacer(modifier = Modifier.height(CampusSpacing.sm))
                }
            }
        }
    }
}

@Composable
fun CreateTicketScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic

    val categories = remember {
        listOf(
            "Network & Wi-Fi" to "الشبكة والإنترنت",
            "Classroom AV" to "تجهيزات القاعات",
            "Accounts & Email" to "الحسابات والبريد",
            "LMS & Portal" to "المنصة التعليمية",
            "Labs & Hardware" to "المعامل والأجهزة"
        )
    }
    var selectedCategoryIdx by rememberSaveable { mutableIntStateOf(0) }
    var selectedPriorityName by rememberSaveable { mutableStateOf(TicketPriority.MEDIUM.name) }
    var subject by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var includeDiagnostics by rememberSaveable { mutableStateOf(true) }
    var attemptedSubmit by rememberSaveable { mutableStateOf(false) }

    val selectedPriority = TicketPriority.valueOf(selectedPriorityName)
    val subjectError = if (attemptedSubmit && subject.trim().length < 5) {
        bi("Summarize the issue in at least 5 characters.", "اكتب عنواناً للمشكلة من ٥ أحرف على الأقل.")
    } else null
    val descriptionError = if (attemptedSubmit && description.trim().length < 15) {
        bi("Describe what happened and where (at least 15 characters).", "وضح تفاصيل المشكلة ومكانها (١٥ حرفاً على الأقل).")
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Create support ticket", "فتح تذكرة دعم فني"),
                subtitle = bi("SGU Campus IT Helpdesk", "مركز الدعم الفني بجامعة SGU"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(CampusSpacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
        ) {
            GlassContainer(
                title = bi("Issue details", "تفاصيل المشكلة")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CampusDropdownField(
                        label = bi("Support category", "فئة الدعم"),
                        options = categories,
                        selectedOption = categories.getOrNull(selectedCategoryIdx),
                        onOptionSelected = { selectedCategoryIdx = categories.indexOf(it).coerceAtLeast(0) },
                        optionLabel = { (en, ar) -> if (isArabic) ar else en }
                    )

                    Text(
                        text = bi("Priority level", "مستوى الأولوية"),
                        style = MaterialTheme.typography.labelLarge,
                        color = GlassTheme.colors.textPrimary
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TicketPriority.entries.forEach { prio ->
                            FilterChip(
                                selected = selectedPriority == prio,
                                onClick = { selectedPriorityName = prio.name },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GlassTheme.colors.fillUltraThin,
                                    labelColor = GlassTheme.colors.textPrimary
                                ),
                                leadingIcon = {
                                    Icon(
                                        imageVector = priorityIcon(prio),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = bi(prio.labelEn, prio.labelAr),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }

                    CampusTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = bi("Subject", "عنوان المشكلة"),
                        placeholder = bi(
                            "e.g. Cannot connect to SGU-Secure in Lab 3",
                            "مثال: تعذر الاتصال بشبكة SGU-Secure في معمل ٣"
                        ),
                        errorText = subjectError
                    )

                    CampusTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = bi("Description", "وصف المشكلة"),
                        placeholder = bi(
                            "Include building/room, error message, and steps tried so far...",
                            "اذكر المبنى أو القاعة ورسالة الخطأ والخطوات التي جربتها..."
                        ),
                        singleLine = false,
                        maxLines = 5,
                        errorText = descriptionError
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includeDiagnostics,
                            onCheckedChange = { includeDiagnostics = it }
                        )
                        Text(
                            text = bi(
                                "Include device & network diagnostics for faster resolution",
                                "إرفاق بيانات تشخيص الجهاز والشبكة لتسريع الحل"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                CampusOutlinedButton(
                    text = bi("Cancel", "إلغاء"),
                    onClick = { appState.navigateBack() },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Open support ticket", "فتح التذكرة"),
                    onClick = {
                        attemptedSubmit = true
                        if (subject.trim().length >= 5 && description.trim().length >= 15) {
                            val (catEn, catAr) = categories[selectedCategoryIdx]
                            val descText = if (includeDiagnostics) {
                                "${description.trim()}\n[Diagnostics attached: Android 16 · Campus Wi-Fi]"
                            } else {
                                description.trim()
                            }
                            val created = appState.createSupportTicket(
                                subjectEn = subject.trim(),
                                subjectAr = subject.trim(),
                                categoryEn = catEn,
                                categoryAr = catAr,
                                descriptionEn = descText,
                                descriptionAr = descText,
                                priority = selectedPriority
                            )
                            appState.navigateTo(CampusRoute.TicketDetail(created.id))
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }

            Spacer(modifier = Modifier.height(CampusSpacing.lg))
        }
    }
}

@Composable
internal fun TicketStatusPill(status: TicketStatus) {
    val extended = CampusTheme.extendedColors
    val bg: Color
    val fg: Color
    val icon: ImageVector
    when (status) {
        TicketStatus.OPEN -> {
            bg = extended.warningContainer
            fg = extended.onWarningContainer
            icon = Icons.Filled.Schedule
        }
        TicketStatus.IN_PROGRESS -> {
            bg = extended.infoContainer
            fg = extended.onInfoContainer
            icon = Icons.Filled.Build
        }
        TicketStatus.RESOLVED -> {
            bg = extended.successContainer
            fg = extended.onSuccessContainer
            icon = Icons.Filled.CheckCircle
        }
        TicketStatus.CLOSED -> {
            bg = extended.neutralContainer
            fg = extended.onNeutralContainer
            icon = Icons.Filled.Lock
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
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = bi(status.labelEn, status.labelAr),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
internal fun TicketPriorityPill(priority: TicketPriority) {
    val extended = CampusTheme.extendedColors
    val (bg, fg) = when (priority) {
        TicketPriority.URGENT -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
        TicketPriority.HIGH -> extended.warningContainer to extended.onWarningContainer
        TicketPriority.MEDIUM -> extended.infoContainer to extended.onInfoContainer
        TicketPriority.LOW -> extended.neutralContainer to extended.onNeutralContainer
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = priorityIcon(priority),
                contentDescription = null,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = bi(priority.labelEn, priority.labelAr),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

internal fun priorityIcon(priority: TicketPriority): ImageVector = when (priority) {
    TicketPriority.URGENT -> Icons.Filled.PriorityHigh
    TicketPriority.HIGH -> Icons.Filled.ArrowUpward
    TicketPriority.MEDIUM -> Icons.Filled.DragHandle
    TicketPriority.LOW -> Icons.Filled.ArrowDownward
}
