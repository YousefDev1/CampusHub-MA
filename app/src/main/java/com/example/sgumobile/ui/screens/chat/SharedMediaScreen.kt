package com.example.sgumobile.ui.screens.chat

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
import com.example.sgumobile.model.SharedMediaItem
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusFrostedCircleBadge
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi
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
    appState: CampusAppState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    val conversation = uiState.data.conversations.firstOrNull { it.id == conversationId }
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
    val linkItems = remember(conversation, uiState.data.chatMessages) {
        buildConversationLinks(conversationId, conversation?.courseCode)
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
            CampusTopBar(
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
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.sm
                )
            )

            when (selectedTab) {
                0 -> {
                    if (mediaItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(CampusSpacing.screenHorizontal),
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
                            contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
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
                    if (documentItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(CampusSpacing.screenHorizontal),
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
                            contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.listItemGap)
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
                    if (linkItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(CampusSpacing.screenHorizontal),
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
                            contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.listItemGap)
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
    val glass = GlassTheme.colors

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        onClick = onClick
    ) {
        GlassHeroBackdropCard(
            modifier = Modifier.fillMaxWidth(),
            meshStyle = SguMeshStyle.CyanOcean,
            shape = GlassShapes.control,
            contentPadding = PaddingValues(vertical = 28.dp, horizontal = 16.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CampusFrostedCircleBadge(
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
            color = glass.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${bi(item.senderNameEn, item.senderNameAr, isArabic)} · ${item.fileSize}",
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = item.timestamp,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = glass.textSecondary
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
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onDownload
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = GlassShapes.iconContainer,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = docIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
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
                    CampusTagChip(text = "${item.fileType} · ${item.fileSize}")
                    Text(
                        text = "${bi(item.senderNameEn, item.senderNameAr, isArabic)} · ${item.timestamp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            GlassIconButton(
                onClick = onDownload,
                icon = Icons.Default.Download,
                contentDescription = bi("Download ${item.fileName}", "تحميل ${item.fileName}", isArabic),
                tint = MaterialTheme.colorScheme.primary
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
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onCopy
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = GlassShapes.iconContainer,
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
            GlassIconButton(
                onClick = onCopy,
                icon = Icons.Default.ContentCopy,
                contentDescription = bi("Copy link", "نسخ الرابط")
            )
        }
    }
}

private fun buildConversationLinks(
    conversationId: String,
    courseCode: String?
): List<SharedLinkItem> = when {
    conversationId == "conv-1" || courseCode == "CS401" -> listOf(
        SharedLinkItem(
            id = "lnk-1",
            titleEn = "CS401 Jetpack Compose Accessibility & RTL Lab Guide",
            titleAr = "دليل معمل إتاحة الوصول ودعم العربية لمقرر CS401",
            url = "https://lms.sgu.edu.eg/courses/cs401/lab6-rtl",
            domain = "lms.sgu.edu.eg",
            senderEn = "Eng. Salma El-Sayed",
            senderAr = "م. سلمى السيد",
            timestamp = "Nov 24"
        ),
        SharedLinkItem(
            id = "lnk-2",
            titleEn = "WCAG 2.1 AA Color Contrast Verification Reference",
            titleAr = "مرجع التحقق من تباين الألوان وفق WCAG 2.1 AA",
            url = "https://www.w3.org/TR/WCAG21/#contrast-minimum",
            domain = "w3.org",
            senderEn = "Yousef Mansour",
            senderAr = "يوسف منصور",
            timestamp = "Nov 25"
        )
    )

    conversationId == "conv-2" -> listOf(
        SharedLinkItem(
            id = "lnk-3",
            titleEn = "SGU Student Affairs Pickup Hours & Window Directory",
            titleAr = "مواعيد استلام الشهادات ودليل شبابيك شؤون الطلاب",
            url = "https://portal.sgu.edu.eg/services/student-affairs",
            domain = "portal.sgu.edu.eg",
            senderEn = "Nourhan Adel",
            senderAr = "نورهان عادل",
            timestamp = "Yesterday"
        )
    )

    else -> listOf(
        SharedLinkItem(
            id = "lnk-4",
            titleEn = "SGU Academic Portal & Course Resources",
            titleAr = "البوابة الأكاديمية ومصادر المقررات لجامعة SGU",
            url = "https://portal.sgu.edu.eg/academics",
            domain = "portal.sgu.edu.eg",
            senderEn = "SGU",
            senderAr = "بوابة جامعة SGU",
            timestamp = "Nov 26"
        )
    )
}
