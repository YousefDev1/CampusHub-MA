package com.sgu.app.features.academic

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.cards.CourseGridCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.PaginationFooter
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState

/**
 * Clean, searchable, department-filterable My Courses screen with 2-column cards & pagination.
 */
@Composable
fun MyCoursesScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
    val isArabic = uiState.isArabic
    var query by rememberSaveable { mutableStateOf("") }
    var selectedDept by rememberSaveable { mutableStateOf("ALL") }
    var visibleCount by remember(query, selectedDept) { mutableIntStateOf(6) }

    val courses = uiState.data.courses
    val enrolledCourses = remember(courses) { courses.filter { it.isEnrolled } }
    val departments = remember(enrolledCourses) {
        enrolledCourses
            .mapNotNull { c ->
                val en = c.departmentEn.trim()
                val ar = c.departmentAr.trim().ifBlank { en }
                if (en.isBlank()) null else en to ar
            }
            .distinctBy { it.first }
    }

    val filteredCourses = remember(enrolledCourses, query, selectedDept) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        enrolledCourses.filter { course ->
            val matchesDept = selectedDept == "ALL" ||
                course.departmentEn.equals(selectedDept, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                course.code.lowercase().contains(q) ||
                course.nameEn.lowercase().contains(q) ||
                course.nameAr.contains(trimmed) ||
                course.departmentEn.lowercase().contains(q) ||
                course.departmentAr.contains(trimmed)
            matchesDept && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("My courses", "مقرراتي", isArabic = isArabic),
                subtitle = bi(
                    "${enrolledCourses.size} enrolled",
                    "${enrolledCourses.size} مقرر مسجّل",
                    isArabic = isArabic,
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Back", "رجوع"),
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = SguSpacing.screenHorizontal,
                end = SguSpacing.screenHorizontal,
                top = SguSpacing.sm,
                bottom = LocalBottomBarHeight.current + SguSpacing.xl,
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
        ) {
            if (uiState.isOffline) {
                item(key = "offline_banner") { OfflineBanner() }
            }
            item(key = "search") {
                SguSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = bi("Search courses...", "ابحث في مقرراتك..."),
                )
            }
            if (departments.size > 1) {
                item(key = "dept_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = selectedDept == "ALL",
                            onClick = { selectedDept = "ALL" },
                            label = {
                                Text(
                                    text = bi("All", "الكل"),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            },
                        )
                        departments.forEach { (en, ar) ->
                            FilterChip(
                                selected = selectedDept == en,
                                onClick = { selectedDept = en },
                                label = {
                                    Text(
                                        text = if (isArabic) ar else en,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            when {
                courses.isEmpty() && uiState.isInitialOrRouteLoading -> {
                    item(key = "loading") { SkeletonCardList(count = 4) }
                }
                courses.isEmpty() && uiState.isOffline -> {
                    item(key = "offline_empty") {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    }
                }
                filteredCourses.isEmpty() -> {
                    item(key = "empty") {
                        EmptyStateView(
                            title = bi("No courses found", "لا توجد مقررات"),
                            description = if (query.isBlank() && selectedDept == "ALL") {
                                bi("You are not enrolled in any course yet.", "لم تسجّل في أي مقرر حتى الآن.")
                            } else {
                                bi("Try a different search or filter.", "جرّب كلمة بحث أو تصفية أخرى.")
                            },
                            actionLabel = if (query.isNotBlank() || selectedDept != "ALL") {
                                bi("Reset", "إعادة تعيين")
                            } else null,
                            onAction = if (query.isNotBlank() || selectedDept != "ALL") {
                                { query = ""; selectedDept = "ALL" }
                            } else null,
                        )
                    }
                }
                else -> {
                    val pagedCourses = filteredCourses.take(visibleCount)
                    val rows = pagedCourses.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                        ) {
                            pair.forEach { course ->
                                CourseGridCard(
                                    code = course.code,
                                    title = if (isArabic) course.nameAr else course.nameEn,
                                    subtitle = (if (isArabic) course.departmentAr else course.departmentEn)
                                        .ifBlank { bi("${course.credits} credits", "${course.credits} ساعات", isArabic = isArabic) },
                                    badge = bi("${course.credits} cr", "${course.credits} س", isArabic = isArabic),
                                    onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "my_courses_pagination") {
                        PaginationFooter(
                            shownCount = pagedCourses.size,
                            totalCount = filteredCourses.size,
                            hasMore = pagedCourses.size < filteredCourses.size,
                            onLoadMore = { visibleCount += 6 },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
