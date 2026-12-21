package com.sgu.app.features.academic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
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
 * Searchable, filterable catalogue of the campus courses. Enrolled courses are
 * highlighted so students can quickly find and open a course page.
 */
@Composable
fun MyCoursesScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
    val isArabic = uiState.isArabic
    var query by rememberSaveable { mutableStateOf("") }

    val courses = uiState.data.courses
    val enrolledCourses = courses.filter { it.isEnrolled }
    val filteredCourses = remember(courses, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        enrolledCourses.filter { course ->
            q.isEmpty() ||
                course.code.lowercase().contains(q) ||
                course.nameEn.lowercase().contains(q) ||
                course.nameAr.contains(trimmed) ||
                course.departmentEn.lowercase().contains(q) ||
                course.departmentAr.contains(trimmed)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("My courses", "مقرراتي", isArabic = isArabic),
                subtitle = bi(
                    "${enrolledCourses.size} enrolled courses",
                    "${enrolledCourses.size} مقرر مسجّل",
                    isArabic = isArabic,
                ),
                onBack = { appState.navigateBack() },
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
                top = SguSpacing.md,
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
                    placeholder = bi("Search by code, title or department...", "ابحث بالكود أو الاسم أو القسم..."),
                )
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
                            description = if (query.isBlank()) {
                                bi(
                                    "You are not enrolled in any course yet.",
                                    "لم تسجّل في أي مقرر حتى الآن.",
                                )
                            } else {
                                bi(
                                    "Try a different search term.",
                                    "جرّب كلمة بحث أخرى.",
                                )
                            },
                        )
                    }
                }
                else -> {
                    items(filteredCourses, key = { it.id }) { course ->
                        SguEntityCard(
                            title = "${course.code} — ${if (isArabic) course.nameAr else course.nameEn}",
                            subtitle = buildString {
                                append(
                                    bi(
                                        "${course.credits} credits",
                                        "${course.credits} ساعات",
                                        isArabic = isArabic,
                                    )
                                )
                                if ((if (isArabic) course.departmentAr else course.departmentEn).isNotBlank()) {
                                    append(" • ")
                                    append(if (isArabic) course.departmentAr else course.departmentEn)
                                }
                            },
                            onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                        )
                    }
                }
            }
        }
    }
}
