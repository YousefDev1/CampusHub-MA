package com.sgu.app.features.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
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
                title = bi("Event details", "تفاصيل الفعالية"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (canManage && event != null) {
                        IconButton(onClick = { appState.navigateTo(SguRoute.EventEditor(eventId)) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = bi("Edit event", "تعديل الفعالية")
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = bi("Delete event", "حذف الفعالية")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (event == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (event == null) {
            EmptyStateView(
                title = bi("Event not found", "الفعالية غير موجودة"),
                description = bi(
                    "This event may have ended or been removed.",
                    "ربما انتهت هذه الفعالية أو تم حذفها."
                ),
                actionLabel = bi("Back to events", "العودة للفعاليات"),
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
                        dismissDescription = bi("Dismiss message", "إغلاق التنبيه"),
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
                                bi(
                                    "${event.attendeesCount} / ${event.capacity} going",
                                    "${event.attendeesCount} / ${event.capacity} حاضر"
                                )
                            } else {
                                bi(
                                    "${event.attendeesCount} going",
                                    "${event.attendeesCount} حاضر"
                                )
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
                            text = bi("Are you going?", "هل ستحضر؟"),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = surfaceColors.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                        ) {
                            if (event.isRegistered) {
                                SguPrimaryButton(
                                    text = bi("Going", "سأحضر"),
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
                                    text = bi("Not Going", "لن أحضر"),
                                    onClick = { eventsViewModel.setEventRsvp(event.id, going = false) },
                                    enabled = !eventsUiState.isMutating,
                                    loading = eventsUiState.isMutating,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                SguPrimaryButton(
                                    text = bi("Going", "سأحضر"),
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
                                    text = bi("Not Going", "لن أحضر"),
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
                                text = bi("About", "عن الفعالية"),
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
                                text = bi("Schedule", "البرنامج"),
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
            title = bi("Delete event?", "حذف الفعالية؟"),
            message = bi(
                "\"${event.titleEn}\" will be permanently removed.",
                "سيتم حذف فعالية \"${event.titleAr}\" نهائياً."
            ),
            confirmLabel = bi("Delete", "حذف"),
            dismissLabel = bi("Cancel", "إلغاء"),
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
