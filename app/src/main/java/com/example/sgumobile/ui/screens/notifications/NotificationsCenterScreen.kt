package com.example.sgumobile.ui.screens.notifications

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
import com.example.sgumobile.model.NotificationItem
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.navigation.homeRouteForRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDestructiveButton
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassButton
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.StatusBadge
import com.example.sgumobile.ui.screens.auth.InlineFeedbackBanner
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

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
    "grades" -> if (role == UserRole.STUDENT) CampusRoute.GradesOverview else CampusRoute.GradeManagement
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
    onBack: (() -> Unit)? = null,
    onOpenPreferences: () -> Unit = { appState.navigateTo(CampusRoute.NotificationSettings) },
    onNavigateDeepLink: (CampusRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsState()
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
                appState.deleteNotification(target.id)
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
                                onClick = { appState.markAllNotificationsRead() },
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
                    onRetry = { appState.refreshFromBackend() },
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
                                        containerColor = Color.White.copy(alpha = 0.85f),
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
                                    "Quiet hours active (10:00 PM – 7:00 AM). Non-urgent alerts are muted.",
                                    "ساعات الهدوء مفعّلة (١٠:٠٠ مساءً – ٧:٠٠ صباحاً). الإشعارات غير العاجلة صامتة."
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
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(
                                        items = filteredNotifications,
                                        key = { it.id }
                                    ) { item ->
                                        SwipeableNotificationRow(
                                            item = item,
                                            onOpen = {
                                                appState.markNotificationRead(item.id)
                                                selectedNotification = item.copy(isRead = true)
                                            },
                                            onMarkRead = {
                                                appState.markNotificationRead(item.id)
                                            },
                                            onSwipedDelete = {
                                                appState.deleteNotification(item.id)
                                            },
                                            onExplicitDelete = {
                                                pendingDeleteItem = item
                                            }
                                        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableNotificationRow(
    item: NotificationItem,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
    onSwipedDelete: () -> Unit,
    onExplicitDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()

    LaunchedEffect(dismissState.currentValue) {
        if (dismissState.currentValue == SwipeToDismissBoxValue.EndToStart) {
            onSwipedDelete()
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            if (isSwiping) {
                val bgColor by animateColorAsState(
                    targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    label = "swipeBg"
                )
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    shape = GlassShapes.card,
                    color = bgColor
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = bi("Delete", "حذف"),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        },
        content = {
            NotificationRichCard(
                item = item,
                onClick = onOpen,
                onMarkRead = onMarkRead,
                onDeleteClick = onExplicitDelete
            )
        }
    )
}

@Composable
private fun NotificationRichCard(
    item: NotificationItem,
    onClick: () -> Unit,
    onMarkRead: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val style = notificationVisualStyle(item)
    val glass = GlassTheme.colors
    val isUnread = !item.isRead
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.card,
        color = if (isUnread) Color.White else Color.White.copy(alpha = 0.75f),
        border = BorderStroke(
            width = 0.8.dp,
            color = if (isUnread) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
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
                                    text = bi(item.category, item.categoryAr),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = style.contentColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "· ${item.timestamp}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = glass.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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
                                DropdownMenuItem(
                                    text = { Text(bi("Delete", "حذف")) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onDeleteClick()
                                    }
                                )
                            }
                        }
                    }

                    Text(
                        text = bi(item.titleEn, item.titleAr),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium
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
