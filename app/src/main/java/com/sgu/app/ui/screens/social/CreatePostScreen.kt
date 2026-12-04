package com.sgu.app.ui.screens.social

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.CommunityViewModel

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sgu.app.network.ApiResult
import com.sgu.app.state.*
import com.sgu.app.ui.components.buttons.SguSecondaryButton
import com.sgu.app.ui.components.cards.SguAvatar
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.surfaces.SguActionButton
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSurface
import com.sgu.app.ui.components.inputs.SguTextField
import com.sgu.app.ui.components.media.SafeUriReadResult
import com.sgu.app.ui.components.media.SafeUriReader
import com.sgu.app.ui.components.media.prepareMediaBytesForUpload
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguSurfaceElevation
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CreatePostScreen(
    appState: SguAppState,
    onBack: () -> Unit,
    onPostCreated: () -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val currentUser = uiState.currentUser
    val glass = SguSurfaceTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var contentText by rememberSaveable { mutableStateOf("") }
    var hasTouchedContent by rememberSaveable { mutableStateOf(false) }
    var attachedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var attachedMediaId by rememberSaveable { mutableStateOf<String?>(null) }
    var isUploadingMedia by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    fun handlePickedUri(
        uri: Uri,
        defaultFileName: String,
        defaultMimeType: String,
        unreadableEn: String,
        unreadableAr: String
    ) {
        isUploadingMedia = true
        uploadError = null
        scope.launch {
            when (val readResult = SafeUriReader.readUri(
                context = context,
                uri = uri,
                defaultFileName = defaultFileName,
                defaultMimeType = defaultMimeType
            )) {
                is SafeUriReadResult.TooLarge -> {
                    isUploadingMedia = false
                    uploadError = bi(
                        "File exceeds the 15 MB upload limit.",
                        "يتجاوز الملف الحد الأقصى للرفع (١٥ ميجابايت).",
                        isArabic
                    )
                }
                SafeUriReadResult.EmptyOrUnreadable -> {
                    isUploadingMedia = false
                    uploadError = bi(unreadableEn, unreadableAr, isArabic)
                }
                is SafeUriReadResult.Success -> {
                    val (bytes, uploadName, mimeType) = withContext(Dispatchers.Default) {
                        prepareMediaBytesForUpload(
                            bytes = readResult.bytes,
                            filename = readResult.fileName,
                            mimeType = readResult.mimeType
                        )
                    }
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
                                uploadError = result.message.ifBlank {
                                    bi("Upload rejected by server.", "رفض الخادم رفع الملف.", isArabic)
                                }
                            }
                            is ApiResult.NetworkError -> {
                                attachedFileName = null
                                attachedMediaId = null
                                uploadError = result.message.ifBlank {
                                    bi("Network error during upload.", "خطأ في الشبكة أثناء الرفع.", isArabic)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            handlePickedUri(
                uri = uri,
                defaultFileName = "post_attachment",
                defaultMimeType = "application/octet-stream",
                unreadableEn = "Could not read selected file.",
                unreadableAr = "تعذر قراءة الملف المختار."
            )
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            handlePickedUri(
                uri = uri,
                defaultFileName = "post_photo.jpg",
                defaultMimeType = "image/jpeg",
                unreadableEn = "Could not read selected image.",
                unreadableAr = "تعذر قراءة الصورة المختارة."
            )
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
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
                SguSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                    shape = SguSurfaceShapes.card,
                    elevation = SguSurfaceElevation.floating
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                    ) {
                        SguActionButton(
                            text = bi("Cancel", "إلغاء"),
                            onClick = onBack,
                            prominent = false,
                            modifier = Modifier.weight(1f)
                        )
                        SguActionButton(
                            text = bi("Publish post", "نشر المنشور"),
                            prominent = true,
                            enabled = isContentValid && !isUploadingMedia && !uiState.isLoading,
                            onClick = {
                                hasTouchedContent = true
                                if (isContentValid) {
                                    communicationViewModel.createSocialPost(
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
                .padding(SguSpacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            SguCard(
                modifier = Modifier.fillMaxWidth(),
                tone = SguSurfaceTone.Regular
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SguAvatar(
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
                            SguTagChip(text = currentUser.role.displayName(isArabic))
                            Text(
                                text = currentUser.displayDepartment(isArabic),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }

            SguCard(
                modifier = Modifier.fillMaxWidth(),
                tone = SguSurfaceTone.Regular
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
                    SguTextField(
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

            SguCard(
                modifier = Modifier.fillMaxWidth(),
                tone = SguSurfaceTone.Regular
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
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
                            SguSecondaryButton(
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
                            SguSecondaryButton(
                                text = bi("Attach file", "إرفاق ملف"),
                                enabled = !isUploadingMedia && !uiState.isLoading,
                                onClick = { mediaPicker.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (attachedFileName != null) {
                            SguTagChip(text = attachedFileName!!)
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

            Spacer(modifier = Modifier.height(SguSpacing.lg))
        }
    }
}
