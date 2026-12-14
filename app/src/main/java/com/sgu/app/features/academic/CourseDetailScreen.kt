package com.sgu.app.features.academic

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.features.chat.ChatViewModel

import com.sgu.app.features.academic.AcademicViewModel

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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.sgu.app.core.model.Assignment
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.CourseMaterial
import com.sgu.app.core.model.CourseStudent
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailScreen(
    courseId: String,
    uiState: SguUiState,
    appState: SguAppState,
    initialTab: Int = 0,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    communicationViewModel: ChatViewModel = viewModel()
) {
    val isArabic = uiState.isArabic
    val academicUiState by academicViewModel.uiState.collectAsStateWithLifecycle()
    val isCourseDetailLoading = courseId in academicUiState.loadingCourseDetailIds || uiState.isInitialOrRouteLoading
    val surfaceColors = SguSurfaceTheme.colors
    val course = remember(uiState.data.courses, courseId) {
        uiState.data.courses.firstOrNull { it.id == courseId }
    }
    LaunchedEffect(courseId, course?.offeringId) {
        academicViewModel.loadCourseDetailsIfNeeded(courseId)
    }
    var selectedTab by rememberSaveable(courseId, initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 4)) }
    var selectedMaterial by remember { mutableStateOf<CourseMaterial?>(null) }
    var materialInfoBanner by remember { mutableStateOf<String?>(null) }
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
            SguTopBar(
                title = course?.code ?: bi("Course", "المقرر"),
                subtitle = course?.let { if (isArabic) it.nameAr else it.nameEn },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    if (course != null && uiState.currentUser.role == com.sgu.app.core.model.UserRole.STUDENT) {
                        SguIconButton(
                            onClick = { appState.navigateTo(SguRoute.CourseGradesDetail(course.id)) },
                            icon = Icons.Default.Grade,
                            contentDescription = bi("Course grades", "درجات المقرر")
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && course == null,
            isOffline = uiState.isOffline && course == null,
            errorMessage = if (course == null) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Course unavailable", "المقرر غير متاح"),
            emptyDescription = bi("Select another course from your academic schedule.", "اختر مقرراً آخر من جدولك الدراسي."),
            onRetry = { appState.refreshCurrentScreen() }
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
                    uiState.data.courseMaterials.filter { it.courseId == course.id }
                }
                val assignments = remember(uiState.data.assignments, course.id) {
                    uiState.data.assignments.filter { it.courseId == course.id }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    SecondaryScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = SguSpacing.screenHorizontal,
                        containerColor = surfaceColors.fillRegular,
                        contentColor = surfaceColors.textPrimary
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
                            horizontal = SguSpacing.screenHorizontal,
                            vertical = SguSpacing.lg
                        ),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
                    ) {
                        if (!materialInfoBanner.isNullOrBlank()) {
                            item(key = "material_opened_banner") {
                                ErrorBanner(message = materialInfoBanner!!)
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
                                                appState.navigateTo(SguRoute.RoomDetail(room.id))
                                            } else {
                                                appState.navigateTo(SguRoute.RoomDirectory)
                                            }
                                        },
                                        onOpenGrades = { appState.navigateTo(SguRoute.CourseGradesDetail(course.id)) },
                                        onOpenTimetable = { appState.navigateTo(SguRoute.Timetable) }
                                    )
                                }
                            }
                            1 -> {
                                item(key = "instructor_tab") {
                                    CourseInstructorTab(
                                        course = course,
                                        uiState = uiState,
                                        onMessageUser = { userId ->
                                            communicationViewModel.startNewConversation(userId, "") { convId ->
                                                if (!convId.isNullOrBlank()) {
                                                    appState.navigateTo(SguRoute.ChatRoom(convId))
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            2 -> {
                                item(key = "roster_search") {
                                    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                        SguSearchBar(
                                            query = rosterQuery,
                                            onQueryChange = { rosterQuery = it },
                                            placeholder = bi("Search students by name or ID...", "ابحث بالاسم أو الرقم الجامعي...")
                                        )

                                    }
                                }
                                val courseScopedRoster = uiState.data.courseStudents.filter {
                                    it.courseId == course.id || it.courseId.isBlank()
                                }
                                val filteredRoster = courseScopedRoster.filter { student ->
                                    val q = rosterQuery.trim().lowercase()
                                    q.isEmpty() ||
                                        student.nameEn.lowercase().contains(q) ||
                                        student.nameAr.contains(rosterQuery.trim()) ||
                                        student.universityId.contains(q)
                                }
                                if (courseScopedRoster.isEmpty() && isCourseDetailLoading) {
                                    item(key = "roster_loading") { SkeletonCardList(count = 3) }
                                } else if (filteredRoster.isEmpty()) {
                                    item(key = "roster_empty") {
                                        EmptyStateView(
                                            title = bi("No matching students", "لا يوجد طلاب مطابقون"),
                                            description = bi("Try searching with another name or university ID.", "جرّب البحث باسم أو رقم جامعي آخر."),
                                            actionLabel = if (rosterQuery.isNotBlank()) bi("Clear search", "مسح البحث") else null,
                                            onAction = if (rosterQuery.isNotBlank()) { { rosterQuery = "" } } else null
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
                                if (materials.isEmpty() && isCourseDetailLoading) {
                                    item(key = "materials_loading") { SkeletonCardList(count = 3) }
                                } else if (materials.isEmpty()) {
                                    item(key = "materials_empty") {
                                        EmptyStateView(
                                            title = bi("No course materials yet", "لا يوجد محتوى دراسي بعد"),
                                            description = bi(
                                                "Lecture slides and lab handouts for ${course.code} will appear here once uploaded.",
                                                "ستظهر شرائح المحاضرات وملفات المعامل لمقرر ${course.code} هنا فور رفعها."
                                            ),
                                            icon = Icons.Default.Description
                                        )
                                    }
                                } else {
                                    item(key = "materials_summary") {
                                        Text(
                                            text = bi(
                                                "${materials.size} files uploaded",
                                                "${materials.size} ملفات مرفوعة"
                                            ),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    items(materials, key = { it.id }) { mat ->
                                        CourseMaterialItemCard(
                                            material = mat,
                                            isArabic = isArabic,
                                            onOpenDetails = { selectedMaterial = mat }
                                        )
                                    }
                                }
                            }
                            4 -> {
                                if (assignments.isEmpty() && isCourseDetailLoading) {
                                    item(key = "assignments_loading") { SkeletonCardList(count = 3) }
                                } else if (assignments.isEmpty()) {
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
                                            onClick = { appState.navigateTo(SguRoute.AssignmentDetail(assignment.id)) }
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
        SguBottomSheet(
            onDismissRequest = { selectedMaterial = null },
            title = bi("Material details", "تفاصيل المحتوى الدراسي")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SguTagChip(text = bi("Week ${liveMaterial.weekNumber}", "الأسبوع ${liveMaterial.weekNumber}"))
                SguTagChip(
                    text = if (isArabic) liveMaterial.typeAr else liveMaterial.typeEn,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            Text(
                text = if (isArabic) liveMaterial.titleAr else liveMaterial.titleEn,
                style = MaterialTheme.typography.titleMedium,
                color = surfaceColors.textPrimary
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            Text(
                text = bi(
                    "Uploaded by ${liveMaterial.uploadedByEn} · ${liveMaterial.uploadedAt} · ${liveMaterial.fileSize}",
                    "رُفع بواسطة ${liveMaterial.uploadedByAr} · ${liveMaterial.uploadedAt} · ${liveMaterial.fileSize}"
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = surfaceColors.textSecondary
            )
            Spacer(modifier = Modifier.height(SguSpacing.lg))
            val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
            SguPrimaryButton(
                text = bi("Open / Download material", "فتح / تنزيل الملف"),
                onClick = {
                    val directUrl = liveMaterial.downloadUrl
                    if (!directUrl.isNullOrBlank()) {
                        runCatching { uriHandler.openUri(directUrl) }
                        selectedMaterial = null
                    } else {
                        academicViewModel.fetchCourseMaterialDownloadUrl(courseId, liveMaterial.id) { url ->
                            if (!url.isNullOrBlank()) {
                                runCatching { uriHandler.openUri(url) }
                            } else {
                                materialInfoBanner = bi(
                                    "Download link is not available for this material yet.",
                                    "رابط تنزيل هذا الملف غير متاح حالياً.",
                                    isArabic = isArabic
                                )
                            }
                            selectedMaterial = null
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun CourseMaterialsScreen(
    courseId: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) = CourseDetailScreen(courseId = courseId, uiState = uiState, appState = appState, initialTab = 3, modifier = modifier)

@Composable
fun CourseAssignmentsScreen(
    courseId: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) = CourseDetailScreen(courseId = courseId, uiState = uiState, appState = appState, initialTab = 4, modifier = modifier)

@Composable
private fun CourseOverviewTab(
    course: Course,
    isArabic: Boolean,
    onOpenRoom: () -> Unit,
    onOpenGrades: () -> Unit,
    onOpenTimetable: () -> Unit
) {
    val progressPct = (course.progress * 100).roundToInt()
    val surfaceColors = SguSurfaceTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)) {
        SguCard(
            modifier = Modifier.fillMaxWidth(),
            tone = SguSurfaceTone.Hero,
            accentGlow = CyanAccent
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                    SguTagChip(text = course.code)
                    SguTagChip(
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
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            Text(
                text = if (isArabic) course.nameAr else course.nameEn,
                style = MaterialTheme.typography.titleLarge,
                color = surfaceColors.textPrimary
            )
            Spacer(modifier = Modifier.height(SguSpacing.xs))
            Text(
                text = if (isArabic) course.departmentAr else course.departmentEn,
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = bi("Semester progress", "تقدم الفصل الدراسي"),
                    style = MaterialTheme.typography.labelMedium,
                    color = surfaceColors.textSecondary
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
                strokeCap = StrokeCap.Butt
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguPrimaryButton(
                    text = bi("Course grades", "درجات المقرر"),
                    onClick = onOpenGrades,
                    modifier = Modifier.weight(1f)
                )
                SguOutlinedButton(
                    text = bi("Timetable", "الجدول"),
                    onClick = onOpenTimetable,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val descText = if (isArabic) course.descriptionAr else course.descriptionEn
        if (descText.isNotBlank() || course.syllabusOverviewEn.isNotBlank()) {
            SguSectionContainer(
                title = bi("Course description", "وصف المقرر"),
                tone = SguSurfaceTone.Regular
            ) {
                if (descText.isNotBlank()) {
                    Text(
                        text = descText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary
                    )
                }
                if (course.syllabusOverviewEn.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.md))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(SguSpacing.md))
                Text(
                    text = bi("Syllabus outline", "الخطة الدراسية"),
                    style = MaterialTheme.typography.titleSmall,
                    color = surfaceColors.textPrimary
                )
                Spacer(modifier = Modifier.height(SguSpacing.xs))
                Text(
                    text = if (isArabic) course.syllabusOverviewAr else course.syllabusOverviewEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary
                )
                }
            }
        }

        SguSectionContainer(
            title = bi("Schedule & enrollment", "المواعيد والتسجيل"),
            tone = SguSurfaceTone.Regular
        ) {
            val schedText = (if (isArabic) course.scheduleSummaryAr else course.scheduleSummaryEn).trim()
            if (schedText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = SguSurfaceTheme.colors.iconAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = schedText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = surfaceColors.textPrimary
                    )
                }
                Spacer(modifier = Modifier.height(SguSpacing.sm))
            }
            if (course.room.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = SguSurfaceTheme.colors.iconAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bi("Room ${course.room}", "قاعة ${course.room}"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = surfaceColors.textPrimary
                        )
                    }
                    SguOutlinedButton(
                        text = bi("Room info", "تفاصيل القاعة"),
                        onClick = onOpenRoom
                    )
                }
            }
            Spacer(modifier = Modifier.height(SguSpacing.md))
            Text(
                text = bi(
                    "Enrollment: ${course.enrolledCount} / ${course.capacity} seats",
                    "التسجيل: ${course.enrolledCount} / ${course.capacity} مقعد"
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = surfaceColors.textSecondary
            )
            if (course.prerequisiteCodes.isNotEmpty()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi("Prerequisites:", "المتطلبات السابقة:"),
                        style = MaterialTheme.typography.labelMedium,
                        color = surfaceColors.textSecondary
                    )
                    course.prerequisiteCodes.forEach { prereq ->
                        SguTagChip(text = prereq)
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseInstructorTab(
    course: Course,
    uiState: SguUiState,
    onMessageUser: (String) -> Unit
) {
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    val instructorUser = remember(uiState.data.users, course.instructorEn, course.instructorAr) {
        uiState.data.users.firstOrNull { u ->
            u.nameEn.equals(course.instructorEn, ignoreCase = true) ||
                u.nameAr.equals(course.instructorAr, ignoreCase = true)
        }
    }
    val taUser = remember(uiState.data.users, course.departmentEn, course.departmentAr, instructorUser?.id) {
        uiState.data.users.firstOrNull { u ->
            u.role == UserRole.TEACHING_ASSISTANT &&
                u.id != instructorUser?.id &&
                ((course.departmentEn.isNotBlank() && u.departmentEn.equals(course.departmentEn, ignoreCase = true)) ||
                    (course.departmentAr.isNotBlank() && u.departmentAr.equals(course.departmentAr, ignoreCase = true)))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)) {
        SguSectionContainer(
            title = bi("Course instructor", "محاضر المقرر"),
            subtitle = if (isArabic) course.departmentAr else course.departmentEn,
            tone = SguSurfaceTone.Regular
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                SguAvatar(
                    initials = instructorUser?.avatarInitials ?: course.instructorEn.split(" ")
                        .filter { it.isNotBlank() && !it.endsWith(".") }
                        .take(2).joinToString("") { it.first().uppercase() }.ifBlank { "DR" },
                    size = 52.dp,
                    isOnline = instructorUser != null
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (if (isArabic) course.instructorAr else course.instructorEn)
                            .ifBlank { bi("Assigned instructor pending", "لم يُعيَّن المحاضر بعد") },
                        style = MaterialTheme.typography.titleMedium,
                        color = surfaceColors.textPrimary
                    )
                    Text(
                        text = bi("Faculty member · Lead lecturer", "عضو هيئة تدريس · المحاضر الرئيسي"),
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary
                    )
                }
            }
            if (!instructorUser?.email.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.md))
                InstructorMetaRow(Icons.Default.Email, instructorUser!!.email)
            }
            val instHours = if (isArabic) instructorUser?.officeHoursAr else instructorUser?.officeHoursEn
            if (!instHours.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                InstructorMetaRow(Icons.Default.Schedule, instHours)
            }
            val instLoc = (if (isArabic) instructorUser?.officeLocationAr else instructorUser?.officeLocationEn)
                ?: course.room.takeIf { it.isNotBlank() }?.let { bi("Room $it", "قاعة $it") }
            if (!instLoc.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                InstructorMetaRow(Icons.Default.LocationOn, instLoc)
            }
            if (instructorUser != null) {
                Spacer(modifier = Modifier.height(SguSpacing.md))
                SguPrimaryButton(
                    text = bi("Message instructor", "مراسلة المحاضر"),
                    onClick = { onMessageUser(instructorUser.id) },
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

        if (taUser != null) {
            SguSectionContainer(
                title = bi("Teaching assistant", "المعيد المساعد"),
                subtitle = bi("Labs, tutorials & grading support", "المعامل والسكاشن والدعم العملي"),
                tone = SguSurfaceTone.Regular
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
                ) {
                    SguAvatar(
                        initials = taUser.avatarInitials,
                        size = 48.dp,
                        isOnline = true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = taUser.displayName(isArabic),
                            style = MaterialTheme.typography.titleMedium,
                            color = surfaceColors.textPrimary
                        )
                        if (taUser.email.isNotBlank()) {
                            Text(
                                text = taUser.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.textSecondary
                            )
                        }
                    }
                }
                val taHours = if (isArabic) taUser.officeHoursAr else taUser.officeHoursEn
                if (!taHours.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(SguSpacing.md))
                    InstructorMetaRow(Icons.Default.Schedule, taHours)
                }
                val taLoc = if (isArabic) taUser.officeLocationAr else taUser.officeLocationEn
                if (!taLoc.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(SguSpacing.sm))
                    InstructorMetaRow(Icons.Default.LocationOn, taLoc)
                }
                Spacer(modifier = Modifier.height(SguSpacing.md))
                SguOutlinedButton(
                    text = bi("Message teaching assistant", "مراسلة المعيد"),
                    onClick = { onMessageUser(taUser.id) },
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
}

@Composable
private fun InstructorMetaRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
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
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = SguSurfaceTheme.colors.textSecondary
        )
    }
}

@Composable
private fun CourseStudentRosterCard(
    student: CourseStudent,
    isArabic: Boolean
) {
    val attendanceBadgeStatus = when (student.attendanceStatus) {
        AttendanceStatus.PRESENT -> SguStatus.Approved
        AttendanceStatus.LATE -> SguStatus.Pending
        AttendanceStatus.EXCUSED -> SguStatus.Submitted
        AttendanceStatus.ABSENT -> SguStatus.Rejected
    }

    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            SguAvatar(initials = student.avatarInitials, size = 44.dp)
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
    onOpenDetails: () -> Unit
) {
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onOpenDetails
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = MaterialTheme.shapes.small,
                color = SguSurfaceTheme.colors.iconAccent.copy(alpha = 0.10f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = SguSurfaceTheme.colors.iconAccent,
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
                    SguTagChip(text = bi("Week ${material.weekNumber}", "الأسبوع ${material.weekNumber}"))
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
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = bi("Open details", "عرض التفاصيل"),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
        AssignmentStatus.PENDING -> SguStatus.Pending
        AssignmentStatus.SUBMITTED -> SguStatus.Submitted
        AssignmentStatus.GRADED -> SguStatus.Approved
        AssignmentStatus.LATE -> SguStatus.Rejected
    }

    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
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
        Spacer(modifier = Modifier.height(SguSpacing.sm))
        Text(
            text = if (isArabic) assignment.titleAr else assignment.titleEn,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(SguSpacing.xs))
        Text(
            text = if (isArabic) assignment.descriptionAr else assignment.descriptionEn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(SguSpacing.sm))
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
