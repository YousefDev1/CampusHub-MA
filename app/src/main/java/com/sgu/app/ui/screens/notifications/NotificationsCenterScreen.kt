package com.sgu.app.ui.screens.notifications

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.NotificationsViewModel

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.NotificationItem
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusDestructiveButton
import com.sgu.app.ui.components.navigation.CampusModalBottomSheet
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.screens.auth.InlineFeedbackBanner
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

enum class NotificationCategoryFilter(
    val labelEn: String,
    val labelAr: String
) {
    ALL("All", "الكل"),
    ACADEMIC("Academic", "أكاديمي"),
    GRADES("Grades", "الدرجات"),
    MESSAGES("Messages", "الرسائل"),
    TIMETABLE("Timetable", "الجدول"),
    ADMIN_REQUESTS("Admin requests", "الطلبات الإدارية")
}

/**
 * Resolves a notification's [actionRoute] string to a typed [CampusRoute] destination.
 */
fun resolveNotificationRoute(actionRoute: String?, role: UserRole): CampusRoute = when (actionRoute?.lowercase()) {
    "grades" -> if (role == UserRole.STUDENT) CampusRoute.GradesOverview else CampusRoute.RoleManage
    "requests", "services" -> CampusRoute.MyRequests
    "announcements" -> CampusRoute.AnnouncementsFeed
    "events" -> CampusRoute.EventsList
    "library" -> CampusRoute.LibraryCatalog
    "messages", "chat" -> CampusRoute.ChatList
    "timetable", "schedule" -> CampusRoute.Timetable
    "exams" -> CampusRoute.ExamsSchedule
    else -> homeRouteForRole(role)
}

private fun NotificationItem.matchesFilter(filter: NotificationCategoryFilter): Boolean {
    val cat = category.lowercase()
    val route = actionRoute?.lowercase().orEmpty()
    val title = titleEn.lowercase()
    return when (filter) {
        NotificationCategoryFilter.ALL -> true
        NotificationCategoryFilter.ACADEMIC ->
            cat == "academic" || cat == "announcements" || cat == "library" || route == "announcements" || route == "library"
        NotificationCategoryFilter.GRADES ->
            cat == "grades" || route == "grades" || title.contains("grade")
        NotificationCategoryFilter.MESSAGES ->
            cat == "messages" || cat == "chat" || route == "messages" || route == "chat"
        NotificationCategoryFilter.TIMETABLE ->
            cat == "timetable" || cat == "schedule" || cat == "events" || cat == "exams" ||
                route == "timetable" || route == "events" || route == "exams"
        NotificationCategoryFilter.ADMIN_REQUESTS ->
            cat == "services" || cat == "requests" || cat == "admin requests" || route == "requests"
    }
}

private data class NotificationVisualStyle(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val actionLabelEn: String,
    val actionLabelAr: String
)

@Composable
private fun notificationVisualStyle(item: NotificationItem): NotificationVisualStyle {
    val extended = CampusTheme.extendedColors
    val cat = item.category.lowercase()
    val route = item.actionRoute?.lowercase().orEmpty()
    return when {
        route == "grades" || cat == "grades" || item.titleEn.contains("Grade", ignoreCase = true) -> NotificationVisualStyle(
            icon = Icons.Default.Grade,
            containerColor = extended.successContainer,
            contentColor = extended.onSuccessContainer,
            actionLabelEn = "Open grades",
            actionLabelAr = "عرض الدرجات"
        )
        cat == "services" || cat == "requests" || route == "requests" -> NotificationVisualStyle(
            icon = Icons.AutoMirrored.Filled.Assignment,
            containerColor = extended.infoContainer,
            contentColor = extended.onInfoContainer,
            actionLabelEn = "View request status",
            actionLabelAr = "عرض حالة الطلب"
        )
        cat == "announcements" || route == "announcements" -> NotificationVisualStyle(
            icon = Icons.Default.Campaign,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionLabelEn = "Read announcement",
            actionLabelAr = "قراءة الإعلان"
        )
        cat == "events" || route == "events" -> NotificationVisualStyle(
            icon = Icons.Default.Event,
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            actionLabelEn = "Open campus event",
            actionLabelAr = "فتح الفعالية"
        )
        cat == "library" || route == "library" -> NotificationVisualStyle(
            icon = Icons.AutoMirrored.Filled.MenuBook,
            containerColor = extended.warningContainer,
            contentColor = extended.onWarningContainer,
            actionLabelEn = "Open campus library",
            actionLabelAr = "فتح المكتبة الجامعية"
        )
        cat == "messages" || cat == "chat" || route == "messages" -> NotificationVisualStyle(
            icon = Icons.Default.ChatBubble,
            containerColor = extended.infoContainer,
            contentColor = extended.onInfoContainer,
            actionLabelEn = "Open conversation",
            actionLabelAr = "فتح المحادثة"
        )
        cat == "timetable" || cat == "exams" || route == "timetable" || route == "exams" -> NotificationVisualStyle(
            icon = Icons.Default.CalendarMonth,
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            actionLabelEn = "Open schedule",
            actionLabelAr = "فتح الجدول"
        )
        else -> NotificationVisualStyle(
            icon = Icons.Default.School,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionLabelEn = "View details",
            actionLabelAr = "عرض التفاصيل"
        )
    }
}

