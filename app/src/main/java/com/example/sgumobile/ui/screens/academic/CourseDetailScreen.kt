package com.example.sgumobile.ui.screens.academic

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.Assignment
import com.example.sgumobile.model.AssignmentStatus
import com.example.sgumobile.model.AttendanceStatus
import com.example.sgumobile.model.Course
import com.example.sgumobile.model.CourseMaterial
import com.example.sgumobile.model.CourseStudent
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassBottomSheet
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.StatusBadge
import com.example.sgumobile.ui.components.SuccessBanner
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    courseId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    initialTab: Int = 0,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    val course = remember(uiState.data.courses, courseId) {
        uiState.data.courses.firstOrNull { it.id == courseId } ?: uiState.data.courses.firstOrNull()
    }
    var selectedTab by rememberSaveable(courseId, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var selectedMaterial by remember { mutableStateOf<CourseMaterial?>(null) }
    var openedMaterialMessage by remember { mutableStateOf<String?>(null) }
    var rosterQuery by rememberSaveable { mutableStateOf("") }

    val tabs = listOf(
        bi("Overview", "نظرة عامة"),
        bi("Instructor", "المحاضر"),
        bi("Students", "الطلاب"),
        bi("Materials", "المحتوى"),
        bi("Assignments", "الواجبات")
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = course?.code ?: bi("Course", "المقرر"),
                subtitle = course?.let { if (isArabic) it.nameAr else it.nameEn },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    if (course != null) {
                        GlassIconButton(
                            onClick = { appState.navigateTo(CampusRoute.CourseGradesDetail(course.id)) },
                            icon = Icons.Default.Grade,
                            contentDescription = bi("Course grades", "درجات المقرر")
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Course unavailable", "المقرر غير متاح"),
            emptyDescription = bi("Select another course from your academic schedule.", "اختر مقرراً آخر من جدولك الدراسي."),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            if (course == null) {
                EmptyStateView(
                    title = bi("Course not found", "المقرر غير موجود"),
                    description = bi("Return to your courses list to view enrolled classes.", "عد إلى قائمة المقررات لعرض المواد المسجلة."),
                    actionLabel = bi("Back to courses", "العودة للمقررات"),
                    onAction = { appState.navigateBack() }
                )
            } else {
                val materials = remember(uiState.data.courseMaterials, course.id) {
                    val exact = uiState.data.courseMaterials.filter { it.courseId == course.id }
                    if (exact.isNotEmpty()) exact else uiState.data.courseMaterials
                }
                val assignments = remember(uiState.data.assignments, course.id) {
                    uiState.data.assignments.filter { it.courseId == course.id }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    SecondaryScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = CampusSpacing.screenHorizontal,
                        containerColor = glass.fillRegular,
                        contentColor = glass.textPrimary
                    ) {
                        tabs.forEachIndexed { index, label ->
                            Tab(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                text = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = CampusSpacing.screenHorizontal,
                            vertical = CampusSpacing.lg
                        ),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                    ) {
                        if (!openedMaterialMessage.isNullOrBlank()) {
                            item(key = "material_opened_banner") {
                                SuccessBanner(message = openedMaterialMessage!!)
                            }
                        }

                        when (selectedTab) {
                            0 -> {
                                item(key = "overview_hero") {
                                    CourseOverviewTab(
                                        course = course,
                                        isArabic = isArabic,
                                        onOpenRoom = {
                                            val room = uiState.data.roomsAndBuildings.firstOrNull {
                                                it.roomCode.equals(course.room, ignoreCase = true)
                                            }
                                            if (room != null) {
                                                appState.navigateTo(CampusRoute.RoomDetail(room.id))
                                            } else {
                                                appState.navigateTo(CampusRoute.RoomDirectory)
                                            }
                                        },
                                        onOpenGrades = { appState.navigateTo(CampusRoute.CourseGradesDetail(course.id)) },
                                        onOpenTimetable = { appState.navigateTo(CampusRoute.Timetable) }
                                    )
                                }
                            }
                            1 -> {
                                item(key = "instructor_tab") {
                                    CourseInstructorTab(
                                        course = course,
                                        uiState = uiState,
                                        onMessageUser = { userId ->
                                            val convId = appState.startNewConversation(userId, "")
                                            appState.navigateTo(CampusRoute.ChatRoom(convId))
                                        }
                                    )
                                }
                            }
                            2 -> {
                                item(key = "roster_search") {
                                    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                        CampusSearchBar(
                                            query = rosterQuery,
                                            onQueryChange = { rosterQuery = it },
                                            placeholder = bi("Search students by name or ID...", "ابحث بالاسم أو الرقم الجامعي...")
                                        )
                                        if (uiState.currentUser.role.canManageGrades) {
                                            CampusOutlinedButton(
                                                text = bi("Mark session attendance", "تسجيل حضور الجلسة"),
                                                onClick = { appState.navigateTo(CampusRoute.MarkAttendance(course.id)) },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                                val filteredRoster = uiState.data.courseStudents.filter { student ->
                                    val q = rosterQuery.trim().lowercase()
                                    q.isEmpty() ||
                                        student.nameEn.lowercase().contains(q) ||
                                        student.nameAr.contains(rosterQuery.trim()) ||
                                        student.universityId.contains(q)
                                }
                                if (filteredRoster.isEmpty()) {
                                    item(key = "roster_empty") {
                                        EmptyStateView(
                                            title = bi("No matching students", "لا يوجد طلاب مطابقون"),
                                            description = bi("Try searching with another name or university ID.", "جرّب البحث باسم أو رقم جامعي آخر."),
                                            actionLabel = bi("Clear search", "مسح البحث"),
                                            onAction = { rosterQuery = "" }
                                        )
                                    }
                                } else {
                                    items(filteredRoster, key = { it.id }) { student ->
                                        CourseStudentRosterCard(
                                            student = student,
                                            isArabic = isArabic
                                        )
                                    }
                                }
                            }
                            3 -> {
                                item(key = "materials_summary") {
                                    val downloadedCount = materials.count { it.isDownloaded }
                                    Text(
                                        text = bi(
                                            "${materials.size} files · $downloadedCount saved offline",
                                            "${materials.size} ملفات · $downloadedCount محفوظة دون إنترنت"
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(materials, key = { it.id }) { mat ->
                                    CourseMaterialItemCard(
                                        material = mat,
                                        isArabic = isArabic,
                                        onOpenDetails = { selectedMaterial = mat },
                                        onToggleDownload = { appState.toggleMaterialDownloaded(mat.id) }
                                    )
                                }
                            }
                            4 -> {
                                if (assignments.isEmpty()) {
                                    item(key = "no_assignments") {
                                        EmptyStateView(
                                            title = bi("No assignments posted yet", "لا توجد واجبات حالياً"),
                                            description = bi(
                                                "New coursework and submission deadlines for ${course.code} will appear here.",
                                                "ستظهر الواجبات والمواعيد النهائية لمقرر ${course.code} هنا."
                                            ),
                                            icon = Icons.AutoMirrored.Filled.Assignment
                                        )
                                    }
                                } else {
                                    items(assignments, key = { it.id }) { assignment ->
                                        CourseAssignmentRowCard(
                                            assignment = assignment,
                                            isArabic = isArabic,
                                            onClick = { appState.navigateTo(CampusRoute.AssignmentDetail(assignment.id)) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Material Details Frosted Bottom Sheet
    selectedMaterial?.let { current ->
        val liveMaterial = uiState.data.courseMaterials.firstOrNull { it.id == current.id } ?: current
        GlassBottomSheet(
            onDismissRequest = { selectedMaterial = null },
            title = bi("Material details", "تفاصيل المحتوى الدراسي")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CampusTagChip(text = bi("Week ${liveMaterial.weekNumber}", "الأسبوع ${liveMaterial.weekNumber}"))
                CampusTagChip(
                    text = if (isArabic) liveMaterial.typeAr else liveMaterial.typeEn,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (liveMaterial.isDownloaded) {
                    StatusBadge(
                        status = CampusStatus.Approved,
                        label = bi("Saved offline", "محفوظ")
                    )
                }
            }
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Text(
                text = if (isArabic) liveMaterial.titleAr else liveMaterial.titleEn,
                style = MaterialTheme.typography.titleMedium,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            Text(
                text = bi(
                    "Uploaded by ${liveMaterial.uploadedByEn} · ${liveMaterial.uploadedAt} · ${liveMaterial.fileSize}",
                    "رُفع بواسطة ${liveMaterial.uploadedByAr} · ${liveMaterial.uploadedAt} · ${liveMaterial.fileSize}"
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                CampusOutlinedButton(
                    text = if (liveMaterial.isDownloaded) {
                        bi("Remove copy", "إزالة النسخة")
                    } else {
                        bi("Download", "تنزيل")
                    },
                    onClick = { appState.toggleMaterialDownloaded(liveMaterial.id) },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Open file", "فتح الملف"),
                    onClick = {
                        if (!liveMaterial.isDownloaded) {
                            appState.toggleMaterialDownloaded(liveMaterial.id)
                        }
                        openedMaterialMessage = if (isArabic) {
                            "تم فتح \"${liveMaterial.titleAr}\" بنجاح."
                        } else {
                            "Opened \"${liveMaterial.titleEn}\" in reader."
                        }
                        selectedMaterial = null
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun CourseMaterialsScreen(
    courseId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) = CourseDetailScreen(courseId = courseId, uiState = uiState, appState = appState, initialTab = 3, modifier = modifier)

@Composable
fun CourseAssignmentsScreen(
    courseId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) = CourseDetailScreen(courseId = courseId, uiState = uiState, appState = appState, initialTab = 4, modifier = modifier)

@Composable
fun CourseRosterScreen(
    courseId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) = CourseDetailScreen(courseId = courseId, uiState = uiState, appState = appState, initialTab = 2, modifier = modifier)

@Composable
private fun CourseOverviewTab(
    course: Course,
    isArabic: Boolean,
    onOpenRoom: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenTimetable: () -> Unit
) {
    val progressPct = (course.progress * 100).roundToInt()
    val glass = GlassTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                    CampusTagChip(text = course.code)
                    CampusTagChip(
                        text = bi("${course.credits} credits", "${course.credits} ساعات"),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (isArabic) course.semesterAr else course.semesterEn,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Text(
                text = if (isArabic) course.nameAr else course.nameEn,
                style = MaterialTheme.typography.titleLarge,
                color = glass.textPrimary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.xs))
            Text(
                text = if (isArabic) course.departmentAr else course.departmentEn,
                style = MaterialTheme.typography.bodySmall,
                color = glass.textSecondary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = bi("Semester progress", "تقدم الفصل الدراسي"),
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Text(
                    text = "$progressPct%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { course.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(MaterialTheme.shapes.extraLarge),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                CampusPrimaryButton(
                    text = bi("Course grades", "درجات المقرر"),
                    onClick = onOpenGrades,
                    modifier = Modifier.weight(1f)
                )
                CampusOutlinedButton(
                    text = bi("Timetable", "الجدول"),
                    onClick = onOpenTimetable,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        GlassContainer(
            title = bi("Course description", "وصف المقرر"),
            intensity = GlassIntensity.Regular
        ) {
            Text(
                text = if (isArabic) course.descriptionAr else course.descriptionEn,
                style = MaterialTheme.typography.bodyMedium,
                color = glass.textSecondary
            )
            if (course.syllabusOverviewEn.isNotBlank()) {
                Spacer(modifier = Modifier.height(CampusSpacing.md))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(CampusSpacing.md))
                Text(
                    text = bi("Syllabus outline", "الخطة الدراسية"),
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(CampusSpacing.xs))
                Text(
                    text = if (isArabic) course.syllabusOverviewAr else course.syllabusOverviewEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }

        GlassContainer(
            title = bi("Schedule & enrollment", "المواعيد والتسجيل"),
            intensity = GlassIntensity.Regular
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isArabic) course.scheduleSummaryAr else course.scheduleSummaryEn,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    color = glass.textPrimary
                )
            }
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = bi("Room ${course.room}", "قاعة ${course.room}"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textPrimary
                    )
                }
                CampusOutlinedButton(
                    text = bi("Room info", "تفاصيل القاعة"),
                    onClick = onOpenRoom
                )
            }
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            Text(
                text = bi(
                    "Enrollment: ${course.enrolledCount} / ${course.capacity} seats",
                    "التسجيل: ${course.enrolledCount} / ${course.capacity} مقعد"
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = glass.textSecondary
            )
            if (course.prerequisiteCodes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi("Prerequisites:", "المتطلبات السابقة:"),
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textSecondary
                    )
                    course.prerequisiteCodes.forEach { prereq ->
                        CampusTagChip(text = prereq)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseInstructorTab(
    course: Course,
    uiState: CampusUiState,
    onMessageUser: (String) -> Unit
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    val taUser = uiState.data.users.firstOrNull {
        it.role == UserRole.TEACHING_ASSISTANT
    }
    val deptHead = uiState.data.users.firstOrNull {
        it.role == UserRole.STAFF_DEPT_HEAD
    }
    val instructorEmail = remember(course.instructorEn) {
        val slug = course.instructorEn
            .replace("Dr. ", "")
            .replace("Prof. ", "")
            .trim()
            .lowercase()
            .replace(" ", ".")
            .replace("-", "")
        "$slug@sgu.edu.eg"
    }

    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)) {
        GlassContainer(
            title = bi("Course instructor", "محاضر المقرر"),
            subtitle = if (isArabic) course.departmentAr else course.departmentEn,
            intensity = GlassIntensity.Regular
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                CampusAvatar(
                    initials = course.instructorEn.split(" ").filter { it.isNotBlank() && !it.endsWith(".") }
                        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "DR" },
                    size = 52.dp,
                    isOnline = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) course.instructorAr else course.instructorEn,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = bi("Faculty member · Lead lecturer", "عضو هيئة تدريس · المحاضر الرئيسي"),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            InstructorMetaRow(Icons.Default.Email, instructorEmail)
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            InstructorMetaRow(
                Icons.Default.Schedule,
                bi("Office hours: Mon & Wed, 11:00 AM – 1:00 PM", "الساعات المكتبية: الاثنين والأربعاء، ١١:٠٠ – ١:٠٠")
            )
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            InstructorMetaRow(
                Icons.Default.LocationOn,
                bi("Engineering & CS Building · Room A-401", "مبنى الهندسة والحاسبات · غرفة A-401")
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            CampusPrimaryButton(
                text = bi("Message instructor", "مراسلة المحاضر"),
                onClick = { onMessageUser(deptHead?.id ?: "u-dh-1") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        GlassContainer(
            title = bi("Teaching assistant", "المعيد المساعد"),
            subtitle = bi("Labs, tutorials & grading support", "المعامل والسكاشن والدعم العملي"),
            intensity = GlassIntensity.Regular
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                CampusAvatar(
                    initials = taUser?.avatarInitials ?: "SE",
                    size = 48.dp,
                    isOnline = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isArabic) course.taNameAr else course.taNameEn,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = taUser?.email ?: "salma.elsayed@sgu.edu.eg",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            InstructorMetaRow(
                Icons.Default.Schedule,
                bi(
                    taUser?.officeHoursEn ?: "Sun & Tue, 2:00 PM – 4:00 PM",
                    taUser?.officeHoursAr ?: "الأحد والثلاثاء، ٢:٠٠ – ٤:٠٠ عصراً"
                )
            )
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            InstructorMetaRow(
                Icons.Default.LocationOn,
                bi(
                    taUser?.officeLocationEn ?: "Engineering & CS Building, Room C-108",
                    taUser?.officeLocationAr ?: "مبنى الهندسة والحاسبات، غرفة C-108"
                )
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            CampusOutlinedButton(
                text = bi("Message teaching assistant", "مراسلة المعيد"),
                onClick = { onMessageUser(taUser?.id ?: "u-ta-1") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun InstructorMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            style = MaterialTheme.typography.bodySmall,
            color = GlassTheme.colors.textSecondary
        )
    }
}

@Composable
private fun CourseStudentRosterCard(
    student: CourseStudent,
    isArabic: Boolean
) {
    val attendanceBadgeStatus = when (student.attendanceStatus) {
        AttendanceStatus.PRESENT -> CampusStatus.Approved
        AttendanceStatus.LATE -> CampusStatus.Pending
        AttendanceStatus.EXCUSED -> CampusStatus.Submitted
        AttendanceStatus.ABSENT -> CampusStatus.Rejected
    }

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            CampusAvatar(initials = student.avatarInitials, size = 44.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isArabic) student.nameAr else student.nameEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = bi("ID ${student.universityId} · Attendance ${student.attendanceRate}%", "الرقم ${student.universityId} · الحضور ${student.attendanceRate}%"),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                status = attendanceBadgeStatus,
                label = if (isArabic) student.attendanceStatus.labelAr else student.attendanceStatus.labelEn
            )
        }
    }
}

@Composable
private fun CourseMaterialItemCard(
    material: CourseMaterial,
    isArabic: Boolean,
    onOpenDetails: () -> Unit,
    onToggleDownload: () -> Unit
) {
    val extended = CampusTheme.extendedColors

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onOpenDetails
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTagChip(text = bi("Week ${material.weekNumber}", "الأسبوع ${material.weekNumber}"))
                    Text(
                        text = "${if (isArabic) material.typeAr else material.typeEn} · ${material.fileSize}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (isArabic) material.titleAr else material.titleEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${if (isArabic) material.uploadedByAr else material.uploadedByEn} · ${material.uploadedAt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleDownload,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = if (material.isDownloaded) Icons.Default.CloudDone else Icons.Default.CloudDownload,
                    contentDescription = if (material.isDownloaded) {
                        bi("Remove downloaded material", "إزالة الملف المحفوظ")
                    } else {
                        bi("Download material", "تنزيل الملف")
                    },
                    tint = if (material.isDownloaded) extended.success else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun CourseAssignmentRowCard(
    assignment: Assignment,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val mappedStatus = when (assignment.status) {
        AssignmentStatus.PENDING -> CampusStatus.Pending
        AssignmentStatus.SUBMITTED -> CampusStatus.Submitted
        AssignmentStatus.GRADED -> CampusStatus.Approved
        AssignmentStatus.LATE -> CampusStatus.Rejected
    }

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
            StatusBadge(
                status = mappedStatus,
                label = if (isArabic) assignment.status.labelAr else assignment.status.labelEn
            )
            Text(
                text = bi("Due ${assignment.dueDate}", "الموعد ${assignment.dueDate}"),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Text(
            text = if (isArabic) assignment.titleAr else assignment.titleEn,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(CampusSpacing.xs))
        Text(
            text = if (isArabic) assignment.descriptionAr else assignment.descriptionEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (assignment.submittedScore != null) {
                    bi(
                        "Score: ${assignment.submittedScore} / ${assignment.maxScore}",
                        "الدرجة: ${assignment.submittedScore} / ${assignment.maxScore}"
                    )
                } else {
                    bi("Max score: ${assignment.maxScore} pts", "الدرجة القصوى: ${assignment.maxScore}")
                },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
