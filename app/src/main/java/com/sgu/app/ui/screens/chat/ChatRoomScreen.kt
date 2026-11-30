package com.sgu.app.ui.screens.chat

import android.net.Uri
import com.sgu.app.notifications.ActiveChatTracker
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
import android.graphics.BitmapFactory
import android.content.Intent
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.sgu.app.ui.components.media.prepareMediaBytesForUpload
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material.icons.filled.NotificationsOff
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
import androidx.compose.material3.Switch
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
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.navigation.CampusModalBottomSheet
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.buttons.CampusTextButton
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.chat.TypingIndicator
import com.sgu.app.ui.theme.CampusGradients
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.material3.CircularProgressIndicator
import kotlinx.coroutines.launch

private val QuickReactions = listOf("👍", "❤️", "🎯", "👏", "🎉")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    conversationId: String,
    appState: CampusAppState,
    onBack: () -> Unit,
    onOpenSharedMedia: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val glass = GlassTheme.colors
    val context = LocalContext.current

    val conversation = uiState.data.conversations.firstOrNull { it.id == conversationId }
    val messages = remember(uiState.data.chatMessages, conversationId) {
        uiState.data.chatMessages.filter { it.conversationId == conversationId }.sortedWith(compareBy<ChatMessage>({ it.timestamp }, { it.id }))
    }
    val sharedMediaCount = remember(uiState.data.sharedMediaItems, conversationId) {
        uiState.data.sharedMediaItems.count { it.conversationId == conversationId }
    }

    var draftText by rememberSaveable { mutableStateOf("") }
    var replyingToMessageId by rememberSaveable { mutableStateOf<String?>(null) }
    var stagedAttachment by remember { mutableStateOf<ChatAttachment?>(null) }
    var stagedMediaPublicId by remember { mutableStateOf<String?>(null) }
    var stagedPreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isUploadingAttachment by remember { mutableStateOf(false) }
    var fullscreenPhoto by remember { mutableStateOf<Pair<Bitmap, String>?>(null) }
    var activeMessageActionId by remember { mutableStateOf<String?>(null) }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isUploadingAttachment = true
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                val resolver = context.contentResolver
                val fileName = resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "attachment"
                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                val rawBytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                if (rawBytes == null || rawBytes.isEmpty()) {
                    null
                } else {
                    val (preparedBytes, preparedName, preparedMime) = prepareMediaBytesForUpload(rawBytes, fileName, mimeType)
                    Triple(preparedBytes, preparedName, preparedMime) to Pair(fileName, mimeType)
                }
            }
            if (prepared == null) {
                isUploadingAttachment = false
                snackbarHostState.showSnackbar(
                    bi("Unable to read selected file.", "تعذر قراءة الملف المختار.", isArabic)
                )
                return@launch
            }
            val (uploadTriple, origMeta) = prepared
            val (preparedBytes, preparedName, preparedMime) = uploadTriple
            val (fileName, mimeType) = origMeta
            val sizeLabel = if (preparedBytes.size >= 1024 * 1024) {
                "${(preparedBytes.size / (1024 * 1024.0)).let { kotlin.math.round(it * 10) / 10 }} MB"
            } else {
                "${(preparedBytes.size / 1024).coerceAtLeast(1)} KB"
            }
            val fileType = when {
                preparedMime.contains("image", ignoreCase = true) -> "Image"
                preparedMime.contains("pdf", ignoreCase = true) -> "PDF"
                preparedMime.contains("presentation", ignoreCase = true) || preparedMime.contains("powerpoint", ignoreCase = true) -> "Slides"
                else -> "File"
            }
            appState.uploadMedia(
                bytes = preparedBytes,
                filename = preparedName,
                mimeType = preparedMime,
                category = "general"
            ) { result ->
                isUploadingAttachment = false
                when (result) {
                is ApiResult.Success -> {
                    val mediaId = result.data.effectiveMediaId.ifBlank { null }
                    stagedMediaPublicId = mediaId
                    stagedAttachment = ChatAttachment(
                        id = mediaId ?: fileName,
                        fileName = fileName,
                        fileType = fileType,
                        fileSize = sizeLabel,
                        mimeType = preparedMime,
                        previewUrl = result.data.url
                    )
                    if (preparedMime.startsWith("image/", ignoreCase = true)) {
                        scope.launch {
                            stagedPreviewBitmap = withContext(Dispatchers.IO) {
                                runCatching { BitmapFactory.decodeByteArray(preparedBytes, 0, preparedBytes.size) }.getOrNull()
                            }
                        }
                    } else {
                        stagedPreviewBitmap = null
                    }
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            bi(
                                "Attached $fileName. Add a note or tap send.",
                                "تم إرفاق $fileName. أضف ملاحظة أو اضغط إرسال.",
                                isArabic
                            )
                        )
                    }
                }
                is ApiResult.HttpError -> {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            result.message.ifBlank { bi("Upload rejected by server.", "رفض الخادم رفع الملف.", isArabic) }
                        )
                    }
                }
                is ApiResult.NetworkError -> {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            result.message.ifBlank { bi("Network error during upload.", "خطأ في الشبكة أثناء الرفع.", isArabic) }
                        )
                    }
                }
            }
            }
        }
    }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var currentMatchCursor by rememberSaveable { mutableIntStateOf(0) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var isMuted by rememberSaveable(conversationId) { mutableStateOf(false) }

    val replyingToMessage = remember(messages, replyingToMessageId) {
        messages.firstOrNull { it.id == replyingToMessageId }
    }

    val matchingMessageIndices = remember(messages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            emptyList()
        } else {
            messages.mapIndexedNotNull { index, msg ->
                val matches = msg.textEn.lowercase().contains(q) ||
                    msg.textAr.lowercase().contains(q) ||
                    msg.senderNameEn.lowercase().contains(q) ||
                    msg.senderNameAr.lowercase().contains(q) ||
                    (msg.attachment?.fileName?.lowercase()?.contains(q) == true)
                if (matches) index else null
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(conversationId, lifecycleOwner) {
        ActiveChatTracker.activeConversationId = conversationId
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    ActiveChatTracker.activeConversationId = conversationId
                    if (!uiState.isOffline) {
                        appState.markConversationRead(conversationId)
                    }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    if (ActiveChatTracker.activeConversationId == conversationId) {
                        ActiveChatTracker.activeConversationId = null
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (ActiveChatTracker.activeConversationId == conversationId) {
                ActiveChatTracker.activeConversationId = null
            }
        }
    }

    DisposableEffect(conversationId, uiState.isOffline) {
        if (!uiState.isOffline) {
            appState.subscribeConversationRealtime(conversationId)
        }
        onDispose {
            appState.unsubscribeConversationRealtime()
        }
    }

    LaunchedEffect(conversationId) {
        if (!uiState.isOffline) {
            appState.loadConversationMessages(conversationId, silent = false)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty() && !isSearchOpen) {
            listState.animateScrollToItem(messages.size)
        }
    }

    LaunchedEffect(matchingMessageIndices) {
        currentMatchCursor = 0
        if (matchingMessageIndices.isNotEmpty()) {
            listState.animateScrollToItem(matchingMessageIndices.first() + 1)
        }
    }

    if (conversation == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = glass.fillThick,
                        titleContentColor = glass.textPrimary
                    ),
                    title = { Text(bi("Conversation", "المحادثة")) },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = bi("Go back", "رجوع")
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            EmptyStateView(
                title = bi("Conversation unavailable", "المحادثة غير متاحة"),
                description = bi(
                    "This conversation could not be found.",
                    "تعذر العثور على هذه المحادثة."
                ),
                actionLabel = bi("Back to messages", "العودة إلى الرسائل"),
                onAction = onBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
        return
    }

    val participantName = bi(conversation.participantNameEn, conversation.participantNameAr, isArabic)
    val participantUser = remember(uiState.data.users, conversation.participantId) {
        uiState.data.users.firstOrNull { it.id == conversation.participantId }
    }
    val groupMembers = remember(uiState.data.users, uiState.currentUser.id, conversation.participantId) {
        uiState.data.users.filter {
            it.id == uiState.currentUser.id || it.id == conversation.participantId
        }
    }
    val showLiveTyping = conversation.isTyping

    val headerSubtitle = when {
        conversation.isGroup -> {
            val countText = bi("${groupMembers.size} members", "${groupMembers.size} أعضاء", isArabic)
            if (!conversation.courseCode.isNullOrBlank()) {
                "$countText · ${conversation.courseCode}"
            } else {
                countText
            }
        }
        conversation.isOnline -> bi(
            "Online · ${conversation.participantRole.displayNameEn}",
            "متصل الآن · ${conversation.participantRole.displayNameAr}",
            isArabic
        )
        else -> conversation.participantRole.displayName(isArabic)
    }

    val isWaDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val waBgColor = if (isWaDark) Color(0xFF0B141A) else Color(0xFFEFEAE2)
    val waTopBarBg = if (isWaDark) Color(0xFF1F2C34) else Color(0xFFFFFFFF)
    val waTopBarText = if (isWaDark) Color(0xFFE9EDEF) else Color(0xFF111B21)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = waBgColor,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = waTopBarBg,
                        titleContentColor = waTopBarText
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = bi("Go back", "رجوع"),
                                tint = glass.textPrimary
                            )
                        }
                    },
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showInfoSheet = true }
                                .padding(vertical = 4.dp)
                        ) {
                            CampusAvatar(
                                initials = conversation.avatarInitials,
                                size = 38.dp,
                                isOnline = false,
                                containerColor = if (conversation.isGroup) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (conversation.isGroup) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = participantName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glass.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = headerSubtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (conversation.isOnline && !conversation.isGroup) {
                                        CampusTheme.extendedColors.success
                                    } else {
                                        glass.textSecondary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        GlassIconButton(
                            onClick = {
                                isSearchOpen = !isSearchOpen
                                if (!isSearchOpen) searchQuery = ""
                            },
                            icon = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                            contentDescription = if (isSearchOpen) {
                                bi("Close message search", "إغلاق البحث في الرسائل")
                            } else {
                                bi("Search messages", "البحث في الرسائل")
                            }
                        )
                        GlassIconButton(
                            onClick = { showInfoSheet = true },
                            icon = Icons.Default.Info,
                            contentDescription = bi("Conversation info", "معلومات المحادثة")
                        )
                    }
                )

                AnimatedVisibility(visible = isSearchOpen) {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        intensity = GlassIntensity.Thick,
                        shape = RoundedCornerShape(24.dp),
                        elevation = GlassElevation.subtle
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CampusSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = bi(
                                    "Search messages in this chat...",
                                    "ابحث في رسائل هذه المحادثة..."
                                )
                            )
                            if (searchQuery.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val matchSummary = if (matchingMessageIndices.isEmpty()) {
                                        bi("No matching messages", "لا توجد رسائل مطابقة", isArabic)
                                    } else {
                                        bi(
                                            "${currentMatchCursor + 1} of ${matchingMessageIndices.size} matches",
                                            "${currentMatchCursor + 1} من ${matchingMessageIndices.size} نتائج",
                                            isArabic
                                        )
                                    }
                                    Text(
                                        text = matchSummary,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = if (matchingMessageIndices.isEmpty()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                                    if (matchingMessageIndices.size > 1) {
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    val prev = (currentMatchCursor - 1 + matchingMessageIndices.size) % matchingMessageIndices.size
                                                    currentMatchCursor = prev
                                                    scope.launch {
                                                        listState.animateScrollToItem(matchingMessageIndices[prev] + 1)
                                                    }
                                                },
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowUp,
                                                    contentDescription = bi("Previous match", "النتيجة السابقة"),
                                                    tint = glass.textPrimary
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val next = (currentMatchCursor + 1) % matchingMessageIndices.size
                                                    currentMatchCursor = next
                                                    scope.launch {
                                                        listState.animateScrollToItem(matchingMessageIndices[next] + 1)
                                                    }
                                                },
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.KeyboardArrowDown,
                                                    contentDescription = bi("Next match", "النتيجة التالية"),
                                                    tint = glass.textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = glass.borderSubtle)
            }
        },
        bottomBar = {
            ChatComposerBar(
                draftText = draftText,
                onDraftChange = { draftText = it },
                replyingTo = replyingToMessage,
                stagedAttachment = stagedAttachment,
                stagedPreviewBitmap = stagedPreviewBitmap,
                isUploadingAttachment = isUploadingAttachment,
                isArabic = isArabic,
                onCancelReply = { replyingToMessageId = null },
                onRemoveAttachment = {
                    stagedAttachment = null
                    stagedMediaPublicId = null
                    stagedPreviewBitmap = null
                },
                onOpenAttachmentPicker = {
                    if (!isUploadingAttachment) {
                        docPickerLauncher.launch(arrayOf("image/*", "application/pdf", "*/*"))
                    }
                },
                onSend = {
                    appState.sendMessage(
                        conversationId = conversation.id,
                        text = draftText,
                        mediaPublicId = stagedMediaPublicId,
                        replyToMessageId = replyingToMessageId
                    ) { ok ->
                        if (ok) {
                            draftText = ""
                            replyingToMessageId = null
                            stagedAttachment = null
                            stagedMediaPublicId = null
                            stagedPreviewBitmap = null
                            activeMessageActionId = null
                        } else {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    bi("Failed to send message.", "فشل إرسال الرسالة.", isArabic)
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(waBgColor)
        ) {
            val patternInk = if (isWaDark) Color(0xFFE9EDEF).copy(alpha = 0.035f) else Color(0xFF111B21).copy(alpha = 0.045f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 54.dp.toPx()
                val cols = (size.width / step).toInt() + 2
                val rows = (size.height / step).toInt() + 2
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        val cx = c * step + if (r % 2 == 0) 0f else step * 0.5f
                        val cy = r * step
                        when ((r + c) % 3) {
                            0 -> drawCircle(color = patternInk, radius = 6.dp.toPx(), center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx()))
                            1 -> drawLine(color = patternInk, start = Offset(cx - 6.dp.toPx(), cy), end = Offset(cx + 6.dp.toPx(), cy), strokeWidth = 1.2.dp.toPx())
                            else -> drawCircle(color = patternInk, radius = 2.5.dp.toPx(), center = Offset(cx, cy))
                        }
                    }
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
            item(key = "channel_banner") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    GlassSurface(
                        intensity = GlassIntensity.Regular,
                        shape = GlassShapes.pill,
                        elevation = GlassElevation.subtle
                    ) {
                        Text(
                            text = if (!conversation.courseCode.isNullOrBlank()) {
                                bi(
                                    "${conversation.courseCode} · Official SGU academic channel",
                                    "${conversation.courseCode} · قناة أكاديمية رسمية بجامعة SGU"
                                )
                            } else {
                                bi(
                                    "Official SGU campus messaging",
                                    "المراسلات الجامعية الرسمية بجامعة SGU"
                                )
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = glass.textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (messages.isEmpty()) {
                item(key = "empty_chat") {
                    EmptyStateView(
                        title = bi("Start the conversation", "ابدأ المحادثة"),
                        description = bi(
                            "Send a message or attach course notes to collaborate with $participantName.",
                            "أرسل رسالة أو أرفق ملفات المقرر للتواصل مع $participantName."
                        ),
                        modifier = Modifier.padding(vertical = CampusSpacing.xxl)
                    )
                }
            } else {
                itemsIndexed(
                    items = messages,
                    key = { _, msg -> msg.id }
                ) { index, message ->
                    val isSearchMatch = index in matchingMessageIndices
                    val isFocusedMatch = matchingMessageIndices.getOrNull(currentMatchCursor) == index
                    AcademicMessageItem(
                        message = message,
                        appState = appState,
                        isGroupChat = conversation.isGroup,
                        isArabic = isArabic,
                        searchQuery = if (isSearchOpen) searchQuery else "",
                        isHighlightedMatch = isSearchMatch,
                        isFocusedMatch = isFocusedMatch,
                        isActionBarExpanded = activeMessageActionId == message.id,
                        onToggleActionBar = {
                            activeMessageActionId = if (activeMessageActionId == message.id) null else message.id
                        },
                        onReplyClick = {
                            replyingToMessageId = message.id
                            activeMessageActionId = null
                        },
                        onReactionToggle = { emoji ->
                            activeMessageActionId = null
                            appState.toggleMessageReaction(message.id, emoji)
                        },
                        onPhotoClick = { bmp, caption ->
                            fullscreenPhoto = bmp to caption
                        },
                        onAttachmentClick = { attachment ->
                            val direct = attachment.previewUrl
                            if (!direct.isNullOrBlank()) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(direct)))
                                }
                            } else if (attachment.id.isNotBlank()) {
                                appState.resolveMediaUrl(attachment.id) { url ->
                                    if (!url.isNullOrBlank()) {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }
                                    } else {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                bi(
                                                    "Unable to open ${attachment.fileName}",
                                                    "تعذر فتح ${attachment.fileName}",
                                                    isArabic
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )
                }
            }

            if (showLiveTyping) {
                item(key = "typing_indicator") {
                    val typingActor = bi("$participantName is typing...", "$participantName يكتب الآن...", isArabic)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Absolute.Left
                    ) {
                        TypingIndicator(label = typingActor)
                    }
                }
            }
            }
        }
    }

    fullscreenPhoto?.let { (bmp, caption) ->
        Dialog(
            onDismissRequest = { fullscreenPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { fullscreenPhoto = null }
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = caption,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                IconButton(
                    onClick = { fullscreenPhoto = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = bi("Close", "إغلاق", isArabic),
                        tint = Color.White
                    )
                }
                if (caption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.6f))
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showInfoSheet) {
        ConversationInfoModalSheet(
            conversation = conversation,
            participantUser = participantUser,
            groupMembers = groupMembers,
            sharedMediaCount = sharedMediaCount,
            isMuted = isMuted,
            isArabic = isArabic,
            onToggleMute = { muted ->
                isMuted = muted
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (muted) {
                            bi("Notifications muted for this chat.", "تم كتم إشعارات هذه المحادثة.", isArabic)
                        } else {
                            bi("Notifications unmuted.", "تم تفعيل إشعارات هذه المحادثة.", isArabic)
                        }
                    )
                }
            },
            onOpenSharedMedia = {
                showInfoSheet = false
                onOpenSharedMedia(conversation.id)
            },
            onDismiss = { showInfoSheet = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun AcademicMessageItem(
    message: ChatMessage,
    appState: CampusAppState,
    isGroupChat: Boolean,
    isArabic: Boolean,
    searchQuery: String,
    isHighlightedMatch: Boolean,
    isFocusedMatch: Boolean,
    isActionBarExpanded: Boolean,
    onToggleActionBar: () -> Unit,
    onReplyClick: () -> Unit,
    onReactionToggle: (String) -> Unit,
    onPhotoClick: (Bitmap, String) -> Unit,
    onAttachmentClick: (ChatAttachment) -> Unit
) {
    val glass = GlassTheme.colors
    val isFromMe = message.isFromMe
    // Always place sender (me) on the Right and receiver (other) on the Left in both Arabic & English
    val alignment = if (isFromMe) AbsoluteAlignment.Right else AbsoluteAlignment.Left
    val bubbleShape = if (isFromMe) {
        AbsoluteRoundedCornerShape(topLeft = 14.dp, topRight = 3.dp, bottomLeft = 14.dp, bottomRight = 14.dp)
    } else {
        AbsoluteRoundedCornerShape(topLeft = 3.dp, topRight = 14.dp, bottomLeft = 14.dp, bottomRight = 14.dp)
    }

    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val outgoingBg = if (isDark) Color(0xFF005C4B) else Color(0xFFD9FDD3)
    val incomingBg = if (isDark) Color(0xFF202C33) else Color(0xFFFFFFFF)
    val incomingBorder = if (isDark) BorderStroke(0.4.dp, Color(0xFF2A3942)) else BorderStroke(0.5.dp, Color(0xFFE2E8F0))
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

    val matchBorder = when {
        isFocusedMatch -> BorderStroke(2.dp, MaterialTheme.colorScheme.tertiary)
        isHighlightedMatch -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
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
                                .background(color = replyAccentBarColor, shape = CircleShape)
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
                    onClick = onToggleActionBar,
                    onLongClick = onToggleActionBar
                ),
            shape = bubbleShape,
            color = if (isFromMe) outgoingBg else incomingBg,
            contentColor = bodyColor,
            border = matchBorder ?: if (!isFromMe) incomingBorder else null
        ) {
            bubbleContent()
        }

        AnimatedVisibility(visible = isActionBarExpanded) {
            GlassSurface(
                modifier = Modifier.padding(top = 6.dp),
                intensity = GlassIntensity.Thick,
                shape = GlassShapes.pill,
                elevation = GlassElevation.card
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickReactions.forEach { emoji ->
                        val active = emoji in message.reactions
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .clickable { onReactionToggle(emoji) }
                                .semantics {
                                    contentDescription = bi(
                                        "React with $emoji",
                                        "تفاعل بالرمز $emoji",
                                        isArabic
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    Color.Transparent
                                }
                            ) {
                                Text(
                                    text = emoji,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (message.reactions.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                message.reactions.forEach { reaction ->
                    val reactionDesc = bi(
                        "Toggle reaction $reaction",
                        "تبديل التفاعل $reaction",
                        isArabic
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(GlassShapes.pill)
                            .clickable { onReactionToggle(reaction) }
                            .semantics { contentDescription = reactionDesc },
                        contentAlignment = Alignment.Center
                    ) {
                        GlassSurface(
                            intensity = GlassIntensity.Thick,
                            shape = GlassShapes.pill,
                            elevation = GlassElevation.subtle
                        ) {
                            Text(
                                text = reaction,
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun isImageAttachment(attachment: ChatAttachment): Boolean {
    val lowerName = attachment.fileName.lowercase()
    return attachment.mimeType.startsWith("image/", ignoreCase = true) ||
        attachment.fileType.uppercase() in setOf("JPEG", "JPG", "PNG", "WEBP", "GIF", "IMAGE", "HEIC") ||
        lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
        lowerName.endsWith(".png") || lowerName.endsWith(".webp") || lowerName.endsWith(".gif")
}

@Composable
private fun AttachmentPreviewCard(
    attachment: ChatAttachment,
    appState: CampusAppState,
    isArabic: Boolean,
    overlayTimestamp: String? = null,
    overlayIsFromMe: Boolean = false,
    overlayIsRead: Boolean = false,
    onPhotoClick: (Bitmap) -> Unit = {},
    onClick: () -> Unit
) {
    val glass = GlassTheme.colors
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
                .clip(RoundedCornerShape(14.dp))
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
                        shape = RoundedCornerShape(10.dp),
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
        border = BorderStroke(1.dp, glass.borderSubtle),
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

@Composable
private fun ChatComposerBar(
    draftText: String,
    onDraftChange: (String) -> Unit,
    replyingTo: ChatMessage?,
    stagedAttachment: ChatAttachment?,
    stagedPreviewBitmap: Bitmap?,
    isUploadingAttachment: Boolean,
    isArabic: Boolean,
    onCancelReply: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onOpenAttachmentPicker: () -> Unit,
    onSend: () -> Unit
) {
    val glass = GlassTheme.colors
    val sendDesc = bi("Send message", "إرسال الرسالة", isArabic)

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
            Column(modifier = Modifier.fillMaxWidth()) {
                if (replyingTo != null) {
                    val replySender = bi(replyingTo.senderNameEn, replyingTo.senderNameAr, isArabic)
                    val replySnippet = bi(replyingTo.textEn, replyingTo.textAr, isArabic)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .background(MaterialTheme.colorScheme.onPrimaryContainer, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Replying to $replySender", "الرد على $replySender"),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = replySnippet,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Content
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onCancelReply,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = bi("Cancel reply", "إلغاء الرد"),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    HorizontalDivider(color = glass.borderSubtle)
                }

                if (isUploadingAttachment) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = bi("Uploading attachment...", "جارٍ رفع المرفق...", isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    HorizontalDivider(color = glass.borderSubtle)
                }

                if (stagedAttachment != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (stagedPreviewBitmap != null) {
                            Image(
                                bitmap = stagedPreviewBitmap.asImageBitmap(),
                                contentDescription = stagedAttachment.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(
                                imageVector = attachmentIconForType(stagedAttachment.fileType),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "${stagedAttachment.fileName} (${stagedAttachment.fileSize})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRemoveAttachment,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = bi("Remove attachment", "إزالة المرفق"),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    HorizontalDivider(color = glass.borderSubtle)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GlassIconButton(
                        onClick = onOpenAttachmentPicker,
                        icon = Icons.Default.AttachFile,
                        contentDescription = bi("Attach file", "إرفاق ملف"),
                        tint = glass.textPrimary
                    )

                    OutlinedTextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        modifier = Modifier.weight(1f),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = TextDirection.Content
                        ),
                        placeholder = {
                            Text(
                                text = bi("Write a message...", "اكتب رسالة...", isArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = glass.textPrimary,
                            unfocusedTextColor = glass.textPrimary,
                            focusedBorderColor = glass.inputBorderFocused,
                            unfocusedBorderColor = glass.inputBorder,
                            focusedContainerColor = glass.inputFill,
                            unfocusedContainerColor = glass.inputFill
                        )
                    )

                    val canSend = draftText.isNotBlank() || stagedAttachment != null
                    val waGreen = Color(0xFF00A884)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(CircleShape)
                            .background(if (canSend) waGreen else waGreen.copy(alpha = 0.45f), CircleShape)
                            .semantics {
                                contentDescription = sendDesc
                                role = Role.Button
                            }
                            .clickable(enabled = canSend, onClick = onSend),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}


@Composable
private fun ConversationInfoModalSheet(
    conversation: ChatConversation,
    participantUser: User?,
    groupMembers: List<User>,
    sharedMediaCount: Int,
    isMuted: Boolean,
    isArabic: Boolean,
    onToggleMute: (Boolean) -> Unit,
    onOpenSharedMedia: () -> Unit,
    onDismiss: () -> Unit
) {
    val glass = GlassTheme.colors
    val name = bi(conversation.participantNameEn, conversation.participantNameAr, isArabic)
    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Conversation info", "معلومات المحادثة")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampusAvatar(
                    initials = conversation.avatarInitials,
                    size = 52.dp,
                    isOnline = false
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CampusTagChip(
                            text = if (conversation.isGroup) {
                                bi("Study group", "مجموعة دراسية")
                            } else {
                                conversation.participantRole.displayName(isArabic)
                            }
                        )
                        if (!conversation.courseCode.isNullOrBlank()) {
                            CampusTagChip(
                                text = conversation.courseCode,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = glass.fillRegular,
                border = BorderStroke(1.dp, glass.borderSubtle)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = glass.textSecondary
                            )
                            Text(
                                text = bi("Mute notifications", "كتم الإشعارات"),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                        }
                        Switch(
                            checked = isMuted,
                            onCheckedChange = onToggleMute
                        )
                    }

                    HorizontalDivider(color = glass.borderSubtle)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(onClick = onOpenSharedMedia)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderShared,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = bi("Shared media, docs & links", "الوسائط والمستندات والروابط"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = bi(
                                        "$sharedMediaCount shared items",
                                        "$sharedMediaCount عناصر مشتركة"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = bi("Open shared media", "فتح الوسائط المشتركة"),
                            tint = glass.textSecondary
                        )
                    }
                }
            }

            if (conversation.isGroup) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bi(
                                "Participants (${groupMembers.size})",
                                "المشاركون (${groupMembers.size})"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                    }
                    groupMembers.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CampusAvatar(
                                initials = member.avatarInitials,
                                size = 36.dp,
                                isOnline = false
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName(isArabic),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = member.role.displayName(isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }
                }
            } else if (participantUser != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Academic details", "البيانات الأكاديمية"),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "${participantUser.displayFaculty(isArabic)} · ${participantUser.displayDepartment(isArabic)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                    val officeLocation = if (isArabic) participantUser.officeLocationAr else participantUser.officeLocationEn
                    val officeHours = if (isArabic) participantUser.officeHoursAr else participantUser.officeHoursEn
                    if (!officeLocation.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = glass.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = officeLocation,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                    if (!officeHours.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = glass.textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = officeHours,
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                CampusTextButton(
                    text = bi("Close", "إغلاق"),
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}

private fun attachmentIconForType(fileType: String): ImageVector = when (fileType.lowercase()) {
    "pdf" -> Icons.Default.PictureAsPdf
    "image", "png", "jpg" -> Icons.Default.Image
    "slides", "pptx" -> Icons.Default.Slideshow
    else -> Icons.Default.Description
}

private fun buildHighlightedText(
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


private fun messageLayoutDirection(text: String, fallbackIsArabic: Boolean): LayoutDirection {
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
