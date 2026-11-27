package com.example.sgumobile.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.sgumobile.model.ChatConversation
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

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
            if (uiState.simulationMode == UiSimulationMode.NORMAL) {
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
            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> {
                    SkeletonCardList(
                        count = 5,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.EMPTY -> {
                    EmptyStateView(
                        title = bi("No conversations yet", "لا توجد محادثات بعد"),
                        description = bi(
                            "Start a conversation with an instructor, advisor, or study group.",
                            "ابدأ محادثة مع محاضر أو مرشد أكاديمي أو مجموعة دراسية."
                        ),
                        icon = Icons.Default.ChatBubbleOutline,
                        actionLabel = bi("Start conversation", "بدء محادثة"),
                        onAction = {
                            appState.setSimulationMode(UiSimulationMode.NORMAL)
                            onNewConversation()
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load messages", "تعذر تحميل الرسائل"),
                        description = bi(
                            "Check your campus network connection and try again.",
                            "تحقق من اتصالك بشبكة الجامعة ثم حاول مرة أخرى."
                        ),
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.OFFLINE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = CampusSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to send or receive new messages.",
                                "أنت غير متصل بالإنترنت. أعد الاتصال لإرسال أو استقبال الرسائل."
                            ),
                            modifier = Modifier.padding(top = CampusSpacing.sm)
                        )
                        OfflineStateView(
                            title = bi("Messaging paused offline", "المراسلات متوقفة دون اتصال"),
                            description = bi(
                                "Your cached campus messages will sync once you reconnect.",
                                "ستتم مزامنة رسائلك الجامعية فور عودة الاتصال."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
                        )
                    }
                }

                UiSimulationMode.NORMAL -> {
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
                                key = { it.id }
                            ) { conversation ->
                                ConversationRowCard(
                                    conversation = conversation,
                                    isArabic = isArabic,
                                    onClick = {
                                        appState.markConversationRead(conversation.id)
                                        onOpenConversation(conversation.id)
                                    }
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
                    isOnline = conversation.isOnline && !conversation.isGroup,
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
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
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

    if (hasUnread) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 76.dp),
            onClick = onClick,
            intensity = GlassIntensity.Hero,
            accentGlow = MaterialTheme.colorScheme.primary
        ) {
            rowBody()
        }
    } else {
        CampusCard(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 76.dp),
            variant = CampusCardVariant.Outlined,
            onClick = onClick
        ) {
            rowBody()
        }
    }
}
