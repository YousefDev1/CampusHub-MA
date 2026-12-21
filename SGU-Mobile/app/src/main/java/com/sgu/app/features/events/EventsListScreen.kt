package com.sgu.app.features.events

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.*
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
                title = "Events",
                subtitle = "${events.size} upcoming · $goingCount going",
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = "Navigate back",
                actions = {
                    if (uiState.currentUser.role.canManageEvents) {
                        IconButton(
                            onClick = { appState.navigateTo(SguRoute.EventEditor()) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Create event"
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
                    dismissDescription = "Dismiss message",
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
                uiState.isInitialOrRouteLoading && events.isEmpty() -> Unit

                uiState.isOffline && events.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = "You are offline. Reconnect to load campus events.",
                            modifier = Modifier.padding(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = "Events unavailable offline",
                            description = "Reconnect to browse events or update your RSVP.",
                            retryLabel = "Reconnect",
                            onRetry = { appState.refreshCurrentScreen() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                !eventsError.isNullOrBlank() && events.isEmpty() -> {
                    ErrorStateView(
                        title = "Unable to load events",
                        description = eventsError,
                        retryLabel = "Try again",
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                events.isEmpty() -> {
                    EmptyStateView(
                        title = "No upcoming events",
                        description = "Campus workshops, talks, and seminars will appear here.",
                        actionLabel = "Refresh",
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
                                    "All (${events.size})",
                                    "Going ($goingCount)"
                                ),
                                selectedIndex = selectedMode,
                                onOptionSelected = { selectedMode = it }
                            )
                        }

                        item(key = "search_events") {
                            SguSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = "Search events..."
                            )
                        }

                        if (filteredEvents.isEmpty()) {
                            item(key = "empty_filtered") {
                                EmptyStateView(
                                    title = if (selectedMode == 1 && searchQuery.isBlank()) {
                                        "No events marked as Going"
                                    } else {
                                        "No matching events"
                                    },
                                    description = if (selectedMode == 1 && searchQuery.isBlank()) {
                                        "Tap Going on any event to add it here."
                                    } else {
                                        "Try a different search keyword."
                                    },
                                    actionLabel = "Show all",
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
                        text = "Going",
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
                            text = "Not Going",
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
                            text = "Going",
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
        isCheckedIn -> Triple(extended.successContainer, extended.onSuccessContainer, "Checked in")
        isRegistered -> Triple(extended.successContainer, extended.onSuccessContainer, "Going")
        else -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Open")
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
