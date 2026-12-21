package com.sgu.app.features.events

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.canManageEvents
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

/**
 * Clean, minimal Event Details screen with instant Going / Not Going RSVP buttons.
 */
@Composable
fun EventDetailScreen(
    eventId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    eventsViewModel: EventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val eventsUiState by eventsViewModel.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    val event = remember(uiState.data.events, eventId) {
        uiState.data.events.firstOrNull { it.id == eventId }
    }
    val canManage = uiState.currentUser.role.canManageEvents

    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = "Event details",
                onBack = { appState.navigateBack() },
                backContentDescription = "Navigate back",
                actions = {
                    if (canManage && event != null) {
                        IconButton(onClick = { appState.navigateTo(SguRoute.EventEditor(eventId)) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit event"
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Delete event"
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (event == null && uiState.isInitialOrRouteLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (event == null) {
            EmptyStateView(
                title = "Event not found",
                description = "This event may have ended or been removed.",
                actionLabel = "Back to events",
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val description = bi(event.descriptionEn, event.descriptionAr)
            val location = bi(event.locationEn, event.locationAr)
            val agenda = if (isArabic) event.agendaAr else event.agendaEn

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                if (!bannerText.isNullOrBlank()) {
                    EventInlineBanner(
                        message = bannerText,
                        dismissDescription = "Dismiss message",
                        onDismiss = { appState.clearBannerMessage() },
                        isError = uiState.isBannerError
                    )
                }

                // Main event summary card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bi(event.titleEn, event.titleAr),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = surfaceColors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            EventStatusPill(
                                isRegistered = event.isRegistered,
                                isCheckedIn = event.isCheckedIn
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        if (event.date.isNotBlank()) {
                            SimpleMetaRow(icon = Icons.Filled.CalendarMonth, value = event.date)
                        }
                        if (event.time.isNotBlank()) {
                            SimpleMetaRow(icon = Icons.Filled.Schedule, value = event.time)
                        }
                        if (location.isNotBlank()) {
                            SimpleMetaRow(icon = Icons.Filled.LocationOn, value = location)
                        }
                        SimpleMetaRow(
                            icon = Icons.Filled.Groups,
                            value = if (event.capacity > 0) {
                                "${event.attendeesCount} / ${event.capacity} going"
                            } else {
                                "${event.attendeesCount} going"
                            }
                        )
                    }
                }

                // Instant 1-tap RSVP (Going / Not Going)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Are you going?",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = surfaceColors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                        ) {
                            if (event.isRegistered) {
                                SguPrimaryButton(
                                    text = "Going",
                                    onClick = {},
                                    enabled = !eventsUiState.isMutating,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SguOutlinedButton(
                                    text = "Not Going",
                                    onClick = { eventsViewModel.setEventRsvp(event.id, going = false) },
                                    enabled = !eventsUiState.isMutating,
                                    loading = eventsUiState.isMutating,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                SguPrimaryButton(
                                    text = "Going",
                                    onClick = { eventsViewModel.setEventRsvp(event.id, going = true) },
                                    enabled = !eventsUiState.isMutating,
                                    loading = eventsUiState.isMutating,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SguOutlinedButton(
                                    text = "Not Going",
                                    onClick = {},
                                    enabled = false,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Cancel,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Description
                if (description.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "About",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = surfaceColors.textPrimary
                            )
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = surfaceColors.textSecondary
                            )
                        }
                    }
                }

                if (agenda.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Schedule",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = surfaceColors.textPrimary
                            )
                            agenda.forEachIndexed { idx, slot ->
                                Text(
                                    text = "${idx + 1}. $slot",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = surfaceColors.textSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }

    if (showDeleteDialog && event != null) {
        SguConfirmationDialog(
            title = "Delete event?",
            message = "\"${event.titleEn}\" will be permanently removed.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            isDestructive = true,
            onConfirm = {
                showDeleteDialog = false
                eventsViewModel.deleteEvent(event.id) { ok ->
                    if (ok) appState.navigateBack()
                }
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

@Composable
private fun SimpleMetaRow(
    icon: ImageVector,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
