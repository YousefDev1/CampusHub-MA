package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.text.input.KeyboardType
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.DepartmentItem
import com.sgu.app.core.model.EnrollmentRecord
import com.sgu.app.core.model.User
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
    // 0=Users, 1=Faculties, 2=Departments, 3=Courses, 4=Notices, 5=Enrollments
    var selectedTab by remember { mutableIntStateOf(0) }
    var userRoleFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }

    var showUserSheet by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<User?>(null) }
    var showCourseSheet by remember { mutableStateOf(false) }
    var editingCourse by remember { mutableStateOf<Course?>(null) }
    var showEnrollmentSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<DeleteTarget?>(null) }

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
    val filteredEnrollments = remember(uiState.data.enrollmentRecords, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.enrollmentRecords
        else uiState.data.enrollmentRecords.filter {
            it.courseCode.lowercase().contains(q) ||
                it.courseNameEn.lowercase().contains(q) ||
                it.courseNameAr.contains(trimmed) ||
                it.studentNameEn.lowercase().contains(q) ||
                it.studentNameAr.contains(trimmed) ||
                it.studentId.lowercase().contains(q)
        }
    }

    val canAdd =
        !uiState.isOffline && !adminUiState.isMutating &&
            (selectedTab == 0 || selectedTab == 3 || selectedTab == 5)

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
                    bi("Enrollments (${uiState.data.enrollmentRecords.size})", "التسجيلات (${uiState.data.enrollmentRecords.size})"),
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
                        bi("Admins", "المديرون"),
                    ),
                    selectedIndex = userRoleFilter,
                    onSelected = { userRoleFilter = it },
                )
            }
        }
        if (canAdd) {
            item(key = "add_action") {
                SguPrimaryButton(
                    text = when (selectedTab) {
                        0 -> bi("Add User", "إضافة مستخدم")
                        3 -> bi("Add Course", "إضافة مقرر")
                        else -> bi("Add Enrollment", "إضافة تسجيل")
                    },
                    onClick = {
                        when (selectedTab) {
                            0 -> { editingUser = null; showUserSheet = true }
                            3 -> { editingCourse = null; showCourseSheet = true }
                            else -> showEnrollmentSheet = true
                        }
                    },
                    enabled = !adminUiState.isMutating,
                    modifier = Modifier.fillMaxWidth(),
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
                            actions = {
                                SguIconButton(
                                    onClick = { editingUser = user; showUserSheet = true },
                                    icon = Icons.Default.Edit,
                                    contentDescription = bi("Edit user", "تعديل المستخدم"),
                                    enabled = !adminUiState.isMutating,
                                )
                                SguIconButton(
                                    onClick = { pendingDelete = DeleteTarget(DeleteKind.USER, user.id, user.displayName(uiState.isArabic)) },
                                    icon = Icons.Default.Delete,
                                    contentDescription = bi("Delete user", "حذف المستخدم"),
                                    enabled = !adminUiState.isMutating,
                                    tint = MaterialTheme.colorScheme.error,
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
                            actions = {
                                SguIconButton(
                                    onClick = { editingCourse = course; showCourseSheet = true },
                                    icon = Icons.Default.Edit,
                                    contentDescription = bi("Edit course", "تعديل المقرر"),
                                    enabled = !adminUiState.isMutating,
                                )
                                SguIconButton(
                                    onClick = { pendingDelete = DeleteTarget(DeleteKind.COURSE, course.id, course.code) },
                                    icon = Icons.Default.Delete,
                                    contentDescription = bi("Delete course", "حذف المقرر"),
                                    enabled = !adminUiState.isMutating,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                        )
                    }
                }
            }
            5 -> {
                if (filteredEnrollments.isEmpty()) {
                    item(key = "empty_enr") {
                        when {
                            uiState.data.enrollmentRecords.isEmpty() && uiState.isInitialOrRouteLoading -> SkeletonCardList(count = 3)
                            uiState.isOffline && query.isBlank() -> OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            else -> EmptyStateView(
                                title = bi("No enrollments found", "لا توجد تسجيلات"),
                                description = bi("Pull down to refresh.", "اسحب للأسفل للتحديث."),
                            )
                        }
                    }
                } else {
                    items(filteredEnrollments, key = { it.id }) { record ->
                        SguEntityCard(
                            title = "${record.courseCode} • ${if (uiState.isArabic) record.studentNameAr else record.studentNameEn}",
                            subtitle = "${if (uiState.isArabic) record.statusAr else record.statusEn} • ${if (uiState.isArabic) record.semesterAr else record.semesterEn}",
                            actions = {
                                SguIconButton(
                                    onClick = { pendingDelete = DeleteTarget(DeleteKind.ENROLLMENT, record.id, record.courseCode) },
                                    icon = Icons.Default.Delete,
                                    contentDescription = bi("Delete enrollment", "حذف التسجيل"),
                                    enabled = !adminUiState.isMutating,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            },
                        )
                    }
                    if (adminUiState.enrollmentsHasMore && query.isBlank()) {
                        item(key = "enrollments_load_more") {
                            SguOutlinedButton(
                                text = if (adminUiState.isLoadingMoreEnrollments) {
                                    bi("Loading more enrollments...", "جارٍ تحميل المزيد...")
                                } else {
                                    bi("Load more enrollments", "تحميل المزيد من التسجيلات")
                                },
                                enabled = !adminUiState.isLoadingMoreEnrollments,
                                onClick = { adminViewModel.loadMoreEnrollments() },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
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
        AdminEnrollmentFormSheet(
            students = uiState.data.users,
            courses = uiState.data.courses,
            isArabic = uiState.isArabic,
            isMutating = adminUiState.isMutating,
            onDismiss = { if (!adminUiState.isMutating) showEnrollmentSheet = false },
            onSubmit = { student, course ->
                adminViewModel.createEnrollment(
                    studentId = student.id,
                    courseOfferingId = course.offeringId.ifBlank { course.id },
                ) { ok -> if (ok) showEnrollmentSheet = false }
            },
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
                bi("Delete course?", "حذف المقرر؟"),
                bi("This will permanently remove \"${target.label}\".", "سيتم حذف \"${target.label}\" نهائياً."),
                bi("Delete", "حذف"),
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

    val errName = bi("Enter the full name.", "أدخل الاسم الكامل.")
    val errEmail = bi("Enter a valid email.", "أدخل بريداً إلكترونياً صحيحاً.")
    val errPassword = bi("Enter a password.", "أدخل كلمة المرور.")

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
                    name.isBlank() -> errName
                    isCreate && !email.contains("@") -> errEmail
                    isCreate && password.isBlank() -> errPassword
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
    departments: List<DepartmentItem>,
    isArabic: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (CourseFormData) -> Unit,
) {
    val isCreate = editing == null
    var code by remember { mutableStateOf(editing?.code.orEmpty()) }
    var title by remember { mutableStateOf(editing?.let { if (isArabic) it.nameAr else it.nameEn }.orEmpty()) }
    var credits by remember { mutableStateOf(editing?.credits?.toString().orEmpty()) }
    var department by remember { mutableStateOf<DepartmentItem?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val errCode = bi("Enter the course code.", "أدخل كود المقرر.")
    val errTitle = bi("Enter the course title.", "أدخل اسم المقرر.")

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
        Spacer(Modifier.height(SguSpacing.sm))
        SguDropdownField(
            label = bi("Department", "القسم"),
            options = departments,
            selectedOption = department,
            onOptionSelected = { department = it; formError = null },
            optionLabel = { if (isArabic) it.nameAr else it.nameEn },
            enabled = !isMutating,
            placeholder = if (departments.isEmpty()) {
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
                formError = when {
                    code.isBlank() -> errCode
                    title.isBlank() -> errTitle
                    else -> null
                }
                if (formError == null) {
                    onSubmit(
                        CourseFormData(
                            code = code.trim(),
                            title = title.trim(),
                            credits = credits.toDoubleOrNull() ?: 0.0,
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
    isArabic: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (User, Course) -> Unit,
) {
    var student by remember { mutableStateOf<User?>(null) }
    var course by remember { mutableStateOf<Course?>(null) }
    var formError by remember { mutableStateOf<String?>(null) }

    val errStudent = bi("Select a student.", "اختر الطالب.")
    val errCourse = bi("Select a course.", "اختر المقرر.")

    SguBottomSheet(
        onDismissRequest = { if (!isMutating) onDismiss() },
        title = bi("Add Enrollment", "إضافة تسجيل"),
    ) {
        SguDropdownField(
            label = bi("Student", "الطالب"),
            options = students,
            selectedOption = student,
            onOptionSelected = { student = it; formError = null },
            optionLabel = { "${it.displayName(isArabic)} — ${it.email}" },
            enabled = !isMutating,
            placeholder = if (students.isEmpty()) {
                bi("No students", "لا يوجد طلاب")
            } else {
                bi("Select a student", "اختر الطالب")
            },
        )
        Spacer(Modifier.height(SguSpacing.sm))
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
            text = bi("Create", "إنشاء"),
            onClick = {
                val s = student
                val c = course
                formError = when {
                    s == null -> errStudent
                    c == null -> errCourse
                    else -> null
                }
                if (formError == null && s != null && c != null) {
                    onSubmit(s, c)
                }
            },
            enabled = !isMutating,
            loading = isMutating,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun roleToSlug(role: UserRole): String = when (role) {
    UserRole.STUDENT -> "student"
    UserRole.TEACHING_ASSISTANT -> "instructor"
    UserRole.ADMIN -> "admin"
}
