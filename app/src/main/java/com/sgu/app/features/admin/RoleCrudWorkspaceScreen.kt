package com.sgu.app.features.admin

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.CourseGridCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.UserRole
import com.sgu.app.features.academic.AcademicUiState
import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.features.academic.GradeRosterEntry
import com.sgu.app.features.announcements.AnnouncementsViewModel
import com.sgu.app.features.auth.InlineFeedbackBanner
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Operational workspace for Admin (Users, Courses, Enrollments)
 * and Instructor (Coursework + Final Gradebook & Assigned Courses).
 * When [fixedSectionTab] is supplied by a dedicated bottom-nav route,
 * the screen focuses directly on that single module without redundant tab chrome.
 */
@Composable
fun RoleCrudWorkspaceScreen(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    fixedSectionTab: Int? = null,
    academicViewModel: AcademicViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsViewModel = viewModel(),
) {
    val academicUiState by academicViewModel.uiState.collectAsStateWithLifecycle()
    val adminUiState by adminViewModel.uiState.collectAsStateWithLifecycle()
    val commUiState by communicationViewModel.uiState.collectAsStateWithLifecycle()

    DisposableEffect(fixedSectionTab, uiState.currentRoute) {
        onDispose {
            adminViewModel.clearBanner()
            academicViewModel.clearBanner()
            communicationViewModel.clearBanner()
        }
    }

    val isMutating = academicUiState.isMutating ||
        adminUiState.isMutating ||
        commUiState.isMutating

    val activeBanner = remember(adminUiState, academicUiState, commUiState) {
        when {
            adminUiState.bannerMessageEn != null -> BannerPayload(
                en = adminUiState.bannerMessageEn!!,
                ar = adminUiState.bannerMessageAr ?: adminUiState.bannerMessageEn!!,
                isError = adminUiState.isBannerError,
                onClear = adminViewModel::clearBanner,
            )
            academicUiState.bannerMessageEn != null -> BannerPayload(
                en = academicUiState.bannerMessageEn!!,
                ar = academicUiState.bannerMessageAr ?: academicUiState.bannerMessageEn!!,
                isError = academicUiState.isBannerError,
                onClear = academicViewModel::clearBanner,
            )
            commUiState.bannerMessageEn != null -> BannerPayload(
                en = commUiState.bannerMessageEn!!,
                ar = commUiState.bannerMessageAr ?: commUiState.bannerMessageEn!!,
                isError = commUiState.isBannerError,
                onClear = communicationViewModel::clearBanner,
            )
            else -> null
        }
    }

    LaunchedEffect(activeBanner) {
        if (activeBanner != null) {
            delay(3500L)
            activeBanner.onClear()
        }
    }

    SguPullToRefreshBox(
        isRefreshing = uiState.isManualRefreshing,
        onRefresh = { appState.refreshCurrentScreen() },
        modifier = modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (uiState.currentUser.role) {
                UserRole.ADMIN -> AdminSimpleCrudContent(
                    appState = appState,
                    uiState = uiState,
                    adminUiState = adminUiState,
                    commUiState = commUiState,
                    adminViewModel = adminViewModel,
                    communicationViewModel = communicationViewModel,
                    fixedSectionTab = fixedSectionTab,
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.TEACHING_ASSISTANT -> InstructorGradebookContent(
                    appState = appState,
                    uiState = uiState,
                    academicViewModel = academicViewModel,
                    academicUiState = academicUiState,
                    fixedSectionTab = fixedSectionTab,
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.STUDENT -> Unit
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = SguSpacing.md, vertical = SguSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.xs),
            ) {
                if (isMutating) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = SguSurfaceTheme.colors.iconAccent,
                    )
                }
                activeBanner?.let { banner ->
                    InlineFeedbackBanner(
                        message = if (uiState.isArabic) banner.ar else banner.en,
                        isError = banner.isError,
                        isSuccess = !banner.isError,
                    )
                }
            }
        }
    }
}

