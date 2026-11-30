package com.sgu.app.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ChatConversation
import com.sgu.app.model.UserRole
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorStateView
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.feedback.SkeletonCardList
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

private enum class ChatListFilter {
    ALL,
    UNREAD,
    GROUPS,
    INSTRUCTORS
}

@Composable
fun ChatListScreen(
    appState: CampusAppState,
    onOpenConversation: (String) -> Unit,
    onNewConversation: () -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterIndex by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        if (uiState.data.conversations.isEmpty() && !uiState.isOffline && !uiState.isSyncing) {
            appState.refreshCurrentScreen(silent = true)
        }
    }

    val conversations = uiState.data.conversations
    val unreadTotal = uiState.unreadMessagesCount

    val filterOptions = listOf(
        bi("All", "الكل"),
        if (unreadTotal > 0) {
            bi("Unread ($unreadTotal)", "غير مقروء ($unreadTotal)")
        } else {
            bi("Unread", "غير مقروء")
        },
        bi("Groups", "المجموعات"),
        bi("Instructors", "هيئة التدريس")
    )

    val activeFilter = ChatListFilter.entries.getOrElse(selectedFilterIndex) { ChatListFilter.ALL }

    val filteredConversations = remember(conversations, searchQuery, activeFilter) {
        val query = searchQuery.trim().lowercase()
        conversations.filter { conv ->
            val matchesFilter = when (activeFilter) {
                ChatListFilter.ALL -> true
                ChatListFilter.UNREAD -> conv.unreadCount > 0
                ChatListFilter.GROUPS -> conv.isGroup
                ChatListFilter.INSTRUCTORS ->
                    conv.participantRole == UserRole.TEACHING_ASSISTANT ||
                        conv.participantRole == UserRole.STAFF_DEPT_HEAD
            }
            val matchesQuery = query.isEmpty() ||
                conv.participantNameEn.lowercase().contains(query) ||
                conv.participantNameAr.lowercase().contains(query) ||
                conv.lastMessageEn.lowercase().contains(query) ||
                conv.lastMessageAr.lowercase().contains(query) ||
                (conv.courseCode?.lowercase()?.contains(query) == true) ||
                conv.participantRole.displayNameEn.lowercase().contains(query) ||
                conv.participantRole.displayNameAr.lowercase().contains(query)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Messages", "الرسائل"),
                subtitle = if (unreadTotal > 0) {
                    bi("$unreadTotal unread messages", "$unreadTotal رسائل غير مقروءة")
                } else {
                    bi("Direct chats & study groups", "المحادثات المباشرة ومجموعات الدراسة")
                },
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        },
        floatingActionButton = {
            val chatError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            if (!uiState.isLoading) {
                ExtendedFloatingActionButton(
                    onClick = onNewConversation,
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = bi("New message", "رسالة جديدة"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val chatError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            when {
                (uiState.isLoading || uiState.isSyncing) && conversations.isEmpty() -> {
                    SkeletonCardList(
                        count = 5,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && conversations.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = CampusSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to send or receive messages.",
                                "أنت غير متصل بالإنترنت. أعد الاتصال لإرسال أو استقبال الرسائل."
                            ),
                            modifier = Modifier.padding(top = CampusSpacing.sm)
                        )
                        OfflineStateView(
                            title = bi("Messaging paused offline", "المراسلات متوقفة دون اتصال"),
                            description = bi(
                                "Reconnect to sync campus conversations from the server.",
                                "أعد الاتصال لمزامنة المحادثات الجامعية مع الخادم."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() }
                        )
                    }
                }

                !chatError.isNullOrBlank() && conversations.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load messages", "تعذر تحميل الرسائل"),
                        description = chatError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                conversations.isEmpty() -> {
                    EmptyStateView(
                        title = bi("No conversations yet", "لا توجد محادثات بعد"),
                        description = bi(
                            "Start a conversation with an instructor, advisor, or study group.",
                            "ابدأ محادثة مع محاضر أو مرشد أكاديمي أو مجموعة دراسية."
                        ),
                        icon = Icons.Default.ChatBubbleOutline,
                        actionLabel = bi("Start conversation", "بدء محادثة"),
                        onAction = onNewConversation,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                else -> {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            ),
                        intensity = GlassIntensity.UltraThin,
                        shape = GlassShapes.card,
                        elevation = GlassElevation.subtle
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            CampusSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = bi(
                                    "Search chats, courses, or instructors...",
                                    "ابحث في المحادثات أو المقررات أو المحاضرين..."
                                )
                            )
                            CampusFilterChipRow(
                                options = filterOptions,
                                selectedIndex = selectedFilterIndex,
                                onSelected = { selectedFilterIndex = it }
                            )
                        }
                    }

                    if (filteredConversations.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = CampusSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            if (searchQuery.isNotBlank()) {
                                EmptyStateView(
                                    title = bi(
                                        "No conversations match \"$searchQuery\"",
                                        "لا توجد محادثات مطابقة لـ \"$searchQuery\""
                                    ),
                                    description = bi(
                                        "Try searching by another name, course code, or start a new chat.",
                                        "جرّب البحث باسم آخر أو كود مقرر، أو ابدأ محادثة جديدة."
                                    ),
                                    icon = Icons.Default.ChatBubbleOutline,
                                    actionLabel = bi("Clear search", "مسح البحث"),
                                    onAction = { searchQuery = "" }
                                )
                            } else {
                                EmptyStateView(
                                    title = bi("No chats in this category", "لا توجد محادثات في هذا التصنيف"),
                                    description = bi(
                                        "Switch filters to view all conversations or start a new chat.",
                                        "غيّر الفلتر لعرض كل المحادثات أو ابدأ محادثة جديدة."
                                    ),
                                    icon = Icons.Default.ChatBubbleOutline,
                                    actionLabel = bi("Show all chats", "عرض كل المحادثات"),
                                    onAction = { selectedFilterIndex = 0 }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.xs,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.listItemGap)
                        ) {
                            items(
                                items = filteredConversations,
                                key = { it.id },
                                contentType = { "conversation" }
                            ) { conversation ->
                                ConversationRowCard(
                                    conversation = conversation,
                                    isArabic = isArabic,
                                    onClick = { onOpenConversation(conversation.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRowCard(
    conversation: ChatConversation,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val extended = CampusTheme.extendedColors
    val glass = GlassTheme.colors
    val hasUnread = conversation.unreadCount > 0
    val displayName = bi(conversation.participantNameEn, conversation.participantNameAr, isArabic)
    val lastMessage = bi(conversation.lastMessageEn, conversation.lastMessageAr, isArabic)
    val roleLabel = conversation.participantRole.displayName(isArabic)
    val statusDescription = when {
        conversation.isGroup -> bi("Group chat", "محادثة جماعية", isArabic)
        conversation.isOnline -> bi("Online", "متصل", isArabic)
        else -> bi("Offline", "غير متصل", isArabic)
    }

    val titleColor = if (hasUnread) glass.textPrimary else MaterialTheme.colorScheme.onSurface
    val secondaryColor = if (hasUnread) glass.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    val rowBody: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            Box(
                modifier = Modifier.semantics {
                    contentDescription = "$displayName, $statusDescription"
                }
            ) {
                CampusAvatar(
                    initials = conversation.avatarInitials,
                    size = 48.dp,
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
                if (conversation.isGroup) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .align(Alignment.BottomEnd)
                            .background(MaterialTheme.colorScheme.secondary, CircleShape)
                            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (hasUnread) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(CampusSpacing.sm))
                    Text(
                        text = conversation.timestamp,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (hasUnread) FontWeight.SemiBold else FontWeight.Medium,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (hasUnread) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            secondaryColor
                        }
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (conversation.isGroup) {
                        CampusTagChip(
                            text = bi("Group", "مجموعة"),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    } else {
                        CampusTagChip(
                            text = roleLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!conversation.courseCode.isNullOrBlank()) {
                        CampusTagChip(
                            text = conversation.courseCode,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }

                    if (conversation.isOnline && !conversation.isGroup) {
                        Surface(
                            shape = GlassShapes.pill,
                            color = extended.successContainer
                        ) {
                            Text(
                                text = bi("Online", "متصل"),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = extended.onSuccessContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (conversation.isTyping) {
                            bi("Typing...", "يكتب الآن...")
                        } else {
                            lastMessage
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontStyle = if (conversation.isTyping) FontStyle.Italic else FontStyle.Normal,
                            fontWeight = if (hasUnread) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = if (conversation.isTyping) {
                            MaterialTheme.colorScheme.secondary
                        } else if (hasUnread) {
                            titleColor
                        } else {
                            secondaryColor
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (hasUnread) {
                        Spacer(modifier = Modifier.width(CampusSpacing.sm))
                        val unreadLabel = bi(
                            "${conversation.unreadCount} unread",
                            "${conversation.unreadCount} غير مقروء",
                            isArabic
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF00A884),
                            contentColor = Color.White,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                                .semantics { contentDescription = unreadLabel }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (conversation.unreadCount > 99) "99+" else conversation.unreadCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 74.dp)
                .padding(horizontal = 4.dp, vertical = 10.dp)
        ) {
            rowBody()
        }
        HorizontalDivider(
            modifier = Modifier.padding(start = 68.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    }
}
