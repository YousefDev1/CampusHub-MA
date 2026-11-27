package com.example.sgumobile.ui.screens.timetable

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.ExamItem
import com.example.sgumobile.model.TimetableEntry
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTabBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassBottomSheet
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

private data class CalendarMonthSpec(
    val titleEn: String,
    val titleAr: String,
    val daysInMonth: Int,
    val startWeekdayOffset: Int, // 0 = Sun .. 6 = Sat
    val examDayNumbers: Map<Int, List<String>> // dayOfMonth -> list of exam IDs
)

@Composable
fun TimetableScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    var viewModeIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedDayIndex by rememberSaveable { mutableIntStateOf(0) }
    var calendarMonthIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedCalendarDay by rememberSaveable { mutableIntStateOf(26) }
    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }

    val viewTabs = listOf(
        bi("Weekly", "أسبوعي"),
        bi("Daily", "يومي"),
        bi("Calendar", "التقويم")
    )

    val dayLabelsShort = listOf(
        bi("Sun", "أحد"),
        bi("Mon", "اثنين"),
        bi("Tue", "ثلاثاء"),
        bi("Wed", "أربعاء"),
        bi("Thu", "خميس")
    )
    val dayLabelsFull = listOf(
        bi("Sunday", "الأحد"),
        bi("Monday", "الاثنين"),
        bi("Tuesday", "الثلاثاء"),
        bi("Wednesday", "الأربعاء"),
        bi("Thursday", "الخميس")
    )

    val calendarMonths = remember {
        listOf(
            CalendarMonthSpec(
                titleEn = "November 2026",
                titleAr = "نوفمبر ٢٠٢٦",
                daysInMonth = 30,
                startWeekdayOffset = 0, // Nov 1, 2026 = Sunday
                examDayNumbers = emptyMap()
            ),
            CalendarMonthSpec(
                titleEn = "December 2026",
                titleAr = "ديسمبر ٢٠٢٦",
                daysInMonth = 31,
                startWeekdayOffset = 2, // Dec 1, 2026 = Tuesday
                examDayNumbers = emptyMap()
            ),
            CalendarMonthSpec(
                titleEn = "January 2027",
                titleAr = "يناير ٢٠٢٧",
                daysInMonth = 31,
                startWeekdayOffset = 5, // Jan 1, 2027 = Friday
                examDayNumbers = mapOf(
                    12 to listOf("ex-1"),
                    15 to listOf("ex-2"),
                    19 to listOf("ex-3"),
                    22 to listOf("ex-4")
                )
            )
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Timetable", "الجدول الدراسي"),
                subtitle = bi("Fall 2026 · Sun – Thu", "خريف ٢٠٢٦ · الأحد – الخميس"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    GlassIconButton(
                        onClick = { appState.navigateTo(CampusRoute.RoomDirectory) },
                        icon = Icons.Default.Apartment,
                        contentDescription = bi("Room directory", "دليل القاعات")
                    )
                    GlassIconButton(
                        onClick = { appState.navigateTo(CampusRoute.ExamsSchedule) },
                        icon = Icons.Default.Quiz,
                        contentDescription = bi("Exams schedule", "جدول الامتحانات")
                    )
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No scheduled classes", "لا توجد محاضرات مجدولة"),
            emptyDescription = bi("Enroll in Fall 2026 courses to populate your weekly schedule.", "سجل في مقررات خريف ٢٠٢٦ لعرض جدولك الأسبوعي."),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CampusTabBar(
                    tabs = viewTabs,
                    selectedIndex = viewModeIndex,
                    onTabSelected = { viewModeIndex = it }
                )

                // Quick Schedule Module Links (Frosted Glass Chips)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CampusSpacing.screenHorizontal, vertical = CampusSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                ) {
                    ScheduleQuickLinkChip(
                        icon = Icons.Default.Apartment,
                        label = bi("Rooms", "القاعات"),
                        onClick = { appState.navigateTo(CampusRoute.RoomDirectory) },
                        modifier = Modifier.weight(1f)
                    )
                    ScheduleQuickLinkChip(
                        icon = Icons.Default.Quiz,
                        label = bi("Exams", "الامتحانات"),
                        onClick = { appState.navigateTo(CampusRoute.ExamsSchedule) },
                        modifier = Modifier.weight(1f)
                    )
                    ScheduleQuickLinkChip(
                        icon = Icons.AutoMirrored.Filled.FactCheck,
                        label = bi("Attendance", "الحضور"),
                        onClick = { appState.navigateTo(CampusRoute.AttendanceOverview) },
                        modifier = Modifier.weight(1f)
                    )
                }

                when (viewModeIndex) {
                    0 -> {
                        // Weekly Timetable
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.sm,
                                bottom = CampusSpacing.xxxl
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                        ) {
                            (0..4).forEach { dayIdx ->
                                val daySlots = uiState.data.timetable.filter { it.dayIndex == dayIdx }
                                item(key = "weekly_day_$dayIdx") {
                                    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = dayLabelsFull[dayIdx],
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = bi("${daySlots.size} session(s)", "${daySlots.size} جلسة"),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (daySlots.isEmpty()) {
                                            CampusCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                variant = CampusCardVariant.Tonal
                                            ) {
                                                Text(
                                                    text = bi("No sessions scheduled", "لا توجد محاضرات مجدولة"),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        } else {
                                            daySlots.forEach { slot ->
                                                TimetableSlotCard(
                                                    entry = slot,
                                                    isArabic = isArabic,
                                                    onClick = { selectedLecture = slot }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Daily Timetable with frosted Sun-Thu day selector strip
                        val dailySlots = remember(uiState.data.timetable, selectedDayIndex) {
                            uiState.data.timetable.filter { it.dayIndex == selectedDayIndex }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.sm,
                                bottom = CampusSpacing.xxxl
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                        ) {
                            item(key = "daily_day_chips") {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    intensity = GlassIntensity.Regular,
                                    shape = GlassShapes.control,
                                    contentPadding = PaddingValues(horizontal = CampusSpacing.sm, vertical = CampusSpacing.sm)
                                ) {
                                    CampusFilterChipRow(
                                        options = dayLabelsShort,
                                        selectedIndex = selectedDayIndex,
                                        onSelected = { selectedDayIndex = it }
                                    )
                                }
                            }

                            item(key = "daily_day_header") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = dayLabelsFull[selectedDayIndex],
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    CampusTagChip(
                                        text = bi("${dailySlots.size} scheduled", "${dailySlots.size} محاضرات")
                                    )
                                }
                            }

                            if (dailySlots.isEmpty()) {
                                item(key = "daily_empty") {
                                    EmptyStateView(
                                        title = bi("Free study day", "يوم دراسة حر"),
                                        description = bi(
                                            "No lectures or labs are scheduled on ${dayLabelsFull[selectedDayIndex]}.",
                                            "لا توجد محاضرات أو معامل مجدولة يوم ${dayLabelsFull[selectedDayIndex]}."
                                        ),
                                        icon = Icons.Default.EventAvailable
                                    )
                                }
                            } else {
                                items(dailySlots, key = { it.id }) { slot ->
                                    TimetableSlotCard(
                                        entry = slot,
                                        isArabic = isArabic,
                                        showInstructor = true,
                                        onClick = { selectedLecture = slot }
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        // Calendar View (Month grid with class & exam dots)
                        val month = calendarMonths[calendarMonthIndex]
                        val selectedWeekday = (month.startWeekdayOffset + selectedCalendarDay - 1) % 7
                        val dayClasses = remember(uiState.data.timetable, selectedWeekday) {
                            uiState.data.timetable.filter { it.dayIndex == selectedWeekday }
                        }
                        val dayExams = remember(uiState.data.exams, month, selectedCalendarDay) {
                            val ids = month.examDayNumbers[selectedCalendarDay].orEmpty()
                            uiState.data.exams.filter { it.id in ids }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.sm,
                                bottom = CampusSpacing.xxxl
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                        ) {
                            item(key = "month_calendar_card") {
                                MonthCalendarGridCard(
                                    month = month,
                                    isArabic = isArabic,
                                    timetable = uiState.data.timetable,
                                    selectedDay = selectedCalendarDay,
                                    canPrev = calendarMonthIndex > 0,
                                    canNext = calendarMonthIndex < calendarMonths.lastIndex,
                                    onPrevMonth = {
                                        if (calendarMonthIndex > 0) {
                                            calendarMonthIndex--
                                            selectedCalendarDay = 1
                                        }
                                    },
                                    onNextMonth = {
                                        if (calendarMonthIndex < calendarMonths.lastIndex) {
                                            calendarMonthIndex++
                                            selectedCalendarDay = if (calendarMonthIndex == 2) 12 else 1
                                        }
                                    },
                                    onSelectDay = { selectedCalendarDay = it }
                                )
                            }

                            item(key = "calendar_selected_day_title") {
                                Text(
                                    text = bi(
                                        "Schedule for ${month.titleEn.substringBefore(" ")} $selectedCalendarDay",
                                        "جدول يوم $selectedCalendarDay ${month.titleAr.substringBefore(" ")}"
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            if (dayExams.isNotEmpty()) {
                                items(dayExams, key = { "cal_exam_${it.id}" }) { exam ->
                                    CalendarExamSlotCard(
                                        exam = exam,
                                        isArabic = isArabic,
                                        onClick = { appState.navigateTo(CampusRoute.ExamDetail(exam.id)) }
                                    )
                                }
                            }

                            if (dayClasses.isNotEmpty()) {
                                items(dayClasses, key = { "cal_tt_${it.id}" }) { slot ->
                                    TimetableSlotCard(
                                        entry = slot,
                                        isArabic = isArabic,
                                        onClick = { selectedLecture = slot }
                                    )
                                }
                            }

                            if (dayClasses.isEmpty() && dayExams.isEmpty()) {
                                item(key = "calendar_day_empty") {
                                    EmptyStateView(
                                        title = bi("No sessions on this date", "لا توجد جلسات في هذا التاريخ"),
                                        description = bi(
                                            "Weekend or study break. Tap a highlighted date to inspect classes or exams.",
                                            "إجازة نهاية الأسبوع أو فترة دراسة. اضغط على تاريخ محدد لعرض المحاضرات أو الامتحانات."
                                        ),
                                        icon = Icons.Default.EventAvailable
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Lecture Details Frosted Bottom Sheet
    selectedLecture?.let { entry ->
        val matchedRoom = uiState.data.roomsAndBuildings.firstOrNull {
            it.roomCode.equals(entry.room, ignoreCase = true)
        }
        GlassBottomSheet(
            onDismissRequest = { selectedLecture = null },
            title = bi("Lecture details", "تفاصيل المحاضرة")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CampusTagChip(text = entry.courseCode)
                CampusTagChip(
                    text = if (isArabic) entry.typeAr else entry.typeEn,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Text(
                text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            TimetableMetaRow(
                Icons.Default.Schedule,
                "${if (isArabic) entry.dayOfWeekAr else entry.dayOfWeekEn} · ${entry.startTime} – ${entry.endTime}"
            )
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            TimetableMetaRow(
                Icons.Default.LocationOn,
                "${entry.room} · ${if (isArabic) entry.buildingAr else entry.buildingEn}"
            )
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            TimetableMetaRow(
                Icons.Default.School,
                if (isArabic) entry.instructorAr else entry.instructorEn
            )
            Spacer(modifier = Modifier.height(CampusSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                CampusOutlinedButton(
                    text = bi("Room & building", "القاعة والمبنى"),
                    onClick = {
                        selectedLecture = null
                        if (matchedRoom != null) {
                            appState.navigateTo(CampusRoute.RoomDetail(matchedRoom.id))
                        } else {
                            appState.navigateTo(CampusRoute.RoomDirectory)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        selectedLecture = null
                        appState.navigateTo(CampusRoute.CourseDetail(entry.courseId))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ScheduleQuickLinkChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        intensity = GlassIntensity.Regular,
        shape = GlassShapes.control,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = GlassTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TimetableSlotCard(
    entry: TimetableEntry,
    isArabic: Boolean,
    showInstructor: Boolean = false,
    onClick: () -> Unit
) {
    val accentColor = when (entry.colorTag) {
        "cyan" -> CampusTheme.extendedColors.info
        "royal" -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(60.dp)
                    .background(accentColor, MaterialTheme.shapes.extraSmall)
            )
            Column(
                modifier = Modifier.width(64.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = entry.startTime,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = entry.endTime,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTagChip(text = entry.courseCode)
                    CampusTagChip(
                        text = if (isArabic) entry.typeAr else entry.typeEn,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (showInstructor) {
                        "${entry.room} · ${if (isArabic) entry.buildingAr else entry.buildingEn} · ${if (isArabic) entry.instructorAr else entry.instructorEn}"
                    } else {
                        "${entry.room} · ${if (isArabic) entry.buildingAr else entry.buildingEn}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthCalendarGridCard(
    month: CalendarMonthSpec,
    isArabic: Boolean,
    timetable: List<TimetableEntry>,
    selectedDay: Int,
    canPrev: Boolean,
    canNext: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (Int) -> Unit
) {
    val glass = GlassTheme.colors
    val weekdayHeaders = listOf(
        bi("S", "ح"), bi("M", "ن"), bi("T", "ث"),
        bi("W", "ر"), bi("T", "خ"), bi("F", "ج"), bi("S", "س")
    )
    val classWeekdays = remember(timetable) { timetable.map { it.dayIndex }.toSet() }
    val totalCells = month.startWeekdayOffset + month.daysInMonth
    val rows = (totalCells + 6) / 7

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = GlassIntensity.Hero,
        accentGlow = CyanAccent
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                onClick = onPrevMonth,
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = bi("Previous month", "الشهر السابق"),
                enabled = canPrev
            )
            Text(
                text = if (isArabic) month.titleAr else month.titleEn,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary
            )
            GlassIconButton(
                onClick = onNextMonth,
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = bi("Next month", "الشهر التالي"),
                enabled = canNext
            )
        }

        Spacer(modifier = Modifier.height(CampusSpacing.sm))

        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayHeaders.forEach { header ->
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(CampusSpacing.sm))

        repeat(rows) { weekRow ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp)
            ) {
                repeat(7) { col ->
                    val cellIdx = weekRow * 7 + col
                    val dayNum = cellIdx - month.startWeekdayOffset + 1
                    if (dayNum in 1..month.daysInMonth) {
                        val isSelected = dayNum == selectedDay
                        val hasClass = col in classWeekdays
                        val hasExam = month.examDayNumbers.containsKey(dayNum)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                                .clickable { onSelectDay(dayNum) },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = dayNum.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        glass.textPrimary
                                    }
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    if (hasClass) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                                    CircleShape
                                                )
                                        )
                                    }
                                    if (hasExam) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.error,
                                                    CircleShape
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(CampusSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CalendarLegendItem(
                color = MaterialTheme.colorScheme.secondary,
                label = bi("Scheduled class", "محاضرة مجدولة")
            )
            CalendarLegendItem(
                color = MaterialTheme.colorScheme.error,
                label = bi("Final exam", "امتحان نهائي")
            )
        }
    }
}

@Composable
private fun CalendarLegendItem(
    color: Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .background(color, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = GlassTheme.colors.textSecondary
        )
    }
}

@Composable
private fun CalendarExamSlotCard(
    exam: ExamItem,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Tonal,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                CampusTagChip(
                    text = bi("Exam · ${exam.courseCode}", "امتحان · ${exam.courseCode}"),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = exam.time,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.xs))
        Text(
            text = if (isArabic) exam.courseNameAr else exam.courseNameEn,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = bi("${exam.hall} · Seat ${exam.seatNumber}", "${exam.hall} · مقعد ${exam.seatNumber}"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun TimetableMetaRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = GlassTheme.colors.textSecondary
        )
    }
}
