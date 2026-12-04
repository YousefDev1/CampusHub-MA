package com.sgu.app.ui.screens.events

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.AnnouncementsEventsViewModel


import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.sgu.app.data.*
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import com.sgu.app.network.ApiResult
import com.sgu.app.network.EventAttendeeDto
import com.sgu.app.state.*
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.buttons.SguPrimaryButton
import com.sgu.app.ui.components.buttons.SguSecondaryButton
import com.sgu.app.ui.components.buttons.SguTextButton
import com.sgu.app.ui.components.cards.SguAvatar
import com.sgu.app.ui.components.cards.SguSurfaceCard
import com.sgu.app.ui.components.cards.SguCardVariant
import com.sgu.app.ui.components.cards.SguMetricCard
import com.sgu.app.ui.components.cards.SguSectionCard
import com.sgu.app.ui.components.cards.SguBannerStyle
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.feedback.SuccessBanner
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguBannerCard
import com.sgu.app.ui.components.inputs.SguSearchBar
import com.sgu.app.ui.components.inputs.SguTextField
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.bi

@Composable
fun EventTicketScreen(
    eventId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val event = remember(uiState.data.events, eventId) {
        uiState.data.events.firstOrNull { it.id == eventId }
    }
    val user = uiState.currentUser

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Event ticket", "التذكرة الرقمية"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (event == null) {
            EmptyStateView(
                icon = Icons.Filled.ConfirmationNumber,
                title = bi("Pass unavailable", "التذكرة غير متاحة"),
                description = bi(
                    "No active pass was found for this event.",
                    "تعذر العثور على تذكرة فعالة لهذه الفعالية."
                ),
                actionLabel = bi("Back to events", "العودة إلى الفعاليات"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val dividerColor = MaterialTheme.colorScheme.outlineVariant
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                val ticketBanner = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                if (!ticketBanner.isNullOrBlank()) {
                    if (uiState.isBannerError) {
                        ErrorBanner(message = ticketBanner)
                    } else {
                        SuccessBanner(message = ticketBanner)
                    }
                } else if (event.isCheckedIn || event.isRegistered) {
                    SuccessBanner(
                        message = if (event.isCheckedIn) {
                            bi("Attendance confirmed. Enjoy the event!", "تم تأكيد حضورك. نتمنى لك وقتاً مفيداً!")
                        } else {
                            bi(
                                "RSVP confirmed. Present this QR pass at the venue entrance.",
                                "تم تأكيد التسجيل. أبرز رمز QR عند مدخل القاعة."
                            )
                        }
                    )
                }

                // Floating Glass Digital Pass Card
                val glass = SguSurfaceTheme.colors
                val passHeaderInk = glass.textOnGradient
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                    shape = SguSurfaceShapes.hero,
                    accentGlow = CyanAccent,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top Frosted Haze Pass Header
                        SguBannerCard(
                            modifier = Modifier.fillMaxWidth(),
                            bannerStyle = SguBannerStyle.RoyalBlue,
                            shape = RectangleShape,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bi("SGU Campus pass", "بطاقة دخول جامعة SGU"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanAccent
                                )
                                EventStatusPill(
                                    isRegistered = event.isRegistered,
                                    isCheckedIn = event.isCheckedIn
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = bi(event.titleEn, event.titleAr),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = passHeaderInk
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${event.date} · ${event.time}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = passHeaderInk
                            )
                            Text(
                                text = bi(event.locationEn, event.locationAr),
                                style = MaterialTheme.typography.bodySmall,
                                color = passHeaderInk
                            )
                        }

                        // Attendee info
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("Attendee", "اسم الحاضر"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary
                                    )
                                    Text(
                                        text = bi(user.nameEn, user.nameAr),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = bi("University ID", "الرقم الجامعي"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = glass.textSecondary
                                    )
                                    Text(
                                        text = user.universityId,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = glass.textPrimary
                                    )
                                }
                            }
                        }

                        // Perforated ticket line
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .padding(horizontal = 16.dp)
                        ) {
                            drawLine(
                                color = dividerColor,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            )
                        }

                        // Scannable QR Plate (high-contrast black on pure white in all themes)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = Color.White,
                                shadowElevation = 0.dp

                            ) {
                                Box(modifier = Modifier.padding(14.dp)) {
                                    EventQrCodeCanvas(
                                        payload = "${event.ticketCode}-${user.universityId}",
                                        modifier = Modifier.size(180.dp)
                                    )
                                }
                            }
                            Text(
                                text = event.ticketCode,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = glass.textPrimary
                            )
                            Text(
                                text = bi(
                                    "Scan at ${event.locationEn} entrance gate",
                                    "يُمسح عند مدخل ${event.locationAr}"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Actions
                val canCheckInAttendees = SguRbac.canPerform(user.role, SguPermission.CHECK_IN_EVENTS)
                if (!event.isCheckedIn) {
                    if (!event.isRegistered) {
                        SguPrimaryButton(
                            text = bi("Register for event", "التسجيل في الفعالية"),
                            onClick = { communicationViewModel.toggleEventRsvp(event.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (canCheckInAttendees) {
                        SguPrimaryButton(
                            text = bi("Open organizer check-in desk", "فتح مكتب تسجيل الحضور"),
                            onClick = { appState.navigateTo(SguRoute.EventCheckIn(event.id)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        SguSectionCard(
                            title = bi("Venue check-in", "تسجيل الحضور في القاعة"),
                            subtitle = bi(
                                "Present pass ${event.ticketCode} to an event organizer at ${event.locationEn}.",
                                "أبرز رمز التذكرة ${event.ticketCode} لمنظم الفعالية عند مدخل ${event.locationAr}."
                            )
                        ) {}
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SguSecondaryButton(
                        text = bi("Rate event", "تقييم الفعالية"),
                        onClick = { appState.navigateTo(SguRoute.EventFeedbackScreen(event.id)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RateReview,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SguOutlinedButton(
                        text = bi("Done", "تم"),
                        onClick = { appState.navigateBack() },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }
}

/**
 * Encodes [payload] into a 2D QR boolean matrix (`rows[y][x]`) with a 2-module quiet zone
 * using ZXing [QRCodeWriter]. Returns an empty list if [payload] is blank or encoding fails.
 */
internal fun encodeQrBitMatrix(payload: String): List<List<Boolean>> {
    if (payload.isBlank()) return emptyList()
    return runCatching {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 2
        )
        val bitMatrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 0, 0, hints)
        List(bitMatrix.height) { y ->
            List(bitMatrix.width) { x -> bitMatrix[x, y] }
        }
    }.getOrElse { emptyList() }
}

@Composable
private fun EventQrCodeCanvas(
    payload: String,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val matrix = remember(payload) { encodeQrBitMatrix(payload) }
    if (matrix.isEmpty()) {
        Box(
            modifier = modifier.background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.QrCodeScanner,
                contentDescription = null,
                tint = Color(0xFF0F172A),
                modifier = Modifier.size(48.dp)
            )
        }
        return
    }
    val rows = matrix.size
    val cols = matrix.first().size
    Canvas(modifier = modifier.background(Color.White)) {
        val cellW = size.width / cols
        val cellH = size.height / rows
        val ink = Color(0xFF0F172A)
        for (r in 0 until rows) {
            val row = matrix[r]
            for (c in 0 until cols) {
                if (row[c]) {
                    drawRect(
                        color = ink,
                        topLeft = Offset(c * cellW, r * cellH),
                        size = Size(cellW + 0.5f, cellH + 0.5f)
                    )
                }
            }
        }
    }
}

