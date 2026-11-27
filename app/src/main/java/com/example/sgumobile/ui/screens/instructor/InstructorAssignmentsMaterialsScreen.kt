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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.AnnouncementScope
import com.example.sgumobile.model.Assignment
import com.example.sgumobile.model.AssignmentStatus
import com.example.sgumobile.model.CourseMaterial
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTabBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

/**
 * Module O – Instructor Course Management Hub:
 * Tab 0: Assignment Management + Submission Review modal (`appState.gradeAssignment`)
 * Tab 1: Course Materials Library + Materials Upload sheet
 */
@Composable
fun InstructorAssignmentsMaterialsScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    courseId: String? = null,
    modifier: Modifier = Modifier
) {
    val isAllowed = uiState.currentUser.role.canManageGrades
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCourseIndex by remember(courseId, uiState.data.courses) {
        val idx = if (courseId != null) {
            uiState.data.courses.indexOfFirst { it.id == courseId }.let { if (it >= 0) it + 1 else 0 }
        } else 0
        mutableIntStateOf(idx)
    }
    var assignmentFilterIndex by remember { mutableIntStateOf(0) }
    var reviewTarget by remember { mutableStateOf<Assignment?>(null) }
    var showUploadSheet by remember { mutableStateOf(false) }

    // Locally staged uploads merged seamlessly with repository materials (strict ownership respects CampusAppState)
    val uploadedMaterials = remember { mutableStateListOf<CourseMaterial>() }

    val courseChips = remember(uiState.data.courses, uiState.isArabic) {
        listOf(bi("All courses", "جميع المقررات", uiState.isArabic)) +
            uiState.data.courses.map { it.code }
    }
    val selectedCourseId = if (selectedCourseIndex == 0) {
        null
    } else {
        uiState.data.courses.getOrNull(selectedCourseIndex - 1)?.id
    }

    val filteredAssignments = remember(uiState.data.assignments, selectedCourseId, assignmentFilterIndex) {
        uiState.data.assignments.filter { item ->
            val matchesCourse = selectedCourseId == null || item.courseId == selectedCourseId
            val matchesStatus = when (assignmentFilterIndex) {
                1 -> item.status == AssignmentStatus.SUBMITTED
                2 -> item.status == AssignmentStatus.PENDING
                3 -> item.status == AssignmentStatus.GRADED
                else -> true
            }
            matchesCourse && matchesStatus
        }
    }

    val allMaterials = uploadedMaterials + uiState.data.courseMaterials
    val filteredMaterials = remember(allMaterials, selectedCourseId) {
        allMaterials.filter { selectedCourseId == null || it.courseId == selectedCourseId }
    }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Assignments & materials", "الواجبات والمحتوى"),
        subtitle = bi("Review submissions and publish course files", "مراجعة التسليمات ورفع ملفات المقررات"),
        appState = appState,
        uiState = uiState,
        floatingActionButton = {
            if (isAllowed && selectedTab == 1) {
                FloatingActionButton(
                    onClick = { showUploadSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = bi("Upload course material", "رفع ملف للمقرر")
                    )
                }
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No course items yet", "لا توجد عناصر حالياً"),
            emptyDescription = bi(
                "Assignments and lecture files will appear here.",
                "ستظهر الواجبات وملفات المحاضرات هنا."
            ),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CampusTabBar(
                    tabs = listOf(
                        bi("Assignments", "الواجبات"),
                        bi("Materials", "المحتوى")
                    ),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.screenVertical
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
                        val glassColors = GlassTheme.colors
                        GlassCard(
                            intensity = GlassIntensity.Regular,
                            accentGlow = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bi("Course & status filters", "تصفية المقررات والحالة"),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = if (selectedTab == 0) {
                                        bi(
                                            "${filteredAssignments.size} assignment(s)",
                                            "${filteredAssignments.size} واجب"
                                        )
                                    } else {
                                        bi(
                                            "${filteredMaterials.size} file(s)",
                                            "${filteredMaterials.size} ملف"
                                        )
                                    },
                                    style = CampusTextStyles.tabularLabel,
                                    color = glassColors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            CampusFilterChipRow(
                                options = courseChips,
                                selectedIndex = selectedCourseIndex.coerceIn(0, courseChips.lastIndex),
                                onSelected = { selectedCourseIndex = it }
                            )
                            if (selectedTab == 0) {
                                Spacer(modifier = Modifier.height(8.dp))
                                CampusFilterChipRow(
                                    options = listOf(
                                        bi("All", "الكل"),
                                        bi("Needs review", "بانتظار التقييم"),
                                        bi("Pending", "قيد الانتظار"),
                                        bi("Graded", "تم التقييم")
                                    ),
                                    selectedIndex = assignmentFilterIndex,
                                    onSelected = { assignmentFilterIndex = it }
                                )
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        if (filteredAssignments.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = bi("No assignments match", "لا توجد واجبات مطابقة"),
                                    description = bi(
                                        "Try selecting another course or status filter.",
                                        "جرّب اختيار مقرر آخر أو تغيير عامل التصفية."
                                    ),
                                    icon = Icons.AutoMirrored.Filled.Assignment,
                                    actionLabel = bi("Show all", "عرض الكل"),
                                    onAction = {
                                        selectedCourseIndex = 0
                                        assignmentFilterIndex = 0
                                    }
                                )
                            }
                        } else {
                            items(filteredAssignments, key = { it.id }) { assignment ->
                                InstructorAssignmentCard(
                                    assignment = assignment,
                                    onReviewClick = { reviewTarget = assignment }
                                )
                            }
                        }
                    } else {
                        item {
                            CampusPrimaryButton(
                                text = bi("Upload lecture slides or lab", "رفع شرائح محاضرة أو دليل معمل"),
                                onClick = { showUploadSheet = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.CloudUpload,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (filteredMaterials.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = bi("No materials uploaded", "لا توجد ملفات مرفوعة"),
                                    description = bi(
                                        "Upload lecture slides, lab guides, or starter code for enrolled students.",
                                        "ارفع شرائح المحاضرات أو أدلة المعامل للطلاب المسجلين."
                                    ),
                                    icon = Icons.Filled.Description,
                                    actionLabel = bi("Upload material", "رفع ملف"),
                                    onAction = { showUploadSheet = true }
                                )
                            }
                        } else {
                            items(filteredMaterials, key = { it.id }) { material ->
                                CourseMaterialInstructorCard(
                                    material = material,
                                    onToggleDownload = { appState.toggleMaterialDownloaded(material.id) }
                                )
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    reviewTarget?.let { target ->
        SubmissionReviewModalSheet(
            assignment = target,
            isArabic = uiState.isArabic,
            onDismiss = { reviewTarget = null },
            onSubmitGrade = { score, feedbackEn, feedbackAr ->
                appState.gradeAssignment(target.id, score, feedbackEn, feedbackAr)
                reviewTarget = null
            }
        )
    }

    if (showUploadSheet) {
        MaterialsUploadModalSheet(
            uiState = uiState,
            initialCourseId = selectedCourseId ?: uiState.data.courses.firstOrNull()?.id,
            onDismiss = { showUploadSheet = false },
            onUpload = { newMaterial, courseCode, notifyStudents ->
                uploadedMaterials.add(0, newMaterial)
                appState.logAudit(
                    actionEn = "Uploaded course material: ${newMaterial.titleEn}",
                    actionAr = "رفع محتوى مقرر: ${newMaterial.titleAr}",
                    targetEn = courseCode,
                    targetAr = courseCode
                )
                if (notifyStudents) {
                    appState.createAnnouncement(
                        titleEn = "New material posted for $courseCode",
                        titleAr = "تم نشر محتوى جديد لمقرر $courseCode",
                        bodyEn = "${newMaterial.titleEn} (${newMaterial.typeEn}, ${newMaterial.fileSize}) is now available in Course Materials.",
                        bodyAr = "${newMaterial.titleAr} (${newMaterial.typeAr}، ${newMaterial.fileSize}) متاح الآن في محتوى المقرر.",
                        scope = AnnouncementScope.COURSE,
                        courseCode = courseCode,
                        isPinned = false
                    )
                }
                showUploadSheet = false
            }
        )
    }
}

@Composable
private fun InstructorAssignmentCard(
    assignment: Assignment,
    onReviewClick: () -> Unit
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampusTagChip(text = assignment.courseCode)
                Text(
                    text = bi("Due ${assignment.dueDate}", "الموعد ${assignment.dueDate}"),
                    style = CampusTextStyles.tabularLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AssignmentStatusPill(status = assignment.status)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = bi(assignment.titleEn, assignment.titleAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = bi(assignment.descriptionEn, assignment.descriptionAr),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!assignment.attachmentName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = assignment.attachmentName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        if (assignment.submittedScore != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = CampusTheme.extendedColors.success,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = bi(
                        "Recorded score: ${assignment.submittedScore} / ${assignment.maxScore}",
                        "الدرجة المرصودة: ${assignment.submittedScore} / ${assignment.maxScore}"
                    ),
                    style = CampusTextStyles.tabularBody,
                    color = CampusTheme.extendedColors.success
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        CampusPrimaryButton(
            text = if (assignment.status == AssignmentStatus.GRADED) {
                bi("Edit grade & feedback", "تعديل الدرجة والملاحظات")
            } else {
                bi("Review & grade submission", "مراجعة وتقييم التسليم")
            },
            onClick = onReviewClick,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CourseMaterialInstructorCard(
    material: CourseMaterial,
    onToggleDownload: () -> Unit
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampusTagChip(text = bi("Week ${material.weekNumber}", "الأسبوع ${material.weekNumber}"))
                CampusTagChip(
                    text = bi(material.typeEn, material.typeAr),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = material.fileSize,
                style = CampusTextStyles.tabularLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(material.titleEn, material.titleAr),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${bi(material.uploadedByEn, material.uploadedByAr)} · ${material.uploadedAt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onToggleDownload,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = if (material.isDownloaded) Icons.Filled.DownloadDone else Icons.Filled.FileDownload,
                    contentDescription = if (material.isDownloaded) {
                        bi("Downloaded locally", "تم التنزيل")
                    } else {
                        bi("Download material", "تنزيل الملف")
                    },
                    tint = if (material.isDownloaded) {
                        CampusTheme.extendedColors.success
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
            }
        }
    }
}

/**
 * Reusable Submission Review modal sheet for grading student assignment submissions.
 */
@Composable
fun SubmissionReviewModalSheet(
    assignment: Assignment,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSubmitGrade: (score: Int, feedbackEn: String, feedbackAr: String) -> Unit
) {
    var scoreText by remember(assignment.id) {
        mutableStateOf((assignment.submittedScore ?: (assignment.maxScore * 0.9).toInt()).toString())
    }
    var feedbackText by remember(assignment.id) {
        mutableStateOf(
            if (isArabic) assignment.feedbackAr.orEmpty() else assignment.feedbackEn.orEmpty()
        )
    }
    var scoreError by remember { mutableStateOf<String?>(null) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Review submission", "مراجعة وتقييم التسليم")
    ) {
        CampusTagChip(text = "${assignment.courseCode} · ${bi("Max ${assignment.maxScore} pts", "الدرجة القصوى ${assignment.maxScore}")}")
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = bi(assignment.titleEn, assignment.titleAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        if (!assignment.submissionNote.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = bi("Student note: ${assignment.submissionNote}", "ملاحظة الطالب: ${assignment.submissionNote}"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!assignment.attachmentName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = bi("File: ${assignment.attachmentName}", "الملف: ${assignment.attachmentName}"),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        CampusTextField(
            value = scoreText,
            onValueChange = {
                scoreText = it.filter { ch -> ch.isDigit() }
                scoreError = null
            },
            label = bi("Score (0 – ${assignment.maxScore})", "الدرجة (0 – ${assignment.maxScore})"),
            errorText = scoreError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusTextField(
            value = feedbackText,
            onValueChange = { feedbackText = it },
            label = bi("Instructor feedback", "ملاحظات المحاضر"),
            placeholder = bi("Summarize strengths and areas to improve", "اذكر نقاط القوة ومجالات التحسين"),
            singleLine = false,
            maxLines = 4
        )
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
                text = bi("Save grade", "حفظ الدرجة"),
                onClick = {
                    val parsed = scoreText.toIntOrNull()
                    if (parsed == null || parsed < 0 || parsed > assignment.maxScore) {
                        scoreError = bi(
                            "Enter a whole number between 0 and ${assignment.maxScore}.",
                            "أدخل رقماً صحيحاً بين 0 و ${assignment.maxScore}.",
                            isArabic
                        )
                    } else {
                        val note = feedbackText.trim().ifBlank {
                            bi("Reviewed and graded by instructor.", "تمت المراجعة والتقييم بواسطة المحاضر.", isArabic)
                        }
                        onSubmitGrade(parsed, note, note)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MaterialsUploadModalSheet(
    uiState: CampusUiState,
    initialCourseId: String?,
    onDismiss: () -> Unit,
    onUpload: (material: CourseMaterial, courseCode: String, notifyStudents: Boolean) -> Unit
) {
    val courses = uiState.data.courses
    var selectedCourse by remember {
        mutableStateOf(courses.firstOrNull { it.id == initialCourseId } ?: courses.firstOrNull())
    }
    val typeOptions = listOf(
        "PDF Slides" to "شرائح PDF",
        "Lab Guide" to "دليل معمل",
        "Reading PDF" to "قراءة بحثية",
        "Code Template" to "قالب برمجي"
    )
    var selectedTypeIndex by remember { mutableIntStateOf(0) }
    var titleText by remember { mutableStateOf("") }
    var weekText by remember { mutableStateOf("9") }
    var selectedFileIndex by remember { mutableIntStateOf(0) }
    var notifyStudents by remember { mutableStateOf(true) }
    var titleError by remember { mutableStateOf<String?>(null) }

    val sampleFiles = listOf(
        "Lecture_09_Testing_Accessibility.pdf" to "3.4 MB",
        "Lab_07_Compose_RTL_Starter.zip" to "1.9 MB",
        "Week09_Reading_Notes.pdf" to "1.1 MB"
    )

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Upload course material", "رفع محتوى للمقرر")
    ) {
        CampusDropdownField(
            label = bi("Course", "المقرر"),
            options = courses,
            selectedOption = selectedCourse,
            onOptionSelected = { selectedCourse = it },
            optionLabel = { "${it.code} · ${bi(it.nameEn, it.nameAr, uiState.isArabic)}" }
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusFilterChipRow(
            options = typeOptions.map { bi(it.first, it.second, uiState.isArabic) },
            selectedIndex = selectedTypeIndex,
            onSelected = { selectedTypeIndex = it }
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusTextField(
            value = titleText,
            onValueChange = {
                titleText = it
                titleError = null
            },
            label = bi("Material title", "عنوان الملف"),
            placeholder = bi("e.g., Lecture 09 – UI Testing & Semantics", "مثال: المحاضرة ٠٩ – اختبار الواجهات"),
            errorText = titleError
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusTextField(
            value = weekText,
            onValueChange = { weekText = it.filter { ch -> ch.isDigit() }.take(2) },
            label = bi("Week number", "رقم الأسبوع"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = bi("Select file attachment", "اختر الملف المرفق"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        CampusFilterChipRow(
            options = sampleFiles.map { it.first },
            selectedIndex = selectedFileIndex,
            onSelected = { selectedFileIndex = it }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = notifyStudents,
                onCheckedChange = { notifyStudents = it }
            )
            Text(
                text = bi("Post a course announcement for students", "نشر إعلان بالمقرر لإخطار الطلاب"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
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
                text = bi("Upload file", "رفع الملف"),
                onClick = {
                    val course = selectedCourse
                    if (titleText.isBlank()) {
                        titleError = bi(
                            "Enter a clear title for this material.",
                            "يرجى إدخال عنوان واضح للملف.",
                            uiState.isArabic
                        )
                    } else if (course != null) {
                        val typePair = typeOptions[selectedTypeIndex]
                        val filePair = sampleFiles[selectedFileIndex]
                        val material = CourseMaterial(
                            id = "mat-up-${System.currentTimeMillis()}",
                            courseId = course.id,
                            titleEn = titleText.trim(),
                            titleAr = titleText.trim(),
                            typeEn = typePair.first,
                            typeAr = typePair.second,
                            fileSize = filePair.second,
                            uploadedAt = "Just now",
                            uploadedByEn = uiState.currentUser.nameEn,
                            uploadedByAr = uiState.currentUser.nameAr,
                            weekNumber = weekText.toIntOrNull()?.coerceIn(1, 16) ?: 9,
                            isDownloaded = true
                        )
                        onUpload(material, course.code, notifyStudents)
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
