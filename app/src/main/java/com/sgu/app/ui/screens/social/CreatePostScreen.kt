package com.sgu.app.ui.screens.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.sgu.app.ui.components.media.prepareMediaBytesForUpload
import androidx.compose.ui.platform.LocalContext
import com.sgu.app.network.ApiResult
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.buttons.CampusSecondaryButton
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

private val PostCategories = listOf(
    "Research" to "الأبحاث",
    "Study tips" to "نصائح الدراسة",
    "Projects" to "المشاريع",
    "Campus life" to "الحياة الجامعية"
)

private val SuggestedAcademicTags = listOf(
    "StudyGroup",
    "Research",
    "ExamPrep",
    "Android",
    "AI",
    "OfficeHours"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatePostScreen(
    appState: CampusAppState,
    onBack: () -> Unit,
    onPostCreated: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val currentUser = uiState.currentUser
    val glass = GlassTheme.colors
    val context = LocalContext.current

    var contentText by rememberSaveable { mutableStateOf("") }
    var hasTouchedContent by rememberSaveable { mutableStateOf(false) }
    var selectedCategoryIndex by rememberSaveable { mutableIntStateOf(2) }
    var selectedCourseCode by rememberSaveable { mutableStateOf<String?>(null) }
    var customTagInput by rememberSaveable { mutableStateOf("") }
    var attachedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var attachedMediaId by rememberSaveable { mutableStateOf<String?>(null) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    val selectedTags = remember { mutableStateListOf<String>() }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val fileName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) c.getString(i) else null
            } else null
        } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "post_attachment"
        val rawMime = resolver.getType(uri) ?: "application/octet-stream"
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        if (rawBytes == null || rawBytes.isEmpty()) {
            uploadError = bi("Could not read selected file.", "تعذر قراءة الملف المختار.", isArabic)
            return@rememberLauncherForActivityResult
        }
        val (bytes, uploadName, mimeType) = prepareMediaBytesForUpload(rawBytes, fileName, rawMime)
        isUploadingMedia = true
        uploadError = null
        appState.uploadMedia(
            bytes = bytes,
            filename = uploadName,
            mimeType = mimeType,
            category = "community"
        ) { result ->
            isUploadingMedia = false
            when (result) {
                is ApiResult.Success -> {
                    attachedFileName = fileName
                    attachedMediaId = result.data.effectiveMediaId.ifBlank { null }
                    uploadError = null
                }
                is ApiResult.HttpError -> {
                    attachedFileName = null
                    attachedMediaId = null
                    uploadError = result.message.ifBlank { bi("Upload rejected by server.", "رفض الخادم رفع الملف.", isArabic) }
                }
                is ApiResult.NetworkError -> {
                    attachedFileName = null
                    attachedMediaId = null
                    uploadError = result.message.ifBlank { bi("Network error during upload.", "خطأ في الشبكة أثناء الرفع.", isArabic) }
                }
            }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = context.contentResolver
        val fileName = resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) c.getString(i) else null
            } else null
        } ?: "post_photo.jpg"
        val rawMime = resolver.getType(uri) ?: "image/jpeg"
        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
        if (rawBytes == null || rawBytes.isEmpty()) {
            uploadError = bi("Could not read selected image.", "تعذر قراءة الصورة المختارة.", isArabic)
            return@rememberLauncherForActivityResult
        }
        val (bytes, uploadName, mimeType) = prepareMediaBytesForUpload(rawBytes, fileName, rawMime)
        isUploadingMedia = true
        uploadError = null
        appState.uploadMedia(
            bytes = bytes,
            filename = uploadName,
            mimeType = mimeType,
            category = "community"
        ) { result ->
            isUploadingMedia = false
            when (result) {
                is ApiResult.Success -> {
                    attachedFileName = uploadName
                    attachedMediaId = result.data.effectiveMediaId.ifBlank { null }
                    uploadError = null
                }
                is ApiResult.HttpError -> {
                    attachedFileName = null
                    attachedMediaId = null
                    uploadError = result.message.ifBlank { bi("Upload rejected by server.", "رفض الخادم رفع الصورة.", isArabic) }
                }
                is ApiResult.NetworkError -> {
                    attachedFileName = null
                    attachedMediaId = null
                    uploadError = result.message.ifBlank { bi("Network error during upload.", "خطأ في الشبكة أثناء الرفع.", isArabic) }
                }
            }
        }
    }

    val maxChars = 500
    val trimmedLength = contentText.trim().length
    val isContentValid = trimmedLength >= 10 && contentText.length <= maxChars
    val contentError = when {
        !hasTouchedContent -> null
        trimmedLength < 10 -> bi(
            "Write at least 10 characters so peers have enough context.",
            "اكتب ١٠ أحرف على الأقل ليحصل زملاؤك على سياق واضح."
        )
        contentText.length > maxChars -> bi(
            "Keep your post within $maxChars characters.",
            "يرجى ألا يتجاوز المنشور $maxChars حرفاً."
        )
        else -> null
    }

    val categoryLabels = PostCategories.map { (en, ar) -> bi(en, ar) }
    val courseCodes = remember(uiState.data.courses) {
        listOf<String?>(null) + uiState.data.courses.map { it.code }
    }
    val courseChipLabels = courseCodes.map { code ->
        code ?: bi("No course tag", "بدون مقرر")
    }
    val selectedCourseIndex = courseCodes.indexOf(selectedCourseCode).coerceAtLeast(0)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Create post", "إنشاء منشور"),
                subtitle = bi(
                    "Share insights with SGU scholars",
                    "شارك أفكارك مع مجتمع جامعة SGU"
                ),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.card,
                    elevation = GlassElevation.floating
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                    ) {
                        GlassButton(
                            text = bi("Cancel", "إلغاء"),
                            onClick = onBack,
                            prominent = false,
                            modifier = Modifier.weight(1f)
                        )
                        GlassButton(
                            text = bi("Publish post", "نشر المنشور"),
                            prominent = true,
                            enabled = isContentValid && !isUploadingMedia && !uiState.isLoading,
                            onClick = {
                                hasTouchedContent = true
                                if (isContentValid) {
                                    appState.createSocialPost(
                                        content = contentText.trim(),
                                        groupId = null,
                                        mediaPublicId = attachedMediaId,
                                        onComplete = { ok ->
                                            if (ok) onPostCreated()
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(CampusSpacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                intensity = GlassIntensity.Regular
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CampusAvatar(
                        initials = currentUser.avatarInitials,
                        size = 44.dp,
                        isOnline = true,
                        avatarRes = currentUser.avatarRes,
                        avatarPath = currentUser.avatarLocalPath,
                        avatarUrl = currentUser.avatarUrl
                    )
                    Column {
                        Text(
                            text = currentUser.displayName(isArabic),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTagChip(text = currentUser.role.displayName(isArabic))
                            Text(
                                text = currentUser.displayDepartment(isArabic),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                intensity = GlassIntensity.Regular
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = bi("Academic topic", "الموضوع الأكاديمي"),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        CampusFilterChipRow(
                            options = categoryLabels,
                            selectedIndex = selectedCategoryIndex,
                            onSelected = { selectedCategoryIndex = it }
                        )
                    }

                    CampusTextField(
                        value = contentText,
                        onValueChange = {
                            if (it.length <= maxChars + 20) {
                                contentText = it
                                hasTouchedContent = true
                            }
                        },
                        label = bi("Post content", "محتوى المنشور"),
                        placeholder = bi(
                            "Share a study resource, project milestone, or academic question...",
                            "شارك ملخصاً دراسياً أو إنجازاً في مشروعك أو سؤالاً أكاديمياً..."
                        ),
                        singleLine = false,
                        maxLines = 8,
                        errorText = contentError,
                        supportingText = bi(
                            "$trimmedLength / $maxChars characters",
                            "$trimmedLength / $maxChars حرف"
                        )
                    )
                }
            }

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                intensity = GlassIntensity.Regular
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = bi("Course tag (optional)", "كود المقرر (اختياري)"),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        CampusFilterChipRow(
                            options = courseChipLabels,
                            selectedIndex = selectedCourseIndex,
                            onSelected = { idx -> selectedCourseCode = courseCodes[idx] }
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = bi("Tags", "الوسوم"),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val allChipTags = (SuggestedAcademicTags + selectedTags).distinct()
                            allChipTags.forEach { tag ->
                                val isSelected = tag in selectedTags
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedTags.remove(tag) else selectedTags.add(tag)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    label = {
                                        Text(
                                            text = "#$tag",
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusTextField(
                                value = customTagInput,
                                onValueChange = { customTagInput = it },
                                label = bi("Custom tag", "وسم مخصص"),
                                placeholder = bi("e.g. Robotics", "مثال: Robotics"),
                                modifier = Modifier.weight(1f)
                            )
                            CampusSecondaryButton(
                                text = bi("Add", "إضافة"),
                                enabled = customTagInput.trim().isNotEmpty(),
                                leadingIcon = {
                                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                },
                                onClick = {
                                    val clean = customTagInput.trim().removePrefix("#").replace(" ", "")
                                    if (clean.isNotEmpty() && clean !in selectedTags) {
                                        selectedTags.add(clean)
                                    }
                                    customTagInput = ""
                                }
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = bi("Attach file (optional)", "إرفاق ملف (اختياري)"),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CampusSecondaryButton(
                                text = if (isUploadingMedia) {
                                    bi("Uploading...", "جاري الرفع...")
                                } else {
                                    bi("Attach photo", "إرفاق صورة")
                                },
                                enabled = !isUploadingMedia && !uiState.isLoading,
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CampusSecondaryButton(
                                text = bi("Attach file", "إرفاق ملف"),
                                enabled = !isUploadingMedia && !uiState.isLoading,
                                onClick = { mediaPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (attachedFileName != null) {
                            CampusTagChip(text = attachedFileName!!)
                        }
                        if (!uploadError.isNullOrBlank()) {
                            ErrorBanner(message = uploadError!!)
                        }
                        val bannerMsg = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                        if (uiState.isBannerError && !bannerMsg.isNullOrBlank()) {
                            ErrorBanner(message = bannerMsg)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(CampusSpacing.lg))
        }
    }
}
