package com.sgu.app.features.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState

/**
 * Clean, minimal Weekly Timetable screen backed by Room offline cache.
 */
@Composable
fun TimetableScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
    val isArabic = uiState.isArabic
    val groupedDays = remember(uiState.data.timetable) {
        groupTimetableByDay(uiState.data.timetable)
    }

    // -1 = All days, otherwise dayOrder (0..6)
    var selectedDayOrder by rememberSaveable { mutableIntStateOf(-1) }
    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }
    val hasScheduleData = groupedDays.isNotEmpty()

    val visibleDays = remember(groupedDays, selectedDayOrder) {
        if (selectedDayOrder == -1) groupedDays
        else groupedDays.filter { it.dayOrder == selectedDayOrder }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Timetable", "الجدول الدراسي"),
                subtitle = uiState.data.currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Weekly schedule", "الجدول الأسبوعي"),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Back", "رجوع"),
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && !hasScheduleData,
            isOffline = uiState.isOffline && !hasScheduleData,
            errorMessage = if (!hasScheduleData) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No schedule available", "لا توجد جداول متاحة"),
            emptyDescription = bi(
                "Your weekly classes will appear here.",
                "ستظهر محاضراتك الأسبوعية هنا."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SguSpacing.screenHorizontal,
                    end = SguSpacing.screenHorizontal,
                    top = SguSpacing.sm,
                    bottom = LocalBottomBarHeight.current + SguSpacing.xl
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                if (uiState.isOffline && hasScheduleData) {
                    item(key = "offline_cached_pill") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = bi(
                                        "Offline mode · Showing saved schedule",
                                        "وضع عدم الاتصال · عرض الجدول المحفوظ على الجهاز"
                                    ),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }

                if (groupedDays.isEmpty() && uiState.isInitialOrRouteLoading) {
                    item(key = "timetable_loading") {
                        SkeletonCardList(count = 3)
                    }
                } else if (groupedDays.isEmpty()) {
                    item(key = "timetable_empty") {
                        EmptyStateView(
                            title = bi("No scheduled classes", "لا توجد محاضرات مجدولة"),
                            description = bi(
                                "Your weekly classes will appear here once enrolled.",
                                "ستظهر محاضراتك الأسبوعية هنا بعد التسجيل في المقررات."
                            ),
                            icon = Icons.Default.CalendarMonth
                        )
                    }
                } else {
                    item(key = "day_filter_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedDayOrder == -1,
                                onClick = { selectedDayOrder = -1 },
                                label = {
                                    Text(
                                        text = bi("All", "الكل"),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                            groupedDays.forEach { day ->
                                FilterChip(
                                    selected = selectedDayOrder == day.dayOrder,
                                    onClick = { selectedDayOrder = day.dayOrder },
                                    label = {
                                        Text(
                                            text = if (isArabic) day.fullLabelAr else day.shortLabelEn,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }
                    }

                    visibleDays.forEach { day ->
                        item(key = "day_header_${day.dayOrder}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isArabic) day.fullLabelAr else day.fullLabelEn,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = bi(
                                        "${day.entries.size} classes",
                                        "${day.entries.size} محاضرات"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        items(
                            items = day.entries,
                            key = { "slot_${day.dayOrder}_${it.id}" }
                        ) { entry ->
                            SimpleTimetableCard(
                                entry = entry,
                                isArabic = isArabic,
                                onClick = { selectedLecture = entry }
                            )
                        }
                    }
                }

                item(key = "nav_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }

    selectedLecture?.let { entry ->
        SguBottomSheet(
            onDismissRequest = { selectedLecture = null },
            title = bi("Class details", "تفاصيل المحاضرة")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (entry.courseCode.isNotBlank()) {
                    SguTagChip(text = entry.courseCode)
                }
                val typeLabel = (if (isArabic) entry.typeAr else entry.typeEn).trim()
                if (typeLabel.isNotBlank()) {
                    SguTagChip(
                        text = typeLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            Text(
                text = (if (isArabic) entry.courseNameAr else entry.courseNameEn).ifBlank { entry.courseCode },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = SguSurfaceTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            TimetableMetaRow(
                icon = Icons.Default.Schedule,
                label = bi(
                    "${entry.dayOfWeekEn} · ${entry.startTime} – ${entry.endTime}",
                    "${entry.dayOfWeekAr} · ${entry.startTime} – ${entry.endTime}"
                )
            )
            val locLabel = formatLocation(entry, isArabic)
            if (locLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                TimetableMetaRow(icon = Icons.Default.LocationOn, label = locLabel)
            }
            val instrName = (if (isArabic) entry.instructorAr else entry.instructorEn).trim()
            if (instrName.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                TimetableMetaRow(icon = Icons.Default.School, label = instrName)
            }
            Spacer(modifier = Modifier.height(SguSpacing.lg))
            SguPrimaryButton(
                text = bi("Open course", "فتح المقرر"),
                onClick = {
                    selectedLecture = null
                    appState.navigateTo(SguRoute.CourseDetail(entry.courseId))
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SimpleTimetableCard(
    entry: TimetableEntry,
    isArabic: Boolean,
    onClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val title = (if (isArabic) entry.courseNameAr else entry.courseNameEn).ifBlank { entry.courseCode }
    val room = formatLocation(entry, isArabic)
    val instructor = (if (isArabic) entry.instructorAr else entry.instructorEn).trim()
    val metaLine = listOf(room, instructor).filter { it.isNotBlank() }.joinToString(" · ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .width(64.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = entry.startTime.ifBlank { "--:--" },
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 1
                )
                if (entry.endTime.isNotBlank()) {
                    Text(
                        text = entry.endTime,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (entry.courseCode.isNotBlank()) {
                    Text(
                        text = entry.courseCode,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun formatLocation(entry: TimetableEntry, isArabic: Boolean): String {
    val room = entry.room.trim()
    val building = (if (isArabic) entry.buildingAr else entry.buildingEn).trim()
    return when {
        room.isBlank() -> building
        building.isBlank() || room.equals(building, true) || room.contains(building, true) -> room
        building.contains(room, true) -> building
        else -> "$room · $building"
    }
}

@Composable
private fun TimetableMetaRow(
    icon: ImageVector,
    label: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = SguSurfaceTheme.colors.textPrimary
        )
    }
}
