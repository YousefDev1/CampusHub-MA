package com.sgu.app.features.academic

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.feedback.PaginationFooter
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguSegmentedControl
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.media.SafeUriReadResult
import com.sgu.app.core.designsystem.components.media.SafeUriReader
import com.sgu.app.core.designsystem.components.media.prepareMediaBytesForUpload
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.CourseMaterial
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.model.canManageCourseMaterials
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import kotlinx.coroutines.launch

/**
 * Clean, minimal Course Page focused on Materials (search, filter, upload, in-app/external open & download)
 * plus a single concise Course Info tab.
 */
@Composable
fun CourseDetailScreen(
    courseId: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel()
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

    // 0 = Materials (default), 1 = Course Info
    var selectedTab by rememberSaveable(courseId) { mutableIntStateOf(0) }
    var materialQuery by rememberSaveable(courseId) { mutableStateOf("") }
    // 0 = All, 1 = Files, 2 = Links
    var materialFilter by rememberSaveable(courseId) { mutableIntStateOf(0) }
    var visibleMaterialsCount by remember(courseId, materialQuery, materialFilter) { mutableIntStateOf(10) }

    var selectedMaterial by remember { mutableStateOf<CourseMaterial?>(null) }
    var inAppViewerPayload by remember { mutableStateOf<InAppViewerPayload?>(null) }
    var materialInfoBanner by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canManageMaterials = uiState.currentUser.role.canManageCourseMaterials
    var showUploadSheet by remember { mutableStateOf(false) }
    var uploadTitle by remember { mutableStateOf("") }
    var pendingFile by remember { mutableStateOf<PendingMaterialFile?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var uploadMode by remember { mutableIntStateOf(0) } // 0 = file, 1 = link
    var uploadLink by remember { mutableStateOf("") }

    val resetUploadSheet: (Boolean) -> Unit = { ok ->
        if (ok) {
            showUploadSheet = false
            uploadTitle = ""
            pendingFile = null
            uploadError = null
            uploadLink = ""
            materialQuery = ""
            materialFilter = 0
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                when (val read = SafeUriReader.readUri(context, uri)) {
                    is SafeUriReadResult.Success -> {
                        val processed = prepareMediaBytesForUpload(read.bytes, read.fileName, read.mimeType)
                        pendingFile = PendingMaterialFile(
                            fileName = processed.second,
                            mimeType = processed.third,
                            bytes = processed.first,
                        )
                        uploadError = null
                    }
                    is SafeUriReadResult.TooLarge -> uploadError = bi(
                        "File exceeds the 15 MB upload limit.",
                        "يتجاوز حجم الملف الحد الأقصى للرفع (15 ميجابايت).",
                        isArabic = isArabic,
                    )
                    SafeUriReadResult.EmptyOrUnreadable -> uploadError = bi(
                        "Unable to read the selected file.",
                        "تعذر قراءة الملف المختار.",
                        isArabic = isArabic,
                    )
                }
            }
        }
    }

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
                    if (course != null && uiState.currentUser.role == UserRole.STUDENT) {
                        SguIconButton(
                            onClick = { appState.navigateTo(SguRoute.CourseGradesDetail(course.id)) },
                            icon = Icons.Default.Grade,
                            contentDescription = bi("Course grades", "درجات المقرر")
                        )
                    }
                    if (course != null && canManageMaterials) {
                        IconButton(
                            onClick = {
                                uploadTitle = ""
                                pendingFile = null
                                uploadError = null
                                uploadMode = 0
                                uploadLink = ""
                                showUploadSheet = true
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = bi("Upload material", "رفع محتوى")
                            )
                        }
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
            emptyDescription = bi("Select another course from your courses list.", "اختر مقرراً آخر من قائمة مقرراتك."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            if (course == null) {
                EmptyStateView(
                    title = bi("Course not found", "المقرر غير موجود"),
                    description = bi("Return to your courses list.", "عد إلى قائمة مقرراتك."),
                    actionLabel = bi("Back to courses", "العودة للمقررات"),
                    onAction = { appState.navigateBack() }
                )
            } else {
                val materials = remember(uiState.data.courseMaterials, course.id) {
                    uiState.data.courseMaterials.filter { it.courseId == course.id }
                }
                val filteredMaterials = remember(materials, materialQuery, materialFilter) {
                    val trimmed = materialQuery.trim()
                    materials.filter { mat ->
                        val isLink = mat.isLinkMaterial()
                        val matchesType = when (materialFilter) {
                            1 -> !isLink
                            2 -> isLink
                            else -> true
                        }
                        val matchesQuery = trimmed.isBlank() ||
                            mat.titleEn.contains(trimmed, ignoreCase = true) ||
                            mat.titleAr.contains(trimmed) ||
                            mat.typeEn.contains(trimmed, ignoreCase = true) ||
                            mat.typeAr.contains(trimmed)
                        matchesType && matchesQuery
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = SguSpacing.screenHorizontal,
                        end = SguSpacing.screenHorizontal,
                        top = SguSpacing.sm,
                        bottom = LocalBottomBarHeight.current + SguSpacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                ) {
                    if (!materialInfoBanner.isNullOrBlank()) {
                        item(key = "material_banner") {
                            ErrorBanner(message = materialInfoBanner!!)
                        }
                    }

                    item(key = "course_tabs") {
                        SguSegmentedControl(
                            options = listOf(
                                bi("Materials (${materials.size})", "المحتوى (${materials.size})"),
                                bi("Course Info", "عن المقرر")
                            ),
                            selectedIndex = selectedTab,
                            onOptionSelected = { selectedTab = it }
                        )
                    }

                    if (selectedTab == 0) {
                        if (materials.isNotEmpty()) {
                            item(key = "materials_search") {
                                SguSearchBar(
                                    query = materialQuery,
                                    onQueryChange = { materialQuery = it },
                                    placeholder = bi("Search materials...", "ابحث في المحتوى...")
                                )
                            }
                            item(key = "materials_filter") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        bi("All", "الكل"),
                                        bi("Files", "ملفات"),
                                        bi("Links", "روابط")
                                    ).forEachIndexed { idx, label ->
                                        FilterChip(
                                            selected = materialFilter == idx,
                                            onClick = { materialFilter = idx },
                                            label = {
                                                Text(text = label, style = MaterialTheme.typography.labelMedium)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        when {
                            materials.isEmpty() && isCourseDetailLoading -> {
                                item(key = "materials_loading") { SkeletonCardList(count = 3) }
                            }
                            materials.isEmpty() -> {
                                item(key = "materials_empty") {
                                    EmptyStateView(
                                        title = bi("No materials yet", "لا يوجد محتوى دراسي بعد"),
                                        description = if (canManageMaterials) {
                                            bi("Tap + above to upload a file or add a link.", "اضغط زر + بالأعلى لرفع ملف أو إضافة رابط.")
                                        } else {
                                            bi("Course files and links will appear here.", "ستظهر ملفات وروابط المقرر هنا.")
                                        },
                                        icon = Icons.Default.Description
                                    )
                                }
                            }
                            filteredMaterials.isEmpty() -> {
                                item(key = "materials_no_match") {
                                    EmptyStateView(
                                        title = bi("No matching materials", "لا يوجد محتوى مطابق"),
                                        description = bi("Try another search or filter.", "جرّب كلمة بحث أو تصفية أخرى."),
                                        actionLabel = bi("Reset", "إعادة تعيين"),
                                        onAction = { materialQuery = ""; materialFilter = 0 },
                                        icon = Icons.Default.Description
                                    )
                                }
                            }
                            else -> {
                                val pagedMaterials = filteredMaterials.take(visibleMaterialsCount)
                                items(pagedMaterials, key = { it.id }) { mat ->
                                    SimpleMaterialCard(
                                        material = mat,
                                        isArabic = isArabic,
                                        onClick = { selectedMaterial = mat }
                                    )
                                }
                                item(key = "materials_pagination") {
                                    PaginationFooter(
                                        shownCount = pagedMaterials.size,
                                        totalCount = filteredMaterials.size,
                                        hasMore = pagedMaterials.size < filteredMaterials.size,
                                        onLoadMore = { visibleMaterialsCount += 10 },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "course_info_card") {
                            SimpleCourseInfoCard(
                                course = course,
                                isArabic = isArabic,
                                showGradesButton = uiState.currentUser.role == UserRole.STUDENT,
                                onOpenGrades = { appState.navigateTo(SguRoute.CourseGradesDetail(course.id)) },
                                onOpenTimetable = { appState.navigateTo(SguRoute.Timetable) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Material Actions Sheet (Open in App / Open Externally / Download)
    selectedMaterial?.let { current ->
        val liveMaterial = uiState.data.courseMaterials.firstOrNull { it.id == current.id } ?: current
        val isLinkMaterial = liveMaterial.isLinkMaterial()
        var isOpeningFile by remember(liveMaterial.id) { mutableStateOf(false) }

        fun resolveUrlAndRun(action: (String) -> Unit) {
            val direct = liveMaterial.downloadUrl
            if (direct.startsWith("http://") || direct.startsWith("https://")) {
                action(direct)
            } else {
                isOpeningFile = true
                academicViewModel.fetchCourseMaterialDownloadUrl(courseId, liveMaterial.id) { url ->
                    if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                        action(url)
                    } else {
                        isOpeningFile = false
                        materialInfoBanner = bi(
                            "Download link is not available for this material yet.",
                            "رابط تنزيل هذا الملف غير متاح حالياً.",
                            isArabic = isArabic
                        )
                        selectedMaterial = null
                    }
                }
            }
        }

        SguBottomSheet(
            onDismissRequest = { if (!isOpeningFile) selectedMaterial = null },
            title = bi("Material", "المحتوى الدراسي")
        ) {
            val displayTitle = if (isArabic) liveMaterial.titleAr else liveMaterial.titleEn
            val fileName = liveMaterial.uploadedByEn.ifBlank { liveMaterial.titleEn }

            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SguTagChip(
                    text = if (isArabic) liveMaterial.typeAr else liveMaterial.typeEn,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (liveMaterial.fileSize.isNotBlank()) {
                    SguTagChip(text = liveMaterial.fileSize)
                }
            }
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))

            SguPrimaryButton(
                text = bi("Open in App", "فتح داخل التطبيق"),
                loading = isOpeningFile,
                enabled = !isOpeningFile,
                onClick = {
                    resolveUrlAndRun { url ->
                        isOpeningFile = false
                        selectedMaterial = null
                        inAppViewerPayload = InAppViewerPayload(
                            title = displayTitle,
                            url = url,
                            preferredFileName = fileName,
                            isLink = isLinkMaterial,
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(SguSpacing.sm))

            if (isLinkMaterial) {
                SguSecondaryButton(
                    text = bi("Open Externally", "فتح خارجياً"),
                    enabled = !isOpeningFile,
                    onClick = {
                        resolveUrlAndRun { url ->
                            val ok = MaterialFileActions.openExternalLink(context, url)
                            isOpeningFile = false
                            if (!ok) {
                                materialInfoBanner = bi("Unable to open this link.", "تعذر فتح هذا الرابط.", isArabic = isArabic)
                            }
                            selectedMaterial = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                SguSecondaryButton(
                    text = bi("Open Externally", "فتح خارجياً"),
                    enabled = !isOpeningFile,
                    onClick = {
                        resolveUrlAndRun { url ->
                            isOpeningFile = true
                            scope.launch {
                                val result = MaterialFileActions.downloadAndOpenInViewer(
                                    context = context,
                                    url = url,
                                    preferredFileName = fileName,
                                )
                                isOpeningFile = false
                                if (result.isFailure) {
                                    materialInfoBanner = bi(
                                        "Could not open externally. Try downloading it.",
                                        "تعذر الفتح خارجياً. جرّب تحميله على الجهاز.",
                                        isArabic = isArabic
                                    )
                                }
                                selectedMaterial = null
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                SguOutlinedButton(
                    text = bi("Download to Device", "تحميل على الجهاز"),
                    enabled = !isOpeningFile,
                    onClick = {
                        resolveUrlAndRun { url ->
                            val res = MaterialFileActions.enqueueDeviceDownload(
                                context = context,
                                url = url,
                                title = displayTitle,
                                preferredFileName = fileName,
                            )
                            isOpeningFile = false
                            if (res.isSuccess) {
                                materialInfoBanner = bi(
                                    "Downloading to your Downloads folder...",
                                    "جارٍ التحميل إلى مجلد التنزيلات...",
                                    isArabic = isArabic
                                )
                            } else {
                                MaterialFileActions.openExternalLink(context, url)
                            }
                            selectedMaterial = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    inAppViewerPayload?.let { payload ->
        InAppMaterialViewerDialog(
            payload = payload,
            isArabic = isArabic,
            onDismiss = { inAppViewerPayload = null },
            onOpenExternally = {
                inAppViewerPayload = null
                if (payload.isLink) {
                    MaterialFileActions.openExternalLink(context, payload.url)
                } else {
                    scope.launch {
                        MaterialFileActions.downloadAndOpenInViewer(
                            context = context,
                            url = payload.url,
                            preferredFileName = payload.preferredFileName,
                        )
                    }
                }
            },
        )
    }

    // Instructor / Admin Upload Sheet
    if (showUploadSheet && course != null) {
        val trimmedLink = uploadLink.trim()
        val invalidLink = uploadMode == 1 && trimmedLink.isNotBlank() &&
            !trimmedLink.startsWith("http://") && !trimmedLink.startsWith("https://")
        SguBottomSheet(
            onDismissRequest = { if (!academicUiState.isMutating) showUploadSheet = false },
            title = bi("Add material", "إضافة محتوى دراسي")
        ) {
            SguSegmentedControl(
                options = listOf(bi("File", "ملف"), bi("Link", "رابط")),
                selectedIndex = uploadMode,
                onOptionSelected = { uploadMode = it }
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            SguTextField(
                value = uploadTitle,
                onValueChange = { uploadTitle = it },
                label = bi("Title", "العنوان"),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            if (uploadMode == 0) {
                val chosen = pendingFile
                Text(
                    text = chosen?.fileName?.let { bi("Selected: $it", "الملف المختار: $it") }
                        ?: bi("No file selected yet.", "لم يتم اختيار ملف بعد."),
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary
                )
                if (!uploadError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(SguSpacing.xs))
                    Text(
                        text = uploadError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(SguSpacing.md))
                SguSecondaryButton(
                    text = if (chosen == null) bi("Choose file", "اختيار ملف") else bi("Change file", "تغيير الملف"),
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    enabled = !academicUiState.isMutating,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                SguTextField(
                    value = uploadLink,
                    onValueChange = { uploadLink = it },
                    label = bi("URL", "الرابط"),
                    placeholder = "https://",
                    singleLine = true,
                    errorText = if (invalidLink) bi("Enter a valid http(s) URL.", "أدخل رابطاً يبدأ بـ http:// أو https://") else null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.md))
            SguPrimaryButton(
                text = if (uploadMode == 1) bi("Add link", "إضافة الرابط") else bi("Upload", "رفع الملف"),
                onClick = {
                    if (uploadMode == 1) {
                        if (trimmedLink.isNotBlank() && !invalidLink) {
                            academicViewModel.uploadCourseMaterial(
                                courseId = courseId,
                                title = uploadTitle,
                                fileName = "",
                                mimeType = "text/uri-list",
                                bytes = ByteArray(0),
                                linkUrl = trimmedLink,
                            ) { ok -> resetUploadSheet(ok) }
                        }
                    } else {
                        val file = pendingFile
                        if (file != null) {
                            academicViewModel.uploadCourseMaterial(
                                courseId = courseId,
                                title = uploadTitle.ifBlank { file.fileName },
                                fileName = file.fileName,
                                mimeType = file.mimeType,
                                bytes = file.bytes,
                            ) { ok -> resetUploadSheet(ok) }
                        }
                    }
                },
                enabled = ((uploadMode == 0 && pendingFile != null) ||
                    (uploadMode == 1 && trimmedLink.isNotBlank() && !invalidLink)) &&
                    !academicUiState.isMutating,
                loading = academicUiState.isMutating,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun CourseMaterial.isLinkMaterial(): Boolean =
    typeEn.equals("Link", ignoreCase = true) ||
        (mediaFileId.isBlank() && downloadUrl.startsWith("http") && !downloadUrl.contains("/media/"))

private data class PendingMaterialFile(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PendingMaterialFile) return false
        return fileName == other.fileName && mimeType == other.mimeType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int {
        var result = fileName.hashCode()
        result = 31 * result + mimeType.hashCode()
        result = 31 * result + bytes.contentHashCode()
        return result
    }
}

@Composable
private fun SimpleMaterialCard(
    material: CourseMaterial,
    isArabic: Boolean,
    onClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val isLink = material.isLinkMaterial()
    val meta = listOf(
        (if (isArabic) material.typeAr else material.typeEn).takeIf { it.isNotBlank() },
        material.fileSize.takeIf { it.isNotBlank() },
        material.uploadedAt.takeIf { it.isNotBlank() },
    ).filterNotNull().joinToString(" · ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isLink) Icons.Default.Link else Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isArabic) material.titleAr else material.titleEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun SimpleCourseInfoCard(
    course: Course,
    isArabic: Boolean,
    showGradesButton: Boolean,
    onOpenGrades: () -> Unit,
    onOpenTimetable: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val instructor = (if (isArabic) course.instructorAr else course.instructorEn).trim()
    val schedule = (if (isArabic) course.scheduleSummaryAr else course.scheduleSummaryEn).trim()
    val description = (if (isArabic) course.descriptionAr else course.descriptionEn).trim()

    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SguTagChip(text = course.code)
                    SguTagChip(
                        text = bi("${course.credits} credits", "${course.credits} ساعات"),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (isArabic) course.nameAr else course.nameEn,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = surfaceColors.textPrimary
                )
                val dept = (if (isArabic) course.departmentAr else course.departmentEn).trim()
                if (dept.isNotBlank()) {
                    Text(
                        text = dept,
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                if (instructor.isNotBlank()) {
                    CourseInfoRow(Icons.Default.School, instructor)
                }
                if (schedule.isNotBlank()) {
                    CourseInfoRow(Icons.Default.Schedule, schedule)
                }
                if (course.room.isNotBlank()) {
                    CourseInfoRow(Icons.Default.LocationOn, bi("Room ${course.room}", "قاعة ${course.room}"))
                }
                if (course.capacity > 0 || course.enrolledCount > 0) {
                    CourseInfoRow(
                        Icons.Default.Groups,
                        if (course.capacity > 0) {
                            bi("${course.enrolledCount} / ${course.capacity} students", "${course.enrolledCount} / ${course.capacity} طالب")
                        } else {
                            bi("${course.enrolledCount} students", "${course.enrolledCount} طالب")
                        }
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                ) {
                    if (showGradesButton) {
                        SguPrimaryButton(
                            text = bi("Grades", "الدرجات"),
                            onClick = onOpenGrades,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SguOutlinedButton(
                        text = bi("Timetable", "الجدول"),
                        onClick = onOpenTimetable,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (description.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = bi("About", "وصف المقرر"),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = surfaceColors.textPrimary
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CourseInfoRow(
    icon: ImageVector,
    text: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
