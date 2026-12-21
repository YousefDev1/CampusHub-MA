package com.sgu.app.features.announcements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguSegmentedControl
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.model.canPostOfficialAnnouncements
import com.sgu.app.state.SguAppState

/**
 * Clean, minimal Announcement authoring screen (Instructor & Admin).
 * Instructors are strictly scoped to their assigned courses, department, or faculty.
 */
@Composable
fun AnnouncementEditorScreen(
    announcementId: String?,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    announcementsViewModel: AnnouncementsViewModel = viewModel(),
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val annUiState by announcementsViewModel.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic

    val canAuthor = uiState.currentUser.role.canPostOfficialAnnouncements
    val existing = remember(announcementId, uiState.data.announcements) {
        announcementId?.let { id -> uiState.data.announcements.firstOrNull { it.id == id } }
    }
    val isEditMode = announcementId != null
    val isAdmin = uiState.currentUser.role == UserRole.ADMIN

    val scopes = remember(isAdmin) {
        if (isAdmin) {
            listOf(
                AnnouncementScope.UNIVERSITY,
                AnnouncementScope.FACULTY,
                AnnouncementScope.DEPARTMENT,
                AnnouncementScope.COURSE
            )
        } else {
            listOf(
                AnnouncementScope.COURSE,
                AnnouncementScope.DEPARTMENT,
                AnnouncementScope.FACULTY
            )
        }
    }
    val priorities = listOf("normal", "high", "urgent")
    val priorityOptions = listOf(
        bi("Normal", "عادي"),
        bi("Important", "مهم"),
        bi("Urgent", "عاجل")
    )
    val courses = uiState.data.courses
    val faculties = uiState.data.faculties
    val departments = uiState.data.departments

    val initialTitle = existing?.let { if (isArabic) it.titleAr.ifBlank { it.titleEn } else it.titleEn.ifBlank { it.titleAr } }.orEmpty()
    val initialBody = existing?.let { if (isArabic) it.bodyAr.ifBlank { it.bodyEn } else it.bodyEn.ifBlank { it.bodyAr } }.orEmpty()

    var title by rememberSaveable(announcementId) { mutableStateOf(initialTitle) }
    var body by rememberSaveable(announcementId) { mutableStateOf(initialBody) }
    val defaultScope = if (isAdmin) AnnouncementScope.UNIVERSITY else AnnouncementScope.COURSE
    var scopeIndex by rememberSaveable(announcementId, isAdmin) {
        mutableIntStateOf(scopes.indexOf(existing?.scope ?: defaultScope).coerceAtLeast(0))
    }
    var priorityIndex by rememberSaveable(announcementId) { mutableIntStateOf(0) }
    var selectedCourseId by rememberSaveable(announcementId) {
        mutableStateOf(
            existing?.courseCode?.let { code -> courses.firstOrNull { it.code == code }?.id }
                ?: courses.firstOrNull()?.id
        )
    }
    var selectedFacultyId by rememberSaveable(announcementId) {
        mutableStateOf(faculties.firstOrNull()?.id)
    }
    var selectedDepartmentId by rememberSaveable(announcementId) {
        mutableStateOf(departments.firstOrNull()?.id)
    }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val selectedScope = scopes.getOrElse(scopeIndex) { defaultScope }
    val titleError = if (attemptedSubmit && title.isBlank()) {
        bi("Enter an announcement title.", "أدخل عنوان الإعلان.")
    } else null
    val bodyError = if (attemptedSubmit && body.isBlank()) {
        bi("Enter the announcement message.", "أدخل نص الإعلان.")
    } else null
    val courseError = if (attemptedSubmit && selectedScope == AnnouncementScope.COURSE && selectedCourseId == null) {
        bi("Choose a course.", "اختر المقرر.")
    } else null
    val facultyError = if (attemptedSubmit && selectedScope == AnnouncementScope.FACULTY && selectedFacultyId == null && faculties.isNotEmpty()) {
        bi("Choose a faculty.", "اختر الكلية.")
    } else null
    val deptError = if (attemptedSubmit && selectedScope == AnnouncementScope.DEPARTMENT && selectedDepartmentId == null && departments.isNotEmpty()) {
        bi("Choose a department.", "اختر القسم.")
    } else null

    val selectedCourse = courses.firstOrNull { it.id == selectedCourseId }
    val selectedFaculty = faculties.firstOrNull { it.id == selectedFacultyId }
    val selectedDepartment = departments.firstOrNull { it.id == selectedDepartmentId }

    fun submit() {
        attemptedSubmit = true
        val valid = title.isNotBlank() &&
            body.isNotBlank() &&
            (selectedScope != AnnouncementScope.COURSE || selectedCourseId != null) &&
            (selectedScope != AnnouncementScope.FACULTY || selectedFacultyId != null || faculties.isEmpty()) &&
            (selectedScope != AnnouncementScope.DEPARTMENT || selectedDepartmentId != null || departments.isEmpty())
        if (!valid) return
        val trimmedTitle = title.trim()
        val trimmedBody = body.trim()
        val onDone: (Boolean) -> Unit = { ok -> if (ok) appState.navigateBack() }
        if (isEditMode) {
            announcementsViewModel.editAnnouncement(
                announcementId = announcementId!!,
                titleEn = trimmedTitle,
                titleAr = trimmedTitle,
                bodyEn = trimmedBody,
                bodyAr = trimmedBody,
                scope = selectedScope,
                onComplete = onDone,
            )
        } else {
            announcementsViewModel.createAnnouncement(
                titleEn = trimmedTitle,
                titleAr = trimmedTitle,
                bodyEn = trimmedBody,
                bodyAr = trimmedBody,
                scope = selectedScope,
                courseId = if (selectedScope == AnnouncementScope.COURSE) selectedCourseId else null,
                priority = priorities[priorityIndex],
                facultyId = if (selectedScope == AnnouncementScope.FACULTY) selectedFacultyId else null,
                departmentId = if (selectedScope == AnnouncementScope.DEPARTMENT) selectedDepartmentId else null,
                onComplete = onDone,
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = if (isEditMode) bi("Edit announcement", "تعديل الإعلان") else bi("New announcement", "إعلان جديد"),
                subtitle = if (isAdmin) {
                    bi("University, faculty, department, or course", "للجامعة أو الكلية أو القسم أو المقرر")
                } else {
                    bi("Your courses, department, or faculty", "لمقرراتك أو قسمك أو كليتك فقط")
                },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة"),
            )
        }
    ) { innerPadding ->
        if (!canAuthor) {
            EmptyStateView(
                title = bi("Authoring restricted", "النشر مقيد"),
                description = bi("Only instructors and admins can publish announcements.", "فقط المحاضرون والإدارة يمكنهم نشر الإعلانات."),
                actionLabel = bi("Go back", "العودة"),
                onAction = { appState.navigateBack() },
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
            return@Scaffold
        }

        if (isEditMode && existing == null) {
            EmptyStateView(
                title = bi("Announcement unavailable", "الإعلان غير متاح"),
                description = bi("This notice may have been removed.", "ربما تم حذف هذا الإعلان."),
                actionLabel = bi("Back", "العودة"),
                onAction = { appState.navigateBack() },
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SguSpacing.screenHorizontal, vertical = SguSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SguTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = bi("Title", "العنوان"),
                        placeholder = bi("Announcement title...", "اكتب عنوان الإعلان..."),
                        errorText = titleError,
                    )
                    SguTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = bi("Message", "نص الإعلان"),
                        placeholder = bi("Write your announcement...", "اكتب تفاصيل الإعلان..."),
                        errorText = bodyError,
                        singleLine = false,
                        maxLines = 6,
                    )
                    SguDropdownField(
                        label = bi("Audience", "الجمهور المستهدف"),
                        options = scopes,
                        selectedOption = selectedScope,
                        onOptionSelected = { scopeIndex = scopes.indexOf(it) },
                        optionLabel = { bi(it.labelEn, it.labelAr, isArabic) },
                        placeholder = bi("Choose audience", "اختر الجمهور"),
                    )
                    if (selectedScope == AnnouncementScope.COURSE) {
                        SguDropdownField(
                            label = bi("Course", "المقرر"),
                            options = courses,
                            selectedOption = selectedCourse,
                            onOptionSelected = { selectedCourseId = it.id },
                            optionLabel = { "${it.code} · ${bi(it.nameEn, it.nameAr, isArabic)}" },
                            placeholder = bi("Choose a course", "اختر المقرر"),
                            errorText = courseError,
                        )
                    } else if (selectedScope == AnnouncementScope.FACULTY && faculties.isNotEmpty()) {
                        SguDropdownField(
                            label = bi("Faculty", "الكلية"),
                            options = faculties,
                            selectedOption = selectedFaculty,
                            onOptionSelected = { selectedFacultyId = it.id },
                            optionLabel = { bi(it.nameEn, it.nameAr, isArabic) },
                            placeholder = bi("Choose a faculty", "اختر الكلية"),
                            errorText = facultyError,
                        )
                    } else if (selectedScope == AnnouncementScope.DEPARTMENT && departments.isNotEmpty()) {
                        SguDropdownField(
                            label = bi("Department", "القسم"),
                            options = departments,
                            selectedOption = selectedDepartment,
                            onOptionSelected = { selectedDepartmentId = it.id },
                            optionLabel = { bi(it.nameEn, it.nameAr, isArabic) },
                            placeholder = bi("Choose a department", "اختر القسم"),
                            errorText = deptError,
                        )
                    }
                    if (!isEditMode) {
                        SguSegmentedControl(
                            options = priorityOptions,
                            selectedIndex = priorityIndex,
                            onOptionSelected = { priorityIndex = it },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguOutlinedButton(
                    text = bi("Cancel", "إلغاء"),
                    onClick = { appState.navigateBack() },
                    enabled = !annUiState.isMutating,
                    modifier = Modifier.weight(1f),
                )
                SguPrimaryButton(
                    text = if (isEditMode) bi("Save", "حفظ") else bi("Publish", "نشر"),
                    onClick = ::submit,
                    enabled = !annUiState.isMutating,
                    loading = annUiState.isMutating,
                    modifier = Modifier.weight(1f),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
            }

            Spacer(modifier = Modifier.height(SguSpacing.lg))
        }
    }
}
