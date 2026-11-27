package com.example.sgumobile.ui.screens.support

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.FaqItem
import com.example.sgumobile.model.TicketStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusFrostedCircleBadge
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

@Composable
fun SupportHomeScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val faqs = uiState.data.faqs
    val tickets = uiState.data.supportTickets
    val openCount = tickets.count { it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    val expandedFaqIds = remember { mutableStateMapOf<String, Boolean>() }

    val categories = remember(faqs) {
        listOf("ALL" to "الكل") + faqs.map { it.categoryEn to it.categoryAr }.distinctBy { it.first }
    }

    val matchingFaqs = remember(faqs, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        faqs.filter { faq ->
            val matchesCat = selectedCategory == "ALL" || faq.categoryEn == selectedCategory
            val matchesQ = q.isEmpty() ||
                faq.questionEn.lowercase().contains(q) ||
                faq.questionAr.lowercase().contains(q) ||
                faq.answerEn.lowercase().contains(q) ||
                faq.answerAr.lowercase().contains(q) ||
                faq.categoryEn.lowercase().contains(q) ||
                faq.categoryAr.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    val matchingTickets = remember(tickets, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) tickets.take(2) else tickets.filter { t ->
            t.id.lowercase().contains(q) ||
                t.subjectEn.lowercase().contains(q) ||
                t.subjectAr.lowercase().contains(q) ||
                t.categoryEn.lowercase().contains(q)
        }
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Help & IT support", "مركز المساعدة والدعم الفني"),
                subtitle = bi(
                    "FAQs, Wi-Fi guides, and campus helpdesk",
                    "الأسئلة الشائعة وأدلة الشبكة ومكتب الدعم"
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
                SupportInlineBanner(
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
                UiSimulationMode.LOADING -> SkeletonCardList(modifier = Modifier.padding(CampusSpacing.screenHorizontal))
                UiSimulationMode.EMPTY -> EmptyStateView(
                    icon = Icons.Filled.SupportAgent,
                    title = bi("Help center ready", "مركز المساعدة جاهز"),
                    description = bi(
                        "No support articles loaded yet. Open a ticket to reach SGU IT Support directly.",
                        "لا توجد مقالات حالياً. يمكنك فتح تذكرة للتواصل المباشر مع الدعم الفني."
                    ),
                    actionLabel = bi("Create support ticket", "فتح تذكرة دعم"),
                    onAction = { appState.navigateTo(CampusRoute.CreateTicket) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.ERROR -> ErrorStateView(
                    title = bi("Unable to load help center", "تعذر تحميل مركز المساعدة"),
                    description = bi("Check your connection and try again.", "تحقق من اتصالك وأعد المحاولة."),
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.OFFLINE -> Column(modifier = Modifier.fillMaxSize()) {
                    OfflineBanner(
                        message = bi("You are offline. New tickets will submit when reconnected.", "أنت غير متصل بالإنترنت."),
                        modifier = Modifier.padding(
                            horizontal = CampusSpacing.screenHorizontal,
                            vertical = CampusSpacing.sm
                        )
                    )
                    OfflineStateView(
                        title = bi("Support portal offline", "بوابة الدعم غير متصلة"),
                        description = bi("Reconnect to chat with campus IT support.", "أعد الاتصال للتواصل مع الدعم الفني."),
                        retryLabel = bi("Reconnect", "إعادة الاتصال"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.weight(1f)
                    )
                }
                UiSimulationMode.NORMAL -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = CampusSpacing.screenHorizontal,
                            end = CampusSpacing.screenHorizontal,
                            top = CampusSpacing.md,
                            bottom = CampusSpacing.xxl
                        ),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                    ) {
                        // Help Center Hero & Search
                        item(key = "hero_search") {
                            val glass = GlassTheme.colors
                            val heroInk = glass.textOnGradient
                            GlassHeroBackdropCard(
                                modifier = Modifier.fillMaxWidth(),
                                meshStyle = SguMeshStyle.RoyalBlue,
                                shape = GlassShapes.hero,
                                contentPadding = PaddingValues(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CampusFrostedCircleBadge(
                                        icon = Icons.Filled.SupportAgent,
                                        size = 38.dp,
                                        iconSize = 20.dp
                                    )
                                    Text(
                                        text = bi("Campus help center", "مركز المساعدة الجامعي"),
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = heroInk
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = bi(
                                        "Search Wi-Fi setup, grade workflows, library policies, or open a helpdesk ticket.",
                                        "ابحث في إعدادات Wi-Fi واعتماد الدرجات والمكتبة أو افتح تذكرة دعم فني."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = heroInk
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = glass.fallbackFillRegular,
                                    shadowElevation = 0.dp
                                ) {
                                    CampusSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi("Search FAQs or ticket IDs...", "ابحث في الأسئلة أو أرقام التذاكر...")
                                    )
                                }
                            }
                        }

                        // Quick CTAs
                        item(key = "quick_actions") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                            ) {
                                CampusPrimaryButton(
                                    text = bi("Create ticket", "تذكرة جديدة"),
                                    onClick = { appState.navigateTo(CampusRoute.CreateTicket) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusSecondaryButton(
                                    text = bi("My tickets ($openCount)", "تذاكري ($openCount)"),
                                    onClick = { appState.navigateTo(CampusRoute.SupportTickets) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.ConfirmationNumber,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Category Filter Strip
                        item(key = "faq_categories") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                            ) {
                                categories.forEach { (en, ar) ->
                                    FilterChip(
                                        selected = selectedCategory == en,
                                        onClick = { selectedCategory = en },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = GlassTheme.colors.fillUltraThin,
                                            labelColor = GlassTheme.colors.textPrimary
                                        ),
                                        label = {
                                            Text(
                                                text = if (en == "ALL") bi("All topics", "جميع المواضيع") else bi(en, ar),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        if (matchingFaqs.isEmpty() && matchingTickets.isEmpty()) {
                            item(key = "no_support_results") {
                                EmptyStateView(
                                    icon = Icons.Filled.SearchOff,
                                    title = bi("No results for \"$searchQuery\"", "لا توجد نتائج لـ \"$searchQuery\""),
                                    description = bi(
                                        "Try another keyword or open a support ticket for assistance from IT Support.",
                                        "جرب كلمة بحث أخرى أو افتح تذكرة دعم فني وسيتواصل معك فريق الدعم."
                                    ),
                                    actionLabel = bi("Create support ticket", "فتح تذكرة دعم"),
                                    onAction = { appState.navigateTo(CampusRoute.CreateTicket) }
                                )
                            }
                        } else {
                            // Top FAQs Section
                            if (matchingFaqs.isNotEmpty()) {
                                item(key = "faq_section_header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bi("Frequently asked questions", "الأسئلة الشائعة"),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            onClick = { appState.navigateTo(CampusRoute.FaqList) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.background
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = bi("See all", "عرض الكل"),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                items(matchingFaqs.take(3), key = { it.id }) { faq ->
                                    FaqAccordionCard(
                                        faq = faq,
                                        expanded = expandedFaqIds[faq.id] == true,
                                        onToggleExpand = {
                                            expandedFaqIds[faq.id] = !(expandedFaqIds[faq.id] ?: false)
                                        },
                                        onToggleHelpful = { appState.toggleFaqHelpful(faq.id) }
                                    )
                                }
                            }

                            // Recent Support Tickets Preview
                            if (matchingTickets.isNotEmpty()) {
                                item(key = "tickets_section_header") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bi("Recent support tickets", "أحدث تذاكر الدعم"),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            onClick = { appState.navigateTo(CampusRoute.SupportTickets) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.background
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = bi("View all", "عرض الكل"),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                items(matchingTickets, key = { "home_tkt_${it.id}" }) { ticket ->
                                    SupportTicketCard(
                                        ticket = ticket,
                                        onClick = { appState.navigateTo(CampusRoute.TicketDetail(ticket.id)) }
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
fun FaqListScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val faqs = uiState.data.faqs
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    val expandedFaqIds = remember { mutableStateMapOf<String, Boolean>() }

    val categories = remember(faqs) {
        listOf("ALL" to "الكل") + faqs.map { it.categoryEn to it.categoryAr }.distinctBy { it.first }
    }

    val filtered = remember(faqs, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        faqs.filter { faq ->
            val matchesCat = selectedCategory == "ALL" || faq.categoryEn == selectedCategory
            val matchesQ = q.isEmpty() ||
                faq.questionEn.lowercase().contains(q) ||
                faq.questionAr.lowercase().contains(q) ||
                faq.answerEn.lowercase().contains(q) ||
                faq.answerAr.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Frequently asked questions", "الأسئلة الشائعة"),
                subtitle = bi("${faqs.size} help articles", "${faqs.size} مقالات مساعدة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        when (uiState.simulationMode) {
            UiSimulationMode.LOADING -> SkeletonCardList(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(CampusSpacing.screenHorizontal)
            )
            UiSimulationMode.EMPTY -> EmptyStateView(
                icon = Icons.AutoMirrored.Filled.HelpOutline,
                title = bi("No FAQs available", "لا توجد أسئلة شائعة"),
                description = bi("Open a ticket for direct assistance from IT Support.", "افتح تذكرة للحصول على مساعدة مباشرة."),
                actionLabel = bi("Create ticket", "فتح تذكرة"),
                onAction = { appState.navigateTo(CampusRoute.CreateTicket) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            UiSimulationMode.ERROR -> ErrorStateView(
                title = bi("Unable to load FAQs", "تعذر تحميل الأسئلة الشائعة"),
                description = bi("Check your connection and retry.", "تحقق من اتصالك وحاول مجدداً."),
                retryLabel = bi("Try again", "إعادة المحاولة"),
                onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            UiSimulationMode.OFFLINE -> OfflineStateView(
                title = bi("FAQs offline", "الأسئلة غير متاحة دون اتصال"),
                description = bi("Reconnect to view the latest campus help guides.", "أعد الاتصال لعرض أحدث الأدلة."),
                retryLabel = bi("Reconnect", "إعادة الاتصال"),
                onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
            UiSimulationMode.NORMAL -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    item(key = "faq_search_filter") {
                        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                            CampusSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = bi("Search questions and guides...", "ابحث في الأسئلة والأدلة...")
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                            ) {
                                categories.forEach { (en, ar) ->
                                    FilterChip(
                                        selected = selectedCategory == en,
                                        onClick = { selectedCategory = en },
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = GlassTheme.colors.fillUltraThin,
                                            labelColor = GlassTheme.colors.textPrimary
                                        ),
                                        label = {
                                            Text(
                                                text = if (en == "ALL") bi("All", "الكل") else bi(en, ar),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (filtered.isEmpty()) {
                        item(key = "faq_empty") {
                            EmptyStateView(
                                icon = Icons.Filled.SearchOff,
                                title = bi("No matching articles", "لا توجد مقالات مطابقة"),
                                description = bi("Try a broader term or contact campus IT Support directly.", "جرب كلمة أخرى أو تواصل مع الدعم الفني."),
                                actionLabel = bi("Clear search", "مسح البحث"),
                                onAction = {
                                    searchQuery = ""
                                    selectedCategory = "ALL"
                                }
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { faq ->
                            FaqAccordionCard(
                                faq = faq,
                                expanded = expandedFaqIds[faq.id] == true,
                                onToggleExpand = {
                                    expandedFaqIds[faq.id] = !(expandedFaqIds[faq.id] ?: false)
                                },
                                onToggleHelpful = { appState.toggleFaqHelpful(faq.id) }
                            )
                        }
                    }

                    item(key = "still_need_help") {
                        GlassContainer(
                            title = bi("Still need help?", "هل ما زلت بحاجة لمساعدة؟"),
                            subtitle = bi(
                                "Campus IT Support responds within 24 hours.",
                                "يرد فريق الدعم الفني الجامعي خلال ٢٤ ساعة."
                            ),
                            intensity = GlassIntensity.Hero
                        ) {
                            CampusOutlinedButton(
                                text = bi("Create support ticket", "فتح تذكرة دعم فني"),
                                onClick = { appState.navigateTo(CampusRoute.CreateTicket) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FaqAccordionCard(
    faq: FaqItem,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleHelpful: () -> Unit
) {
    val extended = CampusTheme.extendedColors
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = if (expanded) GlassIntensity.Thick else GlassIntensity.Regular
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable(onClick = onToggleExpand),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    CampusTagChip(text = bi(faq.categoryEn, faq.categoryAr))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(faq.questionEn, faq.questionAr),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) bi("Collapse answer", "طي الإجابة") else bi("Expand answer", "عرض الإجابة"),
                    tint = glass.textSecondary,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = bi(faq.answerEn, faq.answerAr),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bi("Was this helpful?", "هل كانت الإجابة مفيدة؟"),
                            style = MaterialTheme.typography.labelMedium,
                            color = glass.textSecondary
                        )
                        Surface(
                            onClick = onToggleHelpful,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = if (faq.isMarkedHelpful) extended.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (faq.isMarkedHelpful) extended.onSuccessContainer else glass.textPrimary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (faq.isMarkedHelpful) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${bi("Helpful", "مفيدة")} (${faq.helpfulCount})",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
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
internal fun SupportInlineBanner(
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
