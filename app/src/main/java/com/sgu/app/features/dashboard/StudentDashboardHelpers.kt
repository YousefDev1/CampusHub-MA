package com.sgu.app.features.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.designsystem.components.cards.SguSectionHeader
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.feedback.SguLoopingLoader
import com.sgu.app.core.designsystem.components.feedback.SkeletonBox
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone

@Composable
internal fun TodayLectureRowCard(
    entry: TimetableEntry,
    isArabic: Boolean,
    showDayLabel: Boolean = false,
    onClick: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val dayLabel = if (showDayLabel) {
        (if (isArabic) entry.dayOfWeekAr else entry.dayOfWeekEn.take(3)).trim()
    } else ""
    val typeLabel = (if (isArabic) entry.typeAr else entry.typeEn).trim()
    val roomLabel = entry.room.trim().ifBlank {
        (if (isArabic) entry.buildingAr else entry.buildingEn).trim()
    }
    val metaLine = listOf(dayLabel, entry.courseCode.trim(), typeLabel, roomLabel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        shape = SguSurfaceShapes.card,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .background(surfaceColors.iconAccent)
            )
            Column(
                modifier = Modifier.width(56.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = entry.startTime,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = surfaceColors.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = entry.endTime,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = surfaceColors.textSecondary,
                    maxLines = 1
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = surfaceColors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun DashboardSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    SguSectionHeader(
        title = title,
        actionLabel = actionLabel,
        onAction = onAction
    )
}

@Composable
internal fun LectureDetailMetaRow(
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SguSurfaceTheme.colors.iconAccent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = SguSurfaceTheme.colors.textSecondary
        )
    }
}

@Composable
internal fun DashboardLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(SguSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            SguLoopingLoader(size = 112.dp)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            SkeletonBox(modifier = Modifier.size(48.dp), height = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 18.dp)
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.35f), height = 14.dp)
            }
        }
        SkeletonBox(modifier = Modifier.fillMaxWidth(), height = 148.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
        ) {
            repeat(4) {
                SkeletonBox(modifier = Modifier.weight(1f), height = 72.dp)
            }
        }
        SkeletonCardList(count = 3)
    }
}

internal fun calendarDayToSguIndex(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
    java.util.Calendar.SATURDAY -> 0
    java.util.Calendar.SUNDAY -> 1
    java.util.Calendar.MONDAY -> 2
    java.util.Calendar.TUESDAY -> 3
    java.util.Calendar.WEDNESDAY -> 4
    java.util.Calendar.THURSDAY -> 5
    java.util.Calendar.FRIDAY -> 6
    else -> 0
}

internal fun parseMinutesOfDay(time: String): Int {
    val parts = time.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
}

/**
 * Selects the next upcoming classes from [timetable] relative to [nowDayIndex] (0=Sat..6=Fri)
 * and [nowMinutesOfDay] (0..1439).
 */
internal fun resolveUpcomingClasses(
    timetable: List<TimetableEntry>,
    nowDayIndex: Int,
    nowMinutesOfDay: Int,
    limit: Int = 2
): Pair<List<TimetableEntry>, Boolean> {
    if (timetable.isEmpty()) return emptyList<TimetableEntry>() to false

    val todayRemaining = timetable
        .filter { entry ->
            entry.dayIndex == nowDayIndex && parseMinutesOfDay(entry.endTime) > nowMinutesOfDay
        }
        .sortedBy { parseMinutesOfDay(it.startTime) }

    if (todayRemaining.isNotEmpty()) {
        return todayRemaining.take(limit) to true
    }

    val upcoming = timetable
        .sortedWith(
            compareBy<TimetableEntry> { entry ->
                val diff = (entry.dayIndex - nowDayIndex + 7) % 7
                if (diff == 0) 7 else diff
            }.thenBy { parseMinutesOfDay(it.startTime) }
        )
        .take(limit)

    return upcoming to false
}
