package com.sgu.app.features.events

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.cards.SguIconBadge
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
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
import com.sgu.app.core.designsystem.components.surfaces.SguBannerCard
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.OnCyanBrand
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.SguEvent
import com.sgu.app.core.model.canManageEvents
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsListScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    eventsViewModel: EventsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Discover, 1 = My events, 2 = Calendar
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryEn by rememberSaveable { mutableStateOf("ALL") }
    var visibleCount by remember(selectedMode, searchQuery, selectedCategoryEn) { mutableIntStateOf(5) }

    val events = uiState.data.events
    val categories = remember(events) {
        val unique = events.map { it.categoryEn to it.categoryAr }.distinctBy { it.first }
        listOf("ALL" to "الكل") + unique
    }

    val filteredEvents = remember(events, selectedMode, searchQuery, selectedCategoryEn) {
        val q = searchQuery.trim().lowercase()
        events.filter { ev ->
            val matchesMode = when (selectedMode) {
                1 -> ev.isRegistered
                else -> true
            }
            val matchesCat = selectedCategoryEn == "ALL" || ev.categoryEn.equals(selectedCategoryEn, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                ev.titleEn.lowercase().contains(q) ||
                ev.titleAr.lowercase().contains(q) ||
                ev.locationEn.lowercase().contains(q) ||
                ev.locationAr.lowercase().contains(q) ||
                ev.organizerEn.lowercase().contains(q) ||
                ev.organizerAr.lowercase().contains(q) ||
                ev.categoryEn.lowercase().contains(q) ||
                ev.categoryAr.lowercase().contains(q)
            matchesMode && matchesCat && matchesQuery
        }
    }

    val featuredEvent = remember(events) { events.firstOrNull { it.isFeatured } ?: events.firstOrNull() }
    val bannerText = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Campus events", "فعاليات الجامعة"),
                subtitle = bi(
                    "${events.count { it.isRegistered }} registered · ${events.size} upcoming",
                    "${events.count { it.isRegistered }} مسجل بها · ${events.size} فعالية قادمة"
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
                        vertical = SguSpacing.sm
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
                            title = bi("Events calendar offline", "جدول الفعاليات غير متصل"),
                            description = bi(
                                "Reconnect to browse campus events or update RSVPs.",
                                "أعد الاتصال لتصفح الفعاليات أو تعديل التسجيل."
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
                            "Workshops, career fairs, and faculty talks will appear here once scheduled.",
                            "ستظهر هنا ورش العمل ومعارض التوظيف والندوات الأكاديمية عند جدولتها."
                        ),
                        actionLabel = bi("Reload events", "تحديث الفعاليات"),
                        onAction = { appState.refreshCurrentScreen() },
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
                                bottom = SguSpacing.xxl
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                        ) {
                            item(key = "mode_selector") {
                                val segments = listOf(
                                    bi("Discover", "اكتشف"),
                                    bi(
                                        "My events (${events.count { it.isRegistered }})",
                                        "فعالياتي (${events.count { it.isRegistered }})"
                                    ),
                                    bi("Calendar", "التقويم")
                                )
                                SguSegmentedControl(
                                    options = segments,
                                    selectedIndex = selectedMode,
                                    onOptionSelected = { selectedMode = it }
                                )
                            }

                            item(key = "search_and_categories") {
                                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                    SguSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi(
                                            "Search events, venues, or organizers...",
                                            "ابحث عن الفعاليات أو القاعات أو المنظمين..."
                                        )
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                    ) {
                                        categories.forEach { (en, ar) ->
                                            val displayLabel = if (en == "ALL") bi("All", "الكل") else bi(en, ar)
                                            FilterChip(
                                                selected = selectedCategoryEn == en,
                                                onClick = { selectedCategoryEn = en },
                                                border = null,
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                    labelColor = SguSurfaceTheme.colors.textPrimary
                                                ),
                                                label = {
                                                    Text(
                                                        text = displayLabel,
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (selectedMode == 0 && searchQuery.isBlank() && selectedCategoryEn == "ALL" && featuredEvent != null) {
                                item(key = "discovery_hero") {
                                    FeaturedEventHeroCard(
                                        event = featuredEvent,
                                        onOpenDetails = {
                                            appState.navigateTo(SguRoute.EventDetail(featuredEvent.id))
                                        },
                                        onOpenTicket = {
                                            appState.navigateTo(SguRoute.EventDetail(featuredEvent.id))
                                        },
                                        onToggleRsvp = { eventsViewModel.toggleEventRsvp(featuredEvent.id) }
                                    )
                                }
                            }

                            if (filteredEvents.isEmpty()) {
                                item(key = "empty_events") {
                                    if (selectedMode == 1 && searchQuery.isBlank() && selectedCategoryEn == "ALL") {
                                        EmptyStateView(
                                            title = bi("No registered events yet", "لم تسجل في أي فعالية بعد"),
                                            description = bi(
                                                "Explore campus workshops, career fairs, and seminars to claim your digital pass.",
                                                "استكشف ورش العمل ومعارض التوظيف والندوات للحصول على تذكرتك الرقمية."
                                            ),
                                            actionLabel = bi("Discover events", "استكشف الفعاليات"),
                                            onAction = { selectedMode = 0 }
                                        )
                                    } else {
                                        EmptyStateView(
                                            title = if (searchQuery.isNotBlank()) {
                                                bi("No results for \"$searchQuery\"", "لا توجد نتائج لـ \"$searchQuery\"")
                                            } else {
                                                bi("No events match these filters", "لا توجد فعاليات مطابقة للتصفية")
                                            },
                                            description = bi(
                                                "Try another search term or view all event categories.",
                                                "جرب كلمة بحث أخرى أو اعرض جميع الفئات."
                                            ),
                                            actionLabel = bi("Reset filters", "إعادة التعيين"),
                                            onAction = {
                                                searchQuery = ""
                                                selectedCategoryEn = "ALL"
                                            }
                                        )
                                    }
                                }
                            } else if (selectedMode == 2) {
                                val pagedEvents = filteredEvents.take(visibleCount)
                                val grouped = pagedEvents.groupBy { it.date }
                                grouped.forEach { (dateLabel, dayEvents) ->
                                    item(key = "date_header_$dateLabel") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = SguSpacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                shape = MaterialTheme.shapes.small,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CalendarMonth,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = dateLabel,
                                                        style = MaterialTheme.typography.labelLarge.copy(
                                                            fontFeatureSettings = "tnum"
                                                        )
                                                    )
                                                }
                                            }
                                            Text(
                                                text = bi(
                                                    "${dayEvents.size} scheduled",
                                                    "${dayEvents.size} فعالية مجدولة"
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    items(dayEvents, key = { "cal_${it.id}" }) { ev ->
                                        SguEventListCard(
                                            event = ev,
                                            onOpenDetails = { appState.navigateTo(SguRoute.EventDetail(ev.id)) },
                                            onOpenTicket = { appState.navigateTo(SguRoute.EventDetail(ev.id)) },
                                            onQuickRsvp = { eventsViewModel.toggleEventRsvp(ev.id) }
                                        )
                                    }
                                }
                                item(key = "events_cal_pagination") {
                                    PaginationFooter(
                                        shownCount = pagedEvents.size,
                                        totalCount = filteredEvents.size,
                                        hasMore = pagedEvents.size < filteredEvents.size,
                                        onLoadMore = { visibleCount += 5 },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            } else {
                                val pagedEvents = filteredEvents.take(visibleCount)
                                items(pagedEvents, key = { it.id }) { ev ->
                                    SguEventListCard(
                                        event = ev,
                                        onOpenDetails = { appState.navigateTo(SguRoute.EventDetail(ev.id)) },
                                        onOpenTicket = { appState.navigateTo(SguRoute.EventDetail(ev.id)) },
                                        onQuickRsvp = { eventsViewModel.toggleEventRsvp(ev.id) }
                                    )
                                }
                                item(key = "events_list_pagination") {
                                    PaginationFooter(
                                        shownCount = pagedEvents.size,
                                        totalCount = filteredEvents.size,
                                        hasMore = pagedEvents.size < filteredEvents.size,
                                        onLoadMore = { visibleCount += 5 },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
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
private fun FeaturedEventHeroCard(
    event: SguEvent,
    onOpenDetails: () -> Unit,
    onOpenTicket: () -> Unit,
    onToggleRsvp: () -> Unit
) {
    val fillRatio = (event.attendeesCount.toFloat() / event.capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
    val surfaceColors = SguSurfaceTheme.colors
    val heroInk = surfaceColors.textOnGradient
    SguBannerCard(
        modifier = Modifier.fillMaxWidth(),
        bannerStyle = SguBannerStyle.RoyalBlue,
        shape = SguSurfaceShapes.hero,
        contentPadding = PaddingValues(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SguIconBadge(
                    icon = Icons.Filled.Event,
                    size = 34.dp,
                    iconSize = 18.dp
                )
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = Color(0x9908142E)
                ) {
                    Text(
                        text = "${bi("Featured", "مميز")} · ${bi(event.categoryEn, event.categoryAr)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = heroInk,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = event.date,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = heroInk
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = bi(event.titleEn, event.titleAr),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = heroInk
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "${event.time} · ${bi(event.locationEn, event.locationAr)}",
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = heroInk
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = bi("Seats reserved", "المقاعد المحجوزة"),
                style = MaterialTheme.typography.labelSmall,
                color = heroInk
            )
            Text(
                text = "${event.attendeesCount} / ${event.capacity}",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = heroInk
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { fillRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = CyanAccent,
            trackColor = Color.White.copy(alpha = 0.28f)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = if (event.isRegistered) onOpenTicket else onToggleRsvp,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
                shape = MaterialTheme.shapes.medium,
                color = CyanAccent,
                contentColor = OnCyanBrand
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (event.isRegistered) {
                            bi("Open pass", "فتح التذكرة")
                        } else {
                            bi("Register now", "سجل الآن")
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            Surface(
                onClick = onOpenDetails,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp),
                shape = MaterialTheme.shapes.medium,
                color = Color(0x5208142E),
                contentColor = heroInk
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = bi("View details", "عرض التفاصيل"),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
internal fun SguEventListCard(
    event: SguEvent,
    onOpenDetails: () -> Unit,
    onOpenTicket: () -> Unit,
    onQuickRsvp: () -> Unit
) {
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onOpenDetails
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SguTagChip(text = bi(event.categoryEn, event.categoryAr))
            EventStatusPill(
                isRegistered = event.isRegistered,
                isCheckedIn = event.isCheckedIn
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = bi(event.titleEn, event.titleAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = bi(event.descriptionEn, event.descriptionAr),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = SguSurfaceTheme.colors.iconAccent
            )
            Text(
                text = "${event.date} · ${event.time}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LocationOn,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${bi(event.locationEn, event.locationAr)} · ${bi(event.organizerEn, event.organizerAr)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${event.attendeesCount}/${event.capacity} ${bi("going", "مسجل")}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (event.isRegistered) {
                SguSecondaryButton(
                    text = bi("Event pass", "التذكرة"),
                    onClick = onOpenTicket,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.ConfirmationNumber,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            } else {
                SguOutlinedButton(
                    text = bi("RSVP", "تسجيل حضور"),
                    onClick = onQuickRsvp
                )
            }
        }
    }
}

@Composable
internal fun EventStatusPill(
    isRegistered: Boolean,
    isCheckedIn: Boolean
) {
    val extended = SguTheme.extendedColors
    val (bg, fg, icon, label) = when {
        isCheckedIn -> Quadruple(
            extended.successContainer,
            extended.onSuccessContainer,
            Icons.Filled.Verified,
            bi("Checked in", "تم الحضور")
        )
        isRegistered -> Quadruple(
            extended.infoContainer,
            extended.onInfoContainer,
            Icons.Filled.CheckCircle,
            bi("Registered", "مسجل")
        )
        else -> Quadruple(
            extended.neutralContainer,
            extended.onNeutralContainer,
            Icons.Filled.Event,
            bi("Open RSVP", "التسجيل متاح")
        )
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

internal data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
internal fun EventInlineBanner(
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
