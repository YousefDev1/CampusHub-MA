package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.UserRole
import com.sgu.app.features.announcements.AnnouncementsUiState
import com.sgu.app.features.announcements.AnnouncementsViewModel
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState

@Composable
internal fun AdminSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    adminUiState: AdminUiState,
    commUiState: AnnouncementsUiState,
    adminViewModel: AdminViewModel,
    communicationViewModel: AnnouncementsViewModel,
    modifier: Modifier = Modifier,
) {
    // 0=Users, 1=Faculties, 2=Departments, 3=Courses, 4=Notices
    var selectedTab by remember { mutableIntStateOf(0) }
    var userRoleFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(uiState.usersHasMore) {
        adminViewModel.syncUsersPagination(uiState.usersHasMore)
    }
    LaunchedEffect(uiState.announcementsHasMore) {
        communicationViewModel.syncAnnouncementsPagination(uiState.announcementsHasMore)
    }

    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    val semantic = SguTheme.extendedColors

    val filteredUsers = remember(uiState.data.users, query, userRoleFilter) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.users.filter { u ->
            val roleMatches = when (userRoleFilter) {
                1 -> u.role == UserRole.STUDENT
                2 -> u.role == UserRole.TEACHING_ASSISTANT
                3 -> u.role.isStaff
                4 -> u.role == UserRole.ADMIN
                else -> true
            }
            val textMatches = q.isEmpty() ||
                u.nameEn.lowercase().contains(q) ||
                u.nameAr.contains(trimmed) ||
                u.email.lowercase().contains(q) ||
                u.universityId.lowercase().contains(q)
            roleMatches && textMatches
        }
    }
    val filteredFaculties = remember(uiState.data.faculties, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.faculties
        else uiState.data.faculties.filter {
            it.nameEn.lowercase().contains(q) || it.nameAr.contains(trimmed) || it.code.lowercase().contains(q)
        }
    }
    val filteredDepartments = remember(uiState.data.departments, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.departments
        else uiState.data.departments.filter {
            it.nameEn.lowercase().contains(q) ||
                it.nameAr.contains(trimmed) ||
                it.code.lowercase().contains(q) ||
                it.facultyNameEn.lowercase().contains(q)
        }
    }
    val filteredCourses = remember(uiState.data.courses, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.courses
        else uiState.data.courses.filter {
            it.code.lowercase().contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.nameAr.contains(trimmed)
        }
    }
    val filteredAnnouncements = remember(uiState.data.announcements, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.announcements
        else uiState.data.announcements.filter {
            it.titleEn.lowercase().contains(q) || it.titleAr.contains(trimmed)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.md,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Admin Overview", "نظرة عامة للنظام"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") { OfflineBanner() }
        }
        item(key = "tabs") {
            val usersTotal = uiState.data.analyticsSummary?.totalUsers?.takeIf { it > 0 } ?: uiState.data.users.size
            val noticesTotal = uiState.data.analyticsSummary?.announcementsPublished?.takeIf { it > 0 }
                ?: uiState.data.announcements.size
            SguFilterChipRow(
                options = listOf(
                    bi("Users ($usersTotal)", "المستخدمون ($usersTotal)"),
                    bi("Faculties (${uiState.data.faculties.size})", "الكليات (${uiState.data.faculties.size})"),
                    bi("Depts (${uiState.data.departments.size})", "الأقسام (${uiState.data.departments.size})"),
                    bi("Courses (${uiState.data.courses.size})", "المقررات (${uiState.data.courses.size})"),
                    bi("Notices ($noticesTotal)", "الإعلانات ($noticesTotal)"),
                ),
                selectedIndex = selectedTab,
                onSelected = { selectedTab = it; query = "" },
            )
        }
        if (selectedTab == 0) {
            item(key = "role_filters") {
                SguFilterChipRow(
                    options = listOf(
                        bi("All", "الكل"),
                        bi("Students", "الطلاب"),
                        bi("Instructors", "هيئة التدريس"),
                        bi("Staff", "الموظفون"),
                        bi("Admins", "المديرون"),
                    ),
                    selectedIndex = userRoleFilter,
                    onSelected = { userRoleFilter = it },
                )
            }
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search...", "بحث..."),
            )
        }

        when (selectedTab) {
            0 -> {
                if (filteredUsers.isEmpty()) {
                    item(key = "empty_users") {
                        when {
                            uiState.data.users.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No users found", "لا يوجد مستخدمون"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                            )
                        }
                    }
                } else {
                    items(filteredUsers, key = { it.id }) { user ->
                        SguEntityCard(
                            title = user.displayName(uiState.isArabic),
                            subtitle = "${user.email} • ${bi(user.role.displayNameEn, user.role.displayNameAr)}",
                            trailing = {
                                SguTagChip(
                                    text = if (user.isActive) bi("Active", "نشط") else bi("Suspended", "موقوف"),
                                    containerColor = if (user.isActive) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                                    contentColor = if (user.isActive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
                                )
                            },
                        )
                    }
                    if (adminUiState.usersHasMore && query.isBlank()) {
                        item(key = "users_load_more") {
                            SguOutlinedButton(
                                text = if (adminUiState.isLoadingMoreUsers) {
                                    bi("Loading more users...", "جارٍ تحميل المزيد...")
                                } else {
                                    bi("Load more users", "تحميل المزيد من المستخدمين")
                                },
                                enabled = !adminUiState.isLoadingMoreUsers,
                                onClick = { adminViewModel.loadMoreUsers() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
            1 -> {
                if (filteredFaculties.isEmpty()) {
                    item(key = "empty_fac") {
                        when {
                            uiState.data.faculties.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No faculties found", "لا توجد كليات"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                            )
                        }
                    }
                } else {
                    items(filteredFaculties, key = { it.id }) { fac ->
                        SguEntityCard(
                            title = "${fac.code} — ${if (uiState.isArabic) fac.nameAr else fac.nameEn}",
                            subtitle = bi(
                                "${fac.departmentsCount} depts • ${fac.activeCoursesCount} courses",
                                "${fac.departmentsCount} أقسام • ${fac.activeCoursesCount} مقررات",
                            ),
                        )
                    }
                }
            }
            2 -> {
                if (filteredDepartments.isEmpty()) {
                    item(key = "empty_dept") {
                        when {
                            uiState.data.departments.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No departments found", "لا توجد أقسام"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                            )
                        }
                    }
                } else {
                    items(filteredDepartments, key = { it.id }) { dept ->
                        SguEntityCard(
                            title = "${dept.code} — ${if (uiState.isArabic) dept.nameAr else dept.nameEn}",
                            subtitle = if (uiState.isArabic) dept.facultyNameAr else dept.facultyNameEn,
                        )
                    }
                }
            }
            3 -> {
                if (filteredCourses.isEmpty()) {
                    item(key = "empty_crs") {
                        when {
                            uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No courses found", "لا توجد مقررات"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                            )
                        }
                    }
                } else {
                    items(filteredCourses, key = { it.id }) { course ->
                        SguEntityCard(
                            title = "${course.code} — ${if (uiState.isArabic) course.nameAr else course.nameEn}",
                            subtitle = "${if (uiState.isArabic) course.departmentAr else course.departmentEn} • ${course.credits} ${bi("cr", "ساعات")}",
                            onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                        )
                    }
                }
            }
            else -> {
                if (filteredAnnouncements.isEmpty()) {
                    item(key = "empty_ann") {
                        when {
                            uiState.data.announcements.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No announcements", "لا توجد إعلانات"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                            )
                        }
                    }
                } else {
                    items(filteredAnnouncements, key = { it.id }) { ann ->
                        SguEntityCard(
                            title = if (uiState.isArabic) ann.titleAr else ann.titleEn,
                            subtitle = ann.timestamp,
                            onClick = { appState.navigateTo(SguRoute.AnnouncementDetail(ann.id)) },
                        )
                    }
                    if (commUiState.announcementsHasMore && query.isBlank()) {
                        item(key = "notices_load_more") {
                            SguOutlinedButton(
                                text = if (commUiState.isLoadingMoreAnnouncements) {
                                    bi("Loading more notices...", "جارٍ تحميل المزيد...")
                                } else {
                                    bi("Load more notices", "تحميل المزيد من الإعلانات")
                                },
                                enabled = !commUiState.isLoadingMoreAnnouncements,
                                onClick = { communicationViewModel.loadMoreAnnouncements() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}
