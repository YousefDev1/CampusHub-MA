package com.sgu.app.features.schedule

import android.net.Uri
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgu.app.core.model.ExamItem
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.components.inputs.SguSegmentedControl
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi

enum class ScheduleTab {
    TIMETABLE,
    EXAMS
}

/**
 * Unified SGU Schedules Screen combining Weekly Timetable and Final/Midterm Exams
 * using a clean top switcher and matching color-coded horizontal day capsules.
 */
@Composable
fun TimetableScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    initialTab: ScheduleTab = ScheduleTab.TIMETABLE
) {
    val isArabic = uiState.isArabic
    val isDark = uiState.isDarkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val context = LocalContext.current

    var activeTabIndex by rememberSaveable(initialTab) {
        mutableIntStateOf(if (initialTab == ScheduleTab.EXAMS) 1 else 0)
    }
    val isExamsTab = activeTabIndex == 1

    val groupedDays = remember(uiState.data.timetable) {
        groupTimetableByDay(uiState.data.timetable)
    }
    val groupedExamDays = remember(uiState.data.exams) {
        groupExamsByDate(uiState.data.exams)
    }
    val unreadExamAlerts = uiState.data.examNotifications.count { !it.isRead }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }
    var selectedExam by remember { mutableStateOf<ExamItem?>(null) }
    var lastExportedUri by remember { mutableStateOf<Uri?>(null) }
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }
    var exportIsError by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }

    fun triggerExport(shareImmediately: Boolean = false) {
        if (isExporting) return
        val studentName = if (isArabic) uiState.currentUser.nameAr else uiState.currentUser.nameEn
        if (isExamsTab && groupedExamDays.isEmpty()) return
        if (!isExamsTab && groupedDays.isEmpty()) return
        val termLabel = uiState.data.currentTermLabel
        isExporting = true
        scope.launch {
            val result = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                if (isExamsTab) {
                    TimetableImageExporter.exportExamsToGallery(
                        context = context,
                        groupedDays = groupedExamDays,
                        studentName = studentName,
                        termLabel = termLabel,
                        isArabic = isArabic,
                        isDark = isDark
                    )
                } else {
                    TimetableImageExporter.exportToGallery(
                        context = context,
                        groupedDays = groupedDays,
                        studentName = studentName,
                        termLabel = termLabel,
                        isArabic = isArabic,
                        isDark = isDark
                    )
                }
            }
            isExporting = false
            result.onSuccess { uri ->
                lastExportedUri = uri
                exportIsError = false
                exportStatusMessage = if (isArabic) {
                    "تم حفظ الجدول كصورة في المعرض (Pictures/SGU)"
                } else {
                    "Schedule saved to Gallery (Pictures/SGU)"
                }
                if (shareImmediately) {
                    runCatching { TimetableImageExporter.shareExportedImage(context, uri, isArabic) }
                }
            }.onFailure { err ->
                exportIsError = true
                exportStatusMessage = if (isArabic) {
                    "تعذر حفظ الصورة: ${err.localizedMessage ?: "خطأ غير متوقع"}"
                } else {
                    "Could not export image: ${err.localizedMessage ?: "Unexpected error"}"
                }
            }
        }
    }

    val activeHasItems = if (isExamsTab) groupedExamDays.isNotEmpty() else groupedDays.isNotEmpty()
    val hasAnyScheduleData = groupedDays.isNotEmpty() || groupedExamDays.isNotEmpty()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Schedules", "الجداول"),
                subtitle = uiState.data.currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Timetable & exams", "الجدول الدراسي والامتحانات"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    if (activeHasItems) {
                        IconButton(onClick = { triggerExport(shareImmediately = false) }) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = bi("Save schedule as image", "حفظ الجدول كصورة"),
                                tint = SguSurfaceTheme.colors.iconAccent
                            )
                        }
                    }
                    if (!isExamsTab) {
                        IconButton(onClick = { appState.navigateTo(SguRoute.RoomDirectory) }) {
                            Icon(
                                imageVector = Icons.Default.Apartment,
                                contentDescription = bi("Room directory", "دليل القاعات"),
                                tint = SguSurfaceTheme.colors.iconAccent
                            )
                        }
                    } else {
                        SguIconButton(
                            onClick = { appState.navigateTo(SguRoute.ExamNotifications) },
                            icon = Icons.Rounded.Notifications,
                            contentDescription = bi("Exam alerts", "تنبيهات الامتحانات"),
                            badgeCount = unreadExamAlerts,
                            shape = CircleShape
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && !hasAnyScheduleData,
            isOffline = uiState.isOffline && !hasAnyScheduleData,
            errorMessage = if (!hasAnyScheduleData) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No schedule available", "لا توجد جداول متاحة"),
            emptyDescription = bi(
                "Your class timetable and exam schedule will appear here.",
                "سيظهر جدولك الدراسي وجدول الامتحانات هنا."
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
                // Clear, simple borderless schedule type selector
                item(key = "schedule_tab_switcher") {
                    SguSegmentedControl(
                        options = listOf(
                            bi("Timetable", "الجدول الدراسي"),
                            bi("Exams", "جدول الامتحانات")
                        ),
                        selectedIndex = activeTabIndex,
                        onOptionSelected = { next ->
                            if (next != activeTabIndex) {
                                activeTabIndex = next
                                exportStatusMessage = null
                                lastExportedUri = null
                            }
                        },
                        leadingIcons = listOf(
                            Icons.Default.CalendarMonth,
                            Icons.Default.Quiz
                        ),
                        badgeCounts = listOf(0, unreadExamAlerts)
                    )
                }

                if (activeHasItems) {
                    // Compact summary + Export Image action bar
                    item(key = "schedule_export_bar") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val summaryText = if (isExamsTab) {
                                val totalExams = uiState.data.exams.size
                                bi(
                                    "${groupedExamDays.size} days · $totalExams exams",
                                    "${groupedExamDays.size} أيام · $totalExams امتحانات"
                                )
                            } else {
                                val totalClasses = uiState.data.timetable.size
                                bi(
                                    "${groupedDays.size} days · $totalClasses classes",
                                    "${groupedDays.size} أيام · $totalClasses محاضرات"
                                )
                            }
                            Text(
                                text = summaryText,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { triggerExport(shareImmediately = false) },
                                    shape = RectangleShape,
                                    color = if (isDark) Color(0xFF1E293B) else Color(0xFFE8EEF8)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = bi("Save PNG", "حفظ كصورة"),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E3A8A)
                                        )
                                    }
                                }
                                if (lastExportedUri != null) {
                                    Surface(
                                        onClick = {
                                            lastExportedUri?.let { uri ->
                                                runCatching {
                                                    TimetableImageExporter.shareExportedImage(context, uri, isArabic)
                                                }
                                            }
                                        },
                                        shape = RectangleShape,
                                        color = if (isDark) Color(0xFF1E293B) else Color(0xFFE8EEF8)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = bi("Share image", "مشاركة الصورة"),
                                            tint = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                            modifier = Modifier
                                                .padding(7.dp)
                                                .size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline export feedback banner
                exportStatusMessage?.let { msg ->
                    item(key = "export_feedback") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RectangleShape,
                            color = if (exportIsError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else if (isDark) {
                                Color(0xFF0F2D24)
                            } else {
                                Color(0xFFECFDF5)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (exportIsError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else if (isDark) {
                                        Color(0xFFA7F3D0)
                                    } else {
                                        Color(0xFF065F46)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (!exportIsError && lastExportedUri != null) {
                                    Text(
                                        text = bi("Share", "مشاركة"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                        modifier = Modifier
                                            .clip(RectangleShape)
                                            .clickable {
                                                lastExportedUri?.let { uri ->
                                                    runCatching {
                                                        TimetableImageExporter.shareExportedImage(context, uri, isArabic)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (!isExamsTab) {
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
                } else {
                    if (groupedExamDays.isEmpty() && uiState.isInitialOrRouteLoading) {
                        item(key = "exams_loading") {
                            SkeletonCardList(count = 3)
                        }
                    } else if (groupedExamDays.isEmpty()) {
                        item(key = "exams_empty") {
                            EmptyStateView(
                                title = bi("No exams scheduled", "لا توجد امتحانات مجدولة"),
                                description = bi(
                                    "Exam dates, halls, and seat numbers will appear here once finalized.",
                                    "ستظهر مواعيد الامتحانات والقاعات وأرقام المقاعد هنا بعد اعتمادها."
                                ),
                                icon = Icons.Default.Quiz
                            )
                        }
                    } else {
                        items(items = groupedExamDays, key = { "ex_${it.dateKey}_${it.dayOrder}" }) { examDay ->
                            ExamDayCapsule(
                                day = examDay,
                                isArabic = isArabic,
                                isDark = isDark,
                                onSelectExam = { selectedExam = it }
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

    // Lecture Details Bottom Sheet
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
                SguOutlinedButton(
                    text = bi("Room info", "تفاصيل القاعة"),
                    onClick = {
                        selectedLecture = null
                        val room = uiState.data.roomsAndBuildings.firstOrNull {
                            it.roomCode.equals(entry.room, ignoreCase = true)
                        }
                        if (room != null) {
                            appState.navigateTo(SguRoute.RoomDetail(room.id))
                        } else {
                            appState.navigateTo(SguRoute.RoomDirectory)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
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

    // Exam Details Bottom Sheet
    selectedExam?.let { exam ->
        SguBottomSheet(
            onDismissRequest = { selectedExam = null },
            title = bi("Exam details", "تفاصيل الامتحان")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (exam.courseCode.isNotBlank()) {
                    SguTagChip(text = exam.courseCode)
                }
                val typeLabel = (if (isArabic) exam.examTypeAr else exam.examTypeEn).trim()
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
                text = (if (isArabic) exam.courseNameAr else exam.courseNameEn).ifBlank { exam.courseCode },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = SguSurfaceTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            val timeRange = formatExamTimeRange(exam.time, exam.durationMinutes)
            val dateTimeLabel = listOf(exam.date.trim(), timeRange).filter { it.isNotBlank() }.joinToString(" · ")
            if (dateTimeLabel.isNotBlank()) {
                TimetableMetaRow(icon = Icons.Default.Schedule, label = dateTimeLabel)
            }
            val hallBldg = listOf(
                exam.hall.trim(),
                (if (isArabic) exam.buildingAr else exam.buildingEn).trim()
            ).filter { it.isNotBlank() }.distinct().joinToString(" · ")
            if (hallBldg.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                TimetableMetaRow(icon = Icons.Default.LocationOn, label = hallBldg)
            }
            if (exam.seatNumber.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                TimetableMetaRow(
                    icon = Icons.Default.EventSeat,
                    label = bi("Seat ${exam.seatNumber}", "رقم المقعد: ${exam.seatNumber}")
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguOutlinedButton(
                    text = bi("Admit card", "بطاقة الدخول"),
                    onClick = {
                        selectedExam = null
                        appState.navigateTo(SguRoute.ExamDetail(exam.id))
                    },
                    modifier = Modifier.weight(1f)
                )
                SguPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        selectedExam = null
                        appState.navigateTo(SguRoute.CourseDetail(exam.courseId))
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
private fun ExamDayCapsule(
    day: GroupedExamDaySchedule,
    isArabic: Boolean,
    isDark: Boolean,
    onSelectExam: (ExamItem) -> Unit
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
            Column(
                modifier = Modifier.width(68.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isArabic) day.dayShortAr else day.dayShortEn,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isArabic) 15.sp else 18.sp
                    ),
                    color = dayLabelColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
                val dateLabel = if (isArabic) day.dateShortAr else day.dateShortEn
                if (dateLabel.isNotBlank()) {
                    Text(
                        text = dateLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = secondaryColor,
                        maxLines = 1,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                day.entries.forEachIndexed { idx, exam ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = dividerColor,
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    val typeStr = (if (isArabic) exam.examTypeAr else exam.examTypeEn).trim()
                    val courseCodeOrName = exam.courseCode.ifBlank {
                        if (isArabic) exam.courseNameAr else exam.courseNameEn
                    }
                    val headerLabel = buildString {
                        append(courseCodeOrName)
                        if (typeStr.isNotBlank()) append(" · $typeStr")
                    }
                    val courseFullName = (if (isArabic) exam.courseNameAr else exam.courseNameEn).trim()
                    val timeRange = formatExamTimeRange(exam.time, exam.durationMinutes)
                    val hallSeatLabel = listOfNotNull(
                        exam.hall.trim().takeIf { it.isNotBlank() },
                        exam.seatNumber.trim().takeIf { it.isNotBlank() }?.let {
                            bi("Seat $it", "مقعد $it")
                        }
                    ).joinToString(" · ")

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RectangleShape)
                            .clickable { onSelectExam(exam) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = primaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (timeRange.isNotBlank()) {
                                Spacer(modifier = Modifier.width(8.dp))
                                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                    Text(
                                        text = timeRange,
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
                        }
                        if (courseFullName.isNotBlank() && !courseFullName.equals(courseCodeOrName, ignoreCase = true)) {
                            Text(
                                text = courseFullName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = primaryColor.copy(alpha = 0.9f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (hallSeatLabel.isNotBlank()) {
                            Text(
                                text = hallSeatLabel,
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
