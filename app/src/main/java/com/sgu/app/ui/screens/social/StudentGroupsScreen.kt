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
import androidx.compose.material.icons.filled.Groups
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
import com.sgu.app.model.StudentGroup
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
fun StudentGroupsScreen(
    appState: CampusAppState,
    onBack: () -> Unit,
    onOpenGroup: (String) -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var pendingLeaveGroup by remember { mutableStateOf<StudentGroup?>(null) }

    val filterOptions = listOf(
        bi("All", "الكل"),
        bi("Joined", "مجموعاتي"),
        bi("Course groups", "مجموعات المقررات"),
        bi("Academic", "أكاديمي"),
        bi("Research", "بحث علمي")
    )

    val filteredGroups = remember(uiState.data.studentGroups, searchQuery, selectedFilterIndex) {
        val q = searchQuery.trim().lowercase()
        uiState.data.studentGroups.filter { group ->
            val matchesFilter = when (selectedFilterIndex) {
                1 -> group.isJoined
                2 -> !group.courseCode.isNullOrBlank() || group.categoryEn.contains("Course", true)
                3 -> group.categoryEn.contains("Academic", true)
                4 -> group.categoryEn.contains("Research", true)
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                group.nameEn.lowercase().contains(q) ||
                group.nameAr.lowercase().contains(q) ||
                group.descriptionEn.lowercase().contains(q) ||
                group.descriptionAr.lowercase().contains(q) ||
                (group.courseCode?.lowercase()?.contains(q) == true)
            matchesFilter && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Study groups", "مجموعات الدراسة"),
                subtitle = bi(
                    "Course communities & research circles",
                    "مجتمعات المقررات وحلقات البحث العلمي"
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
            val groupsError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            val groupsList = uiState.data.studentGroups
            when {
                uiState.isLoading && groupsList.isEmpty() -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && groupsList.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = CampusSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to browse or join study groups.",
                                "أنت غير متصل. أعد الاتصال لتصفح المجموعات أو الانضمام إليها."
                            ),
                            modifier = Modifier.padding(top = CampusSpacing.sm)
                        )
                        OfflineStateView(
                            title = bi("Groups unavailable offline", "المجموعات غير متاحة دون اتصال"),
                            description = bi(
                                "Reconnect to view live group discussions.",
                                "أعد الاتصال لعرض نقاشات المجموعات المباشرة."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() }
                        )
                    }
                }

                !groupsError.isNullOrBlank() && groupsList.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load study groups", "تعذر تحميل مجموعات الدراسة"),
                        description = groupsError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                groupsList.isEmpty() -> {
                    EmptyStateView(
                        title = bi("No study groups available", "لا توجد مجموعات دراسية"),
                        description = bi(
                            "Course study groups will appear here once opened.",
                            "ستظهر مجموعات الدراسة هنا فور إتاحتها."
                        ),
                        icon = Icons.Default.Groups,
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
                                    "Search by group name or course code...",
                                    "ابحث باسم المجموعة أو كود المقرر..."
                                )
                            )
                            CampusFilterChipRow(
                                options = filterOptions,
                                selectedIndex = selectedFilterIndex,
                                onSelected = { selectedFilterIndex = it }
                            )
                        }
                    }

                    if (filteredGroups.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(CampusSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                title = if (searchQuery.isNotBlank()) {
                                    bi("No groups match \"$searchQuery\"", "لا توجد مجموعات مطابقة لـ \"$searchQuery\"")
                                } else {
                                    bi("No groups in this category", "لا توجد مجموعات في هذا التصنيف")
                                },
                                description = bi(
                                    "Try another course code or reset filters.",
                                    "جرّب كود مقرر آخر أو أعد تعيين الفلاتر."
                                ),
                                icon = Icons.Default.Groups,
                                actionLabel = bi("Reset filters", "إعادة تعيين الفلاتر"),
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
                            items(items = filteredGroups, key = { it.id }) { group ->
                                StudyGroupSummaryCard(
                                    group = group,
                                    isArabic = isArabic,
                                    onOpen = { onOpenGroup(group.id) },
                                    onJoinOrLeave = {
                                        if (group.isJoined) {
                                            pendingLeaveGroup = group
                                        } else {
                                            communicationViewModel.toggleJoinGroup(group.id)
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

    pendingLeaveGroup?.let { group ->
        CampusConfirmationDialog(
            title = bi("Leave study group?", "مغادرة المجموعة الدراسية؟"),
            message = bi(
                "You can rejoin ${group.nameEn} anytime to follow course discussions.",
                "يمكنك إعادة الانضمام إلى ${group.nameAr} في أي وقت لمتابعة النقاشات."
            ),
            confirmLabel = bi("Leave group", "مغادرة المجموعة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleJoinGroup(group.id)
                pendingLeaveGroup = null
            },
            onDismiss = { pendingLeaveGroup = null }
        )
    }
}
