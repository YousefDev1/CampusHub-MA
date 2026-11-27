package com.example.sgumobile.ui.screens.announcements

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.Announcement
import com.example.sgumobile.model.AnnouncementScope
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusMetricCard
import com.example.sgumobile.ui.components.CampusPullToRefreshBox
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusTabBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GoldAccent
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AnnouncementsFeedScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val canManage = uiState.currentUser.role.canPostOfficialAnnouncements

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedScopeIndex by rememberSaveable { mutableIntStateOf(0) }
    var selectedCategoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var isRefreshing by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Announcement?>(null) }
    val coroutineScope = rememberCoroutineScope()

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
            CampusTopBar(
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
                    onClick = { appState.navigateTo(CampusRoute.CreateAnnouncement()) },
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
                CampusTabBar(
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
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.EMPTY -> {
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
                                appState.navigateTo(CampusRoute.CreateAnnouncement())
                            } else {
                                appState.setSimulationMode(UiSimulationMode.NORMAL)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load announcements", "تعذر تحميل الإعلانات"),
                        description = bi(
                            "Check your connection and try loading the campus feed again.",
                            "تحقق من اتصالك بالشبكة وأعد محاولة تحميل الإعلانات."
                        ),
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                UiSimulationMode.OFFLINE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Showing saved campus notices.",
                                "أنت غير متصل بالإنترنت. يتم عرض الإعلانات المحفوظة."
                            ),
                            modifier = Modifier.padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("No network connection", "لا يوجد اتصال بالشبكة"),
                            description = bi(
                                "Reconnect to receive new official announcements and alerts.",
                                "أعد الاتصال لاستلام أحدث الإعلانات والتنبيهات الرسمية."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                UiSimulationMode.NORMAL -> {
                    CampusPullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            coroutineScope.launch {
                                isRefreshing = true
                                delay(450)
                                isRefreshing = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.md,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                        ) {
                            item(key = "search_and_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                    CampusSearchBar(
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
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                    ) {
                                        scopes.forEachIndexed { index, scope ->
                                            val label = when (scope) {
                                                null -> bi("All", "الكل")
                                                else -> bi(scope.labelEn, scope.labelAr)
                                            }
                                            FilterChip(
                                                selected = selectedScopeIndex == index,
                                                onClick = { selectedScopeIndex = index },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = GlassTheme.colors.fillUltraThin,
                                                    labelColor = GlassTheme.colors.textPrimary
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
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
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
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = GlassTheme.colors.fillUltraThin,
                                                    labelColor = GlassTheme.colors.textPrimary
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
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                                    ) {
                                        CampusMetricCard(
                                            label = bi("Published", "منشورة"),
                                            value = uiState.data.announcements.size.toString(),
                                            supportingText = bi("Active notices", "إعلانات نشطة"),
                                            modifier = Modifier.weight(1f)
                                        )
                                        CampusMetricCard(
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
                                            appState.markAnnouncementRead(item.id)
                                            appState.navigateTo(CampusRoute.AnnouncementDetail(item.id))
                                        },
                                        onTogglePin = { appState.togglePinAnnouncement(item.id) },
                                        onEdit = {
                                            appState.navigateTo(CampusRoute.CreateAnnouncement(item.id))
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
        CampusConfirmationDialog(
            title = bi("Delete announcement?", "حذف الإعلان؟"),
            message = bi(
                "\"${target.titleEn}\" will be removed permanently for all students and staff.",
                "سيتم حذف الإعلان \"${target.titleAr}\" نهائياً من جميع الحسابات."
            ),
            confirmLabel = bi("Delete announcement", "حذف الإعلان"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.deleteAnnouncement(target.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
internal fun AnnouncementFeedCard(
    announcement: Announcement,
    showManageControls: Boolean,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val cardContent: @Composable () -> Unit = {
        val extended = CampusTheme.extendedColors
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                style = MaterialTheme.typography.labelSmall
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
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                            Text(
                                text = bi("Unread", "جديد"),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = announcement.timestamp,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = GlassTheme.colors.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = bi(announcement.titleEn, announcement.titleAr),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (!announcement.isRead) FontWeight.Bold else FontWeight.SemiBold
            ),
            color = GlassTheme.colors.textPrimary
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = bi(announcement.bodyEn, announcement.bodyAr),
            style = MaterialTheme.typography.bodyMedium,
            color = GlassTheme.colors.textSecondary,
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
                    color = GlassTheme.colors.textPrimary
                )
                Text(
                    text = bi(
                        announcement.authorRole.displayNameEn,
                        announcement.authorRole.displayNameAr
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassTheme.colors.textSecondary
                )
            }
            if (!announcement.attachmentName.isNullOrBlank()) {
                CampusTagChip(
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
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = announcement.attachmentName,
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
                        tint = if (announcement.isPinned) MaterialTheme.colorScheme.primary else GlassTheme.colors.textSecondary
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = bi("Edit announcement", "تعديل الإعلان"),
                        tint = MaterialTheme.colorScheme.secondary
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
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpen,
            intensity = GlassIntensity.Regular,
            accentGlow = GoldAccent
        ) {
            cardContent()
        }
    } else {
        CampusCard(
            modifier = Modifier.fillMaxWidth(),
            variant = CampusCardVariant.Outlined,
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
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = extended.successContainer,
        contentColor = extended.onSuccessContainer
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
