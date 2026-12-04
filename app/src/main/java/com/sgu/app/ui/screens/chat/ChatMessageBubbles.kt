package com.sgu.app.ui.screens.chat

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.ChatViewModel

import android.net.Uri
import com.sgu.app.notifications.ActiveChatTracker
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import android.graphics.BitmapFactory
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.sgu.app.ui.components.media.SafeUriReadResult
import com.sgu.app.ui.components.media.SafeUriReader
import com.sgu.app.ui.components.media.prepareMediaBytesForUpload
import androidx.compose.animation.AnimatedVisibility

import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import android.graphics.Bitmap
import com.sgu.app.ui.components.media.RemoteImageLoader
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ChatAttachment
import com.sgu.app.model.ChatConversation
import com.sgu.app.model.ChatMessage
import com.sgu.app.model.User
import com.sgu.app.network.ApiResult
import com.sgu.app.state.*
import com.sgu.app.ui.components.cards.SguAvatar
import com.sgu.app.ui.components.navigation.SguModalBottomSheet
import com.sgu.app.ui.components.inputs.SguSearchBar
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.buttons.SguTextButton
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.surfaces.SguIconButton
import com.sgu.app.ui.components.surfaces.SguSurface
import com.sgu.app.ui.theme.SguGradients
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.SguSurfaceElevation
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun AcademicMessageItem(
    message: ChatMessage,
    appState: SguAppState,
    isGroupChat: Boolean,
    isArabic: Boolean,
    searchQuery: String,
    isHighlightedMatch: Boolean,
    isFocusedMatch: Boolean,
    onReplyClick: () -> Unit,
    onPhotoClick: (Bitmap, String) -> Unit,
    onAttachmentClick: (ChatAttachment) -> Unit
) {
    val glass = SguSurfaceTheme.colors
    val isFromMe = message.isFromMe
    // Always place sender (me) on the Right and receiver (other) on the Left in both Arabic & English
    val alignment = if (isFromMe) AbsoluteAlignment.Right else AbsoluteAlignment.Left
    val bubbleShape = if (isFromMe) {
        RectangleShape
    } else {
        RectangleShape
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val outgoingBg = if (isDark) Color(0xFF005C4B) else Color(0xFFD9FDD3)
    val incomingBg = if (isDark) Color(0xFF202C33) else Color(0xFFFFFFFF)

    val bodyColor = if (isDark) Color(0xFFE9EDEF) else Color(0xFF111B21)
    val metaColor = if (isFromMe) {
        if (isDark) Color(0xFFE9EDEF).copy(alpha = 0.68f) else Color(0xFF667781)
    } else {
        if (isDark) Color(0xFF8696A0) else Color(0xFF667781)
    }
    val replyBoxColor = if (isFromMe) {
        Color.White.copy(alpha = 0.14f)
    } else if (isDark) {
        Color(0xFF111827)
    } else {
        Color(0xFFF1F5F9)
    }
    val replyTextColor = if (isFromMe) Color.White.copy(alpha = 0.92f) else glass.textPrimary
    val replyAccentBarColor = if (isFromMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.primary

    val matchContainerTint = when {
        isFocusedMatch -> MaterialTheme.colorScheme.tertiaryContainer
        isHighlightedMatch -> MaterialTheme.colorScheme.secondaryContainer
        else -> null
    }

    val messageText = bi(message.textEn, message.textAr, isArabic)
    val senderName = bi(message.senderNameEn, message.senderNameAr, isArabic)
    val replyPreview = if (isArabic) message.replyPreviewAr else message.replyPreviewEn

    val highlightedBody = buildHighlightedText(
        text = messageText,
        query = searchQuery,
        highlightBg = MaterialTheme.colorScheme.tertiaryContainer,
        highlightFg = MaterialTheme.colorScheme.onTertiaryContainer
    )

    val isPhotoAttachment = message.attachment != null && isImageAttachment(message.attachment)
    val isPurePhotoBubble = isPhotoAttachment && messageText.isBlank() && replyPreview.isNullOrBlank()
    val readTickColor = if (message.isRead) Color(0xFF53BDEB) else metaColor
    val compactTime = message.timestamp.substringAfter(" ").ifBlank { message.timestamp }

    val bubbleContent: @Composable () -> Unit = {
        Column(
            modifier = if (isPurePhotoBubble) {
                Modifier.padding(4.dp)
            } else {
                Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!replyPreview.isNullOrBlank()) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = replyBoxColor,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(28.dp)
                                .background(color = replyAccentBarColor, shape = RectangleShape)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val replyDir = messageLayoutDirection(replyPreview, isArabic)
                        CompositionLocalProvider(LocalLayoutDirection provides replyDir) {
                            Text(
                                text = replyPreview,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Content
                                ),
                                color = replyTextColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (message.attachment != null) {
                AttachmentPreviewCard(
                    attachment = message.attachment,
                    appState = appState,
                    isArabic = isArabic,
                    overlayTimestamp = if (isPurePhotoBubble) compactTime else null,
                    overlayIsFromMe = isFromMe,
                    overlayIsRead = message.isRead,
                    onPhotoClick = { bmp -> onPhotoClick(bmp, messageText.ifBlank { message.attachment.fileName }) },
                    onClick = { onAttachmentClick(message.attachment) }
                )
            }

            if (messageText.isNotBlank()) {
                val msgDir = messageLayoutDirection(messageText, isArabic)
                CompositionLocalProvider(LocalLayoutDirection provides msgDir) {
                    Text(
                        text = highlightedBody,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = TextDirection.Content
                        ),
                        color = bodyColor
                    )
                }
            }

            if (!isPurePhotoBubble) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        modifier = Modifier.align(AbsoluteAlignment.Right),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = compactTime,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = metaColor
                        )
                        if (isFromMe) {
                            Icon(
                                imageVector = if (message.isRead) Icons.Default.DoneAll else Icons.Default.Check,
                                contentDescription = if (message.isRead) {
                                    bi("Read", "مقروءة", isArabic)
                                } else {
                                    bi("Sent", "مُرسلة", isArabic)
                                },
                                tint = readTickColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        if (!isFromMe && isGroupChat) {
            Text(
                text = senderName,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp, bottom = 3.dp)
            )
        }

        Surface(
            modifier = Modifier
                .widthIn(min = 84.dp, max = 300.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onReplyClick
                ),
            shape = bubbleShape,
            color = matchContainerTint ?: if (isFromMe) outgoingBg else incomingBg,
            contentColor = bodyColor

        ) {
            bubbleContent()
        }

    }
}

internal fun isImageAttachment(attachment: ChatAttachment): Boolean {
    val lowerName = attachment.fileName.lowercase()
    return attachment.mimeType.startsWith("image/", ignoreCase = true) ||
        attachment.fileType.uppercase() in setOf("JPEG", "JPG", "PNG", "WEBP", "GIF", "IMAGE", "HEIC") ||
        lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
        lowerName.endsWith(".png") || lowerName.endsWith(".webp") || lowerName.endsWith(".gif")
}

@Composable
internal fun AttachmentPreviewCard(
    attachment: ChatAttachment,
    appState: SguAppState,
    isArabic: Boolean,
    overlayTimestamp: String? = null,
    overlayIsFromMe: Boolean = false,
    overlayIsRead: Boolean = false,
    onPhotoClick: (Bitmap) -> Unit = {},
    onClick: () -> Unit
) {
    val glass = SguSurfaceTheme.colors
    val isImage = isImageAttachment(attachment)
    val context = LocalContext.current
    var imageUrl by remember(attachment.id, attachment.previewUrl) { mutableStateOf(attachment.previewUrl) }
    var bitmap by remember(attachment.id) {
        mutableStateOf<Bitmap?>(
            if (attachment.id.isNotBlank()) RemoteImageLoader.getCached("chat_media_${attachment.id}") else null
        )
    }
    var isLoadingPhoto by remember(attachment.id) { mutableStateOf(isImage && bitmap == null) }

    if (isImage && (attachment.id.isNotBlank() || !attachment.previewUrl.isNullOrBlank())) {
        LaunchedEffect(attachment.id, attachment.previewUrl) {
            if (bitmap == null && imageUrl.isNullOrBlank() && attachment.id.isNotBlank()) {
                appState.resolveMediaUrl(attachment.id) { resolved ->
                    if (!resolved.isNullOrBlank()) {
                        imageUrl = resolved
                    } else {
                        isLoadingPhoto = false
                    }
                }
            }
        }
        LaunchedEffect(imageUrl) {
            val url = imageUrl
            if (bitmap == null && !url.isNullOrBlank()) {
                val loaded = RemoteImageLoader.loadBitmap(
                    context = context,
                    url = url,
                    cacheKey = "chat_media_${attachment.id.ifBlank { url.hashCode() }}"
                )
                bitmap = loaded
                isLoadingPhoto = false
            }
        }

        val loadedBitmap = bitmap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 165.dp, max = 260.dp)
                .clip(RectangleShape)
                .background(Color(0xFF0F172A).copy(alpha = 0.25f))
                .clickable {
                    if (loadedBitmap != null) onPhotoClick(loadedBitmap) else onClick()
                },
            contentAlignment = Alignment.Center
        ) {
            if (loadedBitmap != null) {
                Image(
                    bitmap = loadedBitmap.asImageBitmap(),
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 165.dp, max = 260.dp)
                )
            } else if (isLoadingPhoto) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        strokeWidth = 2.5.dp,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        text = bi("Loading photo...", "جارٍ تحميل الصورة...", isArabic),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(20.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Image,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = attachment.fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!overlayTimestamp.isNullOrBlank()) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = RectangleShape,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = overlayTimestamp,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = Color.White
                            )
                            if (overlayIsFromMe) {
                                Icon(
                                    imageVector = if (overlayIsRead) Icons.Default.DoneAll else Icons.Default.Check,
                                    contentDescription = if (overlayIsRead) {
                                        bi("Read", "مقروءة", isArabic)
                                    } else {
                                        bi("Sent", "مُرسلة", isArabic)
                                    },
                                    tint = if (overlayIsRead) Color(0xFF53BDEB) else Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }
    val icon = attachmentIconForType(attachment.fileType)
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = glass.fillThick,

        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.fileName,
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${attachment.fileType} · ${attachment.fileSize}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
        }
    }
}


