package com.sgu.app.features.services

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.features.services.ServicesViewModel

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
import com.sgu.app.core.model.FaqItem
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.core.designsystem.components.cards.SguIconBadge
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.SguBannerCard
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi

@Composable
fun SupportHomeScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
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
            SguTopBar(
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
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.sm
                    )
                )
            }

            val supportError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            when {
                uiState.isInitialOrRouteLoading && faqs.isEmpty() && tickets.isEmpty() -> {
                    SkeletonCardList(modifier = Modifier.padding(SguSpacing.screenHorizontal))
                }
                uiState.isOffline && faqs.isEmpty() && tickets.isEmpty() -> Column(modifier = Modifier.fillMaxSize()) {
                    OfflineBanner(
                        message = bi("You are offline. Reconnect to reach IT support.", "أنت غير متصل بالإنترنت."),
                        modifier = Modifier.padding(
                            horizontal = SguSpacing.screenHorizontal,
                            vertical = SguSpacing.sm
                        )
                    )
                    OfflineStateView(
                        title = bi("Support portal offline", "بوابة الدعم غير متصلة"),
                        description = bi("Reconnect to chat with campus IT support.", "أعد الاتصال للتواصل مع الدعم الفني."),
                        retryLabel = bi("Reconnect", "إعادة الاتصال"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.weight(1f)
                    )
                }
                !supportError.isNullOrBlank() && faqs.isEmpty() && tickets.isEmpty() -> ErrorStateView(
                    title = bi("Unable to load help center", "تعذر تحميل مركز المساعدة"),
                    description = supportError,
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.refreshCurrentScreen() },
                    modifier = Modifier.fillMaxSize()
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = SguSpacing.screenHorizontal,
                            end = SguSpacing.screenHorizontal,
                            top = SguSpacing.md,
                            bottom = SguSpacing.xxl
                        ),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
                    ) {
                        // Help Center Hero & Search
                        item(key = "hero_search") {
                            val surfaceColors = SguSurfaceTheme.colors
                            val heroInk = surfaceColors.textOnGradient
                            SguBannerCard(
                                modifier = Modifier.fillMaxWidth(),
                                bannerStyle = SguBannerStyle.RoyalBlue,
                                shape = SguSurfaceShapes.hero,
                                contentPadding = PaddingValues(20.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SguIconBadge(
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
                                    color = surfaceColors.fallbackFillRegular,
                                    shadowElevation = 0.dp
                                ) {
                                    SguSearchBar(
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
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
                            ) {
                                SguPrimaryButton(
                                    text = bi("Create ticket", "تذكرة جديدة"),
                                    onClick = { appState.navigateTo(SguRoute.CreateTicket) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SguSecondaryButton(
                                    text = bi("My tickets ($openCount)", "تذاكري ($openCount)"),
                                    onClick = { appState.navigateTo(SguRoute.SupportTickets) },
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
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                            ) {
                                categories.forEach { (en, ar) ->
                                    FilterChip(
                                        selected = selectedCategory == en,
                                        onClick = { selectedCategory = en },
                                    border = null,
                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                            labelColor = SguSurfaceTheme.colors.textPrimary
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
                                    onAction = { appState.navigateTo(SguRoute.CreateTicket) }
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
                                            onClick = { appState.navigateTo(SguRoute.FaqList) },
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
                                                    tint = SguSurfaceTheme.colors.iconAccent,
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
                                        onToggleHelpful = { servicesViewModel.toggleFaqHelpful(faq.id) }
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
                                            onClick = { appState.navigateTo(SguRoute.SupportTickets) },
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
                                                    tint = SguSurfaceTheme.colors.iconAccent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                items(matchingTickets, key = { "home_tkt_${it.id}" }) { ticket ->
                                    SupportTicketCard(
                                        ticket = ticket,
                                        onClick = { appState.navigateTo(SguRoute.TicketDetail(ticket.id)) }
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
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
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
            SguTopBar(
                title = bi("Frequently asked questions", "الأسئلة الشائعة"),
                subtitle = bi("${faqs.size} help articles", "${faqs.size} مقالات مساعدة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && uiState.data.faqs.isEmpty(),
            isOffline = uiState.isOffline,
            errorMessage = bi(
                uiState.screenErrorEn.orEmpty(),
                uiState.screenErrorAr.orEmpty()
            ).ifBlank { null },
            isEmpty = uiState.data.faqs.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No FAQs available", "لا توجد أسئلة شائعة"),
            emptyDescription = bi(
                "FAQs are not yet populated from the server. Open a ticket for direct assistance from IT Support.",
                "لم تُحمل الأسئلة الشائعة من الخادم بعد. افتح تذكرة للحصول على مساعدة مباشرة."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                item(key = "faq_search_filter") {
                    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                        SguSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = bi("Search questions and guides...", "ابحث في الأسئلة والأدلة...")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                        ) {
                            categories.forEach { (en, ar) ->
                                FilterChip(
                                    selected = selectedCategory == en,
                                    onClick = { selectedCategory = en },
                                    border = null,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                        labelColor = SguSurfaceTheme.colors.textPrimary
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
                            onToggleHelpful = { servicesViewModel.toggleFaqHelpful(faq.id) }
                        )
                    }
                }

                item(key = "still_need_help") {
                    SguSectionContainer(
                        title = bi("Still need help?", "هل ما زلت بحاجة لمساعدة؟"),
                        subtitle = bi(
                            "Campus IT Support responds within 24 hours.",
                            "يرد فريق الدعم الفني الجامعي خلال ٢٤ ساعة."
                        ),
                        tone = SguSurfaceTone.Hero
                    ) {
                        SguOutlinedButton(
                            text = bi("Create support ticket", "فتح تذكرة دعم فني"),
                            onClick = { appState.navigateTo(SguRoute.CreateTicket) },
                            modifier = Modifier.fillMaxWidth()
                        )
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
    val extended = SguTheme.extendedColors
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = if (expanded) SguSurfaceTone.Thick else SguSurfaceTone.Regular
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
                    SguTagChip(text = bi(faq.categoryEn, faq.categoryAr))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(faq.questionEn, faq.questionAr),
                        style = MaterialTheme.typography.titleSmall,
                        color = surfaceColors.textPrimary
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) bi("Collapse answer", "طي الإجابة") else bi("Expand answer", "عرض الإجابة"),
                    tint = surfaceColors.textSecondary,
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
                        color = surfaceColors.textSecondary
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
                            color = surfaceColors.textSecondary
                        )
                        Surface(
                            onClick = onToggleHelpful,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = if (faq.isMarkedHelpful) extended.successContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (faq.isMarkedHelpful) extended.onSuccessContainer else surfaceColors.textPrimary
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
    modifier: Modifier = Modifier,
    isError: Boolean = false,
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
