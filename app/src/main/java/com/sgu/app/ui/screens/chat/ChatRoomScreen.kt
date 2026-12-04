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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    conversationId: String,
    appState: SguAppState,
    onBack: () -> Unit,
    onOpenSharedMedia: (String) -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: ChatViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val glass = SguSurfaceTheme.colors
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

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isUploadingAttachment = true
        scope.launch {
            val readResult = SafeUriReader.readUri(
                context = context,
                uri = uri,
                defaultFileName = "attachment"
            )
            when (readResult) {
                is SafeUriReadResult.TooLarge -> {
                    isUploadingAttachment = false
                    snackbarHostState.showSnackbar(
                        bi("File exceeds the 15 MB upload limit.", "يتجاوز الملف الحد الأقصى للرفع (١٥ ميجابايت).", isArabic)
                    )
                    return@launch
                }
                SafeUriReadResult.EmptyOrUnreadable -> {
                    isUploadingAttachment = false
                    snackbarHostState.showSnackbar(
                        bi("Unable to read selected file.", "تعذر قراءة الملف المختار.", isArabic)
                    )
                    return@launch
                }
                is SafeUriReadResult.Success -> {
                    val (preparedBytes, preparedName, preparedMime) = withContext(Dispatchers.Default) {
                        prepareMediaBytesForUpload(readResult.bytes, readResult.fileName, readResult.mimeType)
                    }
                    val fileName = readResult.fileName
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
        }
    }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var currentMatchCursor by rememberSaveable { mutableIntStateOf(0) }
    var showInfoSheet by remember { mutableStateOf(false) }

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
                        communicationViewModel.markConversationRead(conversationId)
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
            appState.unsubscribeConversationRealtime(conversationId)
        }
    }

    LaunchedEffect(conversationId) {
        if (!uiState.isOffline) {
            communicationViewModel.loadConversationMessages(conversationId, silent = false)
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
                            SguAvatar(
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
                                        SguTheme.extendedColors.success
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
                        SguIconButton(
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
                        SguIconButton(
                            onClick = { showInfoSheet = true },
                            icon = Icons.Default.Info,
                            contentDescription = bi("Conversation info", "معلومات المحادثة")
                        )
                    }
                )

                AnimatedVisibility(visible = isSearchOpen) {
                    SguSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        tone = SguSurfaceTone.Thick,
                        shape = RectangleShape,
                        elevation = SguSurfaceElevation.subtle
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SguSearchBar(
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
                    communicationViewModel.sendMessage(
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
                    SguSurface(
                        tone = SguSurfaceTone.Regular,
                        shape = SguSurfaceShapes.pill,
                        elevation = SguSurfaceElevation.subtle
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
                        modifier = Modifier.padding(vertical = SguSpacing.xxl)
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
                        onReplyClick = {
                            replyingToMessageId = message.id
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
                        .background(Color.Black.copy(alpha = 0.55f), RectangleShape)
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
            isArabic = isArabic,
            onOpenSharedMedia = {
                showInfoSheet = false
                onOpenSharedMedia(conversation.id)
            },
            onDismiss = { showInfoSheet = false }
        )
    }
}
