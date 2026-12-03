package com.sgu.app.ui.screens.social

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.CommunityViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.sgu.app.model.UniversityClub
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorStateView
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.feedback.SkeletonCardList
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.bi

@Composable
fun UniversityClubsScreen(
    appState: CampusAppState,
    onBack: () -> Unit,
    onOpenClub: (String) -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var pendingLeaveClub by remember { mutableStateOf<UniversityClub?>(null) }

    val dynamicCategories = remember(uiState.data.universityClubs) {
        uiState.data.universityClubs
            .map { it.categoryEn to it.categoryAr }
            .distinctBy { it.first }
    }

    val filterOptions = listOf(
        bi("All", "الكل"),
        bi("My clubs", "أنديتي")
    ) + dynamicCategories.map { (en, ar) -> bi(en, ar) }

    val filteredClubs = remember(uiState.data.universityClubs, searchQuery, selectedFilterIndex, dynamicCategories) {
        val q = searchQuery.trim().lowercase()
        uiState.data.universityClubs.filter { club ->
            val matchesFilter = when (selectedFilterIndex) {
                0 -> true
                1 -> club.isMember
                else -> {
                    val targetCat = dynamicCategories.getOrNull(selectedFilterIndex - 2)?.first
                    targetCat == null || club.categoryEn.equals(targetCat, ignoreCase = true)
                }
            }
            val matchesQuery = q.isEmpty() ||
                club.nameEn.lowercase().contains(q) ||
                club.nameAr.lowercase().contains(q) ||
                club.descriptionEn.lowercase().contains(q) ||
                club.descriptionAr.lowercase().contains(q) ||
                club.presidentEn.lowercase().contains(q) ||
                club.presidentAr.lowercase().contains(q) ||
                club.categoryEn.lowercase().contains(q) ||
                club.categoryAr.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("University clubs", "الأندية الطلابية"),
                subtitle = bi(
                    "Robotics, coding, debate & student societies",
                    "الروبوتات والبرمجة والمناظرة والجمعيات الطلابية"
                ),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val clubsError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            val clubsList = uiState.data.universityClubs
            when {
                uiState.isLoading && clubsList.isEmpty() -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && clubsList.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = CampusSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to update club memberships.",
                                "أنت غير متصل. أعد الاتصال لتحديث عضوية الأندية."
                            ),
                            modifier = Modifier.padding(top = CampusSpacing.sm)
                        )
                        OfflineStateView(
                            title = bi("Clubs unavailable offline", "الأندية غير متاحة دون اتصال"),
                            description = bi(
                                "Reconnect to explore campus societies and schedules.",
                                "أعد الاتصال لاستعراض الأندية ومواعيد اجتماعاتها."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() }
                        )
                    }
                }

                !clubsError.isNullOrBlank() && clubsList.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load clubs", "تعذر تحميل الأندية الطلابية"),
                        description = clubsError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                clubsList.isEmpty() -> {
                    EmptyStateView(
                        title = bi("No student clubs listed", "لا توجد أندية طلابية حالياً"),
                        description = bi(
                            "Campus clubs will appear here once synced from the server.",
                            "ستظهر الأندية الطلابية هنا بعد مزامنتها مع الخادم."
                        ),
                        icon = Icons.Default.School,
                        actionLabel = bi("Refresh", "تحديث"),
                        onAction = { appState.refreshCurrentScreen() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                else -> {
                    GlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            ),
                        intensity = GlassIntensity.UltraThin,
                        shape = GlassShapes.card,
                        elevation = GlassElevation.subtle
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            CampusSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = bi(
                                    "Search clubs, categories, or presidents...",
                                    "ابحث عن نادٍ أو تصنيف أو رئيس..."
                                )
                            )
                            CampusFilterChipRow(
                                options = filterOptions,
                                selectedIndex = selectedFilterIndex,
                                onSelected = { selectedFilterIndex = it }
                            )
                        }
                    }

                    if (filteredClubs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(CampusSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                title = if (searchQuery.isNotBlank()) {
                                    bi("No clubs match \"$searchQuery\"", "لا توجد أندية مطابقة لـ \"$searchQuery\"")
                                } else {
                                    bi("No clubs in this filter", "لا توجد أندية في هذا التصنيف")
                                },
                                description = bi(
                                    "Try another keyword or explore all campus clubs.",
                                    "جرّب كلمة مفتاحية أخرى أو استعرض جميع الأندية."
                                ),
                                icon = Icons.Default.School,
                                actionLabel = bi("Show all clubs", "عرض جميع الأندية"),
                                onAction = {
                                    searchQuery = ""
                                    selectedFilterIndex = 0
                                }
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.xs
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                        ) {
                            items(items = filteredClubs, key = { it.id }) { club ->
                                UniversityClubSummaryCard(
                                    club = club,
                                    isArabic = isArabic,
                                    onOpen = { onOpenClub(club.id) },
                                    onJoinOrLeave = {
                                        if (club.isMember) {
                                            pendingLeaveClub = club
                                        } else {
                                            communicationViewModel.toggleJoinClub(club.id)
                                        }
                                    }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(CampusSpacing.lg)) }
                        }
                    }
                }
            }
        }
    }

    pendingLeaveClub?.let { club ->
        CampusConfirmationDialog(
            title = bi("Leave club?", "مغادرة النادي؟"),
            message = bi(
                "You will no longer receive meeting updates from ${club.nameEn}.",
                "لن تتلقى تحديثات الاجتماعات من ${club.nameAr} بعد المغادرة."
            ),
            confirmLabel = bi("Leave club", "مغادرة النادي"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleJoinClub(club.id)
                pendingLeaveClub = null
            },
            onDismiss = { pendingLeaveClub = null }
        )
    }
}
