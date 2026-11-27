package com.example.sgumobile.ui.screens.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

private data class GlobalSearchResultItem(
    val id: String,
    val categoryIndex: Int,
    val categoryLabelEn: String,
    val categoryLabelAr: String,
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val meta: String,
    val icon: ImageVector,
    val route: CampusRoute
)

@Composable
fun GlobalSearchScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }

    val categories = listOf(
        bi("All", "الكل"),
        bi("Courses", "المقررات"),
        bi("Announcements", "الإعلانات"),
        bi("Events", "الفعاليات"),
        bi("Books", "المكتبة"),
        bi("Services", "الخدمات"),
        bi("Rooms", "القاعات")
    )

    val allSearchableItems = remember(uiState.data) {
        buildList {
            uiState.data.courses.forEach { c ->
                add(
                    GlobalSearchResultItem(
                        id = "course-${c.id}",
                        categoryIndex = 1,
                        categoryLabelEn = "Course",
                        categoryLabelAr = "مقرر",
                        titleEn = "${c.code} · ${c.nameEn}",
                        titleAr = "${c.code} · ${c.nameAr}",
                        subtitleEn = "${c.instructorEn} · ${c.departmentEn}",
                        subtitleAr = "${c.instructorAr} · ${c.departmentAr}",
                        meta = "${c.credits} cr · ${c.room}",
                        icon = Icons.Default.School,
                        route = CampusRoute.CourseDetail(c.id)
                    )
                )
            }
            uiState.data.announcements.forEach { a ->
                add(
                    GlobalSearchResultItem(
                        id = "ann-${a.id}",
                        categoryIndex = 2,
                        categoryLabelEn = "Announcement",
                        categoryLabelAr = "إعلان",
                        titleEn = a.titleEn,
                        titleAr = a.titleAr,
                        subtitleEn = "${a.authorEn} · ${a.scope.labelEn}",
                        subtitleAr = "${a.authorAr} · ${a.scope.labelAr}",
                        meta = a.timestamp,
                        icon = Icons.Default.Campaign,
                        route = CampusRoute.AnnouncementDetail(a.id)
                    )
                )
            }
            uiState.data.campusEvents.forEach { e ->
                add(
                    GlobalSearchResultItem(
                        id = "evt-${e.id}",
                        categoryIndex = 3,
                        categoryLabelEn = "Event",
                        categoryLabelAr = "فعالية",
                        titleEn = e.titleEn,
                        titleAr = e.titleAr,
                        subtitleEn = "${e.date} · ${e.locationEn}",
                        subtitleAr = "${e.date} · ${e.locationAr}",
                        meta = e.categoryEn,
                        icon = Icons.Default.Event,
                        route = CampusRoute.EventDetail(e.id)
                    )
                )
            }
            uiState.data.libraryBooks.forEach { b ->
                add(
                    GlobalSearchResultItem(
                        id = "book-${b.id}",
                        categoryIndex = 4,
                        categoryLabelEn = "Library",
                        categoryLabelAr = "المكتبة",
                        titleEn = b.titleEn,
                        titleAr = b.titleAr,
                        subtitleEn = "${b.authorEn} · ${b.categoryEn}",
                        subtitleAr = "${b.authorAr} · ${b.categoryAr}",
                        meta = b.shelfLocation,
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        route = CampusRoute.BookDetail(b.id)
                    )
                )
            }
            uiState.data.universityServices.forEach { s ->
                add(
                    GlobalSearchResultItem(
                        id = "srv-${s.id}",
                        categoryIndex = 5,
                        categoryLabelEn = "Service",
                        categoryLabelAr = "خدمة",
                        titleEn = s.nameEn,
                        titleAr = s.nameAr,
                        subtitleEn = "${s.officeEn} · ${s.estimatedDaysEn}",
                        subtitleAr = "${s.officeAr} · ${s.estimatedDaysAr}",
                        meta = s.feeEn,
                        icon = Icons.Default.RoomService,
                        route = CampusRoute.ServiceDetail(s.id)
                    )
                )
            }
            uiState.data.roomsAndBuildings.forEach { r ->
                add(
                    GlobalSearchResultItem(
                        id = "room-${r.id}",
                        categoryIndex = 6,
                        categoryLabelEn = "Room",
                        categoryLabelAr = "قاعة",
                        titleEn = "${r.roomCode} · ${r.buildingEn}",
                        titleAr = "${r.roomCode} · ${r.buildingAr}",
                        subtitleEn = "${r.typeEn} · ${r.floorEn}",
                        subtitleAr = "${r.typeAr} · ${r.floorAr}",
                        meta = "${r.capacity} seats",
                        icon = Icons.Default.Apartment,
                        route = CampusRoute.RoomDetail(r.id)
                    )
                )
            }
        }
    }

    val trimmedQuery = query.trim()
    val filteredResults = remember(allSearchableItems, trimmedQuery, selectedCategory) {
        allSearchableItems.filter { item ->
            val categoryOk = selectedCategory == 0 || item.categoryIndex == selectedCategory
            if (!categoryOk) return@filter false
            if (trimmedQuery.isEmpty()) return@filter true
            val q = trimmedQuery.lowercase()
            item.titleEn.lowercase().contains(q) ||
                item.titleAr.contains(trimmedQuery) ||
                item.subtitleEn.lowercase().contains(q) ||
                item.subtitleAr.contains(trimmedQuery) ||
                item.categoryLabelEn.lowercase().contains(q) ||
                item.categoryLabelAr.contains(trimmedQuery) ||
                item.meta.lowercase().contains(q)
        }
    }

    val suggestedQueries = listOf(
        bi("CS401", "CS401"),
        bi("Transcript", "بيان درجات"),
        bi("Lab 3", "Lab 3"),
        bi("Career Fair", "معرض التوظيف"),
        bi("Clean Architecture", "المعمارية النظيفة"),
        bi("Registration", "التسجيل")
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Global search", "البحث الشامل"),
                subtitle = bi(
                    "Courses, notices, events, books, services & rooms",
                    "المقررات والإعلانات والفعاليات والكتب والخدمات والقاعات"
                ),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Search index empty", "لا توجد بيانات للبحث"),
            emptyDescription = bi("Campus records will appear here once synced.", "ستظهر بيانات الحرم الجامعي هنا بعد المزامنة."),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Frosted Search & Category Header
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CampusSpacing.screenHorizontal, vertical = CampusSpacing.md),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.card,
                    elevation = GlassElevation.subtle
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CampusSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                    ) {
                        CampusSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = bi(
                                "Search courses, rooms, books, services...",
                                "ابحث عن مقرر، قاعة، كتاب، أو خدمة..."
                            )
                        )
                        CampusFilterChipRow(
                            options = categories,
                            selectedIndex = selectedCategory,
                            onSelected = { selectedCategory = it }
                        )
                    }
                }

                if (trimmedQuery.isNotEmpty() && filteredResults.isEmpty()) {
                    EmptyStateView(
                        title = bi("No results for \"$trimmedQuery\"", "لا توجد نتائج لـ \"$trimmedQuery\""),
                        description = bi(
                            "Try another keyword, course code, or switch back to All categories.",
                            "جرب كلمة مفتاحية أخرى أو كود مقرر أو اختر تصنيف الكل."
                        ),
                        icon = Icons.Default.Search,
                        actionLabel = bi("Clear search", "مسح البحث"),
                        onAction = {
                            query = ""
                            selectedCategory = 0
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = CampusSpacing.screenHorizontal,
                            end = CampusSpacing.screenHorizontal,
                            bottom = CampusSpacing.xxxl
                        ),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        if (trimmedQuery.isEmpty() && selectedCategory == 0) {
                            item(key = "suggested_searches") {
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    intensity = GlassIntensity.UltraThin
                                ) {
                                    Text(
                                        text = bi("Suggested searches", "عمليات بحث مقترحة"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GlassTheme.colors.textSecondary
                                    )
                                    suggestedQueries.chunked(3).forEach { rowChips ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = CampusSpacing.xs),
                                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                        ) {
                                            rowChips.forEach { suggestion ->
                                                AssistChip(
                                                    onClick = { query = suggestion },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                    label = {
                                                        Text(
                                                            text = suggestion,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "results_count") {
                            Text(
                                text = bi(
                                    "${filteredResults.size} matching items",
                                    "${filteredResults.size} نتيجة مطابقة"
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = GlassTheme.colors.textSecondary
                            )
                        }

                        items(filteredResults, key = { it.id }) { result ->
                            CampusCard(
                                modifier = Modifier.fillMaxWidth(),
                                variant = CampusCardVariant.Outlined,
                                onClick = { appState.navigateTo(result.route) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                                ) {
                                    Surface(
                                        modifier = Modifier.size(42.dp),
                                        shape = GlassShapes.iconContainer,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Icon(
                                            imageVector = result.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CampusTagChip(
                                                text = if (isArabic) result.categoryLabelAr else result.categoryLabelEn
                                            )
                                            Text(
                                                text = result.meta,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (isArabic) result.titleAr else result.titleEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isArabic) result.subtitleAr else result.subtitleEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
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
