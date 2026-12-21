package com.sgu.app.features.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import com.sgu.app.core.designsystem.components.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.*
import com.sgu.app.features.academic.*
import com.sgu.app.features.announcements.AnnouncementsViewModel
import com.sgu.app.features.auth.InlineFeedbackBanner
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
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

    // 0 = Grade Entry (coursework-only 0..40), 1 = My Courses
    val selectedTab = (fixedSectionTab ?: uiState.roleManageTab).coerceIn(0, 1)
    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var visibleRosterCount by remember(selectedCourseId, query) { mutableStateOf(10) }
    var visibleCourseCount by remember(query) { mutableStateOf(6) }

    // Grade entry sheet state (Instructors enter coursework 0..40 only; final exam is locked)
    var editingTarget by remember { mutableStateOf<RosterGradeRow?>(null) }
    var courseworkInput by remember { mutableStateOf("") }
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
                        nameAr = row.studentNameAr.ifBlank { "Student" },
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
                    "Grade Entry"
                } else {
                    "My Courses"
                },
                subtitle = if (selectedTab == 0) {
                    "Coursework entry (0–40)"
                } else {
                    "Assigned courses & materials"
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
                            "Gradebook",
                            "Courses (${courses.size})",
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
                                        text = "$totalStudents students • $gradedCount graded • $publishedCount published",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Coursework only (0–40). Final exam scores cannot be edited by instructors.",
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
                            placeholder = "Search student by name or ID...",
                        )
                    }

                    if (isLoadingRoster && combinedRosterRows.isEmpty()) {
                    } else if (combinedRosterRows.isEmpty()) {
                        item(key = "roster_empty") {
                            if (uiState.isOffline && query.isBlank()) {
                                OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            } else {
                                EmptyStateView(
                                    title = "No enrolled students",
                                    description = "No students were found in this course.",
                                )
                            }
                        }
                    } else {
                        val pagedRoster = combinedRosterRows.take(visibleRosterCount)
                        items(pagedRoster, key = { it.entry.studentId }) { item ->
                            val studentName = if (uiState.isArabic) item.entry.nameAr else item.entry.nameEn
                            val grade = item.existingGrade
                            val isPublished = grade?.status == GradeStatus.PUBLISHED
                            val subtitle = if (grade != null) {
                                val cw = formatScoreCompact(grade.courseworkScore)
                                if (grade.finalScore > 0.0) {
                                    val fn = formatScoreCompact(grade.finalScore)
                                    val tot = formatScoreCompact(grade.totalScore)
                                    "Coursework: $cw/40 • Final: $fn/60 • Total: $tot/100 (${grade.letterGrade})"
                                } else {
                                    "Coursework: $cw / 40"
                                }
                            } else {
                                item.entry.studentNumber.ifBlank { item.entry.email }
                                    .ifBlank { "Tap to enter coursework" }
                            }

                            val openEditor: () -> Unit = {
                                editingTarget = item
                                courseworkInput = grade?.let { formatScoreCompact(it.courseworkScore) }.orEmpty()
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
                                            text = "Not graded",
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
                                            contentDescription = "Edit coursework",
                                            enabled = !academicUiState.isMutating,
                                        )
                                        if (grade != null && !isPublished) {
                                            SguIconButton(
                                                onClick = { academicViewModel.publishGrade(grade.id) },
                                                icon = Icons.Default.Publish,
                                                contentDescription = "Publish grade",
                                                enabled = !academicUiState.isMutating,
                                                tint = semantic.success,
                                            )
                                        } else if (grade != null && isPublished) {
                                            SguIconButton(
                                                onClick = { academicViewModel.unpublishGrade(grade.id) },
                                                icon = Icons.Default.VisibilityOff,
                                                contentDescription = "Unpublish grade",
                                                enabled = !academicUiState.isMutating,
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                } else null,
                            )
                        }
                        item(key = "roster_pagination") {
                            PaginationFooter(
                                shownCount = pagedRoster.size,
                                totalCount = combinedRosterRows.size,
                                hasMore = pagedRoster.size < combinedRosterRows.size,
                                onLoadMore = { visibleRosterCount += 10 },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else {
                    item(key = "empty_instructor_courses") {
                        when {
                            uiState.isInitialOrRouteLoading -> Unit
                            uiState.isOffline -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = "No courses assigned",
                                description = "Pull down to refresh your assigned courses.",
                            )
                        }
                    }
                }
            } else {
                item(key = "search_courses") {
                    SguSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Search my courses...",
                    )
                }
                if (filteredCourses.isEmpty()) {
                    item(key = "empty_courses") {
                        when {
                            courses.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                            courses.isEmpty() && uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = "No courses assigned",
                                description = "Pull down to refresh your courses.",
                            )
                        }
                    }
                } else {
                    val pagedCourses = filteredCourses.take(visibleCourseCount)
                    val rows = pagedCourses.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                        ) {
                            pair.forEach { course ->
                                CourseGridCard(
                                    code = course.code,
                                    title = if (uiState.isArabic) course.nameAr else course.nameEn,
                                    subtitle = "${course.enrolledCount} students",
                                    badge = "${course.credits} cr",
                                    onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "courses_pagination") {
                        PaginationFooter(
                            shownCount = pagedCourses.size,
                            totalCount = filteredCourses.size,
                            hasMore = pagedCourses.size < filteredCourses.size,
                            onLoadMore = { visibleCourseCount += 6 },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        val target = editingTarget
        val course = activeCourse
        if (target != null && course != null) {
            val studentDisplayName = if (uiState.isArabic) target.entry.nameAr else target.entry.nameEn
            val existingGrade = target.existingGrade
            val existingFinal = existingGrade?.finalScore ?: 0.0
            val isCurrentlyPublished = existingGrade?.status == GradeStatus.PUBLISHED
            val cwVal = courseworkInput.toDoubleOrNull()
            val validInput = cwVal != null && cwVal in 0.0..40.0

            val errCwRange = "Coursework must be between 0 and 40."
            val errEmpty = "Enter coursework score (0–40)."
            val errSaveFailed = "Could not save coursework grade. Try again."

            fun submitGrade(publishNow: Boolean) {
                when {
                    courseworkInput.isBlank() -> gradeError = errEmpty
                    cwVal == null || cwVal < 0.0 || cwVal > 40.0 -> gradeError = errCwRange
                    else -> {
                        gradeError = null
                        academicViewModel.createGrade(
                            courseId = course.id,
                            studentId = target.entry.studentId,
                            numericScore = null,
                            publishNow = publishNow,
                            courseworkScore = cwVal,
                            finalScore = null,
                        ) { ok ->
                            if (ok) {
                                editingTarget = null
                                courseworkInput = ""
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
                title = "Coursework Grade",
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

                    SguTextField(
                        value = courseworkInput,
                        onValueChange = { input ->
                            courseworkInput = input.filter { it.isDigit() || it == '.' }
                            gradeError = null
                        },
                        label = "Coursework Score (0–40)",
                        placeholder = "0 - 40",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = !academicUiState.isMutating,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text(
                        text = if (existingFinal > 0.0) {
                            "Final exam score: ${formatScoreCompact(existingFinal)} / 60 (read-only)"
                        } else {
                            "Instructors can only add or edit coursework (0–40). Final exam is managed by administration."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    gradeError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    if (validInput) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Coursework: ${formatScoreCompact(cwVal!!)} / 40",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (existingFinal > 0.0) {
                                val previewTotal = (cwVal + existingFinal).coerceIn(0.0, 100.0)
                                val previewLetter = SguRepository.scoreToLetterGrade(previewTotal)
                                SguTagChip(
                                    text = "${formatScoreCompact(previewTotal)}/100 • $previewLetter",
                                    containerColor = semantic.successContainer,
                                    contentColor = semantic.onSuccessContainer,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(SguSpacing.xs))

                    SguPrimaryButton(
                        text = "Save & Publish",
                        onClick = { submitGrade(publishNow = true) },
                        enabled = !academicUiState.isMutating,
                        loading = academicUiState.isMutating,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    SguOutlinedButton(
                        text = "Save as Draft",
                        onClick = { submitGrade(publishNow = false) },
                        enabled = !academicUiState.isMutating,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (isCurrentlyPublished && existingGrade != null) {
                        SguOutlinedButton(
                            text = "Unpublish (Hide from student)",
                            onClick = {
                                academicViewModel.unpublishGrade(existingGrade.id) { ok ->
                                    if (ok) {
                                        editingTarget = null
                                        courseworkInput = ""
                                    }
                                }
                            },
                            enabled = !academicUiState.isMutating,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
    }
}
