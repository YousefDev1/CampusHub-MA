package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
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
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import java.util.Locale

@Composable
internal fun StudentAffairsViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    val semantic = SguTheme.extendedColors

    val filteredRequests = remember(uiState.data.adminRequests, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.adminRequests.filter { req ->
            val stOk = when (statusFilter) {
                1 -> req.status == RequestStatus.PENDING || req.status == RequestStatus.IN_REVIEW
                2 -> req.status == RequestStatus.APPROVED || req.status == RequestStatus.COMPLETED || req.status == RequestStatus.REJECTED
                else -> true
            }
            val qOk = q.isEmpty() ||
                req.titleEn.lowercase().contains(q) ||
                req.titleAr.contains(trimmed) ||
                req.requesterNameEn.lowercase().contains(q) ||
                req.requesterNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Student Affairs Queue", "طلبات الطلاب"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "status_filter") {
            SguFilterChipRow(
                options = listOf(bi("All", "الكل"), bi("Active", "قيد المتابعة"), bi("Closed", "مكتملة")),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search requests...", "ابحث في الطلبات..."),
            )
        }

        if (filteredRequests.isEmpty()) {
            item(key = "empty_req") {
                when {
                    uiState.data.adminRequests.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No requests found", "لا توجد طلبات"),
                        description = bi("Pull down to refresh requests.", "اسحب للأسفل لتحديث الطلبات."),
                    )
                }
            }
        } else {
            items(filteredRequests, key = { it.id }) { req ->
                SguEntityCard(
                    title = if (uiState.isArabic) req.titleAr else req.titleEn,
                    subtitle = if (uiState.isArabic) req.requesterNameAr else req.requesterNameEn,
                    trailing = { SguTagChip(text = bi(req.status.labelEn, req.status.labelAr)) },
                )
            }
        }
    }
}

@Composable
internal fun AcademicAffairsViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val filtered = remember(uiState.data.studentGradeRows, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.studentGradeRows.filter { row ->
            val stOk = when (statusFilter) {
                0 -> row.status == GradeStatus.APPROVED
                1 -> row.status == GradeStatus.PUBLISHED
                else -> row.status == GradeStatus.APPROVED || row.status == GradeStatus.PUBLISHED
            }
            val qOk = q.isEmpty() ||
                row.courseCode.lowercase().contains(q) ||
                row.studentNameEn.lowercase().contains(q) ||
                row.studentNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bi("Academic Records", "السجلات الأكاديمية"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Approved (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})", "معتمدة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})"),
                    bi("Published (${uiState.data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }})", "منشورة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.PUBLISHED }})"),
                    bi("All", "الكل"),
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search course or student...", "ابحث بالمقرر أو الطالب..."),
            )
        }
        if (filtered.isEmpty()) {
            item(key = "empty_pub") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No grade records", "لا توجد سجلات درجات"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                )
            }
        }
    }
}

@Composable
internal fun DeptHeadViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    var statusFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    val queue = remember(uiState.data.studentGradeRows, statusFilter, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.studentGradeRows.filter { row ->
            val stOk = when (statusFilter) {
                0 -> row.status == GradeStatus.SUBMITTED
                1 -> row.status == GradeStatus.APPROVED
                else -> row.status == GradeStatus.SUBMITTED || row.status == GradeStatus.APPROVED
            }
            val qOk = q.isEmpty() ||
                row.courseCode.lowercase().contains(q) ||
                row.studentNameEn.lowercase().contains(q) ||
                row.studentNameAr.contains(trimmed)
            stOk && qOk
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Department Grades", "درجات القسم"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        item(key = "filters") {
            SguFilterChipRow(
                options = listOf(
                    bi("Submitted (${uiState.data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }})", "مرسلة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.SUBMITTED }})"),
                    bi("Approved (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})", "معتمدة (${uiState.data.studentGradeRows.count { it.status == GradeStatus.APPROVED }})"),
                    bi("All", "الكل"),
                ),
                selectedIndex = statusFilter,
                onSelected = { statusFilter = it },
            )
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = bi("Search course or student...", "ابحث بالمقرر أو الطالب..."),
            )
        }
        if (queue.isEmpty()) {
            item(key = "empty_app") {
                when {
                    uiState.data.studentGradeRows.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                    uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    else -> EmptyStateView(
                        title = bi("No grade records", "لا توجد سجلات درجات"),
                        description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                    )
                }
            }
        } else {
            items(queue, key = { it.id }) { row ->
                SguEntityCard(
                    title = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                    subtitle = "${row.totalScore.toInt()} (${row.letterGrade})",
                    trailing = { GradeStatusBadge(status = row.status) },
                )
            }
        }
    }
}

@Composable
internal fun SupportViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    GeneralStaffViewOnlyContent(appState = appState, uiState = uiState, modifier = modifier)
}

@Composable
internal fun FinanceStaffViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    GeneralStaffViewOnlyContent(appState = appState, uiState = uiState, modifier = modifier)
}

@Composable
internal fun GeneralStaffViewOnlyContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = SguSpacing.md, end = SguSpacing.md, top = SguSpacing.md, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        item(key = "title") {
            Text(
                text = bi("Campus Notices", "إعلانات الجامعة"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uiState.isOffline) item(key = "offline_banner") { OfflineBanner() }
        if (uiState.data.announcements.isEmpty()) {
            item(key = "empty_gen") {
                EmptyStateView(
                    title = bi("No announcements", "لا توجد إعلانات"),
                    description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                )
            }
        } else {
            items(uiState.data.announcements, key = { it.id }) { ann ->
                SguEntityCard(
                    title = if (uiState.isArabic) ann.titleAr else ann.titleEn,
                    subtitle = ann.timestamp,
                    onClick = { appState.navigateTo(SguRoute.AnnouncementDetail(ann.id)) },
                )
            }
        }
    }
}
