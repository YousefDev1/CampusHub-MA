package com.sgu.app.ui.screens.timetable

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.AttendanceRecord
import com.sgu.app.model.AttendanceStatus
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassBottomSheet
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi
import kotlin.math.roundToInt

private data class SessionAttendanceLog(
    val date: String,
    val titleEn: String,
    val titleAr: String,
    val status: AttendanceStatus
)

@Composable
fun AttendanceOverviewScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    var selectedFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedRecord by remember { mutableStateOf<AttendanceRecord?>(null) }

    val courseCodes = remember(uiState.data.attendanceRecords) {
        listOf("ALL") + uiState.data.attendanceRecords.map { it.courseCode.trim() }.filter { it.isNotBlank() }.distinct()
    }
    val filterLabels = courseCodes.mapIndexed { idx, code ->
        if (idx == 0) bi("All courses", "كل المقررات") else code
    }

    val filteredRecords = remember(uiState.data.attendanceRecords, selectedFilterIndex, courseCodes) {
        if (selectedFilterIndex == 0 || selectedFilterIndex >= courseCodes.size) {
            uiState.data.attendanceRecords
        } else {
            val target = courseCodes[selectedFilterIndex]
            uiState.data.attendanceRecords.filter { it.courseCode == target }
        }
    }

    val totalAttended = remember(uiState.data.attendanceRecords) {
        uiState.data.attendanceRecords.sumOf { it.attendedSessions }
    }
    val totalSessions = remember(uiState.data.attendanceRecords) {
        uiState.data.attendanceRecords.sumOf { it.totalSessions }
    }
    val overallRatio = if (totalSessions > 0) (totalAttended.toFloat() / totalSessions).coerceIn(0f, 1f) else 0f
    val overallPercent = if (totalSessions > 0) (overallRatio * 100f).roundToInt() else 0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Attendance", "سجل الحضور والغياب"),
                subtitle = uiState.data.currentTermLabel.takeIf { it.isNotBlank() }?.let {
                    bi("$it · Minimum policy 75%", "$it · الحد الأدنى المطلوب ٧٥٪")
                } ?: bi("Minimum policy 75%", "الحد الأدنى المطلوب ٧٥٪"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.attendanceRecords.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.attendanceRecords.isEmpty(),
            errorMessage = if (uiState.data.attendanceRecords.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = uiState.data.attendanceRecords.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No attendance recorded yet", "لا توجد سجلات حضور بعد"),
            emptyDescription = bi("Attendance records will appear here after your instructors log each session.", "ستظهر سجلات الحضور هنا بعد رصد الجلسات من المحاضرين."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                // Overall Attendance Summary Card (Frosted Hero Glass + Circular Progress Ring)
                item(key = "attendance_overall_summary") {
                    val extended = CampusTheme.extendedColors
                    val isSafe = overallPercent >= 75
                    val ringColor = if (isSafe) extended.success else MaterialTheme.colorScheme.error
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant

                    GlassContainer(
                        title = bi("Overall attendance", "معدل الحضور الإجمالي"),
                        subtitle = bi("Minimum requirement: 75%", "الحد الأدنى المطلوب: ٧٥٪"),
                        intensity = GlassIntensity.Hero,
                        trailing = {
                            AttendanceStatusPill(
                                status = if (isSafe) AttendanceStatus.PRESENT else AttendanceStatus.ABSENT,
                                customLabel = if (isSafe) bi("Good standing", "منتظم") else bi("Below 75%", "أقل من ٧٥٪")
                            )
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                        ) {
                            Box(
                                modifier = Modifier.size(80.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 8.dp.toPx()
                                    val inset = strokeWidth / 2f
                                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                    val topLeft = Offset(inset, inset)
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = ringColor,
                                        startAngle = -90f,
                                        sweepAngle = 360f * overallRatio,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = "$overallPercent%",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = ringColor
                                )
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = bi(
                                        "$totalAttended / $totalSessions sessions",
                                        "$totalAttended / $totalSessions جلسة"
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = bi(
                                        "Across ${uiState.data.attendanceRecords.size} enrolled courses this semester.",
                                        "عبر ${uiState.data.attendanceRecords.size} مقررات مسجلة هذا الفصل."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                                LinearProgressIndicator(
                                    progress = { overallRatio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(MaterialTheme.shapes.extraLarge),
                                    color = ringColor,
                                    trackColor = trackColor,
                                    strokeCap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }

                // Course Filter Chips
                item(key = "attendance_course_chips") {
                    CampusFilterChipRow(
                        options = filterLabels,
                        selectedIndex = selectedFilterIndex,
                        onSelected = { selectedFilterIndex = it }
                    )
                }

                if (filteredRecords.isEmpty()) {
                    item(key = "attendance_empty_list") {
                        EmptyStateView(
                            title = bi("No sessions for selection", "لا توجد جلسات لهذا الفلتر"),
                            description = bi("Select All courses to view your full attendance history.", "اختر كل المقررات لعرض سجل الحضور الكامل."),
                            icon = Icons.AutoMirrored.Filled.FactCheck,
                            actionLabel = bi("Show all", "عرض الكل"),
                            onAction = { selectedFilterIndex = 0 }
                        )
                    }
                } else {
                    items(filteredRecords, key = { it.id }) { record ->
                        CourseAttendanceCard(
                            record = record,
                            isArabic = isArabic,
                            onClick = { selectedRecord = record }
                        )
                    }
                }
            }
        }
    }

    // Per-session Attendance Details Frosted Bottom Sheet
    selectedRecord?.let { record ->
        val sessionLogs = remember(record) {
            listOf(
                SessionAttendanceLog(
                    date = record.date,
                    titleEn = record.sessionTitleEn,
                    titleAr = record.sessionTitleAr,
                    status = record.status
                )
            )
        }
        val pct = ((record.attendedSessions.toFloat() / record.totalSessions.coerceAtLeast(1)) * 100f).roundToInt()

        GlassBottomSheet(
            onDismissRequest = { selectedRecord = null },
            title = bi("${record.courseCode} · Attendance details", "${record.courseCode} · تفاصيل الحضور")
        ) {
            Text(
                text = if (isArabic) record.courseNameAr else record.courseNameEn,
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.xs))
            Text(
                text = bi(
                    "Attended ${record.attendedSessions} / ${record.totalSessions} sessions ($pct%)",
                    "حضور ${record.attendedSessions} / ${record.totalSessions} جلسة ($pct%)"
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))

            sessionLogs.forEachIndexed { idx, log ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = CampusSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) log.titleAr else log.titleEn,
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Text(
                            text = log.date,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = glass.textSecondary
                        )
                    }
                    AttendanceStatusPill(status = log.status)
                }
                if (idx < sessionLogs.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            Spacer(modifier = Modifier.height(CampusSpacing.lg))
            CampusPrimaryButton(
                text = bi("Open course details", "فتح تفاصيل المقرر"),
                onClick = {
                    selectedRecord = null
                    appState.navigateTo(CampusRoute.CourseDetail(record.courseId))
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun CourseAttendanceCard(
    record: AttendanceRecord,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val ratio = (record.attendedSessions.toFloat() / record.totalSessions.coerceAtLeast(1)).coerceIn(0f, 1f)
    val percent = (ratio * 100f).roundToInt()
    val barColor = if (percent >= 75) CampusTheme.extendedColors.success else MaterialTheme.colorScheme.error

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (record.courseCode.isNotBlank()) {
                CampusTagChip(text = record.courseCode)
            } else {
                Spacer(modifier = Modifier.size(1.dp))
            }
            AttendanceStatusPill(status = record.status)
        }
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                val cName = (if (isArabic) record.courseNameAr else record.courseNameEn).trim()
                if (cName.isNotBlank()) {
                    Text(
                        text = cName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                }
                val sTitle = (if (isArabic) record.sessionTitleAr else record.sessionTitleEn).trim()
                val subtitle = if (sTitle.isNotBlank()) "$sTitle · ${record.date}" else record.date
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = bi(
                    "${record.attendedSessions} / ${record.totalSessions} sessions",
                    "${record.attendedSessions} / ${record.totalSessions} جلسة"
                ),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { ratio },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(MaterialTheme.shapes.extraLarge),
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
    }
}

/**
 * Distinct icon + semantic container/content color + label for Present/Absent/Excused/Late (never color-alone).
 */
@Composable
private fun AttendanceStatusPill(
    status: AttendanceStatus,
    customLabel: String? = null
) {
    val extended = CampusTheme.extendedColors
    val isArabic = CampusTheme.isArabic
    val label = customLabel ?: if (isArabic) status.labelAr else status.labelEn

    val (icon, containerColor, contentColor) = when (status) {
        AttendanceStatus.PRESENT -> Triple(
            Icons.Default.CheckCircle,
            extended.successContainer,
            extended.onSuccessContainer
        )
        AttendanceStatus.ABSENT -> Triple(
            Icons.Default.Cancel,
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        AttendanceStatus.EXCUSED -> Triple(
            Icons.Default.Info,
            extended.infoContainer,
            extended.onInfoContainer
        )
        AttendanceStatus.LATE -> Triple(
            Icons.Default.AccessTime,
            extended.warningContainer,
            extended.onWarningContainer
        )
    }

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}
