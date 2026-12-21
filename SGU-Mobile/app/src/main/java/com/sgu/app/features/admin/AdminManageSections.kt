package com.sgu.app.features.admin

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.ui.graphics.Color
import com.sgu.app.core.designsystem.components.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.*
import com.sgu.app.features.announcements.*
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*

@Composable
internal fun AdminSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    adminUiState: AdminUiState,
    commUiState: AnnouncementsUiState,
    adminViewModel: AdminViewModel,
    communicationViewModel: AnnouncementsViewModel,
    fixedSectionTab: Int? = null,
    modifier: Modifier = Modifier,
) {
    // 0=Users, 1=Courses, 2=Enrollments, 3=Announcements
    val selectedTab = (fixedSectionTab ?: uiState.roleManageTab).coerceIn(0, 3)
    var userRoleFilter by remember { mutableIntStateOf(0) }
    var courseArchiveTab by remember { mutableIntStateOf(0) } // 0=Active, 1=Archived
    var courseFacultyFilterId by remember { mutableStateOf("ALL") }
    var enrollmentCourseFilterId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var visibleUsersCount by remember(query, userRoleFilter) { mutableIntStateOf(10) }
    var visibleCoursesCount by remember(query, courseArchiveTab, courseFacultyFilterId) { mutableIntStateOf(8) }
    var visibleEnrCoursesCount by remember(query, courseFacultyFilterId) { mutableIntStateOf(8) }
    var visibleEnrollmentsCount by remember(enrollmentCourseFilterId, query) { mutableIntStateOf(10) }
    var visibleNoticesCount by remember(query) { mutableIntStateOf(10) }

    var showUserSheet by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<User?>(null) }
    var showCourseSheet by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var showEnrollmentSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DeleteTarget?>(null) }
    var pendingRestoreCourse by remember { mutableStateOf<Course?>(null) }
    var pendingUserToggle by remember { mutableStateOf<User?>(null) }

    LaunchedEffect(uiState.usersHasMore) {
        adminViewModel.syncUsersPagination(uiState.usersHasMore)
    }
    LaunchedEffect(uiState.enrollmentsHasMore) {
        adminViewModel.syncEnrollmentsPagination(uiState.enrollmentsHasMore)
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
                3 -> u.role == UserRole.ADMIN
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
    val departmentFacultyById = remember(uiState.data.departments) {
        uiState.data.departments.associate { it.id to it.facultyId }
    }
    val activeCoursesByFaculty = remember(uiState.data.courses, courseFacultyFilterId, departmentFacultyById) {
        if (courseFacultyFilterId == "ALL") uiState.data.courses
        else uiState.data.courses.filter { c ->
            val fid = c.facultyId.ifBlank { departmentFacultyById[c.departmentId].orEmpty() }
            fid == courseFacultyFilterId
        }
    }
    val archivedCoursesByFaculty = remember(uiState.data.archivedCourses, courseFacultyFilterId, departmentFacultyById) {
        if (courseFacultyFilterId == "ALL") uiState.data.archivedCourses
        else uiState.data.archivedCourses.filter { c ->
            val fid = c.facultyId.ifBlank { departmentFacultyById[c.departmentId].orEmpty() }
            fid == courseFacultyFilterId
        }
    }
    val filteredCourses = remember(activeCoursesByFaculty, archivedCoursesByFaculty, courseArchiveTab, query) {
        val source = if (courseArchiveTab == 1) archivedCoursesByFaculty else activeCoursesByFaculty
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) source
        else source.filter {
            it.code.lowercase().contains(q) ||
                it.nameEn.lowercase().contains(q) ||
                it.nameAr.contains(trimmed)
        }
    }
    val filteredEnrollmentCourses = remember(activeCoursesByFaculty, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) activeCoursesByFaculty
        else activeCoursesByFaculty.filter {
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
    val selectedEnrollmentCourse = remember(uiState.data.courses, enrollmentCourseFilterId) {
        uiState.data.courses.firstOrNull { it.id == enrollmentCourseFilterId }
    }
    val filteredEnrollments = remember(uiState.data.enrollmentRecords, selectedEnrollmentCourse, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        uiState.data.enrollmentRecords.filter { rec ->
            val courseMatch = selectedEnrollmentCourse == null ||
                rec.courseId == selectedEnrollmentCourse.id ||
                (selectedEnrollmentCourse.code.isNotBlank() && rec.courseCode.equals(selectedEnrollmentCourse.code, ignoreCase = true))
            val textMatch = q.isEmpty() ||
                rec.courseCode.lowercase().contains(q) ||
                rec.courseNameEn.lowercase().contains(q) ||
                rec.courseNameAr.contains(trimmed) ||
                rec.studentNameEn.lowercase().contains(q) ||
                rec.studentNameAr.contains(trimmed) ||
                rec.studentId.lowercase().contains(q)
            courseMatch && textMatch
        }
    }

    val canAdd =
        !uiState.isOffline && !adminUiState.isMutating &&
            (selectedTab == 0 || (selectedTab == 1 && courseArchiveTab == 0) || (selectedTab == 2 && selectedEnrollmentCourse != null))

    val topBarTitle = when {
        selectedTab == 2 && selectedEnrollmentCourse != null -> selectedEnrollmentCourse.code
        fixedSectionTab == 0 -> "Users"
        fixedSectionTab == 1 -> "Courses"
        fixedSectionTab == 2 -> "Enrollments"
        fixedSectionTab == 3 -> "Announcements"
        else -> "Admin Overview"
    }
    val topBarSubtitle = when {
        selectedTab == 2 && selectedEnrollmentCourse != null ->
            if (uiState.isArabic) selectedEnrollmentCourse.nameAr else selectedEnrollmentCourse.nameEn
        selectedTab == 0 -> "Manage accounts & access"
        selectedTab == 1 -> "Manage & archive courses"
        selectedTab == 2 -> "Select a course to manage students"
        else -> null
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = topBarTitle,
                subtitle = topBarSubtitle,
                onBack = if (selectedTab == 2 && selectedEnrollmentCourse != null) {
                    { enrollmentCourseFilterId = null; query = "" }
                } else null,
                backContentDescription = "Back to courses",
            )
        },
        floatingActionButton = {
            if (canAdd) {
                FloatingActionButton(
                    onClick = {
                        when (selectedTab) {
                            0 -> { editingUser = null; showUserSheet = true }
                            1 -> { editingCourse = null; showCourseSheet = true }
                            else -> showEnrollmentSheet = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current + 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = when (selectedTab) {
                            0 -> "Add User"
                            1 -> "Add Course"
                            else -> "Add Student"
                        },
                    )
                }
            }
        }
    ) { innerPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        contentPadding = PaddingValues(
            start = SguSpacing.md,
            end = SguSpacing.md,
            top = SguSpacing.sm,
            bottom = bottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
    ) {
        if (uiState.isOffline) {
            item(key = "offline_banner") { OfflineBanner() }
        }
        if (fixedSectionTab == null) {
            item(key = "tabs") {
                val usersTotal = uiState.data.analyticsSummary?.totalUsers?.takeIf { it > 0 } ?: uiState.data.users.size
                val noticesTotal = uiState.data.analyticsSummary?.announcementsPublished?.takeIf { it > 0 }
                    ?: uiState.data.announcements.size
                SguFilterChipRow(
                    options = listOf(
                        "Users ($usersTotal)",
                        "Courses (${uiState.data.courses.size})",
                        "Enrollments (${uiState.data.enrollmentRecords.size})",
                        "Announcements ($noticesTotal)",
                    ),
                    selectedIndex = selectedTab,
                    onSelected = { appState.setRoleManageTab(it); query = ""; enrollmentCourseFilterId = null },
                )
            }
        }
        if (selectedTab == 0) {
            item(key = "role_filters") {
                SguFilterChipRow(
                    options = listOf(
                        "All",
                        "Students",
                        "Instructors",
                        "Admins",
                    ),
                    selectedIndex = userRoleFilter,
                    onSelected = { userRoleFilter = it },
                )
            }
        }
        if (selectedTab == 1) {
            item(key = "course_archive_tabs") {
                SguSegmentedControl(
                    options = listOf(
                        "Active (${activeCoursesByFaculty.size})",
                        "Archived (${archivedCoursesByFaculty.size})",
                    ),
                    selectedIndex = courseArchiveTab,
                    onOptionSelected = { courseArchiveTab = it; query = "" },
                )
            }
        }
        if ((selectedTab == 1 || (selectedTab == 2 && selectedEnrollmentCourse == null)) && uiState.data.faculties.isNotEmpty()) {
            item(key = "faculty_filters") {
                val facOptions = listOf("ALL" to "All Faculties") +
                    uiState.data.faculties.map { it.id to it.code.ifBlank { it.nameEn } }
                val selectedIdx = facOptions.indexOfFirst { it.first == courseFacultyFilterId }.coerceAtLeast(0)
                SguFilterChipRow(
                    options = facOptions.map { it.second },
                    selectedIndex = selectedIdx,
                    onSelected = { idx ->
                        courseFacultyFilterId = facOptions.getOrNull(idx)?.first ?: "ALL"
                    },
                )
            }
        }
        if (selectedTab == 2 && selectedEnrollmentCourse != null) {
            item(key = "enrollment_course_summary") {
                val enrolledHere = filteredEnrollments.size
                val capLabel = if (selectedEnrollmentCourse.capacity > 0) " / ${selectedEnrollmentCourse.capacity}" else ""
                SguSurfaceCard(variant = SguCardVariant.Outlined) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SguSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${selectedEnrollmentCourse.code} — ${if (uiState.isArabic) selectedEnrollmentCourse.nameAr else selectedEnrollmentCourse.nameEn}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "$enrolledHere$capLabel students enrolled • ${selectedEnrollmentCourse.credits} credits",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        item(key = "search") {
            SguSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = when {
                    selectedTab == 2 && selectedEnrollmentCourse == null -> "Search courses..."
                    selectedTab == 2 -> "Search enrolled students..."
                    else -> "Search..."
                },
            )
        }

        when (selectedTab) {
            0 -> {
                if (filteredUsers.isEmpty()) {
                    item(key = "empty_users") {
                        when {
                            uiState.data.users.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = "No users found",
                                description = "Pull down to refresh.",
                            )
                        }
                    }
                } else {
                    val pagedUsers = filteredUsers.take(visibleUsersCount)
                    items(pagedUsers, key = { it.id }) { user ->
                        SguEntityCard(
                            title = user.displayName(uiState.isArabic),
                            subtitle = "${user.email} • ${bi(user.role.displayNameEn, user.role.displayNameAr)}",
                            trailing = {
                                SguTagChip(
                                    text = if (user.isActive) "Active" else "Suspended",
                                    containerColor = if (user.isActive) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                                    contentColor = if (user.isActive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
                                )
                            },
                            actions = {
                                SguIconButton(
                                    onClick = { editingUser = user; showUserSheet = true },
                                    icon = Icons.Default.Edit,
                                    contentDescription = "Edit user",
                                    enabled = !adminUiState.isMutating,
                                )
                                SguIconButton(
                                    onClick = { pendingUserToggle = user },
                                    icon = if (user.isActive) Icons.Default.Block else Icons.Default.CheckCircle,
                                    contentDescription = if (user.isActive) {
                                        "Suspend user"
                                    } else {
                                        "Activate user"
                                    },
                                    enabled = !adminUiState.isMutating,
                                    tint = if (user.isActive) MaterialTheme.colorScheme.error else semantic.success,
                                )
                            },
                        )
                    }
                    val hasLocalMoreUsers = pagedUsers.size < filteredUsers.size
                    val hasRemoteMoreUsers = adminUiState.usersHasMore && query.isBlank()
                    item(key = "users_pagination") {
                        PaginationFooter(
                            shownCount = pagedUsers.size,
                            totalCount = filteredUsers.size,
                            hasMore = hasLocalMoreUsers || hasRemoteMoreUsers,
                            isLoadingMore = adminUiState.isLoadingMoreUsers,
                            onLoadMore = {
                                visibleUsersCount += 10
                                if (!hasLocalMoreUsers && hasRemoteMoreUsers) {
                                    adminViewModel.loadMoreUsers()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            1 -> {
                if (filteredCourses.isEmpty()) {
                    item(key = "empty_crs") {
                        when {
                            courseArchiveTab == 0 && uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = if (courseArchiveTab == 1) {
                                    "No archived courses"
                                } else {
                                    "No courses found"
                                },
                                description = if (courseArchiveTab == 1) {
                                    "Archived (soft-deleted) courses will appear here so you can restore them anytime."
                                } else {
                                    "Pull down to refresh or tap + to add a course."
                                },
                            )
                        }
                    }
                } else {
                    val pagedCourses = filteredCourses.take(visibleCoursesCount)
                    val rows = pagedCourses.chunked(2)
                    items(rows, key = { row -> "adm_crs_" + courseArchiveTab + "_" + row.joinToString("_") { it.id } }) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                        ) {
                            pair.forEach { course ->
                                val deptLabel = (if (uiState.isArabic) course.departmentAr else course.departmentEn)
                                    .ifBlank { course.facultyCode }
                                val sub = listOf(deptLabel, "${course.credits} ${"cr"}")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                CourseGridCard(
                                    code = course.code,
                                    title = if (uiState.isArabic) course.nameAr else course.nameEn,
                                    subtitle = sub,
                                    badge = if (courseArchiveTab == 1) "Archived" else null,
                                    onClick = {
                                        if (courseArchiveTab == 0) {
                                            appState.navigateTo(SguRoute.CourseDetail(course.id))
                                        } else {
                                            pendingRestoreCourse = course
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    topEndActions = {
                                        if (courseArchiveTab == 1) {
                                            TextButton(
                                                onClick = { pendingRestoreCourse = course },
                                                enabled = !adminUiState.isMutating,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = "Restore",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = SguSurfaceTheme.colors.iconAccent,
                                                )
                                            }
                                        } else {
                                            TextButton(
                                                onClick = { editingCourse = course; showCourseSheet = true },
                                                enabled = !adminUiState.isMutating,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = "Edit",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = SguSurfaceTheme.colors.textPrimary,
                                                )
                                            }
                                            TextButton(
                                                onClick = { pendingDelete = DeleteTarget(DeleteKind.COURSE, course.id, course.code) },
                                                enabled = !adminUiState.isMutating,
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = "Archive",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.error,
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    item(key = "admin_courses_pagination") {
                        PaginationFooter(
                            shownCount = pagedCourses.size,
                            totalCount = filteredCourses.size,
                            hasMore = pagedCourses.size < filteredCourses.size,
                            onLoadMore = { visibleCoursesCount += 8 },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            2 -> {
                if (selectedEnrollmentCourse == null) {
                    if (filteredEnrollmentCourses.isEmpty()) {
                        item(key = "empty_enr_courses") {
                            when {
                                uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                                uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                                else -> EmptyStateView(
                                    title = "No courses found",
                                    description = "Add courses first to manage enrollments.",
                                )
                            }
                        }
                    } else {
                        val pagedEnrCourses = filteredEnrollmentCourses.take(visibleEnrCoursesCount)
                        val rows = pagedEnrCourses.chunked(2)
                        items(rows, key = { row -> "enr_crs_" + row.joinToString("_") { it.id } }) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                            ) {
                                pair.forEach { course ->
                                    val enrolledCount = uiState.data.enrollmentRecords.count { rec ->
                                        rec.courseId == course.id ||
                                            (course.code.isNotBlank() && rec.courseCode.equals(course.code, ignoreCase = true))
                                    }
                                    val capPart = if (course.capacity > 0) "/${course.capacity}" else ""
                                    CourseGridCard(
                                        code = course.code,
                                        title = if (uiState.isArabic) course.nameAr else course.nameEn,
                                        subtitle = "$enrolledCount$capPart students",
                                        badge = "${course.credits} cr",
                                        onClick = {
                                            enrollmentCourseFilterId = course.id
                                            query = ""
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                        item(key = "enr_courses_pagination") {
                            PaginationFooter(
                                shownCount = pagedEnrCourses.size,
                                totalCount = filteredEnrollmentCourses.size,
                                hasMore = pagedEnrCourses.size < filteredEnrollmentCourses.size,
                                onLoadMore = { visibleEnrCoursesCount += 8 },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                } else if (filteredEnrollments.isEmpty()) {
                    item(key = "empty_enr") {
                        when {
                            uiState.data.enrollmentRecords.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = "No students enrolled",
                                description = "Tap Add Student above to enroll students in this course.",
                            )
                        }
                    }
                } else {
                    val pagedEnrollments = filteredEnrollments.take(visibleEnrollmentsCount)
                    items(pagedEnrollments, key = { it.id }) { record ->
                        val studentLabel = (if (uiState.isArabic) record.studentNameAr else record.studentNameEn)
                            .ifBlank { "Student" }
                        val subtitleParts = listOfNotNull(
                            (if (uiState.isArabic) record.statusAr else record.statusEn).takeIf { it.isNotBlank() },
                            (if (uiState.isArabic) record.semesterAr else record.semesterEn).takeIf { it.isNotBlank() },
                        ).joinToString(" • ")
                        SguEntityCard(
                            title = studentLabel,
                            subtitle = subtitleParts,
                            trailing = if (record.hasGrades) {
                                {
                                    SguTagChip(
                                        text = "Graded",
                                        containerColor = semantic.successContainer,
                                        contentColor = semantic.onSuccessContainer,
                                    )
                                }
                            } else null,
                            actions = if (!record.hasGrades) {
                                {
                                    SguIconButton(
                                        onClick = { pendingDelete = DeleteTarget(DeleteKind.ENROLLMENT, record.id, "${selectedEnrollmentCourse.code} - $studentLabel") },
                                        icon = Icons.Default.PersonRemove,
                                        contentDescription = "Remove student",
                                        enabled = !adminUiState.isMutating,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            } else null,
                        )
                    }
                    item(key = "enrollments_pagination") {
                        PaginationFooter(
                            shownCount = pagedEnrollments.size,
                            totalCount = filteredEnrollments.size,
                            hasMore = pagedEnrollments.size < filteredEnrollments.size,
                            onLoadMore = { visibleEnrollmentsCount += 10 },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            else -> {
                if (filteredAnnouncements.isEmpty()) {
                    item(key = "empty_ann") {
                        when {
                            uiState.data.announcements.isEmpty() && uiState.isInitialOrRouteLoading -> Unit
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = "No announcements",
                                description = "Pull down to refresh.",
                            )
                        }
                    }
                } else {
                    val pagedNotices = filteredAnnouncements.take(visibleNoticesCount)
                    items(pagedNotices, key = { it.id }) { ann ->
                        SguEntityCard(
                            title = if (uiState.isArabic) ann.titleAr else ann.titleEn,
                            subtitle = ann.timestamp,
                            onClick = { appState.navigateTo(SguRoute.AnnouncementDetail(ann.id)) },
                        )
                    }
                    val hasLocalMoreNotices = pagedNotices.size < filteredAnnouncements.size
                    val hasRemoteMoreNotices = commUiState.announcementsHasMore && query.isBlank()
                    item(key = "notices_pagination") {
                        PaginationFooter(
                            shownCount = pagedNotices.size,
                            totalCount = filteredAnnouncements.size,
                            hasMore = hasLocalMoreNotices || hasRemoteMoreNotices,
                            isLoadingMore = commUiState.isLoadingMoreAnnouncements,
                            onLoadMore = {
                                visibleNoticesCount += 10
                                if (!hasLocalMoreNotices && hasRemoteMoreNotices) {
                                    communicationViewModel.loadMoreAnnouncements()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
    }

    pendingUserToggle?.let { targetUser ->
        val willSuspend = targetUser.isActive
        SguConfirmationDialog(
            title = if (willSuspend) "Suspend user?" else "Activate user?",
            message = if (willSuspend) {
                "\"${targetUser.displayName(false)}\" will be blocked from signing in until reactivated."
            } else {
                "\"${targetUser.displayName(false)}\" will be able to sign in again."
            },
            confirmLabel = if (willSuspend) "Suspend" else "Activate",
            isDestructive = willSuspend,
            onConfirm = {
                pendingUserToggle = null
                adminViewModel.updateUser(
                    userId = targetUser.id,
                    status = if (willSuspend) "suspended" else "active",
                )
            },
            onDismiss = { pendingUserToggle = null },
        )
    }

    if (showUserSheet) {
        AdminUserFormSheet(
            editing = editingUser,
            isMutating = adminUiState.isMutating,
            onDismiss = { if (!adminUiState.isMutating) { showUserSheet = false; editingUser = null } },
            onSubmit = { data ->
                val editing = editingUser
                if (editing == null) {
                    adminViewModel.createUser(
                        name = data.name,
                        email = data.email,
                        password = data.password,
                        nameAr = data.nameAr.ifBlank { null },
                        phone = data.phone.ifBlank { null },
                        roleSlug = data.roleSlug,
                    ) { ok -> if (ok) { showUserSheet = false; editingUser = null } }
                } else {
                    adminViewModel.updateUser(
                        userId = editing.id,
                        name = data.name,
                        nameAr = data.nameAr.ifBlank { null },
                        phone = data.phone.ifBlank { null },
                        status = data.status,
                    ) { ok -> if (ok) { showUserSheet = false; editingUser = null } }
                }
            },
        )
    }

    if (showCourseSheet) {
        AdminCourseFormSheet(
            editing = editingCourse,
            faculties = uiState.data.faculties,
            departments = uiState.data.departments,
            isArabic = uiState.isArabic,
            isMutating = adminUiState.isMutating,
            onDismiss = { if (!adminUiState.isMutating) { showCourseSheet = false; editingCourse = null } },
            onSubmit = { data ->
                val editing = editingCourse
                if (editing == null) {
                    adminViewModel.createCourse(
                        code = data.code,
                        title = data.title,
                        credits = data.credits,
                        departmentId = data.department?.id,
                    ) { ok -> if (ok) { showCourseSheet = false; editingCourse = null } }
                } else {
                    adminViewModel.updateCourse(
                        courseId = editing.id,
                        code = data.code,
                        title = data.title,
                        credits = data.credits,
                        departmentId = data.department?.id,
                    ) { ok -> if (ok) { showCourseSheet = false; editingCourse = null } }
                }
            },
        )
    }

    if (showEnrollmentSheet) {
        val studentUsers = remember(uiState.data.users) {
            uiState.data.users.filter { it.role == UserRole.STUDENT }.ifEmpty { uiState.data.users }
        }
        AdminEnrollmentFormSheet(
            students = studentUsers,
            courses = activeCoursesByFaculty.ifEmpty { uiState.data.courses },
            initialCourse = selectedEnrollmentCourse,
            existingEnrollments = uiState.data.enrollmentRecords,
            isArabic = uiState.isArabic,
            isMutating = adminUiState.isMutating,
            onDismiss = { if (!adminUiState.isMutating) showEnrollmentSheet = false },
            onSubmit = { student, course ->
                adminViewModel.createEnrollment(
                    studentId = student.studentNumericId.ifBlank { student.id },
                    courseOfferingId = course.offeringId.ifBlank { course.id },
                ) { ok -> if (ok) showEnrollmentSheet = false }
            },
        )
    }

    pendingRestoreCourse?.let { course ->
        SguConfirmationDialog(
            title = "Restore course?",
            message = "Restore \"${course.code} — ${course.nameEn}\" back to active courses?",
            confirmLabel = "Restore",
            onConfirm = {
                pendingRestoreCourse = null
                adminViewModel.restoreCourse(course.id)
            },
            onDismiss = { pendingRestoreCourse = null },
        )
    }

    pendingDelete?.let { target ->
        val (title, message, confirmLabel) = when (target.kind) {
            DeleteKind.USER -> Triple(
                "Delete user?",
                "This will permanently remove \"${target.label}\".",
                "Delete",
            )
            DeleteKind.COURSE -> Triple(
                "Archive course?",
                "This will archive \"${target.label}\" and hide it from active courses while keeping its records.",
                "Archive",
            )
            DeleteKind.ENROLLMENT -> Triple(
                "Remove enrollment?",
                "This will drop the enrollment for \"${target.label}\".",
                "Remove",
            )
        }
        SguConfirmationDialog(
            title = title,
            message = message,
            confirmLabel = confirmLabel,
            isDestructive = true,
            onConfirm = {
                pendingDelete = null
                when (target.kind) {
                    DeleteKind.USER -> adminViewModel.deleteUser(target.id)
                    DeleteKind.COURSE -> adminViewModel.deleteCourse(target.id)
                    DeleteKind.ENROLLMENT -> adminViewModel.deleteEnrollment(target.id)
                }
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

private enum class DeleteKind { USER, COURSE, ENROLLMENT }

private data class DeleteTarget(val kind: DeleteKind, val id: String, val label: String)

private data class UserFormData(
    val name: String,
    val nameAr: String,
    val email: String,
    val password: String,
    val phone: String,
    val roleSlug: String,
    val status: String?,
)

private data class CourseFormData(
    val code: String,
    val title: String,
    val credits: Double,
    val department: DepartmentItem?,
)

@Composable
private fun AdminUserFormSheet(
    editing: User?,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (UserFormData) -> Unit,
) {
    val isCreate = editing == null
    var name by remember { mutableStateOf(editing?.nameEn.orEmpty()) }
    var nameAr by remember { mutableStateOf(editing?.nameAr.orEmpty()) }
    var email by remember { mutableStateOf(editing?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf(editing?.phone.orEmpty()) }
    var roleSlug by remember { mutableStateOf(editing?.role?.let { roleToSlug(it) } ?: "student") }
    var active by remember { mutableStateOf(editing?.isActive ?: true) }
    var formError by remember { mutableStateOf<String?>(null) }

    val roleOptions = listOf(
        "student" to "Student",
        "instructor" to "Instructor",
        "admin" to "System Admin",
    )
    val selectedRole = roleOptions.firstOrNull { it.first == roleSlug }
    val statusOptions = listOf(
        true to "Active",
        false to "Suspended",
    )
    val selectedStatus = statusOptions.firstOrNull { it.first == active }

    val errName = "Enter the full name (at least 3 characters)."
    val errEmail = "Enter a valid email address."
    val errPassword = "Password must be at least 8 characters."
    val errPhone = "Enter a valid phone number (at least 8 digits)."
    val emailRegex = remember { Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""") }

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = if (isCreate) "Add User" else "Edit User",
    ) {
        SguTextField(
            value = name,
            onValueChange = { name = it; formError = null },
            label = "Full name",
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = nameAr,
            onValueChange = { nameAr = it; formError = null },
            label = "Name (Arabic)",
            enabled = !isMutating,
        )
        if (isCreate) {
            Spacer(Modifier.height(SguSpacing.sm))
            SguTextField(
                value = email,
                onValueChange = { email = it; formError = null },
                label = "Email",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                enabled = !isMutating,
            )
            Spacer(Modifier.height(SguSpacing.sm))
            SguTextField(
                value = password,
                onValueChange = { password = it; formError = null },
                label = "Password",
                enabled = !isMutating,
            )
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = "Role",
                options = roleOptions,
                selectedOption = selectedRole,
                onOptionSelected = { roleSlug = it.first; formError = null },
                optionLabel = { it.second },
                enabled = !isMutating,
            )
        }
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = phone,
            onValueChange = { phone = it; formError = null },
            label = "Phone",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            enabled = !isMutating,
        )
        if (!isCreate) {
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = "Status",
                options = statusOptions,
                selectedOption = selectedStatus,
                onOptionSelected = { active = it.first; formError = null },
                optionLabel = { it.second },
                enabled = !isMutating,
            )
        }
        formError?.let {
            Spacer(Modifier.height(SguSpacing.xs))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(SguSpacing.md))
        SguPrimaryButton(
            text = if (isCreate) "Create" else "Save",
            onClick = {
                formError = when {
                    name.trim().length < 3 -> errName
                    isCreate && !emailRegex.matches(email.trim()) -> errEmail
                    isCreate && password.length < 8 -> errPassword
                    phone.isNotBlank() && phone.filter { it.isDigit() }.length < 8 -> errPhone
                    else -> null
                }
                if (formError == null) {
                    onSubmit(
                        UserFormData(
                            name = name.trim(),
                            nameAr = nameAr.trim(),
                            email = email.trim(),
                            password = password,
                            phone = phone.trim(),
                            roleSlug = roleSlug,
                            status = if (active) "active" else "suspended",
                        )
                    )
                }
            },
            enabled = !isMutating,
            loading = isMutating,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AdminCourseFormSheet(
    editing: Course?,
    faculties: List<FacultyItem>,
    departments: List<DepartmentItem>,
    isArabic: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CourseFormData) -> Unit,
) {
    val isCreate = editing == null
    var code by remember(editing) { mutableStateOf(editing?.code.orEmpty()) }
    var title by remember(editing) { mutableStateOf(editing?.let { if (isArabic) it.nameAr else it.nameEn }.orEmpty()) }
    var credits by remember(editing) { mutableStateOf(editing?.credits?.toString().orEmpty()) }
    val initialDept = remember(editing, departments) {
        editing?.let { ed ->
            departments.firstOrNull { it.id == ed.departmentId || it.nameEn.equals(ed.departmentEn, ignoreCase = true) }
        } ?: departments.firstOrNull()
    }
    var selectedFaculty by remember(editing, faculties, initialDept) {
        val fid = editing?.facultyId?.takeIf { it.isNotBlank() } ?: initialDept?.facultyId
        mutableStateOf(faculties.firstOrNull { it.id == fid } ?: faculties.firstOrNull())
    }
    val filteredDepartments = remember(departments, selectedFaculty) {
        val fid = selectedFaculty?.id
        if (fid.isNullOrBlank()) departments
        else departments.filter { it.facultyId == fid }.ifEmpty { departments }
    }
    var department by remember(editing, selectedFaculty, filteredDepartments) {
        mutableStateOf(
            initialDept?.takeIf { it in filteredDepartments } ?: filteredDepartments.firstOrNull()
        )
    }
    var formError by remember { mutableStateOf<String?>(null) }

    val errCode = "Enter a valid course code (2–20 characters)."
    val errTitle = "Enter the course title (at least 3 characters)."
    val errCredits = "Enter credits between 1 and 12."
    val errDept = "Select a department for this course."

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = if (isCreate) "Add Course" else "Edit Course",
    ) {
        SguTextField(
            value = code,
            onValueChange = { code = it; formError = null },
            label = "Course code",
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = title,
            onValueChange = { title = it; formError = null },
            label = "Course title",
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = credits,
            onValueChange = { input ->
                credits = input.filter { it.isDigit() || it == '.' }
                formError = null
            },
            label = "Credits",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            enabled = !isMutating,
        )
        if (faculties.isNotEmpty()) {
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = "Faculty",
                options = faculties,
                selectedOption = selectedFaculty,
                onOptionSelected = { fac ->
                    selectedFaculty = fac
                    department = departments.firstOrNull { it.facultyId == fac.id }
                    formError = null
                },
                optionLabel = { if (isArabic) it.nameAr else it.nameEn },
                enabled = !isMutating,
                placeholder = "Select a faculty",
            )
        }
        Spacer(Modifier.height(SguSpacing.sm))
        SguDropdownField(
            label = "Department",
            options = filteredDepartments,
            selectedOption = department,
            onOptionSelected = { department = it; formError = null },
            optionLabel = { if (isArabic) it.nameAr else it.nameEn },
            enabled = !isMutating,
            placeholder = if (filteredDepartments.isEmpty()) {
                "No departments"
            } else {
                "Select a department"
            },
        )
        formError?.let {
            Spacer(Modifier.height(SguSpacing.xs))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(SguSpacing.md))
        SguPrimaryButton(
            text = if (isCreate) "Create" else "Save",
            onClick = {
                val parsedCredits = credits.toDoubleOrNull()
                formError = when {
                    code.trim().length !in 2..20 -> errCode
                    title.trim().length < 3 -> errTitle
                    parsedCredits == null || parsedCredits < 1.0 || parsedCredits > 12.0 -> errCredits
                    isCreate && department == null && departments.isNotEmpty() -> errDept
                    else -> null
                }
                if (formError == null) {
                    onSubmit(
                        CourseFormData(
                            code = code.trim().uppercase(),
                            title = title.trim(),
                            credits = parsedCredits ?: 3.0,
                            department = department,
                        )
                    )
                }
            },
            enabled = !isMutating,
            loading = isMutating,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AdminEnrollmentFormSheet(
    students: List<User>,
    courses: List<Course>,
    initialCourse: Course?,
    existingEnrollments: List<EnrollmentRecord>,
    isArabic: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (User, Course) -> Unit,
) {
    var course by remember(initialCourse) { mutableStateOf(initialCourse ?: courses.firstOrNull()) }
    var studentQuery by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    val semantic = SguTheme.extendedColors

    val enrolledStudentKeysForCourse = remember(existingEnrollments, course) {
        val c = course ?: return@remember emptySet<String>()
        existingEnrollments
            .filter { rec ->
                rec.courseId == c.id || (c.code.isNotBlank() && rec.courseCode.equals(c.code, ignoreCase = true))
            }
            .flatMap { rec -> listOf(rec.studentId, rec.studentNameEn.lowercase(), rec.studentNameAr) }
            .filter { it.isNotBlank() }
            .toSet()
    }

    val matchingStudents = remember(students, studentQuery) {
        val trimmed = studentQuery.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) students
        else students.filter { s ->
            s.nameEn.lowercase().contains(q) ||
                s.nameAr.contains(trimmed) ||
                s.email.lowercase().contains(q) ||
                s.universityId.lowercase().contains(q)
        }
    }

    val errCourse = "Select a course first."

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = "Enroll Student",
    ) {
        SguDropdownField(
            label = "Course",
            options = courses,
            selectedOption = course,
            onOptionSelected = { course = it; formError = null },
            optionLabel = { "${it.code} — ${if (isArabic) it.nameAr else it.nameEn}" },
            enabled = !isMutating,
            placeholder = if (courses.isEmpty()) {
                "No courses"
            } else {
                "Select a course"
            },
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguSearchBar(
            query = studentQuery,
            onQueryChange = { studentQuery = it; formError = null },
            placeholder = "Search student by name, code or email...",
        )
        formError?.let {
            Spacer(Modifier.height(SguSpacing.xs))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(SguSpacing.sm))
        if (matchingStudents.isEmpty()) {
            Text(
                text = "No matching students found.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.xs),
            ) {
                items(matchingStudents, key = { it.id }) { student ->
                    val alreadyEnrolled = student.id in enrolledStudentKeysForCourse ||
                        student.studentNumericId in enrolledStudentKeysForCourse ||
                        student.nameEn.lowercase() in enrolledStudentKeysForCourse
                    val subtitle = buildString {
                        if (student.universityId.isNotBlank()) append("${student.universityId} • ")
                        if (student.facultyEn.isNotBlank()) append("${student.facultyEn} • ")
                        append(student.email)
                    }
                    SguEntityCard(
                        title = student.displayName(isArabic),
                        subtitle = subtitle,
                        onClick = if (!alreadyEnrolled && !isMutating) {
                            {
                                val chosenCourse = course
                                if (chosenCourse == null) {
                                    formError = errCourse
                                } else {
                                    formError = null
                                    onSubmit(student, chosenCourse)
                                }
                            }
                        } else null,
                        trailing = {
                            if (alreadyEnrolled) {
                                SguTagChip(
                                    text = "Enrolled",
                                    containerColor = semantic.successContainer,
                                    contentColor = semantic.onSuccessContainer,
                                )
                            } else {
                                SguTagChip(
                                    text = "Enroll",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun roleToSlug(role: UserRole): String = when (role) {
    UserRole.STUDENT -> "student"
    UserRole.TEACHING_ASSISTANT -> "instructor"
    UserRole.ADMIN -> "admin"
}
