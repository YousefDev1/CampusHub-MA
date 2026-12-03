package com.sgu.app.ui.screens.events

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.AnnouncementsEventsViewModel

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.sgu.app.navigation.CampusPermission
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.network.ApiResult
import com.sgu.app.network.EventAttendeeDto
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.buttons.CampusSecondaryButton
import com.sgu.app.ui.components.buttons.CampusTextButton
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.cards.CampusMetricCard
import com.sgu.app.ui.components.cards.CampusSectionCard
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.feedback.SuccessBanner
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun EventTicketScreen(
    eventId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val event = remember(uiState.data.campusEvents, eventId) {
        uiState.data.campusEvents.firstOrNull { it.id == eventId }
    }
    val user = uiState.currentUser

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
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
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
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
                val glass = GlassTheme.colors
                val passHeaderInk = glass.textOnGradient
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.hero,
                    accentGlow = CyanAccent,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top Frosted Haze Pass Header
                        GlassHeroBackdropCard(
                            modifier = Modifier.fillMaxWidth(),
                            meshStyle = SguMeshStyle.RoyalBlue,
                            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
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
                                shadowElevation = 0.dp,
                                border = BorderStroke(1.dp, glass.borderSubtle)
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
                val canCheckInAttendees = CampusRbac.canPerform(user.role, CampusPermission.CHECK_IN_EVENTS)
                if (!event.isCheckedIn) {
                    if (!event.isRegistered) {
                        CampusPrimaryButton(
                            text = bi("Register for event", "التسجيل في الفعالية"),
                            onClick = { communicationViewModel.toggleEventRsvp(event.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (canCheckInAttendees) {
                        CampusPrimaryButton(
                            text = bi("Open organizer check-in desk", "فتح مكتب تسجيل الحضور"),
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
                    } else {
                        CampusSectionCard(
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
                    CampusSecondaryButton(
                        text = bi("Rate event", "تقييم الفعالية"),
                        onClick = { appState.navigateTo(CampusRoute.EventFeedbackScreen(event.id)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RateReview,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    CampusOutlinedButton(
                        text = bi("Done", "تم"),
                        onClick = { appState.navigateBack() },
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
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

@Composable
fun EventCheckInScreen(
    eventId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val event = remember(uiState.data.campusEvents, eventId) {
        uiState.data.campusEvents.firstOrNull { it.id == eventId }
    }
    val role = uiState.currentUser.role
    val isOrganizer = CampusRbac.canPerform(role, CampusPermission.CHECK_IN_EVENTS)

    var passCodeInput by rememberSaveable { mutableStateOf("") }
    var deskErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var attendees by remember(eventId) { mutableStateOf<List<EventAttendeeDto>>(emptyList()) }
    var attendeesLoaded by remember(eventId) { mutableStateOf(false) }
    var isLoadingAttendees by remember(eventId) { mutableStateOf(false) }
    var attendeesError by remember(eventId) { mutableStateOf<String?>(null) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(eventId, isOrganizer, uiState.isOffline, refreshNonce) {
        if (!isOrganizer || uiState.isOffline) return@LaunchedEffect
        val service = appState.syncService ?: return@LaunchedEffect
        isLoadingAttendees = true
        attendeesError = null
        when (val res = service.getEventAttendees(eventId)) {
            is ApiResult.Success -> {
                attendees = res.data
                attendeesLoaded = true
                attendeesError = null
            }
            is ApiResult.HttpError -> {
                attendeesError = res.message.ifBlank {
                    bi(
                        "Unable to load event attendees.",
                        "تعذر تحميل قائمة حضور الفعالية.",
                        uiState.isArabic
                    )
                }
            }
            is ApiResult.NetworkError -> {
                attendeesError = res.message.ifBlank {
                    bi(
                        "Network error loading attendees.",
                        "خطأ في الشبكة أثناء تحميل قائمة الحضور.",
                        uiState.isArabic
                    )
                }
            }
        }
        isLoadingAttendees = false
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Event check-in", "تسجيل حضور الفعالية"),
                subtitle = event?.let { bi(it.titleEn, it.titleAr) },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (event == null) {
            EmptyStateView(
                icon = Icons.Filled.Event,
                title = bi("Event not found", "الفعالية غير موجودة"),
                description = bi("Select an active campus event to check in.", "اختر فعالية نشطة لتسجيل الحضور."),
                actionLabel = bi("Back", "رجوع"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (!isOrganizer) {
            val bannerMsg = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                if (!bannerMsg.isNullOrBlank()) {
                    if (uiState.isBannerError) {
                        ErrorBanner(message = bannerMsg)
                    } else {
                        SuccessBanner(message = bannerMsg)
                    }
                }
                GlassContainer(
                    title = bi("Event pass & attendance", "تذكرة الفعالية والحضور"),
                    subtitle = bi(event.locationEn, event.locationAr),
                    intensity = GlassIntensity.Hero
                ) {
                    EventStatusPill(
                        isRegistered = event.isRegistered,
                        isCheckedIn = event.isCheckedIn
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (event.isCheckedIn) {
                            bi(
                                "You are checked in with pass ${event.ticketCode}.",
                                "تم تسجيل حضورك بالتذكرة ${event.ticketCode}."
                            )
                        } else if (event.isRegistered) {
                            bi(
                                "Present your digital QR pass (${event.ticketCode}) to an organizer at ${event.locationEn} to check in.",
                                "أبرز تذكرتك الرقمية (${event.ticketCode}) للمنظم عند مدخل ${event.locationAr} لتأكيد الحضور."
                            )
                        } else {
                            bi(
                                "Register for this event first to receive your digital check-in pass.",
                                "سجل في الفعالية أولاً للحصول على بطاقة الدخول الرقمية."
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    if (event.isCheckedIn || event.isRegistered) {
                        CampusPrimaryButton(
                            text = bi("View event pass", "عرض التذكرة الرقمية"),
                            onClick = { appState.navigateTo(CampusRoute.EventTicket(event.id)) },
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
                        CampusPrimaryButton(
                            text = bi("Register for event", "التسجيل في الفعالية"),
                            onClick = { communicationViewModel.toggleEventRsvp(event.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            val bannerMsg = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
            val registeredTotal = if (attendeesLoaded) attendees.size else event.attendeesCount
            val checkedInTotal = attendees.count { it.is_checked_in }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                val activeError = deskErrorMessage ?: if (uiState.isBannerError) bannerMsg else null
                if (!activeError.isNullOrBlank()) {
                    ErrorBanner(message = activeError)
                } else if (!bannerMsg.isNullOrBlank()) {
                    SuccessBanner(message = bannerMsg)
                }

                CampusMetricCard(
                    label = bi("Registered attendees", "المسجلون في الفعالية"),
                    value = registeredTotal.toString(),
                    supportingText = if (attendeesLoaded) {
                        bi(
                            "$checkedInTotal checked in · Cap ${event.capacity}",
                            "حضر $checkedInTotal · السعة ${event.capacity}"
                        )
                    } else {
                        bi("Cap ${event.capacity}", "السعة ${event.capacity}")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // Pass Code Verification
                GlassContainer(
                    title = bi("Verify pass code", "التحقق من رمز التذكرة"),
                    subtitle = bi(
                        "Enter an attendee ticket code or registration ID to confirm check-in.",
                        "أدخل رمز التذكرة أو رقم التسجيل لتأكيد حضور المشارك."
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CampusTextField(
                            value = passCodeInput,
                            onValueChange = {
                                passCodeInput = it
                                deskErrorMessage = null
                            },
                            label = bi("Event pass or registration code", "رمز التذكرة أو رقم التسجيل"),
                            placeholder = event.ticketCode
                        )
                        CampusPrimaryButton(
                            text = bi("Verify & check in", "تحقق وسجل الحضور"),
                            onClick = {
                                val trimmedCode = passCodeInput.trim()
                                if (trimmedCode.isEmpty()) {
                                    deskErrorMessage = bi(
                                        "Enter a valid pass code or registration ID.",
                                        "أدخل رمز التذكرة أو رقم التسجيل أولاً.",
                                        uiState.isArabic
                                    )
                                } else {
                                    deskErrorMessage = null
                                    communicationViewModel.checkInEvent(event.id, trimmedCode)
                                    passCodeInput = ""
                                    refreshNonce++
                                }
                            },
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
                }

                // Attendee Roster
                CampusSectionCard(
                    title = bi("Attendee roster", "قائمة الحضور"),
                    subtitle = bi("Synced from event check-in endpoint", "تتم مزامنتها من الخادم")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        CampusTextButton(
                            text = bi("Refresh roster", "تحديث القائمة"),
                            onClick = { refreshNonce++ },
                            enabled = !isLoadingAttendees && !uiState.isOffline
                        )
                    }
                    when {
                        isLoadingAttendees && attendees.isEmpty() -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        !attendeesError.isNullOrBlank() && attendees.isEmpty() -> {
                            ErrorBanner(message = attendeesError!!)
                        }
                        attendees.isEmpty() -> {
                            EmptyStateView(
                                icon = Icons.Filled.Event,
                                title = bi("No attendees yet", "لا يوجد مسجلون بعد"),
                                description = bi(
                                    "Registered participants will appear here once they RSVP for this event.",
                                    "سيظهر المشاركون المسجلون هنا فور تأكيد تسجيلهم في الفعالية."
                                )
                            )
                        }
                        else -> {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                attendees.forEachIndexed { index, attendee ->
                                    if (index > 0) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                    val displayName = if (uiState.isArabic) {
                                        attendee.name_ar?.takeIf { it.isNotBlank() }
                                            ?: attendee.name?.takeIf { it.isNotBlank() }
                                            ?: attendee.email.orEmpty()
                                    } else {
                                        attendee.name?.takeIf { it.isNotBlank() }
                                            ?: attendee.name_ar?.takeIf { it.isNotBlank() }
                                            ?: attendee.email.orEmpty()
                                    }.ifBlank { bi("Attendee", "مشارك") }
                                    val meta = attendee.student_number?.takeIf { it.isNotBlank() }
                                        ?: attendee.user_code?.takeIf { it.isNotBlank() }
                                        ?: attendee.email.orEmpty()
                                    val regId = attendee.public_id?.takeIf { it.isNotBlank() }
                                        ?: attendee.id?.takeIf { it.isNotBlank() }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (attendee.is_checked_in) {
                                            EventStatusPill(isRegistered = true, isCheckedIn = true)
                                        } else {
                                            CampusSecondaryButton(
                                                text = bi("Check in", "تسجيل"),
                                                enabled = regId != null,
                                                onClick = {
                                                    if (regId != null) {
                                                        communicationViewModel.checkInEvent(event.id, regId)
                                                        refreshNonce++
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }
}

@Composable
fun EventFeedbackScreen(
    eventId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val event = remember(uiState.data.campusEvents, eventId) {
        uiState.data.campusEvents.firstOrNull { it.id == eventId }
    }
    val existingReviews = remember(uiState.data.eventFeedbacks, eventId) {
        uiState.data.eventFeedbacks.filter { it.eventId == eventId }
    }

    var rating by rememberSaveable(eventId) { mutableIntStateOf(5) }
    var comment by rememberSaveable(eventId) { mutableStateOf("") }
    var attemptedSubmit by rememberSaveable(eventId) { mutableStateOf(false) }
    var submittedNow by rememberSaveable(eventId) { mutableStateOf(false) }

    val commentError = if (attemptedSubmit && comment.trim().length < 5) {
        bi(
            "Share a brief note (at least 5 characters) about your experience.",
            "شاركنا ملاحظة موجزة (٥ أحرف على الأقل) حول تجربتك."
        )
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Event feedback", "تقييم الفعالية"),
                subtitle = event?.let { bi(it.titleEn, it.titleAr) },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (event == null) {
            EmptyStateView(
                icon = Icons.Filled.Event,
                title = bi("Event not found", "الفعالية غير موجودة"),
                description = bi("Unable to load feedback for this event.", "تعذر تحميل التقييم لهذه الفعالية."),
                actionLabel = bi("Back", "رجوع"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val ratingDescriptor = when (rating) {
                1 -> bi("1 of 5 · Needs improvement", "١ من ٥ · يحتاج لتحسين")
                2 -> bi("2 of 5 · Fair", "٢ من ٥ · مقبول")
                3 -> bi("3 of 5 · Good", "٣ من ٥ · جيد")
                4 -> bi("4 of 5 · Very good", "٤ من ٥ · جيد جداً")
                else -> bi("5 of 5 · Excellent", "٥ من ٥ · ممتاز")
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                val feedbackBanner = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                if (uiState.isBannerError && !feedbackBanner.isNullOrBlank()) {
                    ErrorBanner(message = feedbackBanner)
                } else if (submittedNow) {
                    SuccessBanner(
                        message = bi(
                            "Thank you! Your review has been submitted.",
                            "شكراً لك! تم إرسال تقييمك للخادم."
                        )
                    )
                }

                GlassContainer(
                    title = bi("Rate your experience", "قيّم تجربتك في الفعالية"),
                    subtitle = bi(
                        "Your feedback helps organizers improve future campus programs",
                        "يساعد تقييمك المنظمين على تطوير الفعاليات الجامعية القادمة"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (star in 1..5) {
                                val selected = star <= rating
                                IconButton(
                                    onClick = { rating = star },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (selected) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = bi(
                                            "Rate $star out of 5 stars",
                                            "تقييم $star من ٥ نجوم"
                                        ),
                                        tint = if (selected) CampusTheme.extendedColors.warning else MaterialTheme.colorScheme.outline,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = ratingDescriptor,
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        CampusTextField(
                            value = comment,
                            onValueChange = { comment = it },
                            label = bi("Comments & suggestions", "ملاحظاتك ومقترحاتك"),
                            placeholder = bi(
                                "What worked well, and what could be better next time?",
                                "ما الذي أعجبك، وما الذي يمكن تحسينه في المرة القادمة؟"
                            ),
                            singleLine = false,
                            maxLines = 5,
                            errorText = commentError
                        )

                        CampusPrimaryButton(
                            text = bi("Submit feedback", "إرسال التقييم"),
                            loading = uiState.isLoading,
                            onClick = {
                                attemptedSubmit = true
                                if (comment.trim().length >= 5) {
                                    submittedNow = false
                                    communicationViewModel.submitEventFeedback(
                                        eventId = event.id,
                                        rating = rating,
                                        commentEn = comment.trim(),
                                        commentAr = comment.trim()
                                    ) { ok ->
                                        if (ok) {
                                            comment = ""
                                            attemptedSubmit = false
                                            submittedNow = true
                                        }
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Attendee Reviews List
                GlassContainer(
                    title = bi("Attendee reviews (${existingReviews.size})", "تقييمات الحضور (${existingReviews.size})")
                ) {
                    if (existingReviews.isEmpty()) {
                        Text(
                            text = bi(
                                "Be the first attendee to review this event.",
                                "كن أول من يشارك تقييمه لهذه الفعالية."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            existingReviews.forEach { review ->
                                CampusCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    variant = CampusCardVariant.Tonal
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bi(review.authorNameEn, review.authorNameAr),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = CampusTheme.extendedColors.warning,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${review.rating}/5",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = bi(review.commentEn, review.commentAr),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = review.timestamp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }
}
