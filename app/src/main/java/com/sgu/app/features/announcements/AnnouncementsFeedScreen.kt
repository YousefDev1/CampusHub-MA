package com.sgu.app.features.announcements

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.cards.SguMetricCard
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.navigation.SguTabBar
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.theme.GoldAccent
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Announcement
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

@Composable
fun AnnouncementsFeedScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    announcementsViewModel: AnnouncementsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val canManage = uiState.currentUser.role.canPostOfficialAnnouncements

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedScopeIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var pendingDelete by remember { mutableStateOf<Announcement?>(null) }

    val scopes: List<AnnouncementScope?> = listOf(
        null,
        AnnouncementScope.UNIVERSITY,
        AnnouncementScope.FACULTY,
        AnnouncementScope.DEPARTMENT,
        AnnouncementScope.COURSE
    )
    val selectedScope = scopes.getOrNull(selectedScopeIndex)

    val filteredAnnouncements = remember(
        uiState.data.announcements,
        searchQuery,
        selectedScope,
        selectedCategoryIndex
    ) {
        val q = searchQuery.trim().lowercase()
        uiState.data.announcements
            .filter { item ->
                val matchesScope = selectedScope == null || item.scope == selectedScope
                val matchesCategory = when (selectedCategoryIndex) {
                    1 -> item.isPinned
                    2 -> !item.isRead
                    3 -> !item.attachmentName.isNullOrBlank()
                    else -> true
                }
                val matchesQuery = q.isEmpty() ||
                    item.titleEn.lowercase().contains(q) ||
                    item.titleAr.lowercase().contains(q) ||
                    item.bodyEn.lowercase().contains(q) ||
                    item.bodyAr.lowercase().contains(q) ||
                    item.authorEn.lowercase().contains(q) ||
                    item.authorAr.lowercase().contains(q) ||
                    (item.courseCode?.lowercase()?.contains(q) == true)
                matchesScope && matchesCategory && matchesQuery
            }
            .sortedWith(compareByDescending<Announcement> { it.isPinned }.thenBy { it.isRead })
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Announcements", "الإعلانات الجامعية"),
                subtitle = bi(
                    "${uiState.data.announcements.count { !it.isRead }} unread notices",
                    "${uiState.data.announcements.count { !it.isRead }} إعلانات غير مقروءة"
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة")
            )
        },
        floatingActionButton = {
            if (canManage) {
                ExtendedFloatingActionButton(
                    onClick = { appState.navigateTo(SguRoute.CreateAnnouncement()) },
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null
                        )
                    },
                    text = {
                        Text(
                            text = bi("New announcement", "إعلان جديد"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (canManage) {
                SguTabBar(
                    tabs = listOf(
                        bi("All notices", "جميع الإعلانات"),
                        bi("Manage", "إدارة الإعلانات")
                    ),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )
            }

            if (!bannerText.isNullOrBlank()) {
                AnnouncementFeedbackBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق التنبيه"),
                    onDismiss = { appState.clearBannerMessage() },
                    isError = uiState.isBannerError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.sm
                    )
                )
            }

            val annError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            val announcements = uiState.data.announcements
            when {
                uiState.isInitialOrRouteLoading && announcements.isEmpty() -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(SguSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && announcements.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to view campus notices.",
                                "أنت غير متصل بالإنترنت. أعد الاتصال لعرض الإعلانات."
                            ),
                            modifier = Modifier.padding(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("No network connection", "لا يوجد اتصال بالشبكة"),
                            description = bi(
                                "Reconnect to receive official announcements and alerts.",
                                "أعد الاتصال لاستلام أحدث الإعلانات والتنبيهات الرسمية."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                !annError.isNullOrBlank() && announcements.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load announcements", "تعذر تحميل الإعلانات"),
                        description = annError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                announcements.isEmpty() -> {
                    EmptyStateView(
                        icon = Icons.Filled.Campaign,
                        title = bi("No announcements yet", "لا توجد إعلانات حالياً"),
                        description = bi(
                            "Official updates from your university, faculty, and courses will appear here.",
                            "ستظهر هنا التحديثات الرسمية من الجامعة والكلية والمقررات الدراسية."
                        ),
                        actionLabel = if (canManage) bi("Publish announcement", "نشر إعلان") else bi("Refresh feed", "تحديث القائمة"),
                        onAction = {
                            if (canManage) {
                                appState.navigateTo(SguRoute.CreateAnnouncement())
                            } else {
                                appState.refreshCurrentScreen()
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = SguSpacing.screenHorizontal,
                                end = SguSpacing.screenHorizontal,
                                top = SguSpacing.md,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                        ) {
                            item(key = "search_and_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                    SguSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi(
                                            "Search announcements, courses, or authors...",
                                            "ابحث في الإعلانات أو المقررات أو الناشرين..."
                                        )
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                    ) {
                                        scopes.forEachIndexed { index, scope ->
                                            val label = when (scope) {
                                                null -> bi("All", "الكل")
                                                else -> bi(scope.labelEn, scope.labelAr)
                                            }
                                            FilterChip(
                                                selected = selectedScopeIndex == index,
                                                onClick = { selectedScopeIndex = index },
                                                border = null,
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                    labelColor = SguSurfaceTheme.colors.textPrimary
                                                ),
                                                leadingIcon = scope?.let { s ->
                                                    {
                                                        Icon(
                                                            imageVector = scopeIcon(s),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                },
                                                label = {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                    ) {
                                        val categories = listOf(
                                            bi("All categories", "جميع التصنيفات"),
                                            bi("Pinned", "مثبتة"),
                                            bi("Unread", "غير مقروءة"),
                                            bi("With attachments", "بها مرفقات")
                                        )
                                        categories.forEachIndexed { idx, label ->
                                            FilterChip(
                                                selected = selectedCategoryIndex == idx,
                                                onClick = { selectedCategoryIndex = idx },
                                                border = null,
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                    labelColor = SguSurfaceTheme.colors.textPrimary
                                                ),
                                                label = {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (canManage && selectedTab == 1) {
                                item(key = "mgmt_summary") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
                                    ) {
                                        SguMetricCard(
                                            label = bi("Published", "منشورة"),
                                            value = uiState.data.announcements.size.toString(),
                                            supportingText = bi("Active notices", "إعلانات نشطة"),
                                            modifier = Modifier.weight(1f)
                                        )
                                        SguMetricCard(
                                            label = bi("Pinned", "مثبتة"),
                                            value = uiState.data.announcements.count { it.isPinned }.toString(),
                                            supportingText = bi("Highlighted", "في الأعلى"),
                                            accentColor = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }

                            if (filteredAnnouncements.isEmpty()) {
                                item(key = "no_results") {
                                    EmptyStateView(
                                        icon = Icons.Filled.SearchOff,
                                        title = if (searchQuery.isNotBlank()) {
                                            bi("No results for \"$searchQuery\"", "لا توجد نتائج لـ \"$searchQuery\"")
                                        } else {
                                            bi("No matching announcements", "لا توجد إعلانات مطابقة")
                                        },
                                        description = bi(
                                            "Try another keyword or clear your active scope and category filters.",
                                            "جرب كلمة بحث أخرى أو امسح عوامل التصفية المحددة."
                                        ),
                                        actionLabel = bi("Clear filters", "مسح التصفية"),
                                        onAction = {
                                            searchQuery = ""
                                            selectedScopeIndex = 0
                                            selectedCategoryIndex = 0
                                        }
                                    )
                                }
                            } else {
                                items(filteredAnnouncements, key = { it.id }) { item ->
                                    AnnouncementFeedCard(
                                        announcement = item,
                                        showManageControls = canManage && selectedTab == 1,
                                        onOpen = {
                                            appState.navigateTo(SguRoute.AnnouncementDetail(item.id))
                                        },
                                        onTogglePin = { announcementsViewModel.togglePinAnnouncement(item.id) },
                                        onEdit = {
                                            appState.navigateTo(SguRoute.CreateAnnouncement(item.id))
                                        },
                                        onRequestDelete = { pendingDelete = item }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        SguConfirmationDialog(
            title = bi("Delete announcement?", "حذف الإعلان؟"),
            message = bi(
                "\"${target.titleEn}\" will be removed permanently for all students and staff.",
                "سيتم حذف الإعلان \"${target.titleAr}\" نهائياً من جميع الحسابات."
            ),
            confirmLabel = bi("Delete announcement", "حذف الإعلان"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                announcementsViewModel.deleteAnnouncement(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnnouncementFeedCard(
    announcement: Announcement,
    showManageControls: Boolean,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit,
    onTogglePin: (() -> Unit)? = null
) {
    val cardContent: @Composable () -> Unit = {
        val extended = SguTheme.extendedColors
        val surfaceColors = SguSurfaceTheme.colors
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                ScopePill(scope = announcement.scope, courseCode = announcement.courseCode)
                if (announcement.isPinned) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = extended.warningContainer,
                        contentColor = extended.onWarningContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = bi("Pinned", "مثبت"),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (!announcement.isRead) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(MaterialTheme.colorScheme.primary, RectangleShape)
                            )
                            Text(
                                text = bi("Unread", "جديد"),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = announcement.timestamp,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                softWrap = false,
                color = surfaceColors.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = bi(announcement.titleEn, announcement.titleAr),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (!announcement.isRead) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = surfaceColors.textPrimary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = bi(announcement.bodyEn, announcement.bodyAr),
            style = MaterialTheme.typography.bodyMedium,
            color = surfaceColors.textSecondary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(announcement.authorEn, announcement.authorAr),
                    style = MaterialTheme.typography.labelMedium,
                    color = surfaceColors.textPrimary
                )
                Text(
                    text = bi(
                        announcement.authorRole.displayNameEn,
                        announcement.authorRole.displayNameAr
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary
                )
            }
            if (!announcement.attachmentName.isNullOrBlank()) {
                SguTagChip(
                    text = bi("Attachment", "مرفق"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!announcement.attachmentName.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.AttachFile,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = surfaceColors.iconAccent
                )
                Text(
                    text = announcement.attachmentName!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (showManageControls) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onTogglePin != null) {
                    IconButton(
                        onClick = onTogglePin,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = if (announcement.isPinned) {
                                bi("Unpin announcement", "إلغاء تثبيت الإعلان")
                            } else {
                                bi("Pin announcement", "تثبيت الإعلان")
                            },
                            tint = if (announcement.isPinned) MaterialTheme.colorScheme.primary else surfaceColors.textSecondary
                        )
                    }
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = bi("Edit announcement", "تعديل الإعلان"),
                        tint = surfaceColors.iconAccent
                    )
                }
                IconButton(
                    onClick = onRequestDelete,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = bi("Delete announcement", "حذف الإعلان"),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (announcement.isPinned) {
        SguCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpen,
            tone = SguSurfaceTone.Regular,
            accentGlow = GoldAccent
        ) {
            cardContent()
        }
    } else {
        SguSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            variant = SguCardVariant.Outlined,
            onClick = onOpen
        ) {
            cardContent()
        }
    }
}

@Composable
internal fun ScopePill(
    scope: AnnouncementScope,
    courseCode: String? = null
) {
    val label = buildString {
        append(bi(scope.labelEn, scope.labelAr))
        if (!courseCode.isNullOrBlank()) {
            append(" · ")
            append(courseCode)
        }
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = scopeIcon(scope),
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

internal fun scopeIcon(scope: AnnouncementScope): ImageVector = when (scope) {
    AnnouncementScope.UNIVERSITY -> Icons.Filled.AccountBalance
    AnnouncementScope.FACULTY -> Icons.Filled.School
    AnnouncementScope.DEPARTMENT -> Icons.Filled.Domain
    AnnouncementScope.COURSE -> Icons.AutoMirrored.Filled.MenuBook
}

@Composable
internal fun AnnouncementFeedbackBanner(
    message: String,
    dismissDescription: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val extended = SguTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (isError) MaterialTheme.colorScheme.errorContainer else extended.successContainer,
        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else extended.onSuccessContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = dismissDescription
                )
            }
        }
    }
}
