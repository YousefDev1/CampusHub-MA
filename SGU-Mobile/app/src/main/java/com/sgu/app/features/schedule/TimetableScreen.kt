package com.sgu.app.features.schedule

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.*
import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*

/**
 * Weekly Timetable screen backed by Room offline cache,
 * strictly isolated by Faculty, with full Admin CRUD + room/instructor/time conflict checking.
 */
@Composable
fun TimetableScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val isAdmin = user.role == UserRole.ADMIN
    val academicUiState by academicViewModel.uiState.collectAsStateWithLifecycle()

    val faculties = uiState.data.faculties
    val departmentFacultyById = remember(uiState.data.departments) {
        uiState.data.departments.associate { it.id to it.facultyId }
    }
    val coursesById = remember(uiState.data.courses) {
        uiState.data.courses.associateBy { it.id }
    }

    val userFacultyId = remember(user, faculties, departmentFacultyById) {
        user.facultyId.takeIf { it.isNotBlank() }
            ?: user.departmentId.takeIf { it.isNotBlank() }?.let { departmentFacultyById[it] }
            ?: faculties.firstOrNull {
                it.nameEn.equals(user.facultyEn, ignoreCase = true) ||
                    it.code.equals(user.facultyEn, ignoreCase = true)
            }?.id
    }

    var selectedFacultyId by rememberSaveable(isAdmin, faculties.firstOrNull()?.id) {
        mutableStateOf(
            if (isAdmin) faculties.firstOrNull()?.id.orEmpty()
            else userFacultyId.orEmpty()
        )
    }
    // Keep selection valid if faculties finish hydrating after initial compose
    LaunchedEffect(isAdmin, faculties) {
        if (isAdmin && selectedFacultyId.isBlank() && faculties.isNotEmpty()) {
            selectedFacultyId = faculties.first().id
        }
    }

    val activeFaculty = remember(faculties, selectedFacultyId) {
        faculties.firstOrNull { it.id == selectedFacultyId }
    }

    val facultyScopedEntries = remember(
        uiState.data.timetable,
        isAdmin,
        selectedFacultyId,
        userFacultyId,
        coursesById,
        departmentFacultyById,
    ) {
        val targetFacultyId = if (isAdmin) selectedFacultyId else userFacultyId.orEmpty()
        if (targetFacultyId.isBlank() || targetFacultyId == "ALL") {
            uiState.data.timetable
        } else {
            uiState.data.timetable.filter { entry ->
                val course = coursesById[entry.courseId]
                val entryFacId = entry.facultyId.ifBlank {
                    course?.facultyId?.ifBlank { departmentFacultyById[course.departmentId].orEmpty() }.orEmpty()
                }
                entryFacId.isBlank() || entryFacId == targetFacultyId
            }
        }
    }

    val groupedDays = remember(facultyScopedEntries) {
        groupTimetableByDay(facultyScopedEntries)
    }

    // -1 = All days, otherwise dayOrder (0..6)
    var selectedDayOrder by rememberSaveable(selectedFacultyId) { mutableIntStateOf(-1) }
    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }
    var showSlotEditor by remember { mutableStateOf(false) }
    var editingSlot by remember { mutableStateOf<TimetableEntry?>(null) }
    var pendingDeleteSlot by remember { mutableStateOf<TimetableEntry?>(null) }

    val hasScheduleData = uiState.data.timetable.isNotEmpty()
    val visibleDays = remember(groupedDays, selectedDayOrder) {
        if (selectedDayOrder == -1) groupedDays
        else groupedDays.filter { it.dayOrder == selectedDayOrder }
    }

    val subtitleText = when {
        isAdmin && activeFaculty != null ->
            "${activeFaculty.code} · ${if (isArabic) activeFaculty.nameAr else activeFaculty.nameEn}"
        user.facultyEn.isNotBlank() -> user.facultyEn
        else -> uiState.data.currentTermLabel.ifBlank { bi("Weekly schedule", "الجدول الأسبوعي") }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Timetable", "الجدول الدراسي"),
                subtitle = subtitleText,
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    if (isAdmin && !uiState.isOffline) {
                        IconButton(
                            onClick = { editingSlot = null; showSlotEditor = true },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = bi("Add class slot", "إضافة موعد محاضرة"),
                            )
                        }
                    }
                },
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
            emptyDescription = bi("Your weekly classes will appear here.", "ستظهر محاضراتك الأسبوعية هنا."),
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

                if (isAdmin && faculties.isNotEmpty()) {
                    item(key = "faculty_isolation_tabs") {
                        val facOptions = faculties.map { it.id to it.code.ifBlank { it.nameEn } } +
                            ("ALL" to bi("All Faculties", "كل الكليات"))
                        val selectedIdx = facOptions.indexOfFirst { it.first == selectedFacultyId }.coerceAtLeast(0)
                        SguFilterChipRow(
                            options = facOptions.map { it.second },
                            selectedIndex = selectedIdx,
                            onSelected = { idx ->
                                selectedFacultyId = facOptions.getOrNull(idx)?.first ?: ""
                            },
                        )
                    }
                }

                if (groupedDays.isEmpty() && uiState.isInitialOrRouteLoading) {
                } else if (groupedDays.isEmpty()) {
                    item(key = "timetable_empty") {
                        EmptyStateView(
                            title = bi("No scheduled classes", "لا توجد محاضرات مجدولة"),
                            description = if (isAdmin) {
                                bi("Tap + above to add a class session for this faculty.", "اضغط زر + بالأعلى لإضافة موعد محاضرة لهذه الكلية.")
                            } else {
                                bi("Your weekly classes will appear here once enrolled.", "ستظهر محاضراتك الأسبوعية هنا بعد التسجيل في المقررات.")
                            },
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
            if (isAdmin && !uiState.isOffline) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                ) {
                    SguOutlinedButton(
                        text = bi("Edit slot", "تعديل الموعد"),
                        onClick = {
                            selectedLecture = null
                            editingSlot = entry
                            showSlotEditor = true
                        },
                        modifier = Modifier.weight(1f),
                    )
                    SguOutlinedButton(
                        text = bi("Delete", "حذف"),
                        onClick = {
                            selectedLecture = null
                            pendingDeleteSlot = entry
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showSlotEditor && isAdmin) {
        TimetableSlotEditorSheet(
            editing = editingSlot,
            initialFacultyId = editingSlot?.facultyId?.takeIf { it.isNotBlank() }
                ?: editingSlot?.let { coursesById[it.courseId]?.facultyId }
                ?: selectedFacultyId.takeIf { it != "ALL" && it.isNotBlank() }
                ?: faculties.firstOrNull()?.id.orEmpty(),
            faculties = faculties,
            departments = uiState.data.departments,
            courses = uiState.data.courses,
            rooms = uiState.data.roomsAndBuildings,
            instructors = uiState.data.users.filter { it.role == UserRole.TEACHING_ASSISTANT && it.isActive },
            existingSlots = uiState.data.timetable,
            isArabic = isArabic,
            isMutating = academicUiState.isMutating,
            onDismiss = { if (!academicUiState.isMutating) { showSlotEditor = false; editingSlot = null } },
            onSave = { payload, setServerError ->
                val current = editingSlot
                if (current == null) {
                    academicViewModel.createTimetableSlot(
                        courseId = payload.courseId,
                        roomId = payload.roomId,
                        instructorId = payload.instructorId,
                        dayOfWeek = payload.dayOfWeek,
                        startsAt = payload.startsAt,
                        endsAt = payload.endsAt,
                    ) { ok, err ->
                        if (ok) {
                            showSlotEditor = false
                            editingSlot = null
                        } else if (!err.isNullOrBlank()) {
                            setServerError(err)
                        }
                    }
                } else {
                    academicViewModel.updateTimetableSlot(
                        sessionId = current.id,
                        courseId = payload.courseId,
                        roomId = payload.roomId,
                        instructorId = payload.instructorId,
                        dayOfWeek = payload.dayOfWeek,
                        startsAt = payload.startsAt,
                        endsAt = payload.endsAt,
                    ) { ok, err ->
                        if (ok) {
                            showSlotEditor = false
                            editingSlot = null
                        } else if (!err.isNullOrBlank()) {
                            setServerError(err)
                        }
                    }
                }
            },
        )
    }

    pendingDeleteSlot?.let { slot ->
        SguConfirmationDialog(
            title = bi("Delete class slot?", "حذف موعد المحاضرة؟"),
            message = bi(
                "Remove ${slot.courseCode} (${slot.dayOfWeekEn} ${slot.startTime}–${slot.endTime}) from timetable?",
                "هل تريد حذف موعد ${slot.courseCode} (${slot.dayOfWeekAr} ${slot.startTime}–${slot.endTime}) من الجدول؟",
            ),
            confirmLabel = bi("Delete", "حذف"),
            isDestructive = true,
            onConfirm = {
                val id = slot.id
                pendingDeleteSlot = null
                academicViewModel.deleteTimetableSlot(id)
            },
            onDismiss = { pendingDeleteSlot = null },
        )
    }
}

private data class TimetableSlotPayload(
    val courseId: String,
    val roomId: String,
    val instructorId: String?,
    val dayOfWeek: Int,
    val startsAt: String,
    val endsAt: String,
)

@Composable
private fun TimetableSlotEditorSheet(
    editing: TimetableEntry?,
    initialFacultyId: String,
    faculties: List<FacultyItem>,
    departments: List<DepartmentItem>,
    courses: List<Course>,
    rooms: List<RoomBuildingInfo>,
    instructors: List<User>,
    existingSlots: List<TimetableEntry>,
    isArabic: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (TimetableSlotPayload, (String) -> Unit) -> Unit,
) {
    val deptFacMap = remember(departments) { departments.associate { it.id to it.facultyId } }
    var selectedFaculty by remember(editing, faculties) {
        mutableStateOf(faculties.firstOrNull { it.id == initialFacultyId } ?: faculties.firstOrNull())
    }
    val facultyCourses = remember(courses, selectedFaculty, deptFacMap) {
        val fid = selectedFaculty?.id
        if (fid.isNullOrBlank()) courses
        else courses.filter { c ->
            val cf = c.facultyId.ifBlank { deptFacMap[c.departmentId].orEmpty() }
            cf == fid
        }.ifEmpty { courses }
    }
    var selectedCourse by remember(editing, facultyCourses) {
        val matched = editing?.let { ed -> facultyCourses.firstOrNull { it.id == ed.courseId || it.code == ed.courseCode } }
        mutableStateOf(matched ?: facultyCourses.firstOrNull())
    }
    var selectedRoom by remember(editing, rooms) {
        val matched = editing?.let { ed ->
            rooms.firstOrNull { it.id == ed.roomId || it.roomCode.equals(ed.room, ignoreCase = true) || ed.room.contains(it.roomCode) }
        }
        mutableStateOf(matched ?: rooms.firstOrNull())
    }
    var selectedInstructor by remember(editing, instructors) {
        val matched = editing?.let { ed ->
            instructors.firstOrNull {
                it.id == ed.instructorId ||
                    it.employeeNumericId == ed.instructorId ||
                    it.nameEn.equals(ed.instructorEn, ignoreCase = true)
            }
        }
        mutableStateOf(matched)
    }

    val days = listOf(
        0 to bi("Saturday", "السبت"),
        1 to bi("Sunday", "الأحد"),
        2 to bi("Monday", "الاثنين"),
        3 to bi("Tuesday", "الثلاثاء"),
        4 to bi("Wednesday", "الأربعاء"),
        5 to bi("Thursday", "الخميس"),
    )
    var selectedDay by remember(editing) {
        mutableIntStateOf(editing?.dayIndex?.takeIf { it in 0..5 } ?: 0)
    }

    val timeSlots = listOf(
        "08:30", "09:00", "09:30", "10:00", "10:30", "11:00",
        "11:30", "12:00", "12:30", "13:00", "13:30", "14:00",
        "14:30", "15:00", "15:30", "16:00", "16:30", "17:00", "18:00",
    )
    var startsAt by remember(editing) {
        mutableStateOf(editing?.startTime?.take(5)?.takeIf { it in timeSlots } ?: "09:00")
    }
    var endsAt by remember(editing) {
        mutableStateOf(editing?.endTime?.take(5)?.takeIf { it in timeSlots } ?: "10:30")
    }
    var serverError by remember { mutableStateOf<String?>(null) }

    val localConflict = remember(
        existingSlots,
        editing?.id,
        selectedCourse?.id,
        selectedRoom?.id,
        selectedInstructor?.id,
        selectedDay,
        startsAt,
        endsAt,
        isArabic,
    ) {
        if (endsAt <= startsAt) {
            return@remember bi("End time must be after start time.", "وقت الانتهاء يجب أن يكون بعد وقت البداية.", isArabic)
        }
        existingSlots.firstNotNullOfOrNull { other ->
            if (editing != null && other.id == editing.id) return@firstNotNullOfOrNull null
            if (other.dayIndex != selectedDay) return@firstNotNullOfOrNull null
            val oStart = other.startTime.take(5)
            val oEnd = other.endTime.take(5)
            if (!(oStart < endsAt && oEnd > startsAt)) return@firstNotNullOfOrNull null

            val roomConflict = selectedRoom != null && (
                other.roomId == selectedRoom!!.id ||
                    other.room.equals(selectedRoom!!.roomCode, ignoreCase = true) ||
                    other.room.contains(selectedRoom!!.roomCode)
                )
            val instConflict = selectedInstructor != null && (
                other.instructorId == selectedInstructor!!.id ||
                    (selectedInstructor!!.employeeNumericId.isNotBlank() && other.instructorId == selectedInstructor!!.employeeNumericId) ||
                    other.instructorEn.equals(selectedInstructor!!.nameEn, ignoreCase = true)
                )
            val courseConflict = selectedCourse != null && (
                other.courseId == selectedCourse!!.id ||
                    other.courseCode.equals(selectedCourse!!.code, ignoreCase = true)
                )

            when {
                roomConflict -> bi(
                    "Room conflict: ${selectedRoom!!.roomCode} is booked by ${other.courseCode} ($oStart–$oEnd).",
                    "تعارض قاعة: ${selectedRoom!!.roomCode} محجوزة لمقرر ${other.courseCode} ($oStart–$oEnd).",
                    isArabic,
                )
                instConflict -> bi(
                    "Instructor conflict: ${selectedInstructor!!.displayName(false)} teaches ${other.courseCode} ($oStart–$oEnd).",
                    "تعارض محاضر: ${selectedInstructor!!.displayName(true)} لديه ${other.courseCode} ($oStart–$oEnd).",
                    isArabic,
                )
                courseConflict -> bi(
                    "Course conflict: ${selectedCourse!!.code} already has a slot at $oStart–$oEnd.",
                    "تعارض مقرر: ${selectedCourse!!.code} مجدول بالفعل في $oStart–$oEnd.",
                    isArabic,
                )
                else -> null
            }
        }
    }

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = if (editing == null) bi("Add Class Slot", "إضافة موعد محاضرة") else bi("Edit Class Slot", "تعديل موعد المحاضرة"),
    ) {
        if (faculties.isNotEmpty()) {
            SguDropdownField(
                label = bi("Faculty", "الكلية"),
                options = faculties,
                selectedOption = selectedFaculty,
                onOptionSelected = { fac ->
                    selectedFaculty = fac
                    val nextList = courses.filter { c ->
                        c.facultyId.ifBlank { deptFacMap[c.departmentId].orEmpty() } == fac.id
                    }
                    if (selectedCourse !in nextList) {
                        selectedCourse = nextList.firstOrNull()
                    }
                    serverError = null
                },
                optionLabel = { "${it.code} · ${if (isArabic) it.nameAr else it.nameEn}" },
                enabled = !isMutating,
            )
            Spacer(Modifier.height(SguSpacing.sm))
        }

        SguDropdownField(
            label = bi("Course", "المقرر"),
            options = facultyCourses,
            selectedOption = selectedCourse,
            onOptionSelected = { selectedCourse = it; serverError = null },
            optionLabel = { "${it.code} · ${if (isArabic) it.nameAr else it.nameEn}" },
            enabled = !isMutating,
            placeholder = bi("Select a course", "اختر المقرر"),
        )
        Spacer(Modifier.height(SguSpacing.sm))

        SguDropdownField(
            label = bi("Room", "القاعة / المعمل"),
            options = rooms,
            selectedOption = selectedRoom,
            onOptionSelected = { selectedRoom = it; serverError = null },
            optionLabel = { "${it.roomCode} · ${it.buildingEn} (${it.capacity})" },
            enabled = !isMutating,
            placeholder = bi("Select a room", "اختر القاعة"),
        )
        Spacer(Modifier.height(SguSpacing.sm))

        if (instructors.isNotEmpty()) {
            SguDropdownField(
                label = bi("Instructor", "المحاضر"),
                options = instructors,
                selectedOption = selectedInstructor,
                onOptionSelected = { selectedInstructor = it; serverError = null },
                optionLabel = { it.displayName(isArabic) },
                enabled = !isMutating,
                placeholder = bi("Select an instructor (optional)", "اختر المحاضر (اختياري)"),
            )
            Spacer(Modifier.height(SguSpacing.sm))
        }

        SguDropdownField(
            label = bi("Day", "اليوم"),
            options = days,
            selectedOption = days.firstOrNull { it.first == selectedDay } ?: days.first(),
            onOptionSelected = { selectedDay = it.first; serverError = null },
            optionLabel = { it.second },
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
        ) {
            SguDropdownField(
                label = bi("Start time", "وقت البداية"),
                options = timeSlots,
                selectedOption = startsAt,
                onOptionSelected = { startsAt = it; serverError = null },
                optionLabel = { it },
                enabled = !isMutating,
                modifier = Modifier.weight(1f),
            )
            SguDropdownField(
                label = bi("End time", "وقت النهاية"),
                options = timeSlots,
                selectedOption = endsAt,
                onOptionSelected = { endsAt = it; serverError = null },
                optionLabel = { it },
                enabled = !isMutating,
                modifier = Modifier.weight(1f),
            )
        }

        val errorMsg = localConflict ?: serverError
        if (!errorMsg.isNullOrBlank()) {
            Spacer(Modifier.height(SguSpacing.sm))
            Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(Modifier.height(SguSpacing.md))
        SguPrimaryButton(
            text = if (editing == null) bi("Schedule Class", "إضافة للجدول") else bi("Save Changes", "حفظ التعديلات"),
            onClick = {
                val course = selectedCourse ?: return@SguPrimaryButton
                val room = selectedRoom ?: return@SguPrimaryButton
                onSave(
                    TimetableSlotPayload(
                        courseId = course.id,
                        roomId = room.id,
                        instructorId = selectedInstructor?.id,
                        dayOfWeek = selectedDay,
                        startsAt = startsAt,
                        endsAt = endsAt,
                    )
                ) { err -> serverError = err }
            },
            enabled = !isMutating && selectedCourse != null && selectedRoom != null && localConflict == null,
            loading = isMutating,
            modifier = Modifier.fillMaxWidth(),
        )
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
