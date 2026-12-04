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
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.ui.components.cards.SguFeatureRowCard
import com.sgu.app.ui.components.cards.SguSectionHeader
import com.sgu.app.ui.components.feedback.SguStateScaffold
import com.sgu.app.ui.components.feedback.SguSectionAccentBar
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguIconButton
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

private data class HubServiceDestination(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val icon: ImageVector,
    val route: SguRoute,
    val badgeCount: Int = 0
)

@Composable
fun ServicesHubScreen(
    uiState: SguUiState,
    appState: SguAppState,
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
            Icons.Default.RoomService, SguRoute.ServiceCatalog
        ),
        HubServiceDestination(
            "My requests", "طلباتي الإدارية",
            "Track approval status and timelines", "متابعة حالة الطلبات والجدول الزمني",
            Icons.AutoMirrored.Filled.Assignment, SguRoute.MyRequests, activeRequestsCount
        ),
        HubServiceDestination(
            "Support center", "مركز الدعم الفني",
            "IT helpdesk, Wi-Fi guides, and FAQs", "تذاكر الدعم والإنترنت والأسئلة الشائعة",
            Icons.Default.SupportAgent, SguRoute.SupportHome, openTicketsCount
        ),
        HubServiceDestination(
            "Complaints & feedback", "الشكاوى والمقترحات",
            "Submit confidential campus reports", "تقديم الشكاوى السرية ومتابعتها",
            Icons.Default.ReportProblem, SguRoute.ComplaintsList
        )
    )

    val featuredResources = listOf(
        HubServiceDestination(
            "Digital Library", "المكتبة الرقمية",
            "Catalog search, loans & shelf locations", "البحث في الكتب والاستعارة ومواقع الأرفف",
            Icons.AutoMirrored.Filled.MenuBook, SguRoute.LibraryCatalog, uiState.data.libraryBooks.size
        ),
        HubServiceDestination(
            "Campus Events", "فعاليات الجامعة",
            "Workshops, career fairs & digital passes", "ورش العمل ومعارض التوظيف والتذاكر الرقمية",
            Icons.Default.Event, SguRoute.EventsList, uiState.data.events.size
        ),
        HubServiceDestination(
            "Official Announcements", "الإعلانات الرسمية",
            "University, faculty & course notices", "أخبار الجامعة والكليات والمقررات",
            Icons.Default.Campaign, SguRoute.AnnouncementsFeed, uiState.data.announcements.size
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Services hub", "مركز الخدمات"),
                subtitle = bi("El Saleheya El Gadida University", "جامعة الصالحية الجديدة"),
                onBack = if (uiState.backStack.size > 1) { { appState.navigateBack() } } else null,
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    SguIconButton(
                        onClick = { appState.navigateTo(SguRoute.GlobalSearch) },
                        icon = Icons.Default.Search,
                        contentDescription = bi("Search services", "البحث في الخدمات"),
                        tint = SguSurfaceTheme.colors.textPrimary
                    )
                }
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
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
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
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
                    SguSectionHeader(
                        title = bi("Campus library, events & notices", "المكتبة والفعاليات والإعلانات"),
                        modifier = Modifier.padding(top = SguSpacing.xs)
                    )
                }

                featuredResources.forEach { resource ->
                    item(key = "featured_${resource.titleEn}") {
                        SguFeatureRowCard(
                            title = bi(resource.titleEn, resource.titleAr),
                            subtitle = bi(resource.subtitleEn, resource.subtitleAr),
                            icon = resource.icon,
                            badgeCount = resource.badgeCount,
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
private fun ServiceHubGroupCard(
    sectionTitle: String,
    subtitle: String,
    items: List<HubServiceDestination>,
    onSelect: (SguRoute) -> Unit
) {
    SguSectionContainer(
        title = sectionTitle,
        subtitle = subtitle,
        tone = SguSurfaceTone.Regular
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
                        .padding(vertical = SguSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = null,
                        tint = SguSurfaceTheme.colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(destination.titleEn, destination.titleAr),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = SguSurfaceTheme.colors.textPrimary
                        )
                        Text(
                            text = bi(destination.subtitleEn, destination.subtitleAr),
                            style = MaterialTheme.typography.bodySmall,
                            color = SguSurfaceTheme.colors.textSecondary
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
                        tint = SguSurfaceTheme.colors.textSecondary
                    )
                }
            }
            if (index < items.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
