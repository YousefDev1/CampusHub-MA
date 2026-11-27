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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.SupportTicket
import com.example.sgumobile.model.TicketPriority
import com.example.sgumobile.model.TicketStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

/**
 * Module P / O – Support Agent Operational Desk:
 * Urgent/open IT & campus tickets, average response SLA, assigned tickets queue, and quick ticket reply modal.
 */
@Composable
fun SupportAgentDashboardScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var filterIndex by remember { mutableIntStateOf(0) }
    var quickReplyTicket by remember { mutableStateOf<SupportTicket?>(null) }

    val tickets = uiState.data.supportTickets
    val urgentOrHighActive = tickets.filter {
        (it.priority == TicketPriority.URGENT || it.priority == TicketPriority.HIGH) &&
            (it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS)
    }
    val openActiveCount = tickets.count { it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS }
    val priorityTicket = urgentOrHighActive.firstOrNull()
        ?: tickets.firstOrNull { it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS }

    val filterLabels = listOf(
        bi("All", "الكل"),
        bi("Urgent & high", "عاجل وعالي"),
        bi("Open", "مفتوح"),
        bi("In progress", "قيد المعالجة"),
        bi("Resolved", "تم الحل")
    )

    val filteredTickets = remember(tickets, filterIndex) {
        tickets.filter { ticket ->
            when (filterIndex) {
                1 -> ticket.priority == TicketPriority.URGENT || ticket.priority == TicketPriority.HIGH
                2 -> ticket.status == TicketStatus.OPEN
                3 -> ticket.status == TicketStatus.IN_PROGRESS
                4 -> ticket.status == TicketStatus.RESOLVED || ticket.status == TicketStatus.CLOSED
                else -> true
            }
        }
    }

    StaffRoleGuard(
        allowedRole = UserRole.STAFF_SUPPORT,
        title = bi("IT & support desk", "مكتب الدعم الفني"),
        subtitle = bi(
            uiState.currentUser.officeLocationEn ?: "Innovation Wing, Ground Floor Helpdesk",
            uiState.currentUser.officeLocationAr ?: "جناح الابتكار، مكتب الدعم الفني"
        ),
        appState = appState,
        uiState = uiState,
        actions = {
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

                // Active Priority Ticket Pulse
                item {
                    StaffHeroPulseCard(
                        badgeText = bi("Helpdesk priority queue", "أولوية تذاكر الدعم الفني"),
                        title = if (priorityTicket != null) {
                            "${priorityTicket.id} · ${bi(priorityTicket.subjectEn, priorityTicket.subjectAr)}"
                        } else {
                            bi("No urgent tickets open", "لا توجد تذاكر عاجلة مفتوحة")
                        },
                        subtitle = if (priorityTicket != null) {
                            bi(
                                "${priorityTicket.requesterNameEn} · ${priorityTicket.categoryEn} · SLA target < 4h",
                                "${priorityTicket.requesterNameAr} · ${priorityTicket.categoryAr} · هدف الاستجابة < ٤ ساعات"
                            )
                        } else {
                            bi("94.5% tickets resolved within 24h SLA", "تم حل 94.5% من التذاكر خلال ٢٤ ساعة")
                        },
                        timeWindow = if (priorityTicket != null) {
                            bi(priorityTicket.priority.labelEn, priorityTicket.priority.labelAr)
                        } else {
                            bi("SLA 1.4h", "متوسط ١.٤س")
                        },
                        actionLabel = if (priorityTicket != null) bi("Quick reply", "رد سريع") else bi("All tickets", "كل التذاكر"),
                        onAction = {
                            if (priorityTicket != null) {
                                quickReplyTicket = priorityTicket
                            } else {
                                appState.navigateTo(CampusRoute.SupportTickets)
                            }
                        }
                    )
                }

                // 2x2 Support SLA KPI Cards
                item {
                    val extended = CampusTheme.extendedColors
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Urgent & high", "عاجل وعالي"),
                                value = urgentOrHighActive.size.toString(),
                                supporting = bi("Needs fast response", "يتطلب استجابة سريعة"),
                                icon = Icons.Filled.PriorityHigh,
                                accentColor = MaterialTheme.colorScheme.error,
                                onClick = { filterIndex = 1 },
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("Active queue", "التذاكر النشطة"),
                                value = openActiveCount.toString(),
                                supporting = bi("Assigned to desk", "مسندة للمكتب"),
                                icon = Icons.Filled.SupportAgent,
                                accentColor = extended.warning,
                                onClick = { appState.navigateTo(CampusRoute.SupportTickets) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StaffKpiTile(
                                label = bi("Avg response SLA", "متوسط الاستجابة"),
                                value = "1.4h",
                                supporting = bi("Target <= 2.0h", "الهدف <= ٢.٠ ساعة"),
                                icon = Icons.Filled.Schedule,
                                accentColor = extended.info,
                                modifier = Modifier.weight(1f)
                            )
                            StaffKpiTile(
                                label = bi("24h resolution", "نسبة الحل خلال ٢٤س"),
                                value = "94.5%",
                                supporting = bi("+2.1% this week", "+2.1% هذا الأسبوع"),
                                icon = Icons.Filled.CheckCircle,
                                accentColor = extended.success,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Queue Filters
                item {
                    StaffSectionHeader(
                        title = bi("Assigned tickets queue", "تذاكر الدعم المسندة"),
                        actionLabel = bi("All tickets", "كل التذاكر"),
                        onAction = { appState.navigateTo(CampusRoute.SupportTickets) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = filterLabels,
                        selectedIndex = filterIndex,
                        onSelected = { filterIndex = it }
                    )
                }

                if (filteredTickets.isEmpty()) {
                    item {
                        EmptyStateView(
                            title = bi("No tickets in this filter", "لا توجد تذاكر في هذا التصنيف"),
                            description = bi(
                                "Switch back to All to inspect the complete campus helpdesk queue.",
                                "اختر الكل لعرض جميع تذاكر الدعم الفني."
                            ),
                            icon = Icons.Filled.SupportAgent,
                            actionLabel = bi("Show all tickets", "عرض جميع التذاكر"),
                            onAction = { filterIndex = 0 }
                        )
                    }
                } else {
                    items(filteredTickets, key = { it.id }) { ticket ->
                        CampusCard(
                            variant = CampusCardVariant.Outlined,
                            onClick = { appState.navigateTo(CampusRoute.TicketDetail(ticket.id)) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CampusTagChip(text = ticket.id)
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
                                text = "${bi(ticket.requesterNameEn, ticket.requesterNameAr)} · ${bi(ticket.categoryEn, ticket.categoryAr)} · ${ticket.updatedAt}",
                                style = CampusTextStyles.tabularLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bi(ticket.descriptionEn, ticket.descriptionAr),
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
                                    text = bi("Quick reply", "رد سريع"),
                                    onClick = { quickReplyTicket = ticket },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Reply,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED) {
                                    CampusOutlinedButton(
                                        text = bi("Resolve", "تحديد كمحلولة"),
                                        onClick = { appState.updateTicketStatus(ticket.id, TicketStatus.RESOLVED) },
                                        modifier = Modifier.weight(1f)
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

    quickReplyTicket?.let { currentTicket ->
        // Always read live ticket from uiState so sent replies appear immediately
        val liveTicket = uiState.data.supportTickets.firstOrNull { it.id == currentTicket.id } ?: currentTicket
        QuickTicketReplySheet(
            ticket = liveTicket,
            isArabic = uiState.isArabic,
            onDismiss = { quickReplyTicket = null },
            onSendReply = { message ->
                appState.replyToSupportTicket(liveTicket.id, message)
            },
            onUpdateStatus = { newStatus ->
                appState.updateTicketStatus(liveTicket.id, newStatus)
                if (newStatus == TicketStatus.RESOLVED || newStatus == TicketStatus.CLOSED) {
                    quickReplyTicket = null
                }
            }
        )
    }
}

@Composable
private fun QuickTicketReplySheet(
    ticket: SupportTicket,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSendReply: (String) -> Unit,
    onUpdateStatus: (TicketStatus) -> Unit
) {
    var replyText by remember(ticket.id) { mutableStateOf("") }
    var replyError by remember { mutableStateOf<String?>(null) }

    val quickTemplates = listOf(
        bi("Set CA Certificate to System & Domain radius.sgu.edu.eg.", "اضبط شهادة النظام والنطاق radius.sgu.edu.eg."),
        bi("Technician dispatched to inspect classroom AV.", "تم إرسال فني لفحص تجهيزات القاعة."),
        bi("Quota increased and verified on SGU mail server.", "تمت زيادة مساحة البريد الجامعي بنجاح.")
    )

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = "${ticket.id} · ${bi("Quick reply", "رد سريع")}"
    ) {
        Text(
            text = bi(ticket.subjectEn, ticket.subjectAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TicketPriorityPill(priority = ticket.priority)
            TicketStatusPill(status = ticket.status)
        }
        if (ticket.messages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            val latest = ticket.messages.last()
            CampusCard(variant = CampusCardVariant.Tonal) {
                Text(
                    text = "${bi(latest.senderNameEn, latest.senderNameAr)} · ${latest.timestamp}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = bi(latest.bodyEn, latest.bodyAr),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = bi("Quick reply templates", "قوالب ردود سريعة"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        CampusFilterChipRow(
            options = listOf(
                bi("Wi-Fi fix", "حل Wi-Fi"),
                bi("AV technician", "فني قاعات"),
                bi("Quota upgraded", "ترقية البريد")
            ),
            selectedIndex = -1,
            onSelected = { idx ->
                replyText = quickTemplates[idx]
                replyError = null
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusTextField(
            value = replyText,
            onValueChange = { replyText = it; replyError = null },
            label = bi("Reply message", "نص الرد"),
            placeholder = bi("Write a clear troubleshooting step...", "اكتب خطوات الحل بوضوح..."),
            errorText = replyError,
            singleLine = false,
            maxLines = 4
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CampusOutlinedButton(
                text = bi("Mark resolved", "تم الحل"),
                onClick = { onUpdateStatus(TicketStatus.RESOLVED) },
                modifier = Modifier.weight(1f)
            )
            CampusPrimaryButton(
                text = bi("Send reply", "إرسال الرد"),
                onClick = {
                    if (replyText.trim().isEmpty()) {
                        replyError = bi("Enter a reply message first.", "يرجى كتابة نص الرد أولاً.", isArabic)
                    } else {
                        onSendReply(replyText.trim())
                        replyText = ""
                    }
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
