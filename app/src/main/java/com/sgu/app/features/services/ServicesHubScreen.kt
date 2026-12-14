package com.sgu.app.features.services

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.rounded.Search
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
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.bi

private data class HubServiceDestination(
    val titleEn: String,
    val titleAr: String,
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

    val unpaidAssessmentsCount = uiState.data.financeAssessments.count { it.isPayable }

    val adminGroup = listOf(
        HubServiceDestination(
            "Tuition & Finance", "الرسوم والمالية",
            Icons.Default.AccountBalanceWallet, SguRoute.FinanceHub, unpaidAssessmentsCount
        ),
        HubServiceDestination(
            "University services", "الخدمات الجامعية",
            Icons.Default.RoomService, SguRoute.ServiceCatalog
        ),
        HubServiceDestination(
            "My requests", "طلباتي الإدارية",
            Icons.AutoMirrored.Filled.Assignment, SguRoute.MyRequests, activeRequestsCount
        ),
        HubServiceDestination(
            "Support center", "مركز الدعم الفني",
            Icons.Default.SupportAgent, SguRoute.SupportHome, openTicketsCount
        ),
        HubServiceDestination(
            "Complaints & feedback", "الشكاوى والمقترحات",
            Icons.Default.ReportProblem, SguRoute.ComplaintsList
        )
    )

    val campusResourcesGroup = listOf(
        HubServiceDestination(
            "Digital Library", "المكتبة الرقمية",
            Icons.AutoMirrored.Filled.MenuBook, SguRoute.LibraryCatalog, uiState.data.libraryBooks.size
        ),
        HubServiceDestination(
            "Campus Events", "فعاليات الجامعة",
            Icons.Default.Event, SguRoute.EventsList, uiState.data.events.size
        ),
        HubServiceDestination(
            "Official Announcements", "الإعلانات الرسمية",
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
                        icon = Icons.Rounded.Search,
                        contentDescription = bi("Search services", "البحث في الخدمات"),
                        shape = CircleShape
                    )
                }
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isLoading || (
                uiState.isInitialOrRouteLoading &&
                    uiState.data.universityServices.isEmpty() &&
                    uiState.data.announcements.isEmpty() &&
                    uiState.data.events.isEmpty()
                ),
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
                    vertical = SguSpacing.md
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                item(key = "hub_group_admin") {
                    ServiceHubGroupCard(
                        sectionTitle = bi("Administrative & support", "الخدمات الإدارية والدعم"),
                        items = adminGroup,
                        onSelect = { appState.navigateTo(it) }
                    )
                }

                item(key = "hub_group_resources") {
                    ServiceHubGroupCard(
                        sectionTitle = bi("Library, events & notices", "المكتبة والفعاليات والإعلانات"),
                        items = campusResourcesGroup,
                        onSelect = { appState.navigateTo(it) }
                    )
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
    items: List<HubServiceDestination>,
    onSelect: (SguRoute) -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = surfaceColors.textSecondary,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        SguCard(
            modifier = Modifier.fillMaxWidth(),
            tone = SguSurfaceTone.Regular,
            shape = SguSurfaceShapes.card,
            contentPadding = PaddingValues(0.dp)
        ) {
            items.forEachIndexed { index, destination ->
                Surface(
                    onClick = { onSelect(destination.route) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 54.dp),
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .background(surfaceColors.iconAccent.copy(alpha = 0.09f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = bi(destination.titleEn, destination.titleAr),
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = surfaceColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (destination.badgeCount > 0) {
                            Box(
                                modifier = Modifier
                                    .background(surfaceColors.iconAccent.copy(alpha = 0.10f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (destination.badgeCount > 99) "99+" else destination.badgeCount.toString(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = surfaceColors.iconAccent
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = surfaceColors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = surfaceColors.hairlineBorder
                    )
                }
            }
        }
    }
}
