package com.sgu.app.features.notifications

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.PaginationFooter
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.NotificationItem
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.state.SguAppState

enum class NotificationCategoryFilter(
    val labelEn: String,
    val labelAr: String
) {
    ALL("All", "الكل"),
    ACADEMIC("Notices", "الإعلانات"),
    GRADES("Grades", "الدرجات"),
    TIMETABLE("Schedule", "الجدول"),
}

fun resolveNotificationRoute(actionRoute: String?, role: UserRole): SguRoute = when (actionRoute?.lowercase()) {
    "grades" -> if (role == UserRole.STUDENT) SguRoute.GradesOverview else SguRoute.RoleManage
    "announcements" -> SguRoute.AnnouncementsFeed
    "events" -> SguRoute.EventsList
    "timetable", "schedule" -> SguRoute.Timetable
    else -> homeRouteForRole(role)
}

private fun NotificationItem.matchesFilter(filter: NotificationCategoryFilter): Boolean {
    val cat = category.lowercase()
    val route = actionRoute?.lowercase().orEmpty()
    val title = titleEn.lowercase()
    return when (filter) {
        NotificationCategoryFilter.ALL -> true
        NotificationCategoryFilter.ACADEMIC ->
            cat == "academic" || cat == "announcements" || cat == "announcement" || route == "announcements"
        NotificationCategoryFilter.GRADES ->
            cat == "grades" || route == "grades" || title.contains("grade")
        NotificationCategoryFilter.TIMETABLE ->
            cat == "timetable" || cat == "schedule" || cat == "events" ||
                route == "timetable" || route == "events"
    }
}

private fun notificationIcon(item: NotificationItem): ImageVector {
    val cat = item.category.lowercase()
    val route = item.actionRoute?.lowercase().orEmpty()
    return when {
        route == "grades" || cat == "grades" -> Icons.Default.Grade
        cat.contains("announcement") || route == "announcements" -> Icons.Default.Campaign
        cat == "events" || route == "events" -> Icons.Default.Event
        cat == "timetable" || route == "timetable" -> Icons.Default.CalendarMonth
        else -> Icons.Default.School
    }
}

/**
 * Clean, minimal Notifications Center with category filters, mark-all-read, and 10-item pagination.
 */