/**
 * Module M – Notifications Center Screen.
 * Features frosted filter & search strip, clear unread vs read visual contrast,
 * distinct icon + semantic badge per category, swipe & button deletion, frosted
 * Notification Details bottom sheet with deep-link CTA, and full [UiSimulationMode] support.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsCenterScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: NotificationsViewModel = viewModel(),
    onBack: (() -> Unit)? = null,
    onOpenPreferences: () -> Unit = { appState.navigateTo(CampusRoute.NotificationSettings) },
    onNavigateDeepLink: (CampusRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(NotificationCategoryFilter.ALL) }
    var selectedNotification by remember { mutableStateOf<NotificationItem?>(null) }
    var pendingDeleteItem by remember { mutableStateOf<NotificationItem?>(null) }

    val allNotifications = uiState.data.notifications
    val unreadCount = uiState.unreadNotificationsCount

    val filteredNotifications = remember(allNotifications, selectedFilter, searchQuery) {
        val trimmed = searchQuery.trim()
        allNotifications.filter { item ->
            val matchesCat = item.matchesFilter(selectedFilter)
            val matchesQuery = trimmed.isEmpty() ||
                item.titleEn.contains(trimmed, ignoreCase = true) ||
                item.titleAr.contains(trimmed, ignoreCase = true) ||
                item.bodyEn.contains(trimmed, ignoreCase = true) ||
                item.bodyAr.contains(trimmed, ignoreCase = true) ||
                item.category.contains(trimmed, ignoreCase = true) ||
                item.categoryAr.contains(trimmed, ignoreCase = true)
            matchesCat && matchesQuery
        }
    }

    pendingDeleteItem?.let { target ->
        CampusConfirmationDialog(
            title = bi("Delete notification?", "حذف الإشعار؟"),
            message = bi(
                "Remove \"${target.titleEn}\" from your notification center?",
                "هل تريد إزالة \"${target.titleAr}\" من مركز الإشعارات؟"
            ),
            confirmLabel = bi("Delete notification", "حذف الإشعار"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.deleteNotification(target.id)
                if (selectedNotification?.id == target.id) {
                    selectedNotification = null
                }
                pendingDeleteItem = null
            },
            onDismiss = { pendingDeleteItem = null }
        )
    }

    selectedNotification?.let { detail ->
        NotificationDetailSheet(
            notification = detail,
            userRole = uiState.currentUser.role,
            onDismiss = { selectedNotification = null },
            onOpenDestination = { route ->
                selectedNotification = null
                onNavigateDeepLink(route)
            },
            onDeleteRequest = {
                selectedNotification = null
                pendingDeleteItem = detail
            }
        )
    }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Default
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Notifications", "الإشعارات"),
                    subtitle = if (unreadCount > 0) {
                        bi("$unreadCount unread updates", "$unreadCount إشعارات غير مقروءة")
                    } else {
                        bi("All caught up", "اطلعت على جميع الإشعارات")
                    },
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                    actions = {
                        if (unreadCount > 0) {
                            GlassIconButton(
                                onClick = { communicationViewModel.markAllNotificationsRead() },
                                icon = Icons.Default.DoneAll,
                                tint = MaterialTheme.colorScheme.primary,
                                contentDescription = bi(
                                    "Mark all notifications as read",
                                    "تحديد جميع الإشعارات كمقروءة"
                                )
                            )
                        }
                        GlassIconButton(
                            onClick = onOpenPreferences,
                            icon = Icons.Default.Tune,
                            contentDescription = bi("Notification preferences", "تفضيلات الإشعارات")
                        )
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (uiState.isOffline && allNotifications.isNotEmpty()) {
                    OfflineBanner(
                        message = bi(
                            "You're offline. Showing cached campus notifications.",
                            "أنت غير متصل بالإنترنت. يتم عرض الإشعارات المحفوظة."
                        ),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }

                val notifScreenError = if (uiState.isArabic) uiState.screenErrorAr else uiState.screenErrorEn
                CampusStateScaffold(
                    isLoading = uiState.isLoading && allNotifications.isEmpty(),
                    isOffline = uiState.isOffline && allNotifications.isEmpty(),
                    errorMessage = if (allNotifications.isEmpty()) notifScreenError else null,
                    isEmpty = allNotifications.isEmpty(),
                    emptyTitle = bi("No notifications yet", "لا توجد إشعارات حالياً"),
                    emptyDescription = bi(
                        "Grades, faculty announcements, messages, and service updates will appear here.",
                        "ستظهر هنا تحديثات الدرجات وإعلانات الكلية والرسائل وطلبات الخدمات."
                    ),
                    onRetry = { appState.refreshCurrentScreen() },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Streamlined search bar directly on the blue background
                        CampusSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = bi("Search notifications...", "ابحث في الإشعارات..."),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )

                        // Floating horizontal filter chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NotificationCategoryFilter.entries.forEach { filter ->
                                val selected = selectedFilter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedFilter = filter },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
                                        labelColor = GlassTheme.colors.textPrimary,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = Color.White.copy(alpha = 0.6f),
                                        selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                    ),
                                    label = {
                                        Text(
                                            text = bi(filter.labelEn, filter.labelAr),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                        )
                                    }
                                )
                            }
                        }

                        if (uiState.notificationPreferences.quietHoursEnabled) {
                            InlineFeedbackBanner(
                                message = bi(
                                    "Quiet hours active. Non-urgent alerts are muted.",
                                    "ساعات الهدوء مفعّلة. الإشعارات غير العاجلة صامتة."
                                ),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                        }

                        when {
                            allNotifications.isEmpty() -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateView(
                                        title = bi("You're all caught up", "لا توجد إشعارات حالياً"),
                                        description = bi(
                                            "New grade releases, timetable adjustments, and service request decisions will show up here.",
                                            "ستظهر هنا إشعارات الدرجات وتحديثات الجدول وقرارات الطلبات الإدارية."
                                        ),
                                        icon = Icons.Default.NotificationsNone,
                                        actionLabel = bi("Notification preferences", "تفضيلات الإشعارات"),
                                        onAction = onOpenPreferences
                                    )
                                }
                            }

                            filteredNotifications.isEmpty() && searchQuery.isNotBlank() -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateView(
                                        title = bi(
                                            "No notifications match \"${searchQuery.trim()}\"",
                                            "لا توجد إشعارات تطابق \"${searchQuery.trim()}\""
                                        ),
                                        description = bi(
                                            "Try another keyword or clear your active search and category filters.",
                                            "جرّب كلمة بحث أخرى أو امسح البحث وفلاتر التصنيف."
                                        ),
                                        icon = Icons.Default.SearchOff,
                                        actionLabel = bi("Clear search", "مسح البحث"),
                                        onAction = {
                                            searchQuery = ""
                                            selectedFilter = NotificationCategoryFilter.ALL
                                        }
                                    )
                                }
                            }

                            filteredNotifications.isEmpty() -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateView(
                                        title = bi(
                                            "No ${selectedFilter.labelEn.lowercase()} notifications",
                                            "لا توجد إشعارات في تصنيف ${selectedFilter.labelAr}"
                                        ),
                                        description = bi(
                                            "Updates in this category will appear automatically when published.",
                                            "ستظهر التحديثات في هذا التصنيف تلقائياً فور نشرها."
                                        ),
                                        icon = Icons.Default.NotificationsOff,
                                        actionLabel = bi("Show all notifications", "عرض جميع الإشعارات"),
                                        onAction = { selectedFilter = NotificationCategoryFilter.ALL }
                                    )
                                }
                            }

                            else -> {
                                val listState = rememberLazyListState()
                                val shouldLoadMore by remember(listState, uiState.notificationsHasMore, uiState.isLoadingMoreNotifications) {
                                    derivedStateOf {
                                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                                        val totalItems = listState.layoutInfo.totalItemsCount
                                        totalItems > 0 && lastVisible >= totalItems - 3 && uiState.notificationsHasMore && !uiState.isLoadingMoreNotifications
                                    }
                                }
                                LaunchedEffect(shouldLoadMore) {
                                    if (shouldLoadMore) {
                                        communicationViewModel.loadMoreNotifications()
                                    }
                                }
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = filteredNotifications,
                                        key = { it.id },
                                        contentType = { "notification" }
                                    ) { item ->
                                        NotificationRichCard(
                                            item = item,
                                            onClick = {
                                                communicationViewModel.markNotificationRead(item.id)
                                                selectedNotification = item.copy(isRead = true)
                                            },
                                            onMarkRead = {
                                                communicationViewModel.markNotificationRead(item.id)
                                            }
                                        )
                                    }
                                    if (uiState.isLoadingMoreNotifications) {
                                        item(key = "notif_loading_more") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 14.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(24.dp),
                                                    strokeWidth = 2.5.dp
                                                )
                                            }
                                        }
                                    } else if (uiState.notificationsHasMore) {
                                        item(key = "notif_load_more_btn") {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                OutlinedButton(
                                                    onClick = { communicationViewModel.loadMoreNotifications() }
                                                ) {
                                                    Text(text = bi("Load older notifications", "تحميل إشعارات أقدم"))
                                                }
                                            }
                                        }
                                    }
                                    item(key = "bottom_spacer") {
                                        Spacer(modifier = Modifier.height(110.dp + LocalBottomBarHeight.current))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRichCard(
    item: NotificationItem,
    onClick: () -> Unit,
    onMarkRead: () -> Unit
) {
    val style = notificationVisualStyle(item)
    val glass = GlassTheme.colors
    val isUnread = !item.isRead
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.card,
        color = if (isUnread) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 0.8.dp,
            color = if (isUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant
        ),
        shadowElevation = if (isUnread) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isUnread) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = null,
                    tint = glass.textPrimary,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(22.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = style.containerColor
                            ) {
                                Text(
                                    text = formatNotificationCategoryLabel(item.category, item.categoryAr),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = style.contentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = item.timestamp,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = glass.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isUnread) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                                )
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MoreVert,
                                    contentDescription = bi("More options", "خيارات إضافية"),
                                    tint = glass.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (isUnread) {
                                    DropdownMenuItem(
                                        text = { Text(bi("Mark as read", "تحديد كمقروء")) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            onMarkRead()
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = bi(item.titleEn, item.titleAr),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                            textDirection = TextDirection.Content
                        ),
                        color = if (isUnread) glass.textPrimary else glass.textPrimary.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = bi(item.bodyEn, item.bodyAr),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isUnread) glass.textSecondary else glass.textSecondary.copy(alpha = 0.78f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

}

/**
 * Module M – Notification Detail Modal Bottom Sheet.
 * Frosted GlassBottomSheet presenting full metadata, body copy, deep-link CTA, and delete action.
 */
