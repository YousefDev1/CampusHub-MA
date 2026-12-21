package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.GradeStatus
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

/**
 * View-only operational workspace for non-student roles (except Instructor Attendance).
 */
@Composable
fun RoleCrudWorkspaceScreen(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsViewModel = viewModel(),
) {
    val academicUiState by academicViewModel.uiState.collectAsStateWithLifecycle()
    val adminUiState by adminViewModel.uiState.collectAsStateWithLifecycle()
    val commUiState by communicationViewModel.uiState.collectAsStateWithLifecycle()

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
            delay(4000L)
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
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.TEACHING_ASSISTANT -> InstructorViewOnlyContent(
                    appState = appState,
                    uiState = uiState,
                    academicViewModel = academicViewModel,
                    academicUiState = academicUiState,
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

@Composable
private fun InstructorViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    academicViewModel: AcademicViewModel,
    academicUiState: AcademicUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    // 0=All Grades, 1=Draft, 2=Submitted, 3=Courses
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    var showGradeSheet by remember { mutableStateOf(false) }
    var gradeCourse by remember { mutableStateOf<Course?>(null) }
    var gradeStudent by remember { mutableStateOf<GradeRosterEntry?>(null) }
    var gradeScore by remember { mutableStateOf("") }
    var gradeError by remember { mutableStateOf<String?>(null) }

    val filteredGrades = remember(uiState.data.studentGradeRows, selectedTab, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.studentGradeRows.filter { row ->
            val statusMatch = when (selectedTab) {
                1 -> row.status == GradeStatus.DRAFT
                2 -> row.status == GradeStatus.SUBMITTED || row.status == GradeStatus.APPROVED
                else -> true
            }
            val textMatch = q.isEmpty() ||
                row.courseCode.lowercase().contains(q) ||
                row.studentNameEn.lowercase().contains(q) ||
                row.studentNameAr.contains(trimmed) ||
                row.studentId.lowercase().contains(q) ||
                row.letterGrade.lowercase().contains(q)
            statusMatch && textMatch
        }
    }

    val filteredCourses = remember(uiState.data.courses, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.courses
        else uiState.data.courses.filter {
            it.code.lowercase().contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.nameAr.contains(trimmed)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.md,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Courses & Grades", "المقررات والدرجات"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        item(key = "enter_grade") {
            SguPrimaryButton(
                text = bi("Enter Grade", "إدخال درجة"),
                onClick = { showGradeSheet = true },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") { OfflineBanner() }
        }
        item(key = "tabs") {
            SguFilterChipRow(
                options = listOf(
                    bi("All (${uiState.data.studentGradeRows.size})", "الكل (${uiState.data.studentGradeRows.size})"),
                    bi("Draft (${uiState.data.studentGradeRows.count { it.status == GradeStatus.DRAFT }})", "مسودة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.DRAFT }})"),
                    bi("Submitted", "مُقدّمة"),
                    bi("Courses (${uiState.data.courses.size})", "المقررات (${uiState.data.courses.size})"),
                ),
                selectedIndex = selectedTab,
                onSelected = { selectedTab = it; query = "" },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search student or course...", "ابحث بالطالب أو المقرر..."),
            )
        }

        if (selectedTab == 3) {
            if (filteredCourses.isEmpty()) {
                item(key = "empty_courses") {
                    when {
                        uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                        uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                        else -> EmptyStateView(
                            title = bi("No courses assigned", "لا توجد مقررات مسجلة"),
                            description = bi("Pull down to refresh your courses.", "اسحب للأسفل لتحديث المقررات."),
                        )
                    }
                }
            } else {
                items(filteredCourses, key = { it.id }) { course ->
                    SguEntityCard(
                        title = "${course.code} — ${if (uiState.isArabic) course.nameAr else course.nameEn}",
                        subtitle = bi(
                            "${course.enrolledCount} enrolled • ${course.credits} credits",
                            "${course.enrolledCount} طالب • ${course.credits} ساعات",
                        ),
                        onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                    )
                }
            }
        } else if (filteredGrades.isEmpty()) {
            item(key = "empty_grades") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No grade records found", "لا توجد سجلات درجات"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            }
        } else {
            items(filteredGrades, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()}/${row.maxScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                )
            }
        }
    }

    if (showGradeSheet) {
        val roster = gradeCourse?.let { academicUiState.rosterByCourse[it.id] }.orEmpty()
        val isLoadingRoster = gradeCourse?.let { it.id in academicUiState.loadingRosterCourseIds } == true
        val errSelectCourse = bi("Select a course.", "اختر المقرر.")
        val errSelectStudent = bi("Select a student.", "اختر الطالب.")
        val errScoreRange = bi("Enter a score between 0 and 100.", "أدخل درجة بين 0 و 100.")
        val errSaveFailed = bi("Could not save the grade.", "تعذّر حفظ الدرجة.")
        SguBottomSheet(
            onDismissRequest = {
                if (!academicUiState.isMutating) {
                    showGradeSheet = false
                    gradeError = null
                }
            },
            title = bi("Enter Grade", "إدخال درجة"),
        ) {
            SguDropdownField(
                label = bi("Course", "المقرر"),
                options = uiState.data.courses,
                selectedOption = gradeCourse,
                onOptionSelected = { course ->
                    gradeCourse = course
                    gradeStudent = null
                    gradeError = null
                    academicViewModel.loadOfferingRoster(course.id)
                },
                optionLabel = { "${it.code} — ${if (uiState.isArabic) it.nameAr else it.nameEn}" },
            )
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = bi("Student", "الطالب"),
                options = roster,
                selectedOption = gradeStudent,
                onOptionSelected = { gradeStudent = it; gradeError = null },
                optionLabel = { if (uiState.isArabic) it.nameAr else it.nameEn },
                enabled = gradeCourse != null && !isLoadingRoster && roster.isNotEmpty(),
                placeholder = when {
                    gradeCourse == null -> bi("Select a course first", "اختر المقرر أولاً")
                    isLoadingRoster -> bi("Loading students...", "جارٍ تحميل الطلاب...")
                    roster.isEmpty() -> bi("No students found", "لا يوجد طلاب")
                    else -> bi("Select a student", "اختر الطالب")
                },
            )
            Spacer(Modifier.height(SguSpacing.sm))
            SguTextField(
                value = gradeScore,
                onValueChange = { input ->
                    gradeScore = input.filter { it.isDigit() || it == '.' }
                    gradeError = null
                },
                label = bi("Score (0-100)", "الدرجة (0-100)"),
                placeholder = "0 - 100",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                errorText = gradeError,
                enabled = !academicUiState.isMutating,
            )
            Spacer(Modifier.height(SguSpacing.md))
            SguPrimaryButton(
                text = bi("Save Grade", "حفظ الدرجة"),
                onClick = {
                    val score = gradeScore.toDoubleOrNull()
                    val course = gradeCourse
                    val student = gradeStudent
                    when {
                        course == null -> gradeError = errSelectCourse
                        student == null -> gradeError = errSelectStudent
                        score == null || score < 0.0 || score > 100.0 -> gradeError = errScoreRange
                        else -> {
                            gradeError = null
                            academicViewModel.createGrade(course.id, student.studentId, score) { ok ->
                                if (ok) {
                                    showGradeSheet = false
                                    gradeCourse = null
                                    gradeStudent = null
                                    gradeScore = ""
                                } else {
                                    gradeError = errSaveFailed
                                }
                            }
                        }
                    }
                },
                enabled = !academicUiState.isMutating,
                loading = academicUiState.isMutating,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    }
}
