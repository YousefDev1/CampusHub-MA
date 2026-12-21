package com.sgu.app.features.events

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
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
        bi("Enter the event title (at least 2 characters).", "أدخل عنوان الفعالية (حرفين على الأقل).")
    } else null
    val dateError = if (attemptedSubmit && !isValidDate(date)) {
        bi("Enter a valid date (YYYY-MM-DD).", "أدخل تاريخاً صحيحاً بصيغة YYYY-MM-DD.")
    } else null
    val startTimeError = if (attemptedSubmit && startMins == null) {
        bi("Enter a valid start time (HH:MM, 00:00–23:59).", "أدخل وقت بداية صحيحاً بصيغة HH:MM.")
    } else null
    val endTimeError = if (attemptedSubmit && endTime.isNotBlank()) {
        when {
            endMins == null -> bi("Enter a valid end time (HH:MM, 00:00–23:59).", "أدخل وقت نهاية صحيحاً بصيغة HH:MM.")
            startMins != null && endMins <= startMins -> bi("End time must be after start time.", "يجب أن يكون وقت النهاية بعد وقت البداية.")
            else -> null
        }
    } else null
    val capacityError = if (attemptedSubmit && !capacityValid) {
        bi("Enter a valid capacity between 1 and 10,000.", "أدخل سعة صحيحة بين 1 و 10000.")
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
                    bi("Edit event", "تعديل الفعالية")
                } else {
                    bi("New event", "فعالية جديدة")
                },
                subtitle = bi("Instructor & admin authoring", "إنشاء الفعاليات للمدرّسين والإدارة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة"),
            )
        }
    ) { innerPadding ->
        if (!canManage) {
            EmptyStateView(
                title = bi("Authoring restricted", "النشر مقيد"),
                description = bi(
                    "Only instructors and administrators can manage campus events.",
                    "فقط المدرّسون والإدارة يمكنهم إدارة فعاليات الجامعة."
                ),
                actionLabel = bi("Go back", "العودة"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            return@Scaffold
        }

        if (isEditMode && existing == null) {
            EmptyStateView(
                title = bi("Event unavailable", "الفعالية غير متاحة"),
                description = bi(
                    "This event may have been removed or archived.",
                    "ربما تم حذف هذه الفعالية أو أرشفتها."
                ),
                actionLabel = bi("Back to events", "العودة إلى الفعاليات"),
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
                text = bi(
                    "Publish a campus event with its schedule and capacity.",
                    "انشر فعالية جامعية مع موعدها وسعتها الاستيعابية."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = surfaceColors.textSecondary
            )

            SguSectionContainer(title = bi("Details", "البيانات")) {
                SguTextField(
                    value = titleEn,
                    onValueChange = { titleEn = it },
                    label = bi("Title (English)", "العنوان (بالإنجليزية)"),
                    placeholder = bi("Event title", "عنوان الفعالية"),
                    errorText = titleError,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = titleAr,
                    onValueChange = { titleAr = it },
                    label = bi("Title (Arabic)", "العنوان (بالعربية)"),
                    placeholder = bi("عنوان الفعالية", "عنوان الفعالية"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = descriptionEn,
                    onValueChange = { descriptionEn = it },
                    label = bi("Description (English)", "الوصف (بالإنجليزية)"),
                    placeholder = bi("Describe the event...", "اكتب وصف الفعالية..."),
                    singleLine = false,
                    maxLines = 4,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = descriptionAr,
                    onValueChange = { descriptionAr = it },
                    label = bi("Description (Arabic)", "الوصف (بالعربية)"),
                    placeholder = bi("اكتب وصف الفعالية...", "اكتب وصف الفعالية..."),
                    singleLine = false,
                    maxLines = 4,
                )
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = bi("Location", "الموقع"),
                    placeholder = bi("Hall, building, or online link", "القاعة أو المبنى أو رابط إلكتروني"),
                )
            }

            SguSectionContainer(title = bi("Schedule", "الموعد")) {
                SguTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = bi("Date (YYYY-MM-DD)", "التاريخ (YYYY-MM-DD)"),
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
                        label = bi("Start (HH:MM)", "البداية (HH:MM)"),
                        placeholder = "09:00",
                        errorText = startTimeError,
                        modifier = Modifier.weight(1f),
                    )
                    SguTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = bi("End (HH:MM)", "النهاية (HH:MM)"),
                        placeholder = "11:00",
                        errorText = endTimeError,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                SguTextField(
                    value = capacity,
                    onValueChange = { capacity = it.filter { ch -> ch.isDigit() } },
                    label = bi("Capacity (optional)", "السعة (اختياري)"),
                    placeholder = bi("Seats available", "عدد المقاعد"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    errorText = capacityError,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguOutlinedButton(
                    text = bi("Cancel", "إلغاء"),
                    onClick = { appState.navigateBack() },
                    enabled = !eventsUiState.isMutating,
                    modifier = Modifier.weight(1f),
                )
                SguPrimaryButton(
                    text = if (isEditMode) {
                        bi("Save changes", "حفظ التعديلات")
                    } else {
                        bi("Create event", "إنشاء الفعالية")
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
