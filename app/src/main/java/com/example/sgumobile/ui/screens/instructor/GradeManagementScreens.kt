package com.example.sgumobile.ui.screens.instructor

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sgumobile.data.CampusRepository
import com.example.sgumobile.model.Course
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.model.StudentGradeRow
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.SearchNoResultsView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import java.util.Locale

/**
 * Module D / E – Instructor Grade Management Overview:
 * - 4-state Grade Publication Status summary (Draft, Submitted, Approved, Published)
 * - Select course to enter/edit grades
 * - Batch submit draft grades with Grade Submission Confirmation dialog
 */
@Composable
fun GradeManagementScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val role = uiState.currentUser.role
    val isAllowed = role.canManageGrades
    var searchQuery by remember { mutableStateOf("") }
    var statusFilterIndex by remember { mutableIntStateOf(0) }
    var batchSubmitCourse by remember { mutableStateOf<Course?>(null) }

    val allRows = uiState.data.studentGradeRows
    val draftCount = allRows.count { it.status == GradeStatus.DRAFT }
    val submittedCount = allRows.count { it.status == GradeStatus.SUBMITTED }
    val approvedCount = allRows.count { it.status == GradeStatus.APPROVED }
    val publishedCount = allRows.count { it.status == GradeStatus.PUBLISHED }

    val filterOptions = listOf(
        bi("All", "الكل"),
        bi("Draft", "مسودة"),
        bi("Submitted", "مُرسل"),
        bi("Approved", "مُعتمد"),
        bi("Published", "منشور")
    )

    val filteredCourses = remember(uiState.data.courses, allRows, searchQuery, statusFilterIndex) {
        uiState.data.courses.filter { course ->
            val matchesQuery = searchQuery.isBlank() ||
                course.code.contains(searchQuery, ignoreCase = true) ||
                course.nameEn.contains(searchQuery, ignoreCase = true) ||
                course.nameAr.contains(searchQuery, ignoreCase = true)
            val rowsForCourse = allRows.filter { it.courseId == course.id }
            val matchesStatus = when (statusFilterIndex) {
                1 -> rowsForCourse.any { it.status == GradeStatus.DRAFT }
                2 -> rowsForCourse.any { it.status == GradeStatus.SUBMITTED }
                3 -> rowsForCourse.any { it.status == GradeStatus.APPROVED }
                4 -> rowsForCourse.any { it.status == GradeStatus.PUBLISHED }
                else -> true
            }
            matchesQuery && matchesStatus
        }
    }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Grade management", "إدارة الدرجات"),
        subtitle = bi("Fall 2026 grading & publication workflow", "رصد واعتماد ونشر درجات خريف ٢٠٢٦"),
        appState = appState,
        uiState = uiState,
        showBack = uiState.backStack.size > 1,
        actions = {
            if (role.canApproveGrades) {
                IconButton(
                    onClick = { appState.navigateTo(CampusRoute.GradeApprovalQueue) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = bi("Open approval queue", "فتح قائمة الاعتماد")
                    )
                }
            }
            if (role.canPublishGrades) {
                IconButton(
                    onClick = { appState.navigateTo(CampusRoute.GradePublishing) },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Publish,
                        contentDescription = bi("Open grade publishing", "فتح نشر الدرجات")
                    )
                }
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No gradebooks assigned", "لا توجد سجلات درجات مسندة"),
            emptyDescription = bi(
                "Courses assigned for grading will appear here.",
                "ستظهر المقررات المسندة لرصد الدرجات هنا."
            ),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = CampusSpacing.screenVertical + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    InlineBannerFeedback(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // 4-State Grade Publication Status Pipeline Summary
                item {
                    GradeWorkflowPipelineStrip(
                        draftCount = draftCount,
                        submittedCount = submittedCount,
                        approvedCount = approvedCount,
                        publishedCount = publishedCount
                    )
                }

                // Governance Shortcuts for Approvers / Publishers
                if (role.canApproveGrades || role.canPublishGrades) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (role.canApproveGrades) {
                                CampusSecondaryButton(
                                    text = bi("Approval queue ($submittedCount)", "الاعتماد ($submittedCount)"),
                                    onClick = { appState.navigateTo(CampusRoute.GradeApprovalQueue) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (role.canPublishGrades) {
                                CampusPrimaryButton(
                                    text = bi("Publishing ($approvedCount)", "النشر ($approvedCount)"),
                                    onClick = { appState.navigateTo(CampusRoute.GradePublishing) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Search & Status Filter
                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search courses by code or title...", "ابحث بكود أو اسم المقرر...")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = filterOptions,
                        selectedIndex = statusFilterIndex,
                        onSelected = { statusFilterIndex = it }
                    )
                }

                item {
                    InstructorSectionHeader(
                        title = bi("Select course to manage grades", "اختر مقرراً لإدارة الدرجات")
                    )
                }

                if (filteredCourses.isEmpty()) {
                    item {
                        SearchNoResultsView(
                            query = searchQuery.ifBlank { filterOptions[statusFilterIndex] },
                            onClearSearch = {
                                searchQuery = ""
                                statusFilterIndex = 0
                            }
                        )
                    }
                } else {
                    items(filteredCourses, key = { it.id }) { course ->
                        val rows = allRows.filter { it.courseId == course.id }
                        val courseDrafts = rows.count { it.status == GradeStatus.DRAFT }
                        val courseSubmitted = rows.count { it.status == GradeStatus.SUBMITTED }
                        val courseApproved = rows.count { it.status == GradeStatus.APPROVED }
                        val coursePublished = rows.count { it.status == GradeStatus.PUBLISHED }
                        val avg = if (rows.isNotEmpty()) rows.map { it.totalScore }.average() else 0.0

                        CampusCard(
                            variant = CampusCardVariant.Outlined,
                            onClick = { appState.navigateTo(CampusRoute.GradeEntry(course.id)) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CampusTagChip(text = course.code)
                                    Text(
                                        text = bi("${rows.size} graded rows", "${rows.size} سجل درجات"),
                                        style = CampusTextStyles.tabularLabel,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (rows.isNotEmpty()) {
                                    Text(
                                        text = bi(
                                            "Avg ${String.format(Locale.US, "%.1f", avg)}",
                                            "المتوسط ${String.format(Locale.US, "%.1f", avg)}"
                                        ),
                                        style = CampusTextStyles.tabularBody,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = bi(course.nameEn, course.nameAr),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi(
                                    "Instructor: ${course.instructorEn} · TA: ${course.taNameEn}",
                                    "المحاضر: ${course.instructorAr} · المعيد: ${course.taNameAr}"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            // Per-course 4-state badges
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (courseDrafts > 0) {
                                    WorkflowGradeBadge(status = GradeStatus.DRAFT)
                                }
                                if (courseSubmitted > 0) {
                                    WorkflowGradeBadge(status = GradeStatus.SUBMITTED)
                                }
                                if (courseApproved > 0) {
                                    WorkflowGradeBadge(status = GradeStatus.APPROVED)
                                }
                                if (coursePublished > 0) {
                                    WorkflowGradeBadge(status = GradeStatus.PUBLISHED)
                                }
                                if (rows.isEmpty()) {
                                    Text(
                                        text = bi("No grades entered yet", "لم يتم رصد درجات بعد"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusPrimaryButton(
                                    text = bi("Enter / edit grades", "إدخال / تعديل الدرجات"),
                                    onClick = { appState.navigateTo(CampusRoute.GradeEntry(course.id)) },
                                    modifier = Modifier.weight(1f)
                                )
                                if (courseDrafts > 0) {
                                    CampusOutlinedButton(
                                        text = bi("Submit ($courseDrafts)", "إرسال ($courseDrafts)"),
                                        onClick = { batchSubmitCourse = course },
                                        modifier = Modifier.weight(0.85f)
                                    )
                                }
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    batchSubmitCourse?.let { course ->
        val count = allRows.count { it.courseId == course.id && it.status == GradeStatus.DRAFT }
        CampusConfirmationDialog(
            title = bi("Submit draft grades for approval?", "إرسال مسودات الدرجات للاعتماد؟"),
            message = bi(
                "Submit $count draft grade record(s) for ${course.code} to the Department Head. You will not be able to edit submitted rows unless returned to Draft.",
                "سيتم إرسال $count سجل درجات كمسودة لمقرر ${course.code} إلى رئيس القسم للاعتماد."
            ),
            confirmLabel = bi("Submit grades", "إرسال الدرجات"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.submitCourseGradesBatch(course.id)
                batchSubmitCourse = null
            },
            onDismiss = { batchSubmitCourse = null }
        )
    }
}

/**
 * Module D / E – Instructor Grade Entry Screen:
 * - Course students grades list
 * - Inline Enter / Edit Grades sheet (`appState.updateStudentGrade`) with live total & letter calculation
 * - Grade Submission Confirmation dialog (`appState.submitGradeForApproval` / `appState.submitCourseGradesBatch`)
 */
@Composable
fun GradeEntryScreen(
    courseId: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val role = uiState.currentUser.role
    val isAllowed = role.canManageGrades
    val course = remember(courseId, uiState.data.courses) {
        uiState.data.courses.firstOrNull { it.id == courseId } ?: uiState.data.courses.firstOrNull()
    }
    val effectiveCourseId = course?.id ?: courseId

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableIntStateOf(0) }
    var editingRow by remember { mutableStateOf<StudentGradeRow?>(null) }
    var submitSingleRow by remember { mutableStateOf<StudentGradeRow?>(null) }
    var showBatchSubmitDialog by remember { mutableStateOf(false) }

    val courseRows = remember(uiState.data.studentGradeRows, effectiveCourseId) {
        uiState.data.studentGradeRows.filter { it.courseId == effectiveCourseId }
    }
    val draftCount = courseRows.count { it.status == GradeStatus.DRAFT }
    val submittedCount = courseRows.count { it.status == GradeStatus.SUBMITTED }
    val approvedCount = courseRows.count { it.status == GradeStatus.APPROVED }
    val publishedCount = courseRows.count { it.status == GradeStatus.PUBLISHED }

    val filterLabels = listOf(
        bi("All", "الكل"),
        bi("Draft", "مسودة"),
        bi("Submitted", "مُرسل"),
        bi("Approved", "مُعتمد"),
        bi("Published", "منشور")
    )

    val filteredRows = remember(courseRows, searchQuery, statusFilter) {
        courseRows.filter { row ->
            val matchesSearch = searchQuery.isBlank() ||
                row.studentNameEn.contains(searchQuery, ignoreCase = true) ||
                row.studentNameAr.contains(searchQuery, ignoreCase = true) ||
                row.studentId.contains(searchQuery, ignoreCase = true)
            val matchesStatus = when (statusFilter) {
                1 -> row.status == GradeStatus.DRAFT
                2 -> row.status == GradeStatus.SUBMITTED
                3 -> row.status == GradeStatus.APPROVED
                4 -> row.status == GradeStatus.PUBLISHED
                else -> true
            }
            matchesSearch && matchesStatus
        }
    }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = course?.let { "${it.code} · ${bi("Grade entry", "رصد الدرجات")}" }
            ?: bi("Grade entry", "رصد الدرجات"),
        subtitle = course?.let { bi(it.nameEn, it.nameAr) },
        appState = appState,
        uiState = uiState
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No student grade records", "لا توجد سجلات درجات لهذا المقرر"),
            emptyDescription = bi(
                "Grade rows for enrolled students will appear here.",
                "ستظهر صفوف درجات الطلاب المسجلين هنا."
            ),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = CampusSpacing.screenVertical + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    InlineBannerFeedback(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                item {
                    GradeWorkflowPipelineStrip(
                        draftCount = draftCount,
                        submittedCount = submittedCount,
                        approvedCount = approvedCount,
                        publishedCount = publishedCount
                    )
                }

                if (draftCount > 0) {
                    item {
                        GlassSurface(
                            intensity = GlassIntensity.Thick,
                            shape = GlassShapes.card,
                            elevation = GlassElevation.card,
                            accentGlow = MaterialTheme.colorScheme.primary
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = bi(
                                        "$draftCount draft grade(s) ready for Department Head review",
                                        "$draftCount درجة مسودة جاهزة للإرسال إلى رئيس القسم"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GlassTheme.colors.textSecondary
                                )
                                CampusPrimaryButton(
                                    text = bi("Submit all drafts for approval ($draftCount)", "إرسال جميع المسودات للاعتماد ($draftCount)"),
                                    onClick = { showBatchSubmitDialog = true },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ScheduleSend,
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

                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search student name or ID...", "ابحث باسم الطالب أو الرقم الجامعي...")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = filterLabels,
                        selectedIndex = statusFilter,
                        onSelected = { statusFilter = it }
                    )
                }

                if (filteredRows.isEmpty()) {
                    item {
                        if (courseRows.isEmpty()) {
                            EmptyStateView(
                                title = bi("No grade rows in this course", "لا توجد درجات مرصودة لهذا المقرر"),
                                description = bi(
                                    "Switch to another course from Grade Management to view active gradebooks.",
                                    "انتقل لمقرر آخر من إدارة الدرجات لعرض سجلات الدرجات النشطة."
                                )
                            )
                        } else {
                            SearchNoResultsView(
                                query = searchQuery.ifBlank { filterLabels[statusFilter] },
                                onClearSearch = {
                                    searchQuery = ""
                                    statusFilter = 0
                                }
                            )
                        }
                    }
                } else {
                    items(filteredRows, key = { it.id }) { row ->
                        val canEdit = row.status != GradeStatus.PUBLISHED || role == UserRole.ADMIN
                        StudentGradeEntryCard(
                            row = row,
                            canEdit = canEdit,
                            canSubmit = row.status == GradeStatus.DRAFT,
                            onEditClick = { editingRow = row },
                            onSubmitClick = { submitSingleRow = row }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    // Enter / Edit Grades Modal Sheet
    editingRow?.let { target ->
        EditStudentGradeModalSheet(
            row = target,
            isArabic = uiState.isArabic,
            onDismiss = { editingRow = null },
            onSave = { midterm, coursework, finalScore ->
                appState.updateStudentGrade(target.id, midterm, coursework, finalScore)
                editingRow = null
            }
        )
    }

    // Single Grade Submission Confirmation Dialog
    submitSingleRow?.let { target ->
        CampusConfirmationDialog(
            title = bi("Submit grade for approval?", "إرسال الدرجة للاعتماد؟"),
            message = bi(
                "Submit ${target.studentNameEn}'s grade (${String.format(Locale.US, "%.1f", target.totalScore)} / ${target.maxScore.toInt()}, ${target.letterGrade}) for ${target.courseCode} to the Department Head.",
                "إرسال درجة ${target.studentNameAr} (${String.format(Locale.US, "%.1f", target.totalScore)} / ${target.maxScore.toInt()}، ${target.letterGrade}) لمقرر ${target.courseCode} إلى رئيس القسم."
            ),
            confirmLabel = bi("Submit grade", "إرسال الدرجة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.submitGradeForApproval(target.id)
                submitSingleRow = null
            },
            onDismiss = { submitSingleRow = null }
        )
    }

    // Batch Grade Submission Confirmation Dialog
    if (showBatchSubmitDialog) {
        CampusConfirmationDialog(
            title = bi("Submit $draftCount draft grades?", "إرسال $draftCount مسودات درجات؟"),
            message = bi(
                "All $draftCount Draft grades for ${course?.code ?: effectiveCourseId} will move to Submitted status for Department Head review.",
                "ستنتقل جميع المسودات ($draftCount) لمقرر ${course?.code ?: effectiveCourseId} إلى حالة مُرسل لمراجعة رئيس القسم."
            ),
            confirmLabel = bi("Submit all drafts", "إرسال جميع المسودات"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.submitCourseGradesBatch(effectiveCourseId)
                showBatchSubmitDialog = false
            },
            onDismiss = { showBatchSubmitDialog = false }
        )
    }
}

@Composable
private fun StudentGradeEntryCard(
    row: StudentGradeRow,
    canEdit: Boolean,
    canSubmit: Boolean,
    onEditClick: () -> Unit,
    onSubmitClick: () -> Unit
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(row.studentNameEn, row.studentNameAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${row.studentId} · ${bi(row.assessmentNameEn, row.assessmentNameAr)}",
                    style = CampusTextStyles.tabularLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            WorkflowGradeBadge(status = row.status)
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScoreMiniMetric(label = bi("Midterm", "منتصف"), value = formatScore(row.midtermScore))
            ScoreMiniMetric(label = bi("Work", "أعمال"), value = formatScore(row.courseworkScore))
            ScoreMiniMetric(label = bi("Final", "نهائي"), value = formatScore(row.finalScore))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = row.letterGrade,
                        style = CampusTextStyles.tabularMetric.copy(fontSize = 18.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${formatScore(row.totalScore)}/${row.maxScore.toInt()}",
                        style = CampusTextStyles.tabularLabel,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = bi(
                "Updated ${row.updatedAt} by ${row.lastModifiedByEn}",
                "آخر تحديث ${row.updatedAt} بواسطة ${row.lastModifiedByAr}"
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (canEdit || canSubmit) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (canEdit) {
                    CampusOutlinedButton(
                        text = bi("Edit scores", "تعديل الدرجات"),
                        onClick = onEditClick,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (canSubmit) {
                    CampusPrimaryButton(
                        text = bi("Submit", "إرسال للاعتماد"),
                        onClick = onSubmitClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ScoreMiniMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = CampusTextStyles.tabularBody.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EditStudentGradeModalSheet(
    row: StudentGradeRow,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSave: (midterm: Double, coursework: Double, finalScore: Double) -> Unit
) {
    var midtermText by remember(row.id) { mutableStateOf(formatScore(row.midtermScore)) }
    var courseworkText by remember(row.id) { mutableStateOf(formatScore(row.courseworkScore)) }
    var finalText by remember(row.id) { mutableStateOf(formatScore(row.finalScore)) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val previewMidterm = midtermText.toDoubleOrNull() ?: 0.0
    val previewCoursework = courseworkText.toDoubleOrNull() ?: 0.0
    val previewFinal = finalText.toDoubleOrNull() ?: 0.0
    val previewTotal = (previewMidterm + previewCoursework + previewFinal).coerceIn(0.0, row.maxScore)
    val previewLetter = CampusRepository.scoreToLetterGrade((previewTotal / row.maxScore) * 100.0)

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Enter / edit student grades", "إدخال / تعديل درجات الطالب")
    ) {
        Text(
            text = "${bi(row.studentNameEn, row.studentNameAr)} (${row.studentId})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "${row.courseCode} · ${bi(row.assessmentNameEn, row.assessmentNameAr)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CampusTextField(
                value = midtermText,
                onValueChange = {
                    midtermText = it
                    validationError = null
                },
                label = bi("Midterm /30", "منتصف /30"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            CampusTextField(
                value = courseworkText,
                onValueChange = {
                    courseworkText = it
                    validationError = null
                },
                label = bi("Work /30", "أعمال /30"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            CampusTextField(
                value = finalText,
                onValueChange = {
                    finalText = it
                    validationError = null
                },
                label = bi("Final /40", "نهائي /40"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
        }
        if (validationError != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = validationError!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        CampusCard(variant = CampusCardVariant.Tonal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("Calculated total & letter", "المجموع والتقدير المحسوب"),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${formatScore(previewTotal)} / ${row.maxScore.toInt()}  ($previewLetter)",
                    style = CampusTextStyles.tabularMetric,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(
                text = bi("Cancel", "إلغاء"),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            CampusPrimaryButton(
                text = bi("Save draft grade", "حفظ الدرجة"),
                onClick = {
                    val m = midtermText.toDoubleOrNull()
                    val c = courseworkText.toDoubleOrNull()
                    val f = finalText.toDoubleOrNull()
                    when {
                        m == null || c == null || f == null -> {
                            validationError = bi(
                                "Enter valid numeric scores for all three components.",
                                "أدخل قيماً رقمية صحيحة لجميع مكونات الدرجة.",
                                isArabic
                            )
                        }
                        m < 0 || m > 30 || c < 0 || c > 30 || f < 0 || f > 40 -> {
                            validationError = bi(
                                "Keep Midterm (0–30), Coursework (0–30), and Final (0–40) within range.",
                                "تأكد أن الدرجات ضمن النطاق: منتصف (0–30)، أعمال (0–30)، نهائي (0–40).",
                                isArabic
                            )
                        }
                        else -> onSave(m, c, f)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun formatScore(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
