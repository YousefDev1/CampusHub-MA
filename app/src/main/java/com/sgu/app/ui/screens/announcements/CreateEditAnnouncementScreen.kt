package com.sgu.app.ui.screens.announcements

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.AnnouncementsEventsViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sgu.app.model.Announcement
import com.sgu.app.model.AnnouncementScope
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.inputs.CampusDropdownField
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.navigation.CampusTabBar
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.feedback.PermissionDeniedView
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun CreateEditAnnouncementScreen(
    appState: CampusAppState,
    editAnnouncementId: String? = null,
    modifier: Modifier = Modifier,
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val canManage = uiState.currentUser.role.canPostOfficialAnnouncements
    val existing = editAnnouncementId?.let { id ->
        uiState.data.announcements.firstOrNull { it.id == id }
    }
    val isEditing = existing != null

    if (!canManage) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Official announcements", "الإعلانات الرسمية"),
                    onBack = { appState.navigateBack() },
                    backContentDescription = bi("Navigate back", "العودة")
                )
            }
        ) { innerPadding ->
            PermissionDeniedView(
                title = bi("Publishing access required", "صلاحية النشر مطلوبة"),
                description = bi(
                    "Only instructors, department heads, staff, and system administrators can publish or edit official university announcements.",
                    "يُسمح فقط لأعضاء هيئة التدريس ورؤساء الأقسام والموظفين ومديري النظام بنشر أو تعديل الإعلانات الرسمية."
                ),
                actionLabel = bi("Back to feed", "العودة إلى الإعلانات"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
        return
    }

    var activeTab by rememberSaveable { mutableIntStateOf(0) }
    var titleEn by rememberSaveable(editAnnouncementId) { mutableStateOf(existing?.titleEn ?: "") }
    var titleAr by rememberSaveable(editAnnouncementId) { mutableStateOf(existing?.titleAr ?: "") }
    var bodyEn by rememberSaveable(editAnnouncementId) { mutableStateOf(existing?.bodyEn ?: "") }
    var bodyAr by rememberSaveable(editAnnouncementId) { mutableStateOf(existing?.bodyAr ?: "") }
    var selectedScopeName by rememberSaveable(editAnnouncementId) {
        mutableStateOf((existing?.scope ?: AnnouncementScope.UNIVERSITY).name)
    }
    var selectedCourseCode by rememberSaveable(editAnnouncementId) {
        mutableStateOf(existing?.courseCode ?: uiState.data.courses.firstOrNull()?.code ?: "")
    }
    var isPinned by rememberSaveable(editAnnouncementId) { mutableStateOf(existing?.isPinned ?: false) }
    var attemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedScope = AnnouncementScope.valueOf(selectedScopeName)
    val titleError = if (attemptedSubmit && titleEn.trim().length < 5) {
        bi("Enter an English title of at least 5 characters.", "أدخل عنواناً لا يقل عن ٥ أحرف.")
    } else null
    val bodyError = if (attemptedSubmit && bodyEn.trim().length < 15) {
        bi("Write at least 15 characters describing the announcement.", "اكتب ١٥ حرفاً على الأقل لتوضيح محتوى الإعلان.")
    } else null
    val courseError = if (attemptedSubmit && selectedScope == AnnouncementScope.COURSE && selectedCourseCode.isBlank()) {
        bi("Select a target course for this course announcement.", "اختر المقرر المستهدف لهذا الإعلان.")
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = if (isEditing) {
                    bi("Edit announcement", "تعديل الإعلان")
                } else {
                    bi("Publish announcement", "نشر إعلان رسمي")
                },
                subtitle = bi(
                    "Posting as ${uiState.currentUser.nameEn}",
                    "النشر باسم ${uiState.currentUser.nameAr}"
                ),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isEditing) {
                CampusTabBar(
                    tabs = listOf(
                        bi("Compose", "إنشاء إعلان"),
                        bi(
                            "Manage (${uiState.data.announcements.size})",
                            "الإدارة (${uiState.data.announcements.size})"
                        )
                    ),
                    selectedIndex = activeTab,
                    onTabSelected = { activeTab = it }
                )
            }

            if (activeTab == 1 && !isEditing) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(CampusSpacing.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    Text(
                        text = bi(
                            "Manage existing campus notices, pin priorities, or edit details.",
                            "إدارة الإعلانات الحالية أو تثبيتها أو تعديل محتواها."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    uiState.data.announcements.forEach { item: Announcement ->
                        AnnouncementFeedCard(
                            announcement = item,
                            showManageControls = true,
                            onOpen = { appState.navigateTo(CampusRoute.AnnouncementDetail(item.id)) },
                            onTogglePin = { communicationViewModel.togglePinAnnouncement(item.id) },
                            onEdit = { appState.navigateTo(CampusRoute.CreateAnnouncement(item.id)) },
                            onRequestDelete = { pendingDelete = item.id }
                        )
                    }
                    Spacer(modifier = Modifier.height(CampusSpacing.lg))
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(CampusSpacing.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                ) {
                    // Audience selection
                    GlassContainer(
                        title = bi("Audience selection", "اختيار الجمهور المستهدف"),
                        subtitle = bi(
                            "Choose who receives this official announcement",
                            "حدد الفئة التي سيصلها هذا الإعلان الرسمي"
                        )
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    AnnouncementScope.UNIVERSITY,
                                    AnnouncementScope.FACULTY
                                ).forEach { scope ->
                                    FilterChip(
                                        selected = selectedScope == scope,
                                        onClick = { selectedScopeName = scope.name },
                                        border = null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp),
                                        leadingIcon = {
                                            Icon(
                                                imageVector = scopeIcon(scope),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = bi(scope.labelEn, scope.labelAr),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(
                                    AnnouncementScope.DEPARTMENT,
                                    AnnouncementScope.COURSE
                                ).forEach { scope ->
                                    FilterChip(
                                        selected = selectedScope == scope,
                                        onClick = { selectedScopeName = scope.name },
                                        border = null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp),
                                        leadingIcon = {
                                            Icon(
                                                imageVector = scopeIcon(scope),
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = bi(scope.labelEn, scope.labelAr),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }

                            val audienceSummary = when (selectedScope) {
                                AnnouncementScope.UNIVERSITY -> bi(
                                    "Visible to all enrolled students, faculty, and staff across SGU.",
                                    "سيظهر لجميع الطلاب وأعضاء هيئة التدريس والموظفين بالجامعة."
                                )
                                AnnouncementScope.FACULTY -> bi(
                                    "Targeted to ${uiState.currentUser.facultyEn}.",
                                    "موجه إلى ${uiState.currentUser.facultyAr}."
                                )
                                AnnouncementScope.DEPARTMENT -> bi(
                                    "Targeted to ${uiState.currentUser.departmentEn}.",
                                    "موجه إلى ${uiState.currentUser.departmentAr}."
                                )
                                AnnouncementScope.COURSE -> bi(
                                    "Delivered to enrolled students and teaching staff in the selected course.",
                                    "يصل إلى الطلاب المسجلين وهيئة التدريس في المقرر المختار."
                                )
                            }
                            Text(
                                text = audienceSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (selectedScope == AnnouncementScope.COURSE) {
                                val selectedCourse = uiState.data.courses.firstOrNull { it.code == selectedCourseCode }
                                CampusDropdownField(
                                    label = bi("Target course", "المقرر المستهدف"),
                                    options = uiState.data.courses,
                                    selectedOption = selectedCourse,
                                    onOptionSelected = { selectedCourseCode = it.code },
                                    optionLabel = { c ->
                                        "${c.code} · ${if (isArabic) c.nameAr else c.nameEn}"
                                    },
                                    placeholder = bi("Choose course code", "اختر كود المقرر"),
                                    errorText = courseError
                                )
                            }
                        }
                    }

                    // Bilingual content
                    GlassContainer(
                        title = bi("Announcement content", "محتوى الإعلان"),
                        subtitle = bi(
                            "Provide English details and an Arabic version for bilingual learners",
                            "أدخل تفاصيل الإعلان باللغتين الإنجليزية والعربية"
                        )
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CampusTextField(
                                value = titleEn,
                                onValueChange = { titleEn = it },
                                label = bi("Title (English)", "العنوان (بالإنجليزية)"),
                                placeholder = bi(
                                    "e.g. Midterm lab schedule update",
                                    "مثال: تحديث جدول معامل منتصف الفصل"
                                ),
                                errorText = titleError
                            )
                            CampusTextField(
                                value = titleAr,
                                onValueChange = { titleAr = it },
                                label = bi("Title (Arabic, optional)", "العنوان (بالعربية - اختياري)"),
                                placeholder = bi("Arabic headline", "العنوان باللغة العربية"),
                                supportingText = bi(
                                    "Uses the English title if left blank.",
                                    "يُستخدم العنوان الإنجليزي تلقائياً عند تركه فارغاً."
                                )
                            )
                            CampusTextField(
                                value = bodyEn,
                                onValueChange = { bodyEn = it },
                                label = bi("Body message (English)", "نص الإعلان (بالإنجليزية)"),
                                placeholder = bi(
                                    "Include dates, rooms, deadlines, and required actions...",
                                    "أضف المواعيد والقاعات والخطوات المطلوبة..."
                                ),
                                singleLine = false,
                                maxLines = 6,
                                errorText = bodyError
                            )
                            CampusTextField(
                                value = bodyAr,
                                onValueChange = { bodyAr = it },
                                label = bi("Body message (Arabic, optional)", "نص الإعلان (بالعربية - اختياري)"),
                                placeholder = bi("Arabic details", "تفاصيل الإعلان باللغة العربية"),
                                singleLine = false,
                                maxLines = 6
                            )
                        }
                    }

                    // Pin toggle
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 64.dp),
                        onClick = { isPinned = !isPinned },
                        intensity = GlassIntensity.Regular
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = bi("Pin to top of feed", "تثبيت أعلى القائمة"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GlassTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = bi(
                                            "Keep high-priority notices visible first.",
                                            "إبقاء الإعلانات المهمة ظاهرة في المقدمة."
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GlassTheme.colors.textSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = isPinned,
                                onCheckedChange = { isPinned = it }
                            )
                        }
                    }

                    // Live preview
                    if (titleEn.isNotBlank() || bodyEn.isNotBlank()) {
                        GlassContainer(
                            title = bi("Preview", "معاينة الإعلان"),
                            intensity = GlassIntensity.Hero
                        ) {
                            ScopePill(
                                scope = selectedScope,
                                courseCode = if (selectedScope == AnnouncementScope.COURSE) selectedCourseCode else null
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = bi(
                                    titleEn.ifBlank { "Untitled announcement" },
                                    titleAr.ifBlank { titleEn.ifBlank { "إعلان بدون عنوان" } }
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = GlassTheme.colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi(
                                    bodyEn.ifBlank { "Your announcement message preview appears here." },
                                    bodyAr.ifBlank { bodyEn.ifBlank { "تظهر معاينة نص الإعلان هنا." } }
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = GlassTheme.colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        CampusOutlinedButton(
                            text = bi("Cancel", "إلغاء"),
                            onClick = { appState.navigateBack() },
                            modifier = Modifier.weight(1f)
                        )
                        CampusPrimaryButton(
                            text = if (isEditing) {
                                bi("Save changes", "حفظ التعديلات")
                            } else {
                                bi("Publish announcement", "نشر الإعلان")
                            },
                            loading = uiState.isLoading,
                            onClick = {
                                attemptedSubmit = true
                                val validTitle = titleEn.trim().length >= 5
                                val validBody = bodyEn.trim().length >= 15
                                val validCourse = selectedScope != AnnouncementScope.COURSE || selectedCourseCode.isNotBlank()
                                if (validTitle && validBody && validCourse) {
                                    val selectedCourse = uiState.data.courses.firstOrNull { it.code == selectedCourseCode }
                                    if (existing != null) {
                                        communicationViewModel.editAnnouncement(
                                            announcementId = existing.id,
                                            titleEn = titleEn,
                                            titleAr = titleAr,
                                            bodyEn = bodyEn,
                                            bodyAr = bodyAr,
                                            scope = selectedScope,
                                            onComplete = { ok ->
                                                if (ok) appState.navigateBack()
                                            }
                                        )
                                    } else {
                                        communicationViewModel.createAnnouncement(
                                            titleEn = titleEn,
                                            titleAr = titleAr,
                                            bodyEn = bodyEn,
                                            bodyAr = bodyAr,
                                            scope = selectedScope,
                                            courseId = if (selectedScope == AnnouncementScope.COURSE) selectedCourse?.id else null,
                                            priority = if (isPinned) "urgent" else "normal",
                                            onComplete = { ok ->
                                                if (ok) appState.navigateBack()
                                            }
                                        )
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isEditing) Icons.Filled.CheckCircle else Icons.Filled.Campaign,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.weight(1.4f)
                        )
                    }

                    Spacer(modifier = Modifier.height(CampusSpacing.lg))
                }
            }
        }
    }

    pendingDelete?.let { deleteId ->
        val target = uiState.data.announcements.firstOrNull { it.id == deleteId }
        if (target != null) {
            CampusConfirmationDialog(
                title = bi("Delete announcement?", "حذف الإعلان؟"),
                message = bi(
                    "\"${target.titleEn}\" will be removed permanently.",
                    "سيتم حذف الإعلان \"${target.titleAr}\" نهائياً."
                ),
                confirmLabel = bi("Delete announcement", "حذف الإعلان"),
                dismissLabel = bi("Cancel", "إلغاء"),
                isDestructive = true,
                onConfirm = {
                    communicationViewModel.deleteAnnouncement(target.id)
                    pendingDelete = null
                },
                onDismiss = { pendingDelete = null }
            )
        }
    }
}
