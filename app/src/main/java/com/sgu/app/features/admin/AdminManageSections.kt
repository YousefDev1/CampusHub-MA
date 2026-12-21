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
        fixedSectionTab == 0 -> bi("Users", "المستخدمون")
        fixedSectionTab == 1 -> bi("Courses", "المقررات")
        fixedSectionTab == 2 -> bi("Enrollments", "التسجيلات")
        fixedSectionTab == 3 -> bi("Announcements", "الإعلانات")
        else -> bi("Admin Overview", "نظرة عامة للنظام")
    }
    val topBarSubtitle = when {
        selectedTab == 2 && selectedEnrollmentCourse != null ->
            if (uiState.isArabic) selectedEnrollmentCourse.nameAr else selectedEnrollmentCourse.nameEn
        selectedTab == 0 -> bi("Manage accounts & access", "إدارة الحسابات والصلاحيات")
        selectedTab == 1 -> bi("Manage & archive courses", "إدارة وأرشفة المقررات")
        selectedTab == 2 -> bi("Select a course to manage students", "اختر مقرراً لإدارة الطلاب المسجلين")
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
                backContentDescription = bi("Back to courses", "العودة للمقررات"),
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
                            0 -> bi("Add User", "إضافة مستخدم")
                            1 -> bi("Add Course", "إضافة مقرر")
                            else -> bi("Add Student", "إضافة طالب")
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
                        bi("Users ($usersTotal)", "المستخدمون ($usersTotal)"),
                        bi("Courses (${uiState.data.courses.size})", "المقررات (${uiState.data.courses.size})"),
                        bi("Enrollments (${uiState.data.enrollmentRecords.size})", "التسجيلات (${uiState.data.enrollmentRecords.size})"),
                        bi("Announcements ($noticesTotal)", "الإعلانات ($noticesTotal)"),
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
                        bi("All", "الكل"),
                        bi("Students", "الطلاب"),
                        bi("Instructors", "هيئة التدريس"),
                        bi("Admins", "المديرون"),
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
                        bi("Active (${activeCoursesByFaculty.size})", "النشطة (${activeCoursesByFaculty.size})"),
                        bi("Archived (${archivedCoursesByFaculty.size})", "المؤرشفة (${archivedCoursesByFaculty.size})"),
                    ),
                    selectedIndex = courseArchiveTab,
                    onOptionSelected = { courseArchiveTab = it; query = "" },
                )
            }
        }
        if ((selectedTab == 1 || (selectedTab == 2 && selectedEnrollmentCourse == null)) && uiState.data.faculties.isNotEmpty()) {
            item(key = "faculty_filters") {
                val facOptions = listOf("ALL" to bi("All Faculties", "كل الكليات")) +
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
                            text = bi(
                                "$enrolledHere$capLabel students enrolled • ${selectedEnrollmentCourse.credits} credits",
                                "$enrolledHere$capLabel طالب مسجل • ${selectedEnrollmentCourse.credits} ساعات",
                            ),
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
                    selectedTab == 2 && selectedEnrollmentCourse == null -> bi("Search courses...", "ابحث في المقررات...")
                    selectedTab == 2 -> bi("Search enrolled students...", "ابحث في الطلاب المسجلين...")
                    else -> bi("Search...", "بحث...")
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
                                title = bi("No users found", "لا يوجد مستخدمون"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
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
                                    text = if (user.isActive) bi("Active", "نشط") else bi("Suspended", "موقوف"),
                                    containerColor = if (user.isActive) semantic.successContainer else MaterialTheme.colorScheme.errorContainer,
                                    contentColor = if (user.isActive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
                                )
                            },
                            actions = {
                                SguIconButton(
                                    onClick = { editingUser = user; showUserSheet = true },
                                    icon = Icons.Default.Edit,
                                    contentDescription = bi("Edit user", "تعديل المستخدم"),
                                    enabled = !adminUiState.isMutating,
                                )
                                SguIconButton(
                                    onClick = { pendingUserToggle = user },
                                    icon = if (user.isActive) Icons.Default.Block else Icons.Default.CheckCircle,
                                    contentDescription = if (user.isActive) {
                                        bi("Suspend user", "إيقاف المستخدم")
                                    } else {
                                        bi("Activate user", "تفعيل المستخدم")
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
                                    bi("No archived courses", "لا توجد مقررات مؤرشفة")
                                } else {
                                    bi("No courses found", "لا توجد مقررات")
                                },
                                description = if (courseArchiveTab == 1) {
                                    bi("Archived (soft-deleted) courses will appear here so you can restore them anytime.", "تظهر هنا المقررات المؤرشفة (المحذوفة مؤقتاً) لتتمكن من استعادتها في أي وقت.")
                                } else {
                                    bi("Pull down to refresh or tap + to add a course.", "اسحب للأسفل للتحديث أو اضغط + لإضافة مقرر.")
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
                                val sub = listOf(deptLabel, "${course.credits} ${bi("cr", "س")}")
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                CourseGridCard(
                                    code = course.code,
                                    title = if (uiState.isArabic) course.nameAr else course.nameEn,
                                    subtitle = sub,
                                    badge = if (courseArchiveTab == 1) bi("Archived", "مؤرشف") else null,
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
                                                    text = bi("Restore", "استعادة"),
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
                                                    text = bi("Edit", "تعديل"),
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
                                                    text = bi("Archive", "أرشفة"),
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
                                    title = bi("No courses found", "لا توجد مقررات"),
                                    description = bi("Add courses first to manage enrollments.", "أضف المقررات أولاً لإدارة التسجيلات."),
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
                                        subtitle = bi("$enrolledCount$capPart students", "$enrolledCount$capPart طالب"),
                                        badge = bi("${course.credits} cr", "${course.credits} س"),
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
                                title = bi("No students enrolled", "لا يوجد طلاب مسجلون"),
                                description = bi("Tap Add Student above to enroll students in this course.", "اضغط إضافة طالب بالأعلى لتسجيل طلاب في هذا المقرر."),
                            )
                        }
                    }
                } else {
                    val pagedEnrollments = filteredEnrollments.take(visibleEnrollmentsCount)
                    items(pagedEnrollments, key = { it.id }) { record ->
                        val studentLabel = (if (uiState.isArabic) record.studentNameAr else record.studentNameEn)
                            .ifBlank { bi("Student", "طالب") }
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
                                        text = bi("Graded", "مرصود"),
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
                                        contentDescription = bi("Remove student", "إزالة الطالب"),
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
                                title = bi("No announcements", "لا توجد إعلانات"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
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
            title = if (willSuspend) bi("Suspend user?", "إيقاف المستخدم؟") else bi("Activate user?", "تفعيل المستخدم؟"),
            message = if (willSuspend) {
                bi(
                    "\"${targetUser.displayName(false)}\" will be blocked from signing in until reactivated.",
                    "سيتم إيقاف حساب \"${targetUser.displayName(true)}\" ومنعه من تسجيل الدخول حتى إعادة التفعيل.",
                )
            } else {
                bi(
                    "\"${targetUser.displayName(false)}\" will be able to sign in again.",
                    "سيتم إعادة تفعيل حساب \"${targetUser.displayName(true)}\" والسماح له بتسجيل الدخول.",
                )
            },
            confirmLabel = if (willSuspend) bi("Suspend", "إيقاف") else bi("Activate", "تفعيل"),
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
            title = bi("Restore course?", "استعادة المقرر؟"),
            message = bi(
                "Restore \"${course.code} — ${course.nameEn}\" back to active courses?",
                "هل تريد استعادة مقرر \"${course.code} — ${course.nameAr}\" إلى المقررات النشطة؟",
            ),
            confirmLabel = bi("Restore", "استعادة"),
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
                bi("Delete user?", "حذف المستخدم؟"),
                bi("This will permanently remove \"${target.label}\".", "سيتم حذف \"${target.label}\" نهائياً."),
                bi("Delete", "حذف"),
            )
            DeleteKind.COURSE -> Triple(
                bi("Archive course?", "أرشفة المقرر؟"),
                bi("This will archive \"${target.label}\" and hide it from active courses while keeping its records.", "سيتم أرشفة مقرر \"${target.label}\" وإخفاؤه من المقررات النشطة مع الحفاظ على سجلاته."),
                bi("Archive", "أرشفة"),
            )
            DeleteKind.ENROLLMENT -> Triple(
                bi("Remove enrollment?", "حذف التسجيل؟"),
                bi("This will drop the enrollment for \"${target.label}\".", "سيتم إلغاء التسجيل الخاص بـ \"${target.label}\"."),
                bi("Remove", "حذف"),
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
        "student" to bi("Student", "طالب"),
        "instructor" to bi("Instructor", "عضو هيئة تدريس"),
        "admin" to bi("System Admin", "مدير النظام"),
    )
    val selectedRole = roleOptions.firstOrNull { it.first == roleSlug }
    val statusOptions = listOf(
        true to bi("Active", "نشط"),
        false to bi("Suspended", "موقوف"),
    )
    val selectedStatus = statusOptions.firstOrNull { it.first == active }

    val errName = bi("Enter the full name (at least 3 characters).", "أدخل الاسم الكامل (3 أحرف على الأقل).")
    val errEmail = bi("Enter a valid email address.", "أدخل بريداً إلكترونياً صحيحاً.")
    val errPassword = bi("Password must be at least 8 characters.", "كلمة المرور يجب أن تكون 8 أحرف على الأقل.")
    val errPhone = bi("Enter a valid phone number (at least 8 digits).", "أدخل رقم هاتف صحيحاً (8 أرقام على الأقل).")
    val emailRegex = remember { Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""") }

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = if (isCreate) bi("Add User", "إضافة مستخدم") else bi("Edit User", "تعديل المستخدم"),
    ) {
        SguTextField(
            value = name,
            onValueChange = { name = it; formError = null },
            label = bi("Full name", "الاسم الكامل"),
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = nameAr,
            onValueChange = { nameAr = it; formError = null },
            label = bi("Name (Arabic)", "الاسم بالعربية"),
            enabled = !isMutating,
        )
        if (isCreate) {
            Spacer(Modifier.height(SguSpacing.sm))
            SguTextField(
                value = email,
                onValueChange = { email = it; formError = null },
                label = bi("Email", "البريد الإلكتروني"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                enabled = !isMutating,
            )
            Spacer(Modifier.height(SguSpacing.sm))
            SguTextField(
                value = password,
                onValueChange = { password = it; formError = null },
                label = bi("Password", "كلمة المرور"),
                enabled = !isMutating,
            )
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = bi("Role", "الدور"),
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
            label = bi("Phone", "رقم الهاتف"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            enabled = !isMutating,
        )
        if (!isCreate) {
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = bi("Status", "الحالة"),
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
            text = if (isCreate) bi("Create", "إنشاء") else bi("Save", "حفظ"),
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

    val errCode = bi("Enter a valid course code (2–20 characters).", "أدخل كود المقرر (من 2 إلى 20 حرفاً).")
    val errTitle = bi("Enter the course title (at least 3 characters).", "أدخل اسم المقرر (3 أحرف على الأقل).")
    val errCredits = bi("Enter credits between 1 and 12.", "أدخل عدد ساعات معتمدة بين 1 و 12.")
    val errDept = bi("Select a department for this course.", "اختر القسم التابع له هذا المقرر.")

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = if (isCreate) bi("Add Course", "إضافة مقرر") else bi("Edit Course", "تعديل المقرر"),
    ) {
        SguTextField(
            value = code,
            onValueChange = { code = it; formError = null },
            label = bi("Course code", "كود المقرر"),
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = title,
            onValueChange = { title = it; formError = null },
            label = bi("Course title", "اسم المقرر"),
            enabled = !isMutating,
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguTextField(
            value = credits,
            onValueChange = { input ->
                credits = input.filter { it.isDigit() || it == '.' }
                formError = null
            },
            label = bi("Credits", "الساعات المعتمدة"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            enabled = !isMutating,
        )
        if (faculties.isNotEmpty()) {
            Spacer(Modifier.height(SguSpacing.sm))
            SguDropdownField(
                label = bi("Faculty", "الكلية"),
                options = faculties,
                selectedOption = selectedFaculty,
                onOptionSelected = { fac ->
                    selectedFaculty = fac
                    department = departments.firstOrNull { it.facultyId == fac.id }
                    formError = null
                },
                optionLabel = { if (isArabic) it.nameAr else it.nameEn },
                enabled = !isMutating,
                placeholder = bi("Select a faculty", "اختر الكلية"),
            )
        }
        Spacer(Modifier.height(SguSpacing.sm))
        SguDropdownField(
            label = bi("Department", "القسم"),
            options = filteredDepartments,
            selectedOption = department,
            onOptionSelected = { department = it; formError = null },
            optionLabel = { if (isArabic) it.nameAr else it.nameEn },
            enabled = !isMutating,
            placeholder = if (filteredDepartments.isEmpty()) {
                bi("No departments", "لا توجد أقسام")
            } else {
                bi("Select a department", "اختر القسم")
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
            text = if (isCreate) bi("Create", "إنشاء") else bi("Save", "حفظ"),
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

    val errCourse = bi("Select a course first.", "اختر المقرر أولاً.")

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = bi("Enroll Student", "تسجيل طالب في مقرر"),
    ) {
        SguDropdownField(
            label = bi("Course", "المقرر"),
            options = courses,
            selectedOption = course,
            onOptionSelected = { course = it; formError = null },
            optionLabel = { "${it.code} — ${if (isArabic) it.nameAr else it.nameEn}" },
            enabled = !isMutating,
            placeholder = if (courses.isEmpty()) {
                bi("No courses", "لا توجد مقررات")
            } else {
                bi("Select a course", "اختر المقرر")
            },
        )
        Spacer(Modifier.height(SguSpacing.sm))
        SguSearchBar(
            query = studentQuery,
            onQueryChange = { studentQuery = it; formError = null },
            placeholder = bi("Search student by name, code or email...", "ابحث باسم الطالب أو الكود أو البريد..."),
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
                text = bi("No matching students found.", "لا يوجد طلاب مطابقون للبحث."),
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
                                    text = bi("Enrolled", "مسجل"),
                                    containerColor = semantic.successContainer,
                                    contentColor = semantic.onSuccessContainer,
                                )
                            } else {
                                SguTagChip(
                                    text = bi("Enroll", "تسجيل"),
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