@Composable
fun NotificationsCenterScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    notificationsViewModel: NotificationsViewModel = viewModel(),
    onBack: (() -> Unit)? = null,
    onNavigateDeepLink: (SguRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val notifUiState by notificationsViewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(NotificationCategoryFilter.ALL) }
    var visibleCount by remember(searchQuery, selectedFilter) { mutableIntStateOf(10) }
    var pendingDeleteItem by remember { mutableStateOf<NotificationItem?>(null) }

    val allNotifications = uiState.data.notifications
    val unreadCount = uiState.unreadNotificationsCount
    val hasMoreNotifications = uiState.notificationsHasMore && notifUiState.notificationsHasMore
    val isLoadingMoreNotifications = notifUiState.isLoadingMoreNotifications || uiState.isLoadingMoreNotifications

    val filteredNotifications = remember(allNotifications, selectedFilter, searchQuery) {
        val trimmed = searchQuery.trim()
        allNotifications.filter { item ->
            val matchesCat = item.matchesFilter(selectedFilter)
            val matchesQuery = trimmed.isEmpty() ||
                item.titleEn.contains(trimmed, ignoreCase = true) ||
                item.titleAr.contains(trimmed, ignoreCase = true) ||
                item.bodyEn.contains(trimmed, ignoreCase = true) ||
                item.bodyAr.contains(trimmed, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    pendingDeleteItem?.let { target ->
        SguConfirmationDialog(
            title = bi("Delete notification?", "حذف الإشعار؟"),
            message = bi("Remove this notification?", "هل تريد حذف هذا الإشعار؟"),
            confirmLabel = bi("Delete", "حذف"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                notificationsViewModel.deleteNotification(target.id)
                pendingDeleteItem = null
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Notifications", "الإشعارات"),
                subtitle = if (unreadCount > 0) {
                    bi("$unreadCount unread", "$unreadCount غير مقروء")
                } else {
                    bi("All caught up", "تمت قراءة الكل")
                },
                onBack = onBack,
                backContentDescription = bi("Go back", "العودة"),
                actions = {
                    if (unreadCount > 0) {
                        SguIconButton(
                            onClick = { notificationsViewModel.markAllNotificationsRead() },
                            icon = Icons.Default.DoneAll,
                            tint = SguSurfaceTheme.colors.iconAccent,
                            contentDescription = bi("Mark all as read", "تحديد الكل كمقروء")
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        val notifScreenError = if (uiState.isArabic) uiState.screenErrorAr else uiState.screenErrorEn
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && allNotifications.isEmpty(),
            isOffline = uiState.isOffline && allNotifications.isEmpty(),
            errorMessage = if (allNotifications.isEmpty()) notifScreenError else null,
            isEmpty = allNotifications.isEmpty(),
            emptyTitle = bi("No notifications yet", "لا توجد إشعارات حالياً"),
            emptyDescription = bi(
                "New announcements, grades, and schedule alerts will appear here.",
                "ستظهر هنا تنبيهات الإعلانات والدرجات والجدول الدراسي."
            ),
            onRetry = { appState.refreshCurrentScreen() },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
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
                if (uiState.isOffline && allNotifications.isNotEmpty()) {
                    item(key = "offline_banner") { OfflineBanner() }
                }

                item(key = "notif_search") {
                    SguSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search notifications...", "ابحث في الإشعارات...")
                    )
                }

                item(key = "notif_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NotificationCategoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = {
                                    Text(
                                        text = bi(filter.labelEn, filter.labelAr),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }

                if (filteredNotifications.isEmpty()) {
                    item(key = "notif_empty_filtered") {
                        EmptyStateView(
                            title = bi("No matching notifications", "لا توجد إشعارات مطابقة"),
                            description = bi("Try another filter or keyword.", "جرّب تصفية أو كلمة أخرى."),
                            icon = Icons.Default.NotificationsNone,
                            actionLabel = bi("Show all", "عرض الكل"),
                            onAction = {
                                searchQuery = ""
                                selectedFilter = NotificationCategoryFilter.ALL
                            }
                        )
                    }
                } else {
                    val pagedNotifications = filteredNotifications.take(visibleCount)
                    val hasLocalMore = pagedNotifications.size < filteredNotifications.size
                    items(pagedNotifications, key = { it.id }) { item ->
                        SimpleNotificationCard(
                            item = item,
                            onClick = {
                                notificationsViewModel.markNotificationRead(item.id)
                                onNavigateDeepLink(resolveNotificationRoute(item.actionRoute, uiState.currentUser.role))
                            },
                            onDelete = { pendingDeleteItem = item }
                        )
                    }
                    item(key = "notif_pagination") {
                        PaginationFooter(
                            shownCount = pagedNotifications.size,
                            totalCount = filteredNotifications.size,
                            hasMore = hasLocalMore || hasMoreNotifications,
                            isLoadingMore = isLoadingMoreNotifications,
                            onLoadMore = {
                                visibleCount += 10
                                if (!hasLocalMore && hasMoreNotifications) {
                                    notificationsViewModel.loadMoreNotifications()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun SimpleNotificationCard(
    item: NotificationItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (!item.isRead) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = notificationIcon(item),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!item.isRead) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    Text(
                        text = bi(item.titleEn, item.titleAr),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (!item.isRead) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = surfaceColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val body = bi(item.bodyEn, item.bodyAr).trim()
                if (body.isNotBlank()) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.timestamp.isNotBlank()) {
                    Text(
                        text = item.timestamp,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = bi("Delete", "حذف"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
