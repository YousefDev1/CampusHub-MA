package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.domain.academic.AcademicGradingRules
import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.features.admin.AdminViewModel
import com.sgu.app.features.announcements.AnnouncementsViewModel
import com.sgu.app.features.services.ServicesViewModel
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmDialog
import com.sgu.app.core.designsystem.components.feedback.SguInputDialog
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.features.auth.InlineFeedbackBanner
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import kotlinx.coroutines.delay

/**
 * Backend-backed CRUD workspace for all non-student roles with unified mutation
 * feedback banners, pull-to-refresh, and role-specific action sets.
 */
@Composable
fun RoleCrudWorkspaceScreen(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsViewModel = viewModel(),
) {
    val academicUiState by academicViewModel.uiState.collectAsStateWithLifecycle()
    val servicesUiState by servicesViewModel.uiState.collectAsStateWithLifecycle()
    val adminUiState by adminViewModel.uiState.collectAsStateWithLifecycle()
    val commUiState by communicationViewModel.uiState.collectAsStateWithLifecycle()

    val isMutating = academicUiState.isMutating ||
        servicesUiState.isMutating ||
        adminUiState.isMutating ||
        commUiState.isMutating

    val activeBanner = remember(adminUiState, academicUiState, servicesUiState, commUiState) {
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
            servicesUiState.bannerMessageEn != null -> BannerPayload(
                en = servicesUiState.bannerMessageEn!!,
                ar = servicesUiState.bannerMessageAr ?: servicesUiState.bannerMessageEn!!,
                isError = servicesUiState.isBannerError,
                onClear = servicesViewModel::clearBanner,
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
                UserRole.TEACHING_ASSISTANT -> InstructorSimpleCrudContent(
                    appState = appState,
                    uiState = uiState,
                    academicViewModel = academicViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.STAFF_STUDENT_AFFAIRS -> StudentAffairsSimpleCrudContent(
                    appState = appState,
                    uiState = uiState,
                    servicesViewModel = servicesViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.STAFF_ACADEMIC_AFFAIRS -> AcademicAffairsSimpleCrudContent(
                    appState = appState,
                    uiState = uiState,
                    academicViewModel = academicViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.STAFF_DEPT_HEAD -> DeptHeadSimpleCrudContent(
                    appState = appState,
                    uiState = uiState,
                    academicViewModel = academicViewModel,
                    modifier = Modifier.fillMaxSize(),
                )
                UserRole.STAFF_SUPPORT -> SupportSimpleCrudContent(
                    appState = appState,
                    uiState = uiState,
                    servicesViewModel = servicesViewModel,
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

// ----------------------------------------------------------------------------
// 2. INSTRUCTOR / TA: Courses & Grades CRUD
// ----------------------------------------------------------------------------
@Composable
private fun InstructorSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    academicViewModel: AcademicViewModel,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    // 0=All Grades, 1=Draft, 2=Submitted, 3=Courses
    var selectedTab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showAddGrade by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<StudentGradeRow?>(null) }
    var pendingBatchSubmitCourse by remember { mutableStateOf<Pair<String, String>?>(null) }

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

    val draftCoursePair = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows
            .firstOrNull { it.status == GradeStatus.DRAFT }
            ?.let { it.courseId to it.courseCode }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        floatingActionButton = {
            if (selectedTab != 3) {
                FloatingActionButton(
                    shape = RectangleShape,
                    containerColor = SguSurfaceTheme.colors.iconAccent,
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                    onClick = { showAddGrade = true },
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = bi("Add grade", "إضافة درجة"))
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = SguSpacing.md,
                end = SguSpacing.md,
                top = SguSpacing.md,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
        ) {
            item(key = "title") {
                Text(
                    text = bi("Courses & Grades", "المقررات والدرجات"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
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
                        bi("Courses (${uiState.data.courses.size})", "المقررات (${uiState.data.courses.size})")
                    ),
                    selectedIndex = selectedTab,
                    onSelected = { selectedTab = it; query = "" }
                )
            }
            item(key = "search") {
                SguSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = bi("Search student or course...", "ابحث بالطالب أو المقرر...")
                )
            }
            if (selectedTab in 0..1 && draftCoursePair != null) {
                item(key = "batch_submit") {
                    val (cid, cCode) = draftCoursePair
                    SguOutlinedButton(
                        text = bi(
                            "Submit All $cCode Draft Grades",
                            "إرسال كل مسودات $cCode للاعتماد"
                        ),
                        onClick = { pendingBatchSubmitCourse = cid to cCode },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (selectedTab == 3) {
                if (filteredCourses.isEmpty()) {
                    item(key = "empty_courses") {
                        when {
                            uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No courses assigned", "لا توجد مقررات مسجلة"),
                                description = bi("Pull down to refresh your courses.", "اسحب للتحديث.")
                            )
                        }
                    }
                } else {
                    items(filteredCourses, key = { it.id }) { course ->
                        SguEntityCard(
                            title = "${course.code} — ${if (uiState.isArabic) course.nameAr else course.nameEn}",
                            subtitle = bi(
                                "${course.enrolledCount} enrolled • ${course.credits} credits",
                                "${course.enrolledCount} طالب • ${course.credits} ساعات"
                            ),
                            onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) }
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
                            description = bi("Tap + to record a grade or pull down to refresh.", "اضغط + لرصد درجة أو اسحب للتحديث.")
                        )
                    }
                }
            } else {
                items(filteredGrades, key = { it.id }) { row ->
                    SguEntityCard(
                        title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                        subtitle = "${row.totalScore.toInt()}/${row.maxScore.toInt()} (${row.letterGrade})",
                        trailing = { GradeStatusBadge(status = row.status) },
                        actions = if (row.status == GradeStatus.DRAFT) {
                            {
                                TextButton(onClick = { editingRow = row }) {
                                    Text(bi("Edit Score", "تعديل الدرجة"))
                                }
                                TextButton(onClick = { academicViewModel.submitGradeForApproval(row.id) }) {
                                    Text(bi("Submit", "إرسال"))
                                }
                            }
                        } else null
                    )
                }
            }
        }
    }

    if (showAddGrade) {
        RecordGradeDialog(
            uiState = uiState,
            onSave = { courseId, studentId, score ->
                academicViewModel.createGrade(courseId, studentId, score)
                showAddGrade = false
            },
            onDismiss = { showAddGrade = false }
        )
    }

    editingRow?.let { row ->
        var newScoreText by remember(row.id) { mutableStateOf(row.totalScore.toInt().toString()) }
        val parsed = newScoreText.toDoubleOrNull()
        val previewLetter = parsed?.takeIf { it in 0.0..100.0 }?.let { AcademicGradingRules.scoreToLetterGrade(it) }
        SguInputDialog(
            title = bi("Edit Score — ${row.studentNameEn}", "تعديل الدرجة — ${row.studentNameAr}"),
            value = newScoreText,
            onValueChange = { newScoreText = it },
            label = if (previewLetter != null) {
                bi("Score 0–100 (Letter: $previewLetter)", "الدرجة 0–100 (التقدير: $previewLetter)")
            } else {
                bi("Score (0–100)", "الدرجة (0–100)")
            },
            confirmLabel = bi("Update", "تحديث"),
            singleLine = true,
            confirmEnabled = parsed != null && parsed in 0.0..100.0,
            onConfirm = {
                academicViewModel.instructorUpdateGrade(row.id, parsed!!)
                editingRow = null
            },
            onDismiss = { editingRow = null }
        )
    }

    pendingBatchSubmitCourse?.let { (courseId, courseCode) ->
        SguConfirmDialog(
            title = bi("Submit All Drafts", "إرسال كل المسودات"),
            message = bi(
                "Submit all draft grades for $courseCode to Department Head for approval?",
                "إرسال جميع مسودات الدرجات لمقرر $courseCode إلى رئيس القسم للاعتماد؟"
            ),
            confirmLabel = bi("Submit All", "إرسال الكل"),
            onConfirm = {
                academicViewModel.batchUpdateGrades(courseId, GradeStatus.SUBMITTED)
                pendingBatchSubmitCourse = null
            },
            onDismiss = { pendingBatchSubmitCourse = null }
        )
    }
}

private data class StudentChoice(
    val id: String,
    val label: String,
)

@Composable
private fun RecordGradeDialog(
    uiState: SguUiState,
    onSave: (courseId: String, studentId: String, score: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    val courses = uiState.data.courses
    var selectedCourse by remember { mutableStateOf<Course?>(courses.firstOrNull()) }
    var manualCourseId by remember { mutableStateOf(courses.firstOrNull()?.id.orEmpty()) }
    val activeCourseId = selectedCourse?.id ?: manualCourseId.trim()

    val enrolledChoices = remember(uiState.data.enrollmentRecords, uiState.data.courseStudents, activeCourseId, uiState.isArabic) {
        val fromEnrollments = uiState.data.enrollmentRecords
            .filter { activeCourseId.isBlank() || it.courseId == activeCourseId || it.courseCode == selectedCourse?.code }
            .distinctBy { it.studentId }
            .map {
                val name = if (uiState.isArabic) it.studentNameAr else it.studentNameEn
                StudentChoice(it.studentId, "$name (${it.studentId})")
            }
        if (fromEnrollments.isNotEmpty()) fromEnrollments
        else uiState.data.courseStudents.map {
            val name = if (uiState.isArabic) it.nameAr else it.nameEn
            StudentChoice(it.id, "$name (${it.universityId.ifBlank { it.id }})")
        }
    }

    var selectedStudent by remember(activeCourseId) { mutableStateOf(enrolledChoices.firstOrNull()) }
    var manualStudentId by remember(activeCourseId) { mutableStateOf(enrolledChoices.firstOrNull()?.id.orEmpty()) }
    var scoreText by remember { mutableStateOf("") }

    val resolvedStudentId = selectedStudent?.id ?: manualStudentId.trim()
    val parsedScore = scoreText.toDoubleOrNull()
    val previewLetter = parsedScore?.takeIf { it in 0.0..100.0 }?.let { AcademicGradingRules.scoreToLetterGrade(it) }

    SguConfirmDialog(
        title = bi("Record Grade", "رصد درجة"),
        confirmLabel = bi("Save Draft", "حفظ كمسودة"),
        confirmEnabled = activeCourseId.isNotBlank() && resolvedStudentId.isNotBlank() &&
            parsedScore != null && parsedScore in 0.0..100.0,
        onConfirm = { onSave(activeCourseId, resolvedStudentId, parsedScore!!) },
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (courses.isNotEmpty()) {
                SguDropdownField(
                    label = bi("Course", "المقرر"),
                    options = courses,
                    selectedOption = selectedCourse,
                    onOptionSelected = { selectedCourse = it },
                    optionLabel = { "${it.code} — ${if (uiState.isArabic) it.nameAr else it.nameEn}" }
                )
            } else {
                SguTextField(value = manualCourseId, onValueChange = { manualCourseId = it }, label = bi("Course ID", "رقم المقرر"))
            }

            if (enrolledChoices.isNotEmpty()) {
                SguDropdownField(
                    label = bi("Student", "الطالب"),
                    options = enrolledChoices,
                    selectedOption = selectedStudent,
                    onOptionSelected = {
                        selectedStudent = it
                        manualStudentId = it.id
                    },
                    optionLabel = { it.label }
                )
            } else {
                SguTextField(value = manualStudentId, onValueChange = { manualStudentId = it }, label = bi("Student ID", "رقم الطالب"))
            }

            SguTextField(
                value = scoreText,
                onValueChange = { scoreText = it },
                label = if (previewLetter != null) {
                    bi("Score 0–100 ($previewLetter)", "الدرجة 0–100 ($previewLetter)")
                } else {
                    bi("Score (0–100)", "الدرجة (0–100)")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        }
    }
}