private data class BannerPayload(
    val en: String,
    val ar: String,
    val isError: Boolean,
    val onClear: () -> Unit,
)

private data class RosterGradeRow(
    val entry: GradeRosterEntry,
    val existingGrade: StudentGradeRow?,
)

private fun formatScoreCompact(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)

@Composable
private fun InstructorGradebookContent(
    appState: SguAppState,
    uiState: SguUiState,
    academicViewModel: AcademicViewModel,
    academicUiState: AcademicUiState,
    fixedSectionTab: Int? = null,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    val semantic = SguTheme.extendedColors
    val courses = uiState.data.courses

    // 0 = Grade Entry (course roster gradebook), 1 = My Courses
    val selectedTab = (fixedSectionTab ?: uiState.roleManageTab).coerceIn(0, 1)
    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    // Grade entry sheet state (Coursework 0..40 + Final 0..60 = Total 0..100)
    var editingTarget by remember { mutableStateOf<RosterGradeRow?>(null) }
    var courseworkInput by remember { mutableStateOf("") }
    var finalInput by remember { mutableStateOf("") }
    var gradeError by remember { mutableStateOf<String?>(null) }

    val activeCourse: Course? = remember(courses, selectedCourseId) {
        courses.firstOrNull { it.id == selectedCourseId } ?: courses.firstOrNull()
    }

    LaunchedEffect(activeCourse?.id, selectedTab) {
        if (selectedTab != 0) return@LaunchedEffect
        val cid = activeCourse?.id ?: return@LaunchedEffect
        if (selectedCourseId != cid) selectedCourseId = cid
        academicViewModel.loadOfferingRoster(cid)
    }

    val roster = activeCourse?.let { academicUiState.rosterByCourse[it.id] }.orEmpty()
    val isLoadingRoster = activeCourse?.let { it.id in academicUiState.loadingRosterCourseIds } == true

    val gradesForCourse = remember(uiState.data.studentGradeRows, activeCourse) {
        if (activeCourse == null) emptyList()
        else uiState.data.studentGradeRows.filter { row ->
            row.courseId == activeCourse.id ||
                (activeCourse.code.isNotBlank() && row.courseCode.equals(activeCourse.code, ignoreCase = true))
        }
    }

    val combinedRosterRows = remember(roster, gradesForCourse, query) {
        val gradesByStudent = gradesForCourse.associateBy { it.studentId }
        val merged = if (roster.isNotEmpty()) {
            roster.map { entry ->
                RosterGradeRow(
                    entry = entry,
                    existingGrade = gradesByStudent[entry.studentId],
                )
            }
        } else {
            gradesForCourse.map { row ->
                RosterGradeRow(
                    entry = GradeRosterEntry(
                        studentId = row.studentId,
                        nameEn = row.studentNameEn.ifBlank { "Student" },
                        nameAr = row.studentNameAr.ifBlank { "طالب" },
                        enrollmentId = "",
                    ),
                    existingGrade = row,
                )
            }
        }
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) merged
        else merged.filter { item ->
            item.entry.nameEn.lowercase().contains(q) ||
                item.entry.nameAr.contains(trimmed) ||
                item.entry.studentNumber.lowercase().contains(q) ||
                item.entry.email.lowercase().contains(q) ||
                (item.existingGrade?.letterGrade?.lowercase()?.contains(q) == true)
        }
    }

    val filteredCourses = remember(courses, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) courses
        else courses.filter {
            it.code.lowercase().contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.nameAr.contains(trimmed)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = if (selectedTab == 0) {
                    bi("Grade Entry", "رصد الدرجات")
                } else {
                    bi("My Courses", "مقرراتي")
                },
                subtitle = if (selectedTab == 0) {
                    bi("Coursework (40) + Final (60)", "أعمال السنة (40) + النهائي (60)")
                } else {
                    bi("Assigned courses & materials", "المقررات المسندة والمحتوى الدراسي")
                },
            )
        }
    ) { innerPadding ->
    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = SguSpacing.md,
                end = SguSpacing.md,
                top = SguSpacing.sm,
                bottom = bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
        ) {
            if (uiState.isOffline) {
                item(key = "offline_banner") { OfflineBanner() }
            }

            if (fixedSectionTab == null) {
                item(key = "workspace_tabs") {
                    SguFilterChipRow(
                        options = listOf(
                            bi("Gradebook", "رصد الدرجات"),
                            bi("Courses (${courses.size})", "المقررات (${courses.size})"),
                        ),
                        selectedIndex = selectedTab,
                        onSelected = { appState.setRoleManageTab(it); query = "" },
                    )
                }
            }

            if (selectedTab == 0) {
                if (courses.isNotEmpty()) {
                    item(key = "course_picker") {
                        val courseIndex = courses.indexOfFirst { it.id == activeCourse?.id }.coerceAtLeast(0)
                        SguFilterChipRow(
                            options = courses.map { c ->
                                c.code.ifBlank { if (uiState.isArabic) c.nameAr else c.nameEn }
                            },
                            selectedIndex = courseIndex,
                            onSelected = { idx ->
                                courses.getOrNull(idx)?.let { chosen ->
                                    selectedCourseId = chosen.id
                                    academicViewModel.loadOfferingRoster(chosen.id)
                                }
                            },
                        )
                    }

                    activeCourse?.let { course ->
                        item(key = "course_summary") {
                            val totalStudents = combinedRosterRows.size
                            val gradedCount = combinedRosterRows.count { it.existingGrade != null }
                            val publishedCount = combinedRosterRows.count { it.existingGrade?.status == GradeStatus.PUBLISHED }
                            SguSurfaceCard(variant = SguCardVariant.Outlined) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(SguSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${course.code} — ${if (uiState.isArabic) course.nameAr else course.nameEn}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = bi(
                                            "$totalStudents students • $gradedCount graded • $publishedCount published",
                                            "$totalStudents طالب • $gradedCount مرصودة • $publishedCount منشورة",
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = bi(
                                            "Coursework (40) + Final Exam (60) = Total (100). Tap any student to grade.",
                                            "أعمال السنة (40) + الامتحان النهائي (60) = الإجمالي (100). اضغط على أي طالب للرصد.",
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SguSurfaceTheme.colors.iconAccent,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "search_students") {
                        SguSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = bi("Search student by name or ID...", "ابحث باسم الطالب أو رقمه..."),
                        )
                    }

                    if (isLoadingRoster && combinedRosterRows.isEmpty()) {
                        item(key = "roster_loading") { SkeletonCardList(count = 4) }
                    } else if (combinedRosterRows.isEmpty()) {
                        item(key = "roster_empty") {
                            if (uiState.isOffline && query.isBlank()) {
                                OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            } else {
                                EmptyStateView(
                                    title = bi("No enrolled students", "لا يوجد طلاب مسجلون"),
                                    description = bi(
                                        "No students were found in this course.",
                                        "لم يتم العثور على طلاب مسجلين في هذا المقرر.",
                                    ),
                                )
                            }
                        }
                    } else {
                        items(combinedRosterRows, key = { it.entry.studentId }) { item ->
                            val studentName = if (uiState.isArabic) item.entry.nameAr else item.entry.nameEn
                            val grade = item.existingGrade
                            val isPublished = grade?.status == GradeStatus.PUBLISHED
                            val subtitle = if (grade != null) {
                                val cw = formatScoreCompact(grade.courseworkScore)
                                val fn = formatScoreCompact(grade.finalScore)
                                val tot = formatScoreCompact(grade.totalScore)
                                bi(
                                    "Coursework: $cw/40 • Final: $fn/60 • Total: $tot/100 (${grade.letterGrade})",
                                    "أعمال السنة: $cw/40 • النهائي: $fn/60 • الإجمالي: $tot/100 (${grade.letterGrade})",
                                )
                            } else {
                                item.entry.studentNumber.ifBlank { item.entry.email }
                                    .ifBlank { bi("Tap to enter grade", "اضغط لإدخال الدرجة") }
                            }

                            val openEditor: () -> Unit = {
                                editingTarget = item
                                courseworkInput = grade?.let { formatScoreCompact(it.courseworkScore) }.orEmpty()
                                finalInput = grade?.let { formatScoreCompact(it.finalScore) }.orEmpty()
                                gradeError = null
                            }

                            SguEntityCard(
                                title = studentName,
                                subtitle = subtitle,
                                onClick = if (!uiState.isOffline) openEditor else null,
                                trailing = {
                                    if (grade != null) {
                                        GradeStatusBadge(status = grade.status)
                                    } else {
                                        SguTagChip(
                                            text = bi("Not graded", "لم تُرصد"),
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                actions = if (!uiState.isOffline) {
                                    {
                                        SguIconButton(
                                            onClick = openEditor,
                                            icon = Icons.Default.Edit,
                                            contentDescription = bi("Enter or edit grade", "إدخال أو تعديل الدرجة"),
                                            enabled = !academicUiState.isMutating,
                                        )
                                        if (grade != null && !isPublished) {
                                            SguIconButton(
                                                onClick = { academicViewModel.publishGrade(grade.id) },
                                                icon = Icons.Default.Publish,
                                                contentDescription = bi("Publish grade", "نشر الدرجة"),
                                                enabled = !academicUiState.isMutating,
                                                tint = semantic.success,
                                            )
                                        }
                                    }
                                } else null,
                            )
                        }
                    }
                } else {
                    item(key = "empty_instructor_courses") {
                        when {
                            uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No courses assigned", "لا توجد مقررات مسندة لك"),
                                description = bi("Pull down to refresh your assigned courses.", "اسحب للأسفل لتحديث مقرراتك المسندة."),
                            )
                        }
                    }
                }
            } else {
                item(key = "search_courses") {
                    SguSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = bi("Search my courses...", "ابحث في مقرراتي..."),
                    )
                }
                if (filteredCourses.isEmpty()) {
                    item(key = "empty_courses") {
                        when {
                            courses.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No courses assigned", "لا توجد مقررات مسندة لك"),
                                description = bi("Pull down to refresh your courses.", "اسحب للأسفل لتحديث المقررات."),
                            )
                        }
                    }
                } else {
                    val rows = filteredCourses.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                        ) {
                            pair.forEach { course ->
                                CourseGridCard(
                                    code = course.code,
                                    title = if (uiState.isArabic) course.nameAr else course.nameEn,
                                    subtitle = bi(
                                        "${course.enrolledCount} students",
                                        "${course.enrolledCount} طالب",
                                    ),
                                    badge = bi("${course.credits} cr", "${course.credits} س"),
                                    onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        val target = editingTarget
        val course = activeCourse
        if (target != null && course != null) {
            val studentDisplayName = if (uiState.isArabic) target.entry.nameAr else target.entry.nameEn
            val cwVal = if (courseworkInput.isBlank()) 0.0 else courseworkInput.toDoubleOrNull()
            val fnVal = if (finalInput.isBlank()) 0.0 else finalInput.toDoubleOrNull()
            val validInputs = cwVal != null && fnVal != null &&
                cwVal in 0.0..40.0 && fnVal in 0.0..60.0 &&
                (courseworkInput.isNotBlank() || finalInput.isNotBlank())
            val computedTotal = if (validInputs) (cwVal!! + fnVal!!).coerceIn(0.0, 100.0) else null
            val previewLetter = computedTotal?.let { SguRepository.scoreToLetterGrade(it) }
            val previewPoints = previewLetter?.let { SguRepository.letterToGradePoints(it) }

            val errCwRange = bi("Coursework must be between 0 and 40.", "أعمال السنة يجب أن تكون بين 0 و 40.")
            val errFnRange = bi("Final exam must be between 0 and 60.", "الامتحان النهائي يجب أن يكون بين 0 و 60.")
            val errEmpty = bi("Enter coursework or final exam score.", "أدخل درجة أعمال السنة أو الامتحان النهائي.")
            val errSaveFailed = bi("Could not save the grade. Try again.", "تعذّر حفظ الدرجة، حاول مجدداً.")

            fun submitGrade(publishNow: Boolean) {
                when {
                    courseworkInput.isBlank() && finalInput.isBlank() -> gradeError = errEmpty
                    cwVal == null || cwVal < 0.0 || cwVal > 40.0 -> gradeError = errCwRange
                    fnVal == null || fnVal < 0.0 || fnVal > 60.0 -> gradeError = errFnRange
                    else -> {
                        gradeError = null
                        val total = (cwVal + fnVal).coerceIn(0.0, 100.0)
                        academicViewModel.createGrade(
                            courseId = course.id,
                            studentId = target.entry.studentId,
                            numericScore = total,
                            publishNow = publishNow,
                            courseworkScore = cwVal,
                            finalScore = fnVal,
                        ) { ok ->
                            if (ok) {
                                editingTarget = null
                                courseworkInput = ""
                                finalInput = ""
                            } else {
                                gradeError = errSaveFailed
                            }
                        }
                    }
                }
            }

            SguBottomSheet(
                onDismissRequest = {
                    if (!academicUiState.isMutating) {
                        editingTarget = null
                        gradeError = null
                    }
                },
                title = bi("Enter Grade", "رصد الدرجة"),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                ) {
                    Text(
                        text = studentDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = buildString {
                            append("${course.code} — ${if (uiState.isArabic) course.nameAr else course.nameEn}")
                            if (target.entry.studentNumber.isNotBlank()) {
                                append(" • ${target.entry.studentNumber}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                    ) {
                        SguTextField(
                            value = courseworkInput,
                            onValueChange = { input ->
                                courseworkInput = input.filter { it.isDigit() || it == '.' }
                                gradeError = null
                            },
                            label = bi("Coursework (0–40)", "أعمال السنة (0–40)"),
                            placeholder = "0 - 40",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !academicUiState.isMutating,
                            modifier = Modifier.weight(1f),
                        )
                        SguTextField(
                            value = finalInput,
                            onValueChange = { input ->
                                finalInput = input.filter { it.isDigit() || it == '.' }
                                gradeError = null
                            },
                            label = bi("Final Exam (0–60)", "النهائي (0–60)"),
                            placeholder = "0 - 60",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            enabled = !academicUiState.isMutating,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    gradeError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    if (computedTotal != null && previewLetter != null && previewPoints != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bi(
                                    "Total: ${formatScoreCompact(computedTotal)} / 100",
                                    "الإجمالي: ${formatScoreCompact(computedTotal)} / 100",
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            SguTagChip(
                                text = "$previewLetter • ${String.format(Locale.US, "%.2f", previewPoints)} GPA",
                                containerColor = semantic.successContainer,
                                contentColor = semantic.onSuccessContainer,
                            )
                        }
                    }

                    Spacer(Modifier.height(SguSpacing.xs))

                    SguPrimaryButton(
                        text = bi("Save & Publish", "حفظ ونشر الدرجة"),
                        onClick = { submitGrade(publishNow = true) },
                        enabled = !academicUiState.isMutating,
                        loading = academicUiState.isMutating,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    SguOutlinedButton(
                        text = bi("Save as Draft", "حفظ كمسودة"),
                        onClick = { submitGrade(publishNow = false) },
                        enabled = !academicUiState.isMutating,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
    }
}
