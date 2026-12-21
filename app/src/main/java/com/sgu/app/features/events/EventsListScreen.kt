package com.sgu.app.features.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguSegmentedControl
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.SguEvent
import com.sgu.app.core.model.canManageEvents
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

/**
 * Clean, simple Campus Events list with instant RSVP and 5-item pagination.
 */
@Composable
fun EventsListScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    eventsViewModel: EventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val eventsUiState by eventsViewModel.uiState.collectAsState()
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = All, 1 = Going
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var visibleCount by remember(selectedMode, searchQuery) { mutableIntStateOf(5) }

    val events = uiState.data.events
    val goingCount = events.count { it.isRegistered }

    val filteredEvents = remember(events, selectedMode, searchQuery) {
        val q = searchQuery.trim().lowercase()
        events.filter { ev ->
            val matchesMode = selectedMode == 0 || ev.isRegistered
            val matchesQuery = q.isEmpty() ||
                ev.titleEn.lowercase().contains(q) ||
                ev.titleAr.lowercase().contains(q) ||
                ev.locationEn.lowercase().contains(q) ||
                ev.locationAr.lowercase().contains(q)
            matchesMode && matchesQuery
        }
    }

    val bannerText = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Events", "الفعاليات"),
                subtitle = bi(
                    "${events.size} upcoming · $goingCount going",
                    "${events.size} فعالية · $goingCount مسجل بها"
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (uiState.currentUser.role.canManageEvents) {
                        IconButton(
                            onClick = { appState.navigateTo(SguRoute.EventEditor()) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = bi("Create event", "إضافة فعالية")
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
                EventInlineBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                    onDismiss = { appState.clearBannerMessage() },
                    isError = uiState.isBannerError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.xs
                    )
                )
            }

            val eventsError = if (uiState.isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            when {
                uiState.isInitialOrRouteLoading && events.isEmpty() -> {
                    SkeletonCardList(
                        count = 3,
                        modifier = Modifier.padding(SguSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && events.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to load campus events.",
                                "أنت غير متصل بالإنترنت. أعد الاتصال لتحميل الفعاليات."
                            ),
                            modifier = Modifier.padding(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("Events unavailable offline", "الفعاليات غير متاحة بدون إنترنت"),
                            description = bi(
                                "Reconnect to browse events or update your RSVP.",
                                "أعد الاتصال لتصفح الفعاليات أو تحديث حالة الحضور."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                !eventsError.isNullOrBlank() && events.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load events", "تعذر تحميل الفعاليات"),
                        description = eventsError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                events.isEmpty() -> {
                    EmptyStateView(
                        title = bi("No upcoming events", "لا توجد فعاليات قادمة"),
                        description = bi(
                            "Campus workshops, talks, and seminars will appear here.",
                            "ستظهر هنا ورش العمل والندوات والفعاليات الجامعية."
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
                        item(key = "mode_selector") {
                            SguSegmentedControl(
                                options = listOf(
                                    bi("All (${events.size})", "الكل (${events.size})"),
                                    bi("Going ($goingCount)", "سأحضر ($goingCount)")
                                ),
                                selectedIndex = selectedMode,
                                onOptionSelected = { selectedMode = it }
                            )
                        }

                        item(key = "search_events") {
                            SguSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = bi("Search events...", "ابحث في الفعاليات...")
                            )
                        }

                        if (filteredEvents.isEmpty()) {
                            item(key = "empty_filtered") {
                                EmptyStateView(
                                    title = if (selectedMode == 1 && searchQuery.isBlank()) {
                                        bi("No events marked as Going", "لم تسجّل في أي فعالية بعد")
                                    } else {
                                        bi("No matching events", "لا توجد فعاليات مطابقة")
                                    },
                                    description = if (selectedMode == 1 && searchQuery.isBlank()) {
                                        bi("Tap Going on any event to add it here.", "اضغط (سأحضر) على أي فعالية لتظهر هنا.")
                                    } else {
                                        bi("Try a different search keyword.", "جرّب كلمة بحث أخرى.")
                                    },
                                    actionLabel = bi("Show all", "عرض الكل"),
                                    onAction = {
                                        selectedMode = 0
                                        searchQuery = ""
                                    }
                                )
                            }
                        } else {
                            val pagedEvents = filteredEvents.take(visibleCount)
                            items(pagedEvents, key = { it.id }) { ev ->
                                SimpleEventCard(
                                    event = ev,
                                    isMutating = eventsUiState.isMutating,
                                    onOpenDetails = { appState.navigateTo(SguRoute.EventDetail(ev.id)) },
                                    onToggleRsvp = { eventsViewModel.toggleEventRsvp(ev.id) }
                                )
                            }
                            item(key = "events_pagination") {
                                PaginationFooter(
                                    shownCount = pagedEvents.size,
                                    totalCount = filteredEvents.size,
                                    hasMore = pagedEvents.size < filteredEvents.size,
                                    onLoadMore = { visibleCount += 5 },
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
private fun SimpleEventCard(
    event: SguEvent,
    isMutating: Boolean,
    onOpenDetails: () -> Unit,
    onToggleRsvp: () -> Unit,
) {
    val extended = SguTheme.extendedColors
    val surfaceColors = SguSurfaceTheme.colors
    val dateTimeText = listOf(event.date, event.time).filter { it.isNotBlank() }.joinToString(" · ")
    val locationText = bi(event.locationEn, event.locationAr)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenDetails),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi(event.titleEn, event.titleAr),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (event.isRegistered) {
                    Spacer(modifier = Modifier.size(8.dp))
                    SguTagChip(
                        text = bi("Going", "سأحضر"),
                        containerColor = extended.successContainer,
                        contentColor = extended.onSuccessContainer
                    )
                }
            }

            if (dateTimeText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = dateTimeText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (locationText.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = locationText,
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (event.capacity > 0) {
                            "${event.attendeesCount} / ${event.capacity}"
                        } else {
                            "${event.attendeesCount}"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (event.isRegistered) {
                    OutlinedButton(
                        onClick = onToggleRsvp,
                        enabled = !isMutating,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = bi("Not Going", "إلغاء الحضور"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                } else {
                    FilledTonalButton(
                        onClick = onToggleRsvp,
                        enabled = !isMutating,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = bi("Going", "سأحضر"),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EventStatusPill(
    isRegistered: Boolean,
    isCheckedIn: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = SguTheme.extendedColors
    val (bg, fg, label) = when {
        isCheckedIn -> Triple(extended.successContainer, extended.onSuccessContainer, bi("Checked in", "تم الحضور"))
        isRegistered -> Triple(extended.successContainer, extended.onSuccessContainer, bi("Going", "سأحضر"))
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, bi("Open", "متاح"))
    }
    SguTagChip(
        text = label,
        containerColor = bg,
        contentColor = fg,
        modifier = modifier
    )
}

@Composable
internal fun EventInlineBanner(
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
