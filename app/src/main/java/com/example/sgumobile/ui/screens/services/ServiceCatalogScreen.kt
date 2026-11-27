package com.example.sgumobile.ui.screens.services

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
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UniversityService
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusPullToRefreshBox
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ServiceCatalogScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val services = uiState.data.universityServices
    val activeRequestsCount = uiState.data.adminRequests.count {
        it.status == RequestStatus.PENDING ||
            it.status == RequestStatus.IN_REVIEW ||
            it.status == RequestStatus.INFO_REQUESTED
    }
    val complaintsCount = uiState.data.complaints.size

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    var isRefreshing by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()

    val categories = remember {
        listOf(
            Triple("ALL", "All", "الكل"),
            Triple("Certificates", "Certificates", "الشهادات"),
            Triple("Academic Records", "Enrollment & records", "القيد والسجلات"),
            Triple("Academic Petitions", "Petitions & appeals", "الالتماسات"),
            Triple("Campus Identity", "ID cards", "البطاقات الجامعية"),
            Triple("Financial", "Financial", "المالية"),
            Triple("IT", "IT & access", "تكنولوجيا المعلومات"),
            Triple("Housing", "Housing", "الإسكان")
        )
    }

    val filteredServices = remember(services, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        services.filter { srv ->
            val matchesCat = when (selectedCategory) {
                "ALL" -> true
                "Certificates" -> srv.categoryEn.contains("Certificate", ignoreCase = true) || srv.nameEn.contains("Enrollment", ignoreCase = true)
                "Academic Records" -> srv.categoryEn.contains("Record", ignoreCase = true) || srv.nameEn.contains("Enrollment", ignoreCase = true)
                else -> srv.categoryEn.equals(selectedCategory, ignoreCase = true) ||
                    srv.categoryEn.contains(selectedCategory, ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                srv.nameEn.lowercase().contains(q) ||
                srv.nameAr.lowercase().contains(q) ||
                srv.descriptionEn.lowercase().contains(q) ||
                srv.descriptionAr.lowercase().contains(q) ||
                srv.categoryEn.lowercase().contains(q) ||
                srv.categoryAr.lowercase().contains(q) ||
                srv.officeEn.lowercase().contains(q) ||
                srv.officeAr.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("University services", "الخدمات الجامعية"),
                subtitle = bi(
                    "Official certificates, petitions, and campus offices",
                    "الشهادات الرسمية والالتماسات ومكاتب الجامعة"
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
                ServiceInlineBanner(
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
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.EMPTY -> {
                    EmptyStateView(
                        icon = Icons.Filled.AccountBalance,
                        title = bi("No services available", "لا توجد خدمات متاحة"),
                        description = bi(
                            "University service forms will appear here once configured by administration.",
                            "ستظهر نماذج الخدمات الجامعية هنا فور تفعيلها من الإدارة."
                        ),
                        actionLabel = bi("Reload catalog", "تحديث الدليل"),
                        onAction = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load services", "تعذر تحميل الخدمات"),
                        description = bi(
                            "Check your connection and try opening the service catalog again.",
                            "تحقق من اتصالك بالشبكة وأعد المحاولة."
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
                                "You are offline. Service submissions require an active connection.",
                                "أنت غير متصل بالإنترنت. تقديم الطلبات يتطلب اتصالاً نشطاً."
                            ),
                            modifier = Modifier.padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("Services portal offline", "بوابة الخدمات غير متصلة"),
                            description = bi(
                                "Reconnect to browse services or check live request statuses.",
                                "أعد الاتصال لتصفح الخدمات أو متابعة حالة الطلبات."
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
                            // Quick navigation shortcuts to My Requests, Complaints, Directory
                            item(key = "quick_shortcuts") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                ) {
                                    ServiceQuickShortcutCard(
                                        title = bi("My requests", "طلباتي"),
                                        badge = activeRequestsCount.toString(),
                                        icon = Icons.AutoMirrored.Filled.Assignment,
                                        onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ServiceQuickShortcutCard(
                                        title = bi("Complaints", "الشكاوى"),
                                        badge = complaintsCount.toString(),
                                        icon = Icons.Filled.Feedback,
                                        onClick = { appState.navigateTo(CampusRoute.ComplaintsList) },
                                        modifier = Modifier.weight(1f)
                                    )
                                    ServiceQuickShortcutCard(
                                        title = bi("Directory", "الدليل"),
                                        badge = uiState.data.departmentContacts.size.toString(),
                                        icon = Icons.Filled.Business,
                                        onClick = { appState.navigateTo(CampusRoute.DepartmentDirectory) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            item(key = "search_and_filters") {
                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                    CampusSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi(
                                            "Search certificates, transcripts, ID cards...",
                                            "ابحث عن الشهادات أو بيان الدرجات أو البطاقة..."
                                        )
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                    ) {
                                        categories.forEach { (key, en, ar) ->
                                            FilterChip(
                                                selected = selectedCategory == key,
                                                onClick = { selectedCategory = key },
                                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    containerColor = GlassTheme.colors.fillUltraThin,
                                                    labelColor = GlassTheme.colors.textPrimary
                                                ),
                                                label = {
                                                    Text(
                                                        text = bi(en, ar),
                                                        style = MaterialTheme.typography.labelMedium
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            item(key = "catalog_heading") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = bi("Service catalog", "دليل الخدمات"),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = bi(
                                            "${filteredServices.size} services",
                                            "${filteredServices.size} خدمات"
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (filteredServices.isEmpty()) {
                                item(key = "no_services_found") {
                                    EmptyStateView(
                                        icon = Icons.Filled.SearchOff,
                                        title = if (searchQuery.isNotBlank()) {
                                            bi("No results for \"$searchQuery\"", "لا توجد نتائج لـ \"$searchQuery\"")
                                        } else {
                                            bi("No services in this category", "لا توجد خدمات ضمن هذه الفئة")
                                        },
                                        description = bi(
                                            "Clear filters to view all available university services, or submit a general request.",
                                            "امسح عوامل التصفية لعرض جميع الخدمات الجامعية المتاحة."
                                        ),
                                        actionLabel = bi("Show all services", "عرض جميع الخدمات"),
                                        onAction = {
                                            searchQuery = ""
                                            selectedCategory = "ALL"
                                        }
                                    )
                                }
                            } else {
                                items(filteredServices, key = { it.id }) { service ->
                                    ServiceCatalogItemCard(
                                        service = service,
                                        onClick = { appState.navigateTo(CampusRoute.ServiceDetail(service.id)) }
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
private fun ServiceQuickShortcutCard(
    title: String,
    badge: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.defaultMinSize(minHeight = 84.dp),
        onClick = onClick,
        intensity = GlassIntensity.Regular
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = GlassTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ServiceCatalogItemCard(
    service: UniversityService,
    onClick: () -> Unit
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = serviceIcon(service.iconKey),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTagChip(text = bi(service.categoryEn, service.categoryAr))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bi(service.nameEn, service.nameAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = bi(service.descriptionEn, service.descriptionAr),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = CampusTheme.extendedColors.infoContainer,
                contentColor = CampusTheme.extendedColors.onInfoContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = bi(service.estimatedDaysEn, service.estimatedDaysAr),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = CampusTheme.extendedColors.neutralContainer,
                contentColor = CampusTheme.extendedColors.onNeutralContainer
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = bi(service.feeEn, service.feeAr),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}

internal fun serviceIcon(iconKey: String): ImageVector = when (iconKey) {
    "certificate" -> Icons.Filled.WorkspacePremium
    "transcript" -> Icons.Filled.Description
    "petition" -> Icons.AutoMirrored.Filled.FactCheck
    "badge" -> Icons.Filled.Badge
    "appeal" -> Icons.Filled.Gavel
    else -> Icons.Filled.Description
}

@Composable
internal fun ServiceInlineBanner(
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
