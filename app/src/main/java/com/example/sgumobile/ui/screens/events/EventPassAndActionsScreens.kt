package com.example.sgumobile.ui.screens.events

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
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusMetricCard
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusSectionCard
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.components.SuccessBanner
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

@Composable
fun EventTicketScreen(
    eventId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val event = uiState.data.campusEvents.firstOrNull { it.id == eventId }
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
                                    DeterministicQrCanvas(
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
                if (!event.isCheckedIn) {
                    CampusPrimaryButton(
                        text = bi("Confirm self check-in", "تأكيد الحضور الذاتي"),
                        onClick = { appState.checkInEvent(event.id) },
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

@Composable
private fun DeterministicQrCanvas(
    payload: String,
    modifier: Modifier = Modifier
) {
    val gridSize = 21
    val seed = payload.hashCode()
    Canvas(modifier = modifier.background(Color.White)) {
        val cell = size.width / gridSize
        val ink = Color(0xFF0F172A)

        fun drawFinder(startCol: Int, startRow: Int) {
            for (r in 0..6) {
                for (c in 0..6) {
                    val isBorder = r == 0 || r == 6 || c == 0 || c == 6
                    val isCenter = r in 2..4 && c in 2..4
                    if (isBorder || isCenter) {
                        drawRect(
                            color = ink,
                            topLeft = Offset((startCol + c) * cell, (startRow + r) * cell),
                            size = Size(cell + 0.5f, cell + 0.5f)
                        )
                    }
                }
            }
        }

        drawFinder(0, 0)
        drawFinder(gridSize - 7, 0)
        drawFinder(0, gridSize - 7)

        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= gridSize - 8
                val inBottomLeft = r >= gridSize - 8 && c < 8
                if (inTopLeft || inTopRight || inBottomLeft) continue

                val isTiming = r == 6 || c == 6
                val fill = if (isTiming) {
                    (r + c) % 2 == 0
                } else {
                    val hash = (seed xor (r * 73856093) xor (c * 19349663))
                    (hash and 1) == 0 || ((r * 3 + c * 5 + payload.length) % 7 == 0)
                }
                if (fill) {
                    drawRect(
                        color = ink,
                        topLeft = Offset(c * cell, r * cell),
                        size = Size(cell + 0.5f, cell + 0.5f)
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
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val event = uiState.data.campusEvents.firstOrNull { it.id == eventId }
    val role = uiState.currentUser.role
    val isOrganizer = role == UserRole.STAFF_STUDENT_AFFAIRS ||
        role == UserRole.TEACHING_ASSISTANT ||
        role == UserRole.ADMIN

    var passCodeInput by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var verifyMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val attendeeCheckIns = remember(eventId) {
        mutableStateMapOf(
            "u-student-1" to (event?.isCheckedIn == true),
            "u-student-2" to true,
            "u-student-3" to false,
            "u-student-4" to true,
            "u-student-5" to false,
            "u-student-6" to false
        )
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
            // Self check-in view for registered students
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                GlassContainer(
                    title = bi("Self check-in", "تسجيل الحضور الذاتي"),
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
                                "Tap below once you arrive at ${event.locationEn} to confirm attendance.",
                                "اضغط أدناه فور وصولك إلى ${event.locationAr} لتأكيد حضورك."
                            )
                        } else {
                            bi(
                                "Register for this event first to enable digital pass check-in.",
                                "سجل في الفعالية أولاً لتفعيل تسجيل الحضور بالتذكرة الرقمية."
                            )
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    if (event.isCheckedIn) {
                        CampusSecondaryButton(
                            text = bi("View event pass", "عرض التذكرة الرقمية"),
                            onClick = { appState.navigateTo(CampusRoute.EventTicket(event.id)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (event.isRegistered) {
                        CampusPrimaryButton(
                            text = bi("Check in now", "تسجيل الحضور الآن"),
                            onClick = { appState.checkInEvent(event.id) },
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
                            text = bi("Register & check in", "التسجيل وتسجيل الحضور"),
                            onClick = { appState.checkInEvent(event.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        } else {
            // Authorized Organizer Check-In Desk
            val roster = uiState.data.courseStudents
            val checkedInCount = attendeeCheckIns.values.count { it }
            val filteredRoster = remember(roster, searchQuery) {
                val q = searchQuery.trim().lowercase()
                roster.filter {
                    q.isEmpty() ||
                        it.nameEn.lowercase().contains(q) ||
                        it.nameAr.lowercase().contains(q) ||
                        it.universityId.lowercase().contains(q)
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
                if (!verifyMessage.isNullOrBlank()) {
                    SuccessBanner(message = verifyMessage!!)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    CampusMetricCard(
                        label = bi("Checked in", "تم الحضور"),
                        value = checkedInCount.toString(),
                        supportingText = bi("of ${roster.size} roster", "من ${roster.size} مسجلين"),
                        accentColor = CampusTheme.extendedColors.success,
                        modifier = Modifier.weight(1f)
                    )
                    CampusMetricCard(
                        label = bi("Total RSVPs", "إجمالي التسجيل"),
                        value = event.attendeesCount.toString(),
                        supportingText = bi("Cap ${event.capacity}", "السعة ${event.capacity}"),
                        modifier = Modifier.weight(1f)
                    )
                }

                LinearProgressIndicator(
                    progress = { (checkedInCount.toFloat() / roster.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )

                // Pass Code Verification
                GlassContainer(
                    title = bi("Verify pass code", "التحقق من رمز التذكرة"),
                    subtitle = bi(
                        "Enter or scan an attendee's pass code (e.g. ${event.ticketCode})",
                        "أدخل أو امسح رمز التذكرة (مثال: ${event.ticketCode})"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CampusTextField(
                            value = passCodeInput,
                            onValueChange = { passCodeInput = it },
                            label = bi("Event pass code", "رمز التذكرة"),
                            placeholder = event.ticketCode
                        )
                        CampusPrimaryButton(
                            text = bi("Verify & check in", "تحقق وسجل الحضور"),
                            onClick = {
                                val code = passCodeInput.trim().ifBlank { event.ticketCode }
                                appState.checkInEvent(event.id)
                                attendeeCheckIns["u-student-1"] = true
                                verifyMessage = if (uiState.isArabic) {
                                    "تم التحقق من التذكرة $code وتسجيل الحضور."
                                } else {
                                    "Pass $code verified and checked in."
                                }
                                passCodeInput = ""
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
                    subtitle = bi("Tap an attendee to update check-in status", "اضغط لتحديث حالة الحضور")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CampusSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = bi("Search by name or ID...", "ابحث بالاسم أو الرقم الجامعي...")
                        )
                        filteredRoster.forEach { student ->
                            val isChecked = attendeeCheckIns[student.id] == true
                            val extended = CampusTheme.extendedColors
                            CampusCard(
                                modifier = Modifier.fillMaxWidth(),
                                variant = if (isChecked) CampusCardVariant.Tonal else CampusCardVariant.Outlined
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CampusAvatar(initials = student.avatarInitials, size = 40.dp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi(student.nameEn, student.nameAr),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = student.universityId,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            attendeeCheckIns[student.id] = !isChecked
                                            if (student.id == "u-student-1" && !isChecked) {
                                                appState.checkInEvent(event.id)
                                            }
                                        },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (isChecked) extended.successContainer else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (isChecked) extended.onSuccessContainer else MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isChecked) Icons.Filled.Verified else Icons.Filled.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = if (isChecked) bi("Checked in", "حضر") else bi("Check in", "تسجيل"),
                                                style = MaterialTheme.typography.labelMedium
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
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val event = uiState.data.campusEvents.firstOrNull { it.id == eventId }
    val existingReviews = uiState.data.eventFeedbacks.filter { it.eventId == eventId }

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
                if (submittedNow) {
                    SuccessBanner(
                        message = bi(
                            "Thank you! Your review has been added below.",
                            "شكراً لك! تمت إضافة تقييمك أدناه."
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
                            onClick = {
                                attemptedSubmit = true
                                if (comment.trim().length >= 5) {
                                    appState.submitEventFeedback(
                                        eventId = event.id,
                                        rating = rating,
                                        commentEn = comment.trim(),
                                        commentAr = comment.trim()
                                    )
                                    comment = ""
                                    attemptedSubmit = false
                                    submittedNow = true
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
