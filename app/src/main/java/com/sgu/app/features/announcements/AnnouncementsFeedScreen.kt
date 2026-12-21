package com.sgu.app.features.announcements

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.*
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

/**
 * Clean, minimal Announcements feed with search, course filter, scope chips, and 10-item pagination.
 */
@Composable
fun AnnouncementsFeedScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    announcementsViewModel: AnnouncementsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val announcementsUiState by announcementsViewModel.uiState.collectAsState()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedScopeIndex by rememberSaveable { mutableIntStateOf(0) }
    var visibleCount by remember(searchQuery, selectedScopeIndex, announcementsUiState.selectedCourseId) {
        mutableIntStateOf(10)
    }

    val user = uiState.currentUser
    val departmentFacultyById = remember(uiState.data.departments) {
        uiState.data.departments.associate { it.id to it.facultyId }
    }
    val departmentFacultyByName = remember(uiState.data.departments) {
        uiState.data.departments.associate { it.nameEn.lowercase() to it.facultyId }
    }
    val userFacultyId = remember(user, uiState.data.faculties, departmentFacultyById, departmentFacultyByName) {
        user.facultyId.takeIf { it.isNotBlank() }
            ?: user.departmentId.takeIf { it.isNotBlank() }?.let { departmentFacultyById[it] }
            ?: uiState.data.faculties.firstOrNull {
                it.nameEn.equals(user.facultyEn, ignoreCase = true) ||
                    it.code.equals(user.facultyEn, ignoreCase = true)
            }?.id
            ?: departmentFacultyByName[user.departmentEn.lowercase()]
    }
    val scopedCourseOptions = remember(uiState.data.courses, user.role, userFacultyId, departmentFacultyById) {
        if (user.role == UserRole.ADMIN || userFacultyId.isNullOrBlank()) {
            uiState.data.courses
        } else {
            uiState.data.courses.filter { c ->
                val cFacId = c.facultyId.ifBlank { departmentFacultyById[c.departmentId].orEmpty() }
                cFacId.isBlank() || cFacId == userFacultyId
            }
        }
    }

    val selectedCourseId = announcementsUiState.selectedCourseId
    val selectedCourse = remember(scopedCourseOptions, selectedCourseId) {
        scopedCourseOptions.firstOrNull { it.id == selectedCourseId }
    }

    val scopes: List<AnnouncementScope?> = listOf(
        null,
        AnnouncementScope.UNIVERSITY,
        AnnouncementScope.FACULTY,
        AnnouncementScope.DEPARTMENT,
        AnnouncementScope.COURSE
    )
    val selectedScope = scopes.getOrNull(selectedScopeIndex)

    val filteredAnnouncements = remember(
        uiState.data.announcements,
        searchQuery,
        selectedScope,
        selectedCourse
    ) {
        val q = searchQuery.trim().lowercase()
        uiState.data.announcements
            .filter { item ->
                val matchesScope = selectedScope == null || item.scope == selectedScope
                val matchesCourse = selectedCourse == null || item.courseCode == selectedCourse.code
                val matchesQuery = q.isEmpty() ||
                    item.titleEn.lowercase().contains(q) ||
                    item.titleAr.lowercase().contains(q) ||
                    item.bodyEn.lowercase().contains(q) ||
                    item.bodyAr.lowercase().contains(q) ||
                    (item.courseCode?.lowercase()?.contains(q) == true)
                matchesScope && matchesCourse && matchesQuery
            }
            .sortedWith(compareByDescending<Announcement> { it.isPinned }.thenBy { it.isRead })
    }

    val unreadCount = uiState.data.announcements.count { !it.isRead }
    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Announcements", "الإعلانات"),
                subtitle = if (unreadCount > 0) {
                    bi("$unreadCount unread", "$unreadCount غير مقروء")
                } else {
                    bi("All caught up", "تمت قراءة الكل")
                },
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (uiState.currentUser.role.canPostOfficialAnnouncements) {
                        IconButton(
                            onClick = { appState.navigateTo(SguRoute.AnnouncementEditor()) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = bi("Create announcement", "إضافة إعلان")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!bannerText.isNullOrBlank()) {
                AnnouncementFeedbackBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق التنبيه"),
                    onDismiss = { appState.clearBannerMessage() },
                    isError = uiState.isBannerError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.xs
                    )
                )
            }

            val annError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            val announcements = uiState.data.announcements

            when {
                uiState.isInitialOrRouteLoading && announcements.isEmpty() -> Unit

                uiState.isOffline && announcements.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to view announcements.",
                                "أنت غير متصل بالإنترنت. أعد الاتصال لعرض الإعلانات."
                            ),
                            modifier = Modifier.padding(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("No network connection", "لا يوجد اتصال بالشبكة"),
                            description = bi("Reconnect to load announcements.", "أعد الاتصال لتحميل الإعلانات."),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                !annError.isNullOrBlank() && announcements.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load announcements", "تعذر تحميل الإعلانات"),
                        description = annError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                announcements.isEmpty() -> {
                    EmptyStateView(
                        title = bi("No announcements yet", "لا توجد إعلانات حالياً"),
                        description = bi(
                            "University, faculty, and course notices will appear here.",
                            "ستظهر هنا إعلانات الجامعة والكلية والمقررات."
                        ),
                        actionLabel = bi("Refresh", "تحديث"),
                        onAction = { appState.refreshCurrentScreen() },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = SguSpacing.screenHorizontal,
                            end = SguSpacing.screenHorizontal,
                            top = SguSpacing.sm,
                            bottom = LocalBottomBarHeight.current + SguSpacing.xl
                        ),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                    ) {
                        item(key = "search_and_filters") {
                            Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                SguSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = bi("Search announcements...", "ابحث في الإعلانات...")
                                )

                                if (scopedCourseOptions.isNotEmpty()) {
                                    SguDropdownField(
                                        label = bi("Filter by course", "تصفية حسب المقرر"),
                                        options = listOf("") + scopedCourseOptions.map { it.id },
                                        selectedOption = selectedCourseId ?: "",
                                        onOptionSelected = { id ->
                                            announcementsViewModel.selectCourseFilter(id.ifBlank { null })
                                        },
                                        optionLabel = { id ->
                                            if (id.isBlank()) {
                                                bi("All courses", "جميع المقررات", isArabic)
                                            } else {
                                                scopedCourseOptions.firstOrNull { it.id == id }
                                                    ?.let { "${it.code} · ${bi(it.nameEn, it.nameAr, isArabic)}" }
                                                    ?: id
                                            }
                                        },
                                        placeholder = bi("All courses", "جميع المقررات"),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    scopes.forEachIndexed { index, scope ->
                                        val label = scope?.let { bi(it.labelEn, it.labelAr) } ?: bi("All", "الكل")
                                        FilterChip(
                                            selected = selectedScopeIndex == index,
                                            onClick = { selectedScopeIndex = index },
                                            label = {
                                                Text(text = label, style = MaterialTheme.typography.labelMedium)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (filteredAnnouncements.isEmpty()) {
                            item(key = "no_results") {
                                EmptyStateView(
                                    title = bi("No matching announcements", "لا توجد إعلانات مطابقة"),
                                    description = bi("Try another keyword or clear filters.", "جرّب كلمة أخرى أو امسح التصفية."),
                                    actionLabel = bi("Reset", "إعادة تعيين"),
                                    onAction = {
                                        searchQuery = ""
                                        selectedScopeIndex = 0
                                        announcementsViewModel.selectCourseFilter(null)
                                    }
                                )
                            }
                        } else {
                            val pagedAnnouncements = filteredAnnouncements.take(visibleCount)
                            items(pagedAnnouncements, key = { it.id }) { item ->
                                SimpleAnnouncementCard(
                                    announcement = item,
                                    onOpen = { appState.navigateTo(SguRoute.AnnouncementDetail(item.id)) }
                                )
                            }
                            val hasLocalMore = pagedAnnouncements.size < filteredAnnouncements.size
                            val hasRemoteMore = announcementsUiState.announcementsHasMore && searchQuery.isBlank()
                            item(key = "announcements_pagination") {
                                PaginationFooter(
                                    shownCount = pagedAnnouncements.size,
                                    totalCount = filteredAnnouncements.size,
                                    hasMore = hasLocalMore || hasRemoteMore,
                                    isLoadingMore = announcementsUiState.isLoadingMoreAnnouncements,
                                    onLoadMore = {
                                        visibleCount += 10
                                        if (!hasLocalMore && hasRemoteMore) {
                                            announcementsViewModel.loadMoreAnnouncements()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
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
private fun SimpleAnnouncementCard(
    announcement: Announcement,
    onOpen: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val author = bi(announcement.authorEn, announcement.authorAr).trim()
    val meta = listOf(author, announcement.timestamp.trim()).filter { it.isNotBlank() }.joinToString(" · ")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (!announcement.isRead) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScopePill(scope = announcement.scope, courseCode = announcement.courseCode)
                    if (announcement.isPinned) {
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = bi("Pinned", "مثبت"),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                if (!announcement.isRead) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            Text(
                text = bi(announcement.titleEn, announcement.titleAr),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = bi(announcement.bodyEn, announcement.bodyAr),
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun ScopePill(
    scope: AnnouncementScope,
    courseCode: String?,
) {
    val label = if (scope == AnnouncementScope.COURSE && !courseCode.isNullOrBlank()) {
        courseCode
    } else {
        bi(scope.labelEn, scope.labelAr)
    }
    SguTagChip(
        text = label,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    )
}

@Composable
private fun AnnouncementFeedbackBanner(
    message: String,
    dismissDescription: String,
    onDismiss: () -> Unit,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val extended = SguTheme.extendedColors
    val bg = if (isError) MaterialTheme.colorScheme.errorContainer else extended.successContainer
    val fg = if (isError) MaterialTheme.colorScheme.onErrorContainer else extended.onSuccessContainer
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = dismissDescription,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
