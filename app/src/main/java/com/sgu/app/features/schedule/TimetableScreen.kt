package com.sgu.app.features.schedule

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState

/**
 * Weekly Timetable Screen using color-coded horizontal day capsules and cached offline rooms.
 */
@Composable
fun TimetableScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
    val isArabic = uiState.isArabic
    val isDark = uiState.isDarkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f

    val groupedDays = remember(uiState.data.timetable) {
        groupTimetableByDay(uiState.data.timetable)
    }

    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }
    val hasScheduleData = groupedDays.isNotEmpty()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Timetable", "الجدول الدراسي"),
                subtitle = uiState.data.currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Weekly class schedule", "الجدول الأسبوعي للمحاضرات"),
                onBack = { appState.navigateBack() },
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
                "Your class timetable will appear here.",
                "سيظهر جدولك الدراسي هنا."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 8.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasScheduleData) {
                    item(key = "schedule_summary_bar") {
                        val totalClasses = uiState.data.timetable.size
                        Text(
                            text = bi(
                                "${groupedDays.size} days · $totalClasses classes",
                                "${groupedDays.size} أيام · $totalClasses محاضرات"
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        )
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
                                "Enroll in courses to populate your weekly timetable.",
                                "سجّل في المقررات لعرض جدولك الأسبوعي."
                            ),
                            icon = Icons.Default.CalendarMonth
                        )
                    }
                } else {
                    items(items = groupedDays, key = { "tt_${it.dayOrder}" }) { day ->
                        DayScheduleCapsule(
                            day = day,
                            isArabic = isArabic,
                            isDark = isDark,
                            onSelectLecture = { selectedLecture = it }
                        )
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
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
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
            val locRoom = entry.room.trim()
            val locBldg = (if (isArabic) entry.buildingAr else entry.buildingEn).trim()
            val locLabel = when {
                locRoom.isBlank() -> locBldg
                locBldg.isBlank() || locRoom.equals(locBldg, true) || locRoom.contains(locBldg, true) -> locRoom
                locBldg.contains(locRoom, true) -> locBldg
                else -> "$locRoom · $locBldg"
            }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        selectedLecture = null
                        appState.navigateTo(SguRoute.CourseDetail(entry.courseId))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DayScheduleCapsule(
    day: GroupedDaySchedule,
    isArabic: Boolean,
    isDark: Boolean,
    onSelectLecture: (TimetableEntry) -> Unit,
) {
    val palette = remember(day.dayOrder, isDark) { dayBandPaletteFor(day.dayOrder, isDark) }
    val bgColor = Color(palette.backgroundArgb)
    val dayLabelColor = Color(palette.dayLabelArgb)
    val primaryColor = Color(palette.primaryTextArgb)
    val secondaryColor = Color(palette.secondaryTextArgb)
    val dividerColor = Color(palette.dividerArgb)

    val capsuleShape = RectangleShape
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = capsuleShape,
        color = bgColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.width(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isArabic) day.shortLabelAr else day.shortLabelEn,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isArabic) 16.sp else 19.sp
                    ),
                    color = dayLabelColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                day.entries.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = dividerColor,
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    val typeStr = (if (isArabic) entry.typeAr else entry.typeEn).trim()
                    val courseLabel = buildString {
                        append(entry.courseCode.ifBlank { if (isArabic) entry.courseNameAr else entry.courseNameEn })
                        if (typeStr.isNotBlank()) append(" · $typeStr")
                    }
                    val roomLabel = entry.room.trim().ifBlank { (if (isArabic) entry.buildingAr else entry.buildingEn).trim() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RectangleShape)
                            .clickable { onSelectLecture(entry) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = courseLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = primaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${entry.startTime} - ${entry.endTime}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = secondaryColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (roomLabel.isNotBlank()) {
                            Text(
                                text = roomLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp
                                ),
                                color = secondaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableMetaRow(
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SguSurfaceTheme.colors.iconAccent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = SguSurfaceTheme.colors.textPrimary
        )
    }
}
