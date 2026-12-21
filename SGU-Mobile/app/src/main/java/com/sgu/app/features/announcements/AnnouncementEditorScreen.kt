package com.sgu.app.features.announcements

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.*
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
        "Normal",
        "Important",
        "Urgent"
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
        "Enter an announcement title."
    } else null
    val bodyError = if (attemptedSubmit && body.isBlank()) {
        "Enter the announcement message."
    } else null
    val courseError = if (attemptedSubmit && selectedScope == AnnouncementScope.COURSE && selectedCourseId == null) {
        "Choose a course."
    } else null
    val facultyError = if (attemptedSubmit && selectedScope == AnnouncementScope.FACULTY && selectedFacultyId == null && faculties.isNotEmpty()) {
        "Choose a faculty."
    } else null
    val deptError = if (attemptedSubmit && selectedScope == AnnouncementScope.DEPARTMENT && selectedDepartmentId == null && departments.isNotEmpty()) {
        "Choose a department."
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
                title = if (isEditMode) "Edit announcement" else "New announcement",
                subtitle = if (isAdmin) {
                    "University, faculty, department, or course"
                } else {
                    "Your courses, department, or faculty"
                },
                onBack = { appState.navigateBack() },
                backContentDescription = "Navigate back",
            )
        }
    ) { innerPadding ->
        if (!canAuthor) {
            EmptyStateView(
                title = "Authoring restricted",
                description = "Only instructors and admins can publish announcements.",
                actionLabel = "Go back",
                onAction = { appState.navigateBack() },
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
            return@Scaffold
        }

        if (isEditMode && existing == null) {
            EmptyStateView(
                title = "Announcement unavailable",
                description = "This notice may have been removed.",
                actionLabel = "Back",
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
                        label = "Title",
                        placeholder = "Announcement title...",
                        errorText = titleError,
                    )
                    SguTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = "Message",
                        placeholder = "Write your announcement...",
                        errorText = bodyError,
                        singleLine = false,
                        maxLines = 6,
                    )
                    SguDropdownField(
                        label = "Audience",
                        options = scopes,
                        selectedOption = selectedScope,
                        onOptionSelected = { scopeIndex = scopes.indexOf(it) },
                        optionLabel = { bi(it.labelEn, it.labelAr, isArabic) },
                        placeholder = "Choose audience",
                    )
                    if (selectedScope == AnnouncementScope.COURSE) {
                        SguDropdownField(
                            label = "Course",
                            options = courses,
                            selectedOption = selectedCourse,
                            onOptionSelected = { selectedCourseId = it.id },
                            optionLabel = { "${it.code} · ${bi(it.nameEn, it.nameAr, isArabic)}" },
                            placeholder = "Choose a course",
                            errorText = courseError,
                        )
                    } else if (selectedScope == AnnouncementScope.FACULTY && faculties.isNotEmpty()) {
                        SguDropdownField(
                            label = "Faculty",
                            options = faculties,
                            selectedOption = selectedFaculty,
                            onOptionSelected = { selectedFacultyId = it.id },
                            optionLabel = { bi(it.nameEn, it.nameAr, isArabic) },
                            placeholder = "Choose a faculty",
                            errorText = facultyError,
                        )
                    } else if (selectedScope == AnnouncementScope.DEPARTMENT && departments.isNotEmpty()) {
                        SguDropdownField(
                            label = "Department",
                            options = departments,
                            selectedOption = selectedDepartment,
                            onOptionSelected = { selectedDepartmentId = it.id },
                            optionLabel = { bi(it.nameEn, it.nameAr, isArabic) },
                            placeholder = "Choose a department",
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
                    text = "Cancel",
                    onClick = { appState.navigateBack() },
                    enabled = !annUiState.isMutating,
                    modifier = Modifier.weight(1f),
                )
                SguPrimaryButton(
                    text = if (isEditMode) "Save" else "Publish",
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
