package com.example.sgumobile.ui.screens.events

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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.CampusEvent
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFrostedCircleBadge
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPullToRefreshBox
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.OnCyanBrand
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsListScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    var selectedMode by rememberSaveable { mutableIntStateOf(0) } // 0 = Discover, 1 = My events, 2 = Calendar
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryEn by rememberSaveable { mutableStateOf("ALL") }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val events = uiState.data.campusEvents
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
    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Campus events", "فعاليات الجامعة"),
                subtitle = bi(
                    "${events.count { it.isRegistered }} registered · ${events.size} upcoming",
                    "${events.count { it.isRegistered }} مسجل بها · ${events.size} فعالية قادمة"
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة")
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
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> {
                    SkeletonCardList(
                        count = 3,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.EMPTY -> {
                    EmptyStateView(
                        icon = Icons.Filled.Event,
                        title = bi("No upcoming events", "لا توجد فعاليات قادمة"),
                        description = bi(
                            "Workshops, career fairs, and faculty talks will appear here once scheduled.",
                            "ستظهر هنا ورش العمل ومعارض التوظيف والندوات الأكاديمية عند جدولتها."
                        ),
                        actionLabel = bi("Reload events", "تحديث الفعاليات"),
                        onAction = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load events", "تعذر تحميل الفعاليات"),
                        description = bi(
                            "Check your connection and try loading the campus calendar again.",
                            "تحقق من اتصالك وأعد محاولة تحميل جدول الفعاليات."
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
                                "You are offline. Saved passes remain available.",
                                "أنت غير متصل بالإنترنت. التذاكر المحفوظة لا تزال متاحة."
                            ),
                            modifier = Modifier.padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("Events calendar offline", "جدول الفعاليات غير متصل"),
                            description = bi(
                                "Reconnect to browse new campus events or update RSVPs.",
                                "أعد الاتصال لتصفح الفعاليات الجديدة أو تعديل التسجيل."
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
                                bottom = CampusSpacing.xxl
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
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
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    segments.forEachIndexed { index, label ->
                                        SegmentedButton(
                                            selected = selectedMode == index,
                                            onClick = { selectedMode = index },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = segments.size
                                            ),
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "search_and_categories") {
                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                    CampusSearchBar(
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
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                    ) {
                                        categories.forEach { (en, ar) ->
                                            val displayLabel = if (en == "ALL") bi("All", "الكل") else bi(en, ar)
                                            FilterChip(
                                                selected = selectedCategoryEn == en,
                                                onClick = { selectedCategoryEn = en },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = GlassTheme.colors.fillUltraThin,
                                                    labelColor = GlassTheme.colors.textPrimary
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

                            // Discovery Hero Strip
                            if (selectedMode == 0 && searchQuery.isBlank() && selectedCategoryEn == "ALL" && featuredEvent != null) {
                                item(key = "discovery_hero") {
                                    FeaturedEventHeroCard(
                                        event = featuredEvent,
                                        onOpenDetails = {
                                            appState.navigateTo(CampusRoute.EventDetail(featuredEvent.id))
                                        },
                                        onOpenTicket = {
                                            appState.navigateTo(CampusRoute.EventTicket(featuredEvent.id))
                                        },
                                        onToggleRsvp = { appState.toggleEventRsvp(featuredEvent.id) }
                                    )
                                }
                            }

                            if (filteredEvents.isEmpty()) {
                                item(key = "empty_events") {
                                    if (selectedMode == 1 && searchQuery.isBlank() && selectedCategoryEn == "ALL") {
                                        EmptyStateView(
                                            icon = Icons.Filled.ConfirmationNumber,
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
                                            icon = Icons.Filled.SearchOff,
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
                                // Calendar date-grouped schedule
                                val grouped = filteredEvents.groupBy { it.date }
                                grouped.forEach { (dateLabel, dayEvents) ->
                                    item(key = "date_header_$dateLabel") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = CampusSpacing.xs),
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
                                        CampusEventListCard(
                                            event = ev,
                                            onOpenDetails = { appState.navigateTo(CampusRoute.EventDetail(ev.id)) },
                                            onOpenTicket = { appState.navigateTo(CampusRoute.EventTicket(ev.id)) },
                                            onQuickRsvp = { appState.toggleEventRsvp(ev.id) }
                                        )
                                    }
                                }
                            } else {
                                items(filteredEvents, key = { it.id }) { ev ->
                                    CampusEventListCard(
                                        event = ev,
                                        onOpenDetails = { appState.navigateTo(CampusRoute.EventDetail(ev.id)) },
                                        onOpenTicket = { appState.navigateTo(CampusRoute.EventTicket(ev.id)) },
                                        onQuickRsvp = { appState.toggleEventRsvp(ev.id) }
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
    event: CampusEvent,
    onOpenDetails: () -> Unit,
    onOpenTicket: () -> Unit,
    onToggleRsvp: () -> Unit
) {
    val fillRatio = (event.attendeesCount.toFloat() / event.capacity.coerceAtLeast(1)).coerceIn(0f, 1f)
    val glass = GlassTheme.colors
    val heroInk = glass.textOnGradient
    GlassHeroBackdropCard(
        modifier = Modifier.fillMaxWidth(),
        meshStyle = SguMeshStyle.RoyalBlue,
        shape = GlassShapes.hero,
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
                CampusFrostedCircleBadge(
                    icon = Icons.Filled.Event,
                    size = 34.dp,
                    iconSize = 18.dp
                )
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = Color(0x9908142E),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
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
                contentColor = heroInk,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f))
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
internal fun CampusEventListCard(
    event: CampusEvent,
    onOpenDetails: () -> Unit,
    onOpenTicket: () -> Unit,
    onQuickRsvp: () -> Unit
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onOpenDetails
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusTagChip(text = bi(event.categoryEn, event.categoryAr))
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
                tint = MaterialTheme.colorScheme.secondary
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
                CampusSecondaryButton(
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
                CampusOutlinedButton(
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
    val extended = CampusTheme.extendedColors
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
