package com.sgu.app.ui.screens.student

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.TicketStatus
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.SectionAccentBar
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

private data class HubServiceDestination(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val icon: ImageVector,
    val route: CampusRoute,
    val badgeCount: Int = 0
)

@Composable
fun ServicesHubScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val activeRequestsCount = uiState.data.adminRequests.count {
        it.requesterId == uiState.currentUser.universityId || it.requesterId == uiState.currentUser.id
    }
    val openTicketsCount = uiState.data.supportTickets.count {
        it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS
    }

    val adminGroup = listOf(
        HubServiceDestination(
            "University services", "الخدمات الجامعية",
            "Enrollment certificates, transcripts, smart IDs", "شهادات القيد وبيانات الدرجات والبطاقات",
            Icons.Default.RoomService, CampusRoute.ServiceCatalog
        ),
        HubServiceDestination(
            "My requests", "طلباتي الإدارية",
            "Track approval status and timelines", "متابعة حالة الطلبات والجدول الزمني",
            Icons.AutoMirrored.Filled.Assignment, CampusRoute.MyRequests, activeRequestsCount
        ),
        HubServiceDestination(
            "Support center", "مركز الدعم الفني",
            "IT helpdesk, Wi-Fi guides, and FAQs", "تذاكر الدعم والإنترنت والأسئلة الشائعة",
            Icons.Default.SupportAgent, CampusRoute.SupportHome, openTicketsCount
        ),
        HubServiceDestination(
            "Complaints & feedback", "الشكاوى والمقترحات",
            "Submit confidential campus reports", "تقديم الشكاوى السرية ومتابعتها",
            Icons.Default.ReportProblem, CampusRoute.ComplaintsList
        )
    )

    val featuredResources = listOf(
        HubServiceDestination(
            "Digital Library", "المكتبة الرقمية",
            "Catalog search, loans & shelf locations", "البحث في الكتب والاستعارة ومواقع الأرفف",
            Icons.AutoMirrored.Filled.MenuBook, CampusRoute.LibraryCatalog, uiState.data.libraryBooks.size
        ),
        HubServiceDestination(
            "Campus Events", "فعاليات الجامعة",
            "Workshops, career fairs & digital passes", "ورش العمل ومعارض التوظيف والتذاكر الرقمية",
            Icons.Default.Event, CampusRoute.EventsList, uiState.data.campusEvents.size
        ),
        HubServiceDestination(
            "Official Announcements", "الإعلانات الرسمية",
            "University, faculty & course notices", "أخبار الجامعة والكليات والمقررات",
            Icons.Default.Campaign, CampusRoute.AnnouncementsFeed, uiState.data.announcements.size
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Services hub", "مركز الخدمات"),
                subtitle = bi("El Saleheya El Gadida University", "جامعة الصالحية الجديدة"),
                onBack = if (uiState.backStack.size > 1) { { appState.navigateBack() } } else null,
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    GlassIconButton(
                        onClick = { appState.navigateTo(CampusRoute.GlobalSearch) },
                        icon = Icons.Default.Search,
                        contentDescription = bi("Search services", "البحث في الخدمات"),
                        tint = GlassTheme.colors.textPrimary
                    )
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading,
            isOffline = false,
            errorMessage = null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No services available", "لا توجد خدمات متاحة"),
            emptyDescription = bi("University services will appear here once configured.", "ستظهر الخدمات الجامعية هنا بمجرد تفعيلها."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item(key = "hub_group_admin") {
                    ServiceHubGroupCard(
                        sectionTitle = bi("Administrative & support", "الخدمات الإدارية والدعم"),
                        subtitle = bi("Requests & technical support", "الطلبات الجامعية والدعم الفني والشكاوى"),
                        items = adminGroup,
                        onSelect = { appState.navigateTo(it) }
                    )
                }

                item(key = "campus_resources_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = CampusSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SectionAccentBar(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = bi("Campus library, events & notices", "المكتبة والفعاليات والإعلانات"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = GlassTheme.colors.textPrimary
                        )
                    }
                }

                featuredResources.forEach { resource ->
                    item(key = "featured_${resource.titleEn}") {
                        ServiceFeaturedResourceCard(
                            item = resource,
                            onClick = { appState.navigateTo(resource.route) }
                        )
                    }
                }

                item(key = "bottom_nav_spacer") {
                    Spacer(modifier = Modifier.height(LocalBottomBarHeight.current))
                }
            }
        }
    }
}

@Composable
private fun ServiceFeaturedResourceCard(
    item: HubServiceDestination,
    onClick: () -> Unit
) {
    val glass = GlassTheme.colors
    val monoInk = glass.textPrimary
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = GlassIntensity.Hero,
        shape = GlassShapes.card,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(40.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = monoInk,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = bi(item.titleEn, item.titleAr),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = monoInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bi(item.subtitleEn, item.subtitleAr),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.badgeCount > 0) {
                Surface(
                    shape = RectangleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ServiceHubGroupCard(
    sectionTitle: String,
    subtitle: String,
    items: List<HubServiceDestination>,
    onSelect: (CampusRoute) -> Unit
) {
    GlassContainer(
        title = sectionTitle,
        subtitle = subtitle,
        intensity = GlassIntensity.Regular
    ) {
        items.forEachIndexed { index, destination ->
            Surface(
                onClick = { onSelect(destination.route) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp),
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = CampusSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = GlassTheme.colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(destination.titleEn, destination.titleAr),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = GlassTheme.colors.textPrimary
                        )
                        Text(
                            text = bi(destination.subtitleEn, destination.subtitleAr),
                            style = MaterialTheme.typography.bodySmall,
                            color = GlassTheme.colors.textSecondary
                        )
                    }
                    if (destination.badgeCount > 0) {
                        Surface(
                            shape = RectangleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = if (destination.badgeCount > 99) "99+" else destination.badgeCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = GlassTheme.colors.textSecondary
                    )
                }
            }
            if (index < items.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
