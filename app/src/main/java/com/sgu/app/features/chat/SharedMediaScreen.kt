package com.sgu.app.features.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.cards.SguIconBadge
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguBannerCard
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.SharedMediaItem
import com.sgu.app.state.SguAppState
import kotlinx.coroutines.launch

private data class SharedLinkItem(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val url: String,
    val domain: String,
    val senderEn: String,
    val senderAr: String,
    val timestamp: String
)

@Composable
fun SharedMediaScreen(
    conversationId: String,
    appState: SguAppState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val conversation = remember(uiState.data.conversations, conversationId) {
        uiState.data.conversations.firstOrNull { it.id == conversationId }
    }
    val allItems = remember(uiState.data.sharedMediaItems, conversationId) {
        uiState.data.sharedMediaItems.filter { it.conversationId == conversationId }
    }
    val mediaItems = remember(allItems) {
        allItems.filter { it.fileType.equals("Image", ignoreCase = true) }
    }
    val documentItems = remember(allItems) {
        allItems.filterNot {
            it.fileType.equals("Image", ignoreCase = true) ||
                it.fileType.equals("Link", ignoreCase = true)
        }
    }
    val convMessages = remember(uiState.data.chatMessages, conversationId) {
        uiState.data.chatMessages.filter { it.conversationId == conversationId }
    }
    val linkItems = remember(convMessages, allItems) {
        buildConversationLinks(convMessages, allItems)
    }

    val tabs = listOf(
        bi("Media (${mediaItems.size})", "الصور (${mediaItems.size})"),
        bi("Documents (${documentItems.size})", "المستندات (${documentItems.size})"),
        bi("Links (${linkItems.size})", "الروابط (${linkItems.size})")
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            SguTopBar(
                title = bi("Shared media", "الوسائط المشتركة"),
                subtitle = conversation?.let {
                    bi(it.participantNameEn, it.participantNameAr, isArabic)
                },
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ChatFrostedTabRow(
                tabs = tabs,
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.sm
                )
            )

            val isTabInitialLoading = allItems.isEmpty() && convMessages.isEmpty() && uiState.isInitialOrRouteLoading
            when (selectedTab) {
                0 -> {
                    if (mediaItems.isEmpty() && isTabInitialLoading) {
                        SkeletonCardList(
                            count = 3,
                            modifier = Modifier.padding(SguSpacing.screenHorizontal)
                        )
                    } else if (mediaItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(SguSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                title = bi("No shared photos yet", "لا توجد صور مشتركة بعد"),
                                description = bi(
                                    "Photos and whiteboard snapshots shared in this conversation will appear here.",
                                    "ستظهر الصور ولقطات السبورة المشتركة في هذه المحادثة هنا."
                                ),
                                icon = Icons.Default.Image
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(SguSpacing.screenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                        ) {
                            items(items = mediaItems, key = { it.id }) { item ->
                                SharedPhotoGridCard(
                                    item = item,
                                    isArabic = isArabic,
                                    onClick = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                bi(
                                                    "Viewing ${item.fileName}",
                                                    "عرض ${item.fileName}",
                                                    isArabic
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                1 -> {
                    if (documentItems.isEmpty() && isTabInitialLoading) {
                        SkeletonCardList(
                            count = 3,
                            modifier = Modifier.padding(SguSpacing.screenHorizontal)
                        )
                    } else if (documentItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(SguSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                title = bi("No shared documents", "لا توجد مستندات مشتركة"),
                                description = bi(
                                    "PDFs, lecture slides, and lab guides sent here will be organized in this tab.",
                                    "سيتم تنظيم ملفات PDF والشرائح وأدلة المعامل المرسلة هنا."
                                ),
                                icon = Icons.Default.Description
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(SguSpacing.screenHorizontal),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.listItemGap)
                        ) {
                            items(items = documentItems, key = { it.id }) { doc ->
                                SharedDocumentCard(
                                    item = doc,
                                    isArabic = isArabic,
                                    onDownload = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                bi(
                                                    "Saved ${doc.fileName} (${doc.fileSize})",
                                                    "تم حفظ ${doc.fileName} (${doc.fileSize})",
                                                    isArabic
                                                )
                                            )
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                else -> {
                    if (linkItems.isEmpty() && isTabInitialLoading) {
                        SkeletonCardList(
                            count = 3,
                            modifier = Modifier.padding(SguSpacing.screenHorizontal)
                        )
                    } else if (linkItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(SguSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                title = bi("No shared links", "لا توجد روابط مشتركة"),
                                description = bi(
                                    "Academic resources and links mentioned in this chat will appear here.",
                                    "ستظهر الروابط والمصادر الأكاديمية المرسلة في هذه المحادثة هنا."
                                ),
                                icon = Icons.Default.Link
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(SguSpacing.screenHorizontal),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.listItemGap)
                        ) {
                            items(items = linkItems, key = { it.id }) { link ->
                                SharedLinkCard(
                                    link = link,
                                    isArabic = isArabic,
                                    onCopy = {
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                bi(
                                                    "Link copied: ${link.domain}",
                                                    "تم نسخ الرابط: ${link.domain}",
                                                    isArabic
                                                )
                                            )
                                        }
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
private fun SharedPhotoGridCard(
    item: SharedMediaItem,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors

    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        onClick = onClick
    ) {
        SguBannerCard(
            modifier = Modifier.fillMaxWidth(),
            bannerStyle = SguBannerStyle.CyanOcean,
            shape = SguSurfaceShapes.control,
            contentPadding = PaddingValues(vertical = 28.dp, horizontal = 16.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                SguIconBadge(
                    icon = Icons.Default.Image,
                    size = 44.dp,
                    iconSize = 24.dp,
                    tint = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = bi(item.titleEn, item.titleAr, isArabic),
            style = MaterialTheme.typography.titleSmall,
            color = surfaceColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${bi(item.senderNameEn, item.senderNameAr, isArabic)} · ${item.fileSize}",
            style = MaterialTheme.typography.labelSmall,
            color = surfaceColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.timestamp,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = surfaceColors.textSecondary
        )
    }
}

@Composable
private fun SharedDocumentCard(
    item: SharedMediaItem,
    isArabic: Boolean,
    onDownload: () -> Unit
) {
    val docIcon = when (item.fileType.lowercase()) {
        "pdf" -> Icons.Default.PictureAsPdf
        "slides", "pptx" -> Icons.Default.Slideshow
        else -> Icons.Default.Description
    }
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onDownload
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = SguSurfaceShapes.iconContainer,
                color = SguSurfaceTheme.colors.iconAccent.copy(alpha = 0.10f),
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = docIcon,
                        contentDescription = null,
                        tint = SguSurfaceTheme.colors.iconAccent
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = bi(item.titleEn, item.titleAr, isArabic),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SguTagChip(text = "${item.fileType} · ${item.fileSize}")
                    Text(
                        text = "${bi(item.senderNameEn, item.senderNameAr, isArabic)} · ${item.timestamp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            SguIconButton(
                onClick = onDownload,
                icon = Icons.Default.Download,
                contentDescription = bi("Download ${item.fileName}", "تحميل ${item.fileName}", isArabic),
                tint = SguSurfaceTheme.colors.iconAccent
            )
        }
    }
}

@Composable
private fun SharedLinkCard(
    link: SharedLinkItem,
    isArabic: Boolean,
    onCopy: () -> Unit
) {
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onCopy
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = SguSurfaceShapes.iconContainer,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = bi(link.titleEn, link.titleAr, isArabic),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = link.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${bi(link.senderEn, link.senderAr, isArabic)} · ${link.timestamp}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SguIconButton(
                onClick = onCopy,
                icon = Icons.Default.ContentCopy,
                contentDescription = bi("Copy link", "نسخ الرابط")
            )
        }
    }
}

private val CHAT_URL_REGEX = Regex("""https?://[^\s)]+""")

private fun buildConversationLinks(
    messages: List<ChatMessage>,
    sharedLinkItems: List<SharedMediaItem>
): List<SharedLinkItem> {
    val fromMedia = sharedLinkItems
        .filter { it.fileType.equals("Link", ignoreCase = true) }
        .map { item ->
            val cleanDomain = item.fileName.substringAfter("://").substringBefore("/").ifBlank { item.fileName }
            SharedLinkItem(
                id = item.id,
                titleEn = item.titleEn,
                titleAr = item.titleAr,
                url = item.fileName,
                domain = cleanDomain,
                senderEn = item.senderNameEn,
                senderAr = item.senderNameAr,
                timestamp = item.timestamp
            )
        }
    val fromMessages = messages.flatMap { msg ->
        CHAT_URL_REGEX.findAll(msg.textEn).mapIndexed { idx, match ->
            val url = match.value
            val domain = url.substringAfter("://").substringBefore("/")
            SharedLinkItem(
                id = "${msg.id}_lnk_$idx",
                titleEn = domain,
                titleAr = domain,
                url = url,
                domain = domain,
                senderEn = msg.senderNameEn,
                senderAr = msg.senderNameAr,
                timestamp = msg.timestamp
            )
        }.toList()
    }
    return (fromMedia + fromMessages).distinctBy { it.url }
}
