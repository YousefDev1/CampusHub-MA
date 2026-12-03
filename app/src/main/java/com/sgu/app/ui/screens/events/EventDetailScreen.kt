package com.sgu.app.ui.screens.events

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.AnnouncementsEventsViewModel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.buttons.CampusSecondaryButton
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun EventDetailScreen(
    eventId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val event = remember(uiState.data.campusEvents, eventId) {
        uiState.data.campusEvents.firstOrNull { it.id == eventId }
    }
    val feedbacks = remember(uiState.data.eventFeedbacks, eventId) {
        uiState.data.eventFeedbacks.filter { it.eventId == eventId }
    }
    val role = uiState.currentUser.role
    val isOrganizer = role == UserRole.STAFF_STUDENT_AFFAIRS ||
        role == UserRole.TEACHING_ASSISTANT ||
        role == UserRole.ADMIN

    var showCancelRsvpDialog by rememberSaveable { mutableStateOf(false) }
    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Event details", "تفاصيل الفعالية"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (event == null) {
            EmptyStateView(
                icon = Icons.Filled.Event,
                title = bi("Event not found", "الفعالية غير موجودة"),
                description = bi(
                    "This event may have ended or been cancelled.",
                    "ربما انتهت هذه الفعالية أو تم إلغاؤها."
                ),
                actionLabel = bi("Back to events", "العودة إلى الفعاليات"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val fillRatio = (event.attendeesCount.toFloat() / event.capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
            val agenda = if (isArabic) event.agendaAr else event.agendaEn

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                if (!bannerText.isNullOrBlank()) {
                    EventInlineBanner(
                        message = bannerText,
                        dismissDescription = bi("Dismiss message", "إغلاق التنبيه"),
                        onDismiss = { appState.clearBannerMessage() },
                        isError = uiState.isBannerError
                    )
                }

                // Editorial Header Card
                val glass = GlassTheme.colors
                val heroInk = glass.textOnGradient
                GlassHeroBackdropCard(
                    modifier = Modifier.fillMaxWidth(),
                    meshStyle = SguMeshStyle.RoyalBlue,
                    shape = GlassShapes.hero,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = Color(0x9908142E),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                        ) {
                            Text(
                                text = bi(event.categoryEn, event.categoryAr),
                                style = MaterialTheme.typography.labelMedium,
                                color = heroInk,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        EventStatusPill(
                            isRegistered = event.isRegistered,
                            isCheckedIn = event.isCheckedIn
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = bi(event.titleEn, event.titleAr),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = heroInk
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "${bi("Hosted by", "بتنظيم")} ${bi(event.organizerEn, event.organizerAr)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = heroInk
                    )
                }

                // Logistics & Capacity
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Regular
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        EventMetaRow(
                            icon = Icons.Filled.CalendarMonth,
                            label = bi("Date", "التاريخ"),
                            value = event.date
                        )
                        EventMetaRow(
                            icon = Icons.Filled.Schedule,
                            label = bi("Time", "الوقت"),
                            value = event.time
                        )
                        EventMetaRow(
                            icon = Icons.Filled.LocationOn,
                            label = bi("Location", "الموقع"),
                            value = bi(event.locationEn, event.locationAr)
                        )
                        EventMetaRow(
                            icon = Icons.Filled.Groups,
                            label = bi("Attendance", "الحضور المسجل"),
                            value = "${event.attendeesCount} / ${event.capacity} ${bi("seats", "مقعد")}"
                        )
                        LinearProgressIndicator(
                            progress = { fillRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }

                // Interactive RSVP & Ticket Actions
                GlassContainer(
                    title = bi("Registration & pass", "التسجيل والتذكرة الرقمية"),
                    subtitle = if (event.isRegistered) {
                        bi(
                            "Pass ${event.ticketCode} is active for your account",
                            "التذكرة ${event.ticketCode} فعالة لحسابك"
                        )
                    } else {
                        bi(
                            "Reserve your spot to receive an instant QR event pass",
                            "احجز مقعدك للحصول على تذكرة دخول رقمية فورية"
                        )
                    },
                    intensity = GlassIntensity.Hero
                ) {
                    if (!event.isRegistered) {
                        CampusPrimaryButton(
                            text = bi("Register for event", "تأكيد التسجيل في الفعالية"),
                            onClick = { communicationViewModel.toggleEventRsvp(event.id) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CampusPrimaryButton(
                                text = bi("Open event ticket", "عرض التذكرة الرقمية"),
                                onClick = { appState.navigateTo(CampusRoute.EventTicket(event.id)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.ConfirmationNumber,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (!event.isCheckedIn && !isOrganizer) {
                                    CampusSecondaryButton(
                                        text = bi("Self check-in", "تسجيل الحضور"),
                                        onClick = { communicationViewModel.checkInEvent(event.id) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.QrCodeScanner,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                CampusOutlinedButton(
                                    text = bi("Cancel RSVP", "إلغاء التسجيل"),
                                    onClick = { showCancelRsvpDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // About
                GlassContainer(
                    title = bi("About this event", "عن الفعالية")
                ) {
                    Text(
                        text = bi(event.descriptionEn, event.descriptionAr),
                        style = MaterialTheme.typography.bodyLarge,
                        color = GlassTheme.colors.textPrimary
                    )
                }

                // Agenda
                if (agenda.isNotEmpty()) {
                    GlassContainer(
                        title = bi("Event schedule", "برنامج الفعالية"),
                        subtitle = bi("Chronological session outline", "الجدول الزمني للجلسات")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            agenda.forEachIndexed { idx, slot ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(26.dp),
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = (idx + 1).toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFeatureSettings = "tnum"
                                                )
                                            )
                                        }
                                    }
                                    Text(
                                        text = slot,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = GlassTheme.colors.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Check-in & Feedback Hub
                GlassContainer(
                    title = bi("Check-in & attendee feedback", "تسجيل الحضور وتقييم الفعالية")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isOrganizer) {
                            CampusSecondaryButton(
                                text = bi("Open organizer check-in desk", "فتح مكتب تسجيل الحضور للمنظمين"),
                                onClick = { appState.navigateTo(CampusRoute.EventCheckIn(event.id)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.QrCodeScanner,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val avgRating = if (feedbacks.isNotEmpty()) {
                            String.format("%.1f", feedbacks.map { it.rating }.average())
                        } else null
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = null,
                                    tint = CampusTheme.extendedColors.warning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (avgRating != null) {
                                        bi(
                                            "$avgRating / 5.0 · ${feedbacks.size} review(s)",
                                            "$avgRating / ٥.٠ · ${feedbacks.size} تقييمات"
                                        )
                                    } else {
                                        bi("No reviews yet", "لا توجد تقييمات بعد")
                                    },
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        CampusOutlinedButton(
                            text = bi("Write event feedback", "تقييم الفعالية"),
                            onClick = { appState.navigateTo(CampusRoute.EventFeedbackScreen(event.id)) },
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
                }

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }

    if (showCancelRsvpDialog && event != null) {
        CampusConfirmationDialog(
            title = bi("Cancel registration?", "إلغاء التسجيل في الفعالية؟"),
            message = bi(
                "Your reserved seat and pass ${event.ticketCode} for \"${event.titleEn}\" will be released.",
                "سيتم إلغاء مقعدك المحجوز والتذكرة ${event.ticketCode} لفعالية \"${event.titleAr}\"."
            ),
            confirmLabel = bi("Cancel registration", "إلغاء التسجيل"),
            dismissLabel = bi("Keep seat", "الاحتفاظ بالمقعد"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleEventRsvp(event.id)
                showCancelRsvpDialog = false
            },
            onDismiss = { showCancelRsvpDialog = false }
        )
    }
}

@Composable
private fun EventMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
