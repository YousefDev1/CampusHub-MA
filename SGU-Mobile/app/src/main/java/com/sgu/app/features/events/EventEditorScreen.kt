package com.sgu.app.features.events

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.canManageEvents
import com.sgu.app.state.SguAppState

/**
 * Module H – Campus event authoring screen (Instructor / Admin).
 * Creates a new event when [eventId] is null, otherwise edits the existing one.
 */
@Composable
fun EventEditorScreen(
    eventId: String?,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    eventsViewModel: EventsViewModel = viewModel(),
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val eventsUiState by eventsViewModel.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors

    val canManage = uiState.currentUser.role.canManageEvents
    val existing = remember(eventId, uiState.data.events) {
        eventId?.let { id -> uiState.data.events.firstOrNull { it.id == id } }
    }
    val isEditMode = eventId != null

    val (initialStart, initialEnd) = remember(existing) {
        val parts = existing?.time?.split(" - ") ?: emptyList()
        val start = parts.getOrNull(0)?.trim().orEmpty()
        val end = parts.getOrNull(1)?.trim().orEmpty()
        start to end
    }

    var titleEn by rememberSaveable(eventId) { mutableStateOf(existing?.titleEn.orEmpty()) }
    var titleAr by rememberSaveable(eventId) { mutableStateOf(existing?.titleAr.orEmpty()) }
    var descriptionEn by rememberSaveable(eventId) { mutableStateOf(existing?.descriptionEn.orEmpty()) }
    var descriptionAr by rememberSaveable(eventId) { mutableStateOf(existing?.descriptionAr.orEmpty()) }
    var location by rememberSaveable(eventId) { mutableStateOf(existing?.locationEn.orEmpty()) }
    var date by rememberSaveable(eventId) { mutableStateOf(existing?.date.orEmpty()) }
    var startTime by rememberSaveable(eventId) { mutableStateOf(initialStart) }
    var endTime by rememberSaveable(eventId) { mutableStateOf(initialEnd) }
    var capacity by rememberSaveable(eventId) {
        mutableStateOf(existing?.capacity?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val datePattern = remember { Regex("""^(\d{4})-(\d{2})-(\d{2})$""") }
    val timePattern = remember { Regex("""^(\d{2}):(\d{2})$""") }

    fun isValidDate(raw: String): Boolean {
        val m = datePattern.matchEntire(raw.trim()) ?: return false
        val month = m.groupValues[2].toIntOrNull() ?: return false
        val day = m.groupValues[3].toIntOrNull() ?: return false
        return month in 1..12 && day in 1..31
    }

    fun parseMinutes(raw: String): Int? {
        val m = timePattern.matchEntire(raw.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    val startMins = parseMinutes(startTime)
    val endMins = if (endTime.isBlank()) null else parseMinutes(endTime)
    val capInt = if (capacity.isBlank()) null else capacity.trim().toIntOrNull()
    val capacityValid = capacity.isBlank() || (capInt != null && capInt in 1..10000)

    val titleError = if (attemptedSubmit && titleEn.trim().length < 2 && titleAr.trim().length < 2) {
        "Enter the event title (at least 2 characters)."
    } else null
    val dateError = if (attemptedSubmit && !isValidDate(date)) {
        "Enter a valid date (YYYY-MM-DD)."
    } else null
    val startTimeError = if (attemptedSubmit && startMins == null) {
        "Enter a valid start time (HH:MM, 00:00–23:59)."
    } else null
    val endTimeError = if (attemptedSubmit && endTime.isNotBlank()) {
        when {
            endMins == null -> "Enter a valid end time (HH:MM, 00:00–23:59)."
            startMins != null && endMins <= startMins -> "End time must be after start time."
            else -> null
        }
    } else null
    val capacityError = if (attemptedSubmit && !capacityValid) {
        "Enter a valid capacity between 1 and 10,000."
    } else null

    fun submit() {
        attemptedSubmit = true
        val valid = (titleEn.trim().length >= 2 || titleAr.trim().length >= 2) &&
            isValidDate(date) &&
            startMins != null &&
            (endTime.isBlank() || (endMins != null && endMins > startMins)) &&
            capacityValid
        if (!valid) return
        val cleanDate = date.trim()
        val startsAt = "${cleanDate}T${startTime.trim()}:00"
        val endsAt = endTime.trim().takeIf { it.isNotBlank() }?.let { "${cleanDate}T${it}:00" }
        val capacityValue = capacity.trim().toIntOrNull()
        val onDone: (Boolean) -> Unit = { ok -> if (ok) appState.navigateBack() }
        if (isEditMode && eventId != null) {
            eventsViewModel.updateEvent(
                eventId = eventId,
                title = titleEn.ifBlank { titleAr },
                description = descriptionEn.ifBlank { descriptionAr }.takeIf { it.isNotBlank() },
                location = location.takeIf { it.isNotBlank() },
                startsAt = startsAt,
                endsAt = endsAt,
                capacity = capacityValue,
                onComplete = onDone,
            )
        } else {
            eventsViewModel.createEvent(
                title = titleEn.ifBlank { titleAr },
                description = descriptionEn.ifBlank { descriptionAr }.takeIf { it.isNotBlank() },
                location = location.takeIf { it.isNotBlank() },
                startsAt = startsAt,
                endsAt = endsAt,
                capacity = capacityValue,
                onComplete = onDone,
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = if (isEditMode) {
                    "Edit event"
                } else {
                    "New event"
                },
                subtitle = "Instructor & admin authoring",
                onBack = { appState.navigateBack() },
                backContentDescription = "Navigate back",
            )
        }
    ) { innerPadding ->
        if (!canManage) {
            EmptyStateView(
                title = "Authoring restricted",
                description = "Only instructors and administrators can manage campus events.",
                actionLabel = "Go back",
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        if (isEditMode && existing == null) {
            EmptyStateView(
                title = "Event unavailable",
                description = "This event may have been removed or archived.",
                actionLabel = "Back to events",
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SguSpacing.screenHorizontal, vertical = SguSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            Text(
                text = "Publish a campus event with its schedule and capacity.",
                style = MaterialTheme.typography.bodyMedium,
                color = surfaceColors.textSecondary
            )

            SguSectionContainer(title = "Details") {
                SguTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = "Title (English)",
                    placeholder = "Event title",
                    errorText = titleError,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = titleAr,
                    onValueChange = { titleAr = it },
                    label = "Title (Arabic)",
                    placeholder = "Event title",
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = descriptionEn,
                    onValueChange = { descriptionEn = it },
                    label = "Description (English)",
                    placeholder = "Describe the event...",
                    singleLine = false,
                    maxLines = 4,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = descriptionAr,
                    onValueChange = { descriptionAr = it },
                    label = "Description (Arabic)",
                    placeholder = "Write event description...",
                    singleLine = false,
                    maxLines = 4,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = "Location",
                    placeholder = "Hall, building, or online link",
                )
            }

            SguSectionContainer(title = "Schedule") {
                SguTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = "Date (YYYY-MM-DD)",
                    placeholder = "2026-03-15",
                    errorText = dateError,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                ) {
                    SguTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = "Start (HH:MM)",
                        placeholder = "09:00",
                        errorText = startTimeError,
                        modifier = Modifier.weight(1f),
                    )
                    SguTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = "End (HH:MM)",
                        placeholder = "11:00",
                        errorText = endTimeError,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = capacity,
                    onValueChange = { capacity = it.filter { ch -> ch.isDigit() } },
                    label = "Capacity (optional)",
                    placeholder = "Seats available",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = capacityError,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguOutlinedButton(
                    text = "Cancel",
                    onClick = { appState.navigateBack() },
                    enabled = !eventsUiState.isMutating,
                    modifier = Modifier.weight(1f),
                )
                SguPrimaryButton(
                    text = if (isEditMode) {
                        "Save changes"
                    } else {
                        "Create event"
                    },
                    onClick = ::submit,
                    enabled = !eventsUiState.isMutating,
                    loading = eventsUiState.isMutating,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Event,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(SguSpacing.lg))
        }
    }
}