@Composable
fun NotificationDetailSheet(
    notification: NotificationItem,
    userRole: UserRole,
    onDismiss: () -> Unit,
    onOpenDestination: (CampusRoute) -> Unit,
    onDeleteRequest: () -> Unit
) {
    val style = notificationVisualStyle(notification)
    val glass = GlassTheme.colors
    val destination = resolveNotificationRoute(notification.actionRoute, userRole)

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Notification details", "تفاصيل الإشعار")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = GlassShapes.iconContainer,
                color = style.containerColor
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = null,
                        tint = style.contentColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = style.containerColor
                    ) {
                        Text(
                            text = bi(notification.category, notification.categoryAr),
                            style = MaterialTheme.typography.labelMedium,
                            color = style.contentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = notification.timestamp,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = glass.textSecondary
                    )
                }
                Text(
                    text = bi(notification.titleEn, notification.titleAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = glass.borderSubtle)
        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = bi(notification.bodyEn, notification.bodyAr),
            style = MaterialTheme.typography.bodyLarge,
            color = glass.textPrimary
        )

        Spacer(modifier = Modifier.height(18.dp))

        if (!notification.actionRoute.isNullOrBlank()) {
            GlassButton(
                text = bi(style.actionLabelEn, style.actionLabelAr),
                onClick = { onOpenDestination(destination) },
                prominent = true,
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(
                text = bi("Close", "إغلاق"),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            CampusDestructiveButton(
                text = bi("Delete", "حذف"),
                onClick = onDeleteRequest,
                modifier = Modifier.weight(1f),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            )
        }
    }
}


@Composable
private fun formatNotificationCategoryLabel(rawEn: String, rawAr: String): String {
    val slug = rawEn.trim().lowercase()
    return when {
        slug.contains("event") -> bi("Event", "فعالية")
        slug.contains("attendance") -> bi("Attendance", "الحضور")
        slug.contains("library") -> bi("Library", "المكتبة")
        slug.contains("service_request") || slug.contains("request") -> bi("Request", "طلب خدمة")
        slug.contains("grade") -> bi("Grades", "الدرجات")
        slug.contains("chat") || slug.contains("message") -> bi("Message", "رسالة")
        slug.contains("announcement") -> bi("Announcement", "إعلان")
        slug.contains("exam") -> bi("Exam", "امتحان")
        slug.contains("ticket") || slug.contains("support") -> bi("Support", "الدعم")
        slug.contains("complaint") -> bi("Complaint", "شكوى")
        slug.contains("finance") || slug.contains("payment") -> bi("Finance", "المالية")
        slug.contains(".") -> rawEn.substringAfterLast('.').replace('_', ' ').replaceFirstChar { it.uppercase() }
        else -> bi(rawEn, rawAr)
    }
}
