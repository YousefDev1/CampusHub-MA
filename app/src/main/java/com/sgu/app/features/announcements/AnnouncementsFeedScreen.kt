package com.sgu.app.features.announcements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.PaginationFooter
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Announcement
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.model.canPostOfficialAnnouncements
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

/**
 * Clean, minimal Announcements feed with search, course filter, scope chips, and 10-item pagination.
 */
@Composable
fun AnnouncementsFeedScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    announcementsViewModel: AnnouncementsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val announcementsUiState by announcementsViewModel.uiState.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedScopeIndex by rememberSaveable { mutableIntStateOf(0) }
    var visibleCount by remember(searchQuery, selectedScopeIndex, announcementsUiState.selectedCourseId) {
        mutableIntStateOf(10)
    }

    val selectedCourseId = announcementsUiState.selectedCourseId
    val selectedCourse = remember(uiState.data.courses, selectedCourseId) {
        uiState.data.courses.firstOrNull { it.id == selectedCourseId }
    }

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
        selectedCourse
    ) {
        val q = searchQuery.trim().lowercase()
        uiState.data.announcements
            .filter { item ->
                val matchesScope = selectedScope == null || item.scope == selectedScope
                val matchesCourse = selectedCourse == null || item.courseCode == selectedCourse.code
                val matchesQuery = q.isEmpty() ||
                    item.titleEn.lowercase().contains(q) ||
                    item.titleAr.lowercase().contains(q) ||
                    item.bodyEn.lowercase().contains(q) ||
                    item.bodyAr.lowercase().contains(q) ||
                    (item.courseCode?.lowercase()?.contains(q) == true)
                matchesScope && matchesCourse && matchesQuery
            }
            .sortedWith(compareByDescending<Announcement> { it.isPinned }.thenBy { it.isRead })
    }

    val unreadCount = uiState.data.announcements.count { !it.isRead }
    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Announcements", "الإعلانات"),
                subtitle = if (unreadCount > 0) {
                    bi("$unreadCount unread", "$unreadCount غير مقروء")
                } else {
                    bi("All caught up", "تمت قراءة الكل")
                },
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (uiState.currentUser.role.canPostOfficialAnnouncements) {
                        IconButton(
                            onClick = { appState.navigateTo(SguRoute.AnnouncementEditor()) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = bi("Create announcement", "إضافة إعلان")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!bannerText.isNullOrBlank()) {
                AnnouncementFeedbackBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق التنبيه"),
                    onDismiss = { appState.clearBannerMessage() },
                    isError = uiState.isBannerError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.xs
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
                                "You are offline. Reconnect to view announcements.",
                                "أنت غير متصل بالإنترنت. أعد الاتصال لعرض الإعلانات."
                            ),
                            modifier = Modifier.padding(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("No network connection", "لا يوجد اتصال بالشبكة"),
                            description = bi("Reconnect to load announcements.", "أعد الاتصال لتحميل الإعلانات."),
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
                        title = bi("No announcements yet", "لا توجد إعلانات حالياً"),
                        description = bi(
                            "University, faculty, and course notices will appear here.",
                            "ستظهر هنا إعلانات الجامعة والكلية والمقررات."
                        ),
                        actionLabel = bi("Refresh", "تحديث"),
                        onAction = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = SguSpacing.screenHorizontal,
                            end = SguSpacing.screenHorizontal,
                            top = SguSpacing.sm,
                            bottom = LocalBottomBarHeight.current + SguSpacing.xl
                        ),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                    ) {
                        item(key = "search_and_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                SguSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = bi("Search announcements...", "ابحث في الإعلانات...")
                                )

                                if (uiState.data.courses.isNotEmpty()) {
                                    SguDropdownField(
                                        label = bi("Filter by course", "تصفية حسب المقرر"),
                                        options = listOf("") + uiState.data.courses.map { it.id },
                                        selectedOption = selectedCourseId ?: "",
                                        onOptionSelected = { id ->
                                            announcementsViewModel.selectCourseFilter(id.ifBlank { null })
                                        },
                                        optionLabel = { id ->
                                            if (id.isBlank()) {
                                                bi("All courses", "جميع المقررات", isArabic)
                                            } else {
                                                uiState.data.courses.firstOrNull { it.id == id }
                                                    ?.let { "${it.code} · ${bi(it.nameEn, it.nameAr, isArabic)}" }
                                                    ?: id
                                            }
                                        },
                                        placeholder = bi("All courses", "جميع المقررات"),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    scopes.forEachIndexed { index, scope ->
                                        val label = scope?.let { bi(it.labelEn, it.labelAr) } ?: bi("All", "الكل")
                                        FilterChip(
                                            selected = selectedScopeIndex == index,
                                            onClick = { selectedScopeIndex = index },
                                            label = {
                                                Text(text = label, style = MaterialTheme.typography.labelMedium)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredAnnouncements.isEmpty()) {
                            item(key = "no_results") {
                                EmptyStateView(
                                    title = bi("No matching announcements", "لا توجد إعلانات مطابقة"),
                                    description = bi("Try another keyword or clear filters.", "جرّب كلمة أخرى أو امسح التصفية."),
                                    actionLabel = bi("Reset", "إعادة تعيين"),
                                    onAction = {
                                        searchQuery = ""
                                        selectedScopeIndex = 0
                                        announcementsViewModel.selectCourseFilter(null)
                                    }
                                )
                            }
                        } else {
                            val pagedAnnouncements = filteredAnnouncements.take(visibleCount)
                            items(pagedAnnouncements, key = { it.id }) { item ->
                                SimpleAnnouncementCard(
                                    announcement = item,
                                    onOpen = { appState.navigateTo(SguRoute.AnnouncementDetail(item.id)) }
                                )
                            }
                            val hasLocalMore = pagedAnnouncements.size < filteredAnnouncements.size
                            val hasRemoteMore = announcementsUiState.announcementsHasMore && searchQuery.isBlank()
                            item(key = "announcements_pagination") {
                                PaginationFooter(
                                    shownCount = pagedAnnouncements.size,
                                    totalCount = filteredAnnouncements.size,
                                    hasMore = hasLocalMore || hasRemoteMore,
                                    isLoadingMore = announcementsUiState.isLoadingMoreAnnouncements,
                                    onLoadMore = {
                                        visibleCount += 10
                                        if (!hasLocalMore && hasRemoteMore) {
                                            announcementsViewModel.loadMoreAnnouncements()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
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
private fun SimpleAnnouncementCard(
    announcement: Announcement,
    onOpen: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val author = bi(announcement.authorEn, announcement.authorAr).trim()
    val meta = listOf(author, announcement.timestamp.trim()).filter { it.isNotBlank() }.joinToString(" · ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (!announcement.isRead) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScopePill(scope = announcement.scope, courseCode = announcement.courseCode)
                    if (announcement.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = bi("Pinned", "مثبت"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (!announcement.isRead) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            Text(
                text = bi(announcement.titleEn, announcement.titleAr),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = bi(announcement.bodyEn, announcement.bodyAr),
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ScopePill(
    scope: AnnouncementScope,
    courseCode: String?,
) {
    val label = if (scope == AnnouncementScope.COURSE && !courseCode.isNullOrBlank()) {
        courseCode
    } else {
        bi(scope.labelEn, scope.labelAr)
    }
    SguTagChip(
        text = label,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
}

@Composable
private fun AnnouncementFeedbackBanner(
    message: String,
    dismissDescription: String,
    onDismiss: () -> Unit,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val extended = SguTheme.extendedColors
    val bg = if (isError) MaterialTheme.colorScheme.errorContainer else extended.successContainer
    val fg = if (isError) MaterialTheme.colorScheme.onErrorContainer else extended.onSuccessContainer
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = dismissDescription,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