internal fun attachmentIconForType(fileType: String): ImageVector = when (fileType.lowercase()) {
    "pdf" -> Icons.Default.PictureAsPdf
    "image", "png", "jpg" -> Icons.Default.Image
    "slides", "pptx" -> Icons.Default.Slideshow
    else -> Icons.Default.Description
}

internal fun buildHighlightedText(
    text: String,
    query: String,
    highlightBg: Color,
    highlightFg: Color
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        val lowerText = text.lowercase()
        val lowerQuery = cleanQuery.lowercase()
        var startIndex = 0
        while (startIndex < text.length) {
            val found = lowerText.indexOf(lowerQuery, startIndex)
            if (found < 0) {
                append(text.substring(startIndex))
                break
            }
            if (found > startIndex) {
                append(text.substring(startIndex, found))
            }
            withStyle(
                SpanStyle(
                    background = highlightBg,
                    color = highlightFg,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(text.substring(found, found + cleanQuery.length))
            }
            startIndex = found + cleanQuery.length
        }
    }
}


internal fun messageLayoutDirection(text: String, fallbackIsArabic: Boolean): LayoutDirection {
    for (ch in text) {
        val dir = Character.getDirectionality(ch)
        if (dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
            dir == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC
        ) {
            return LayoutDirection.Rtl
        }
        if (dir == Character.DIRECTIONALITY_LEFT_TO_RIGHT) {
            return LayoutDirection.Ltr
        }
    }
    return if (fallbackIsArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
}
