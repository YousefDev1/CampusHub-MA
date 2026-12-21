package com.sgu.app.features.academic

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*

/**
 * Clean, icon-free Courses screen featuring both My Courses and Available Courses
 * strictly isolated to the user's faculty.
 */
@Composable
fun MyCoursesScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    var selectedScopeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = My Courses, 1 = Available
    var query by rememberSaveable { mutableStateOf("") }
    var selectedDept by rememberSaveable { mutableStateOf("ALL") }
    var visibleCount by remember(selectedScopeTab, query, selectedDept) { mutableIntStateOf(8) }

    val departmentFacultyById = remember(uiState.data.departments) {
        uiState.data.departments.associate { it.id to it.facultyId }
    }
    val userFacultyId = remember(user, uiState.data.faculties, departmentFacultyById) {
        user.facultyId.takeIf { it.isNotBlank() }
            ?: user.departmentId.takeIf { it.isNotBlank() }?.let { departmentFacultyById[it] }
            ?: uiState.data.faculties.firstOrNull {
                it.nameEn.equals(user.facultyEn, ignoreCase = true) ||
                    it.code.equals(user.facultyEn, ignoreCase = true)
            }?.id
    }

    val facultyCourses = remember(uiState.data.courses, user.role, userFacultyId, departmentFacultyById) {
        val active = uiState.data.courses.filterNot { it.isArchived }
        if (user.role == UserRole.ADMIN || userFacultyId.isNullOrBlank()) {
            active
        } else {
            active.filter { c ->
                val cFacId = c.facultyId.ifBlank { departmentFacultyById[c.departmentId].orEmpty() }
                cFacId.isBlank() || cFacId == userFacultyId
            }
        }
    }

    val enrolledCourses = remember(facultyCourses) { facultyCourses.filter { it.isEnrolled } }
    val availableCourses = remember(facultyCourses) { facultyCourses.filter { !it.isEnrolled } }
    val baseCourses = if (selectedScopeTab == 0) enrolledCourses else availableCourses

    val departments = remember(baseCourses) {
        baseCourses
            .mapNotNull { c ->
                val en = c.departmentEn.trim()
                val ar = c.departmentAr.trim().ifBlank { en }
                if (en.isBlank()) null else en to ar
            }
            .distinctBy { it.first }
    }

    val filteredCourses = remember(baseCourses, query, selectedDept) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        baseCourses.filter { course ->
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
                title = bi("Courses", "المقررات", isArabic = isArabic),
                subtitle = user.facultyEn.takeIf { it.isNotBlank() }
                    ?: bi("${enrolledCourses.size} enrolled", "${enrolledCourses.size} مقرر مسجّل", isArabic = isArabic),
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
            if (user.role == UserRole.STUDENT) {
                item(key = "courses_scope_tabs") {
                    SguSegmentedControl(
                        options = listOf(
                            bi("My Courses (${enrolledCourses.size})", "مقرراتي (${enrolledCourses.size})"),
                            bi("Available (${availableCourses.size})", "المتاحة (${availableCourses.size})"),
                        ),
                        selectedIndex = selectedScopeTab,
                        onOptionSelected = { selectedScopeTab = it; selectedDept = "ALL" },
                    )
                }
            }
            item(key = "search") {
                SguSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = bi("Search courses...", "ابحث في المقررات..."),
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
                uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                uiState.data.courses.isEmpty() && uiState.isOffline -> {
                    item(key = "offline_empty") {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    }
                }
                filteredCourses.isEmpty() -> {
                    item(key = "empty") {
                        EmptyStateView(
                            title = bi("No courses found", "لا توجد مقررات"),
                            description = when {
                                query.isNotBlank() || selectedDept != "ALL" ->
                                    bi("Try a different search or filter.", "جرّب كلمة بحث أو تصفية أخرى.")
                                selectedScopeTab == 0 ->
                                    bi("You are not enrolled in any course yet.", "لم تسجّل في أي مقرر حتى الآن.")
                                else ->
                                    bi("No additional courses are available in your faculty.", "لا توجد مقررات إضافية متاحة في كليتك حالياً.")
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
                                val deptLabel = (if (isArabic) course.departmentAr else course.departmentEn)
                                    .ifBlank { bi("${course.credits} credits", "${course.credits} ساعات", isArabic = isArabic) }
                                CourseGridCard(
                                    code = course.code,
                                    title = if (isArabic) course.nameAr else course.nameEn,
                                    subtitle = deptLabel,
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
                            onLoadMore = { visibleCount += 8 },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
