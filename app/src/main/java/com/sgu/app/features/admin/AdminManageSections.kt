package com.sgu.app.features.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sgu.app.features.admin.AdminUiState
import com.sgu.app.features.admin.AdminViewModel
import com.sgu.app.features.announcements.AnnouncementsViewModel
import com.sgu.app.features.announcements.AnnouncementsUiState
import com.sgu.app.core.model.DepartmentItem
import com.sgu.app.core.model.FacultyItem
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmDialog
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi

private enum class AdminDeleteTarget { USER, FACULTY, DEPARTMENT, COURSE, NOTICE }

private data class PendingDelete(
    val type: AdminDeleteTarget,
    val id: String,
    val label: String,
)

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

    var showCreateUser by remember { mutableStateOf(false) }
    var showCreateFaculty by remember { mutableStateOf(false) }
    var showCreateDepartment by remember { mutableStateOf(false) }
    var showCreateCourse by remember { mutableStateOf(false) }
    var roleEditUser by remember { mutableStateOf<User?>(null) }
    var toggleConfirmUser by remember { mutableStateOf<User?>(null) }
    var pendingDelete by remember { mutableStateOf<PendingDelete?>(null) }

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

    Scaffold(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        floatingActionButton = {
            FloatingActionButton(
                shape = RectangleShape,
                containerColor = SguSurfaceTheme.colors.iconAccent,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 2.dp),
                onClick = {
                    when (selectedTab) {
                        0 -> showCreateUser = true
                        1 -> showCreateFaculty = true
                        2 -> showCreateDepartment = true
                        3 -> showCreateCourse = true
                        else -> appState.navigateTo(SguRoute.CreateAnnouncement())
                    }
                },
                modifier = Modifier.padding(bottom = LocalBottomBarHeight.current)
            ) {
                Icon(Icons.Filled.Add, contentDescription = bi("Add", "إضافة"))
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
                top = SguSpacing.md,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
        ) {
            item(key = "title") {
                Text(
                    text = bi("Admin Management", "إدارة النظام"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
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
                        bi("Notices ($noticesTotal)", "الإعلانات ($noticesTotal)")
                    ),
                    selectedIndex = selectedTab,
                    onSelected = { selectedTab = it; query = "" }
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
                            bi("Admins", "المديرون")
                        ),
                        selectedIndex = userRoleFilter,
                        onSelected = { userRoleFilter = it }
                    )
                }
            }
            item(key = "search") {
                SguSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = bi("Search...", "بحث...")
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
                                    description = bi("Tap + to create a user or pull down to refresh.", "اضغط + لإضافة مستخدم أو اسحب للتحديث.")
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
                                        contentColor = if (user.isActive) semantic.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                                    )
                                },
                                actions = {
                                    TextButton(onClick = { roleEditUser = user }) {
                                        Text(bi("Role", "الدور"), style = MaterialTheme.typography.labelMedium)
                                    }
                                    TextButton(onClick = {
                                        if (user.isActive) {
                                            toggleConfirmUser = user
                                        } else {
                                            adminViewModel.adminToggleUserActive(user.id)
                                        }
                                    }) {
                                        Text(
                                            text = if (user.isActive) bi("Suspend", "تعطيل") else bi("Enable", "تفعيل"),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                    if (user.id != uiState.currentUser.id) {
                                        IconButton(
                                            onClick = {
                                                pendingDelete = PendingDelete(
                                                    type = AdminDeleteTarget.USER,
                                                    id = user.id,
                                                    label = user.displayName(uiState.isArabic)
                                                )
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Delete,
                                                contentDescription = bi("Delete", "حذف"),
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            )
                        }
                        if (adminUiState.usersHasMore && query.isBlank()) {
                            item(key = "users_load_more") {
                                SguOutlinedButton(
                                    text = if (adminUiState.isLoadingMoreUsers) {
                                        bi("Loading more users...", "جاري تحميل المزيد...")
                                    } else {
                                        bi("Load more users", "تحميل المزيد من المستخدمين")
                                    },
                                    enabled = !adminUiState.isLoadingMoreUsers,
                                    onClick = { adminViewModel.loadMoreUsers() },
                                    modifier = Modifier.fillMaxWidth()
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
                                    description = bi("Tap + to add a faculty.", "اضغط + لإضافة كلية.")
                                )
                            }
                        }
                    } else {
                        items(filteredFaculties, key = { it.id }) { fac ->
                            SguEntityCard(
                                title = "${fac.code} — ${if (uiState.isArabic) fac.nameAr else fac.nameEn}",
                                subtitle = bi(
                                    "${fac.departmentsCount} depts • ${fac.activeCoursesCount} courses",
                                    "${fac.departmentsCount} أقسام • ${fac.activeCoursesCount} مقررات"
                                ),
                                trailing = {
                                    IconButton(
                                        onClick = {
                                            pendingDelete = PendingDelete(
                                                type = AdminDeleteTarget.FACULTY,
                                                id = fac.id,
                                                label = "${fac.code} — ${if (uiState.isArabic) fac.nameAr else fac.nameEn}"
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete", "حذف"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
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
                                    description = bi("Tap + to add a department.", "اضغط + لإضافة قسم.")
                                )
                            }
                        }
                    } else {
                        items(filteredDepartments, key = { it.id }) { dept ->
                            SguEntityCard(
                                title = "${dept.code} — ${if (uiState.isArabic) dept.nameAr else dept.nameEn}",
                                subtitle = if (uiState.isArabic) dept.facultyNameAr else dept.facultyNameEn,
                                trailing = {
                                    IconButton(
                                        onClick = {
                                            pendingDelete = PendingDelete(
                                                type = AdminDeleteTarget.DEPARTMENT,
                                                id = dept.id,
                                                label = "${dept.code} — ${if (uiState.isArabic) dept.nameAr else dept.nameEn}"
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete", "حذف"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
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
                                    description = bi("Tap + to add a course.", "اضغط + لإضافة مقرر.")
                                )
                            }
                        }
                    } else {
                        items(filteredCourses, key = { it.id }) { course ->
                            SguEntityCard(
                                title = "${course.code} — ${if (uiState.isArabic) course.nameAr else course.nameEn}",
                                subtitle = "${if (uiState.isArabic) course.departmentAr else course.departmentEn} • ${course.credits} ${bi("cr", "ساعات")}",
                                onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                                trailing = {
                                    IconButton(
                                        onClick = {
                                            pendingDelete = PendingDelete(
                                                type = AdminDeleteTarget.COURSE,
                                                id = course.id,
                                                label = course.code
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete", "حذف"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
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
                                    description = bi("Tap + to publish an announcement.", "اضغط + لنشر إعلان جديد.")
                                )
                            }
                        }
                    } else {
                        items(filteredAnnouncements, key = { it.id }) { ann ->
                            SguEntityCard(
                                title = if (uiState.isArabic) ann.titleAr else ann.titleEn,
                                subtitle = ann.timestamp,
                                onClick = { appState.navigateTo(SguRoute.AnnouncementDetail(ann.id)) },
                                trailing = {
                                    IconButton(
                                        onClick = {
                                            pendingDelete = PendingDelete(
                                                type = AdminDeleteTarget.NOTICE,
                                                id = ann.id,
                                                label = if (uiState.isArabic) ann.titleAr else ann.titleEn
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete", "حذف"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            )
                        }
                        if (commUiState.announcementsHasMore && query.isBlank()) {
                            item(key = "notices_load_more") {
                                SguOutlinedButton(
                                    text = if (commUiState.isLoadingMoreAnnouncements) {
                                        bi("Loading more notices...", "جاري تحميل المزيد...")
                                    } else {
                                        bi("Load more notices", "تحميل المزيد من الإعلانات")
                                    },
                                    enabled = !commUiState.isLoadingMoreAnnouncements,
                                    onClick = { communicationViewModel.loadMoreAnnouncements() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateUser) {
        CreateUserDialog(
            isArabic = uiState.isArabic,
            onCreate = { name, nameAr, email, phone, password, role ->
                adminViewModel.adminCreateUser(name, email, password, role, nameAr, phone)
                showCreateUser = false
            },
            onDismiss = { showCreateUser = false }
        )
    }

    roleEditUser?.let { target ->
        var selectedRole by remember(target.id) { mutableStateOf(target.role) }
        SguConfirmDialog(
            title = bi("Assign User Role", "تغيير دور المستخدم"),
            message = target.displayName(uiState.isArabic),
            confirmLabel = bi("Update Role", "تحديث الدور"),
            confirmEnabled = selectedRole != target.role,
            onConfirm = {
                adminViewModel.adminAssignUserRole(target.id, selectedRole)
                roleEditUser = null
            },
            onDismiss = { roleEditUser = null }
        ) {
            SguDropdownField(
                label = bi("Role", "الدور الوظيفي"),
                options = UserRole.entries,
                selectedOption = selectedRole,
                onOptionSelected = { selectedRole = it },
                optionLabel = { it.displayName(uiState.isArabic) }
            )
        }
    }

    toggleConfirmUser?.let { target ->
        SguConfirmDialog(
            title = bi("Suspend User", "تعطيل الحساب"),
            message = bi(
                "Are you sure you want to suspend ${target.nameEn}?",
                "هل أنت متأكد من تعطيل حساب ${target.nameAr}؟"
            ),
            confirmLabel = bi("Suspend", "تعطيل"),
            isDestructive = true,
            onConfirm = {
                adminViewModel.adminToggleUserActive(target.id)
                toggleConfirmUser = null
            },
            onDismiss = { toggleConfirmUser = null }
        )
    }

    pendingDelete?.let { del ->
        SguConfirmDialog(
            title = bi("Confirm Deletion", "تأكيد الحذف"),
            message = bi(
                "Delete \"${del.label}\"? This action cannot be undone.",
                "هل تريد حذف \"${del.label}\"؟ لا يمكن التراجع عن هذا الإجراء."
            ),
            confirmLabel = bi("Delete", "حذف"),
            isDestructive = true,
            onConfirm = {
                when (del.type) {
                    AdminDeleteTarget.USER -> adminViewModel.adminDeleteUser(del.id)
                    AdminDeleteTarget.FACULTY -> adminViewModel.adminDeleteFaculty(del.id)
                    AdminDeleteTarget.DEPARTMENT -> adminViewModel.adminDeleteDepartment(del.id)
                    AdminDeleteTarget.COURSE -> adminViewModel.adminDeleteCourse(del.id)
                    AdminDeleteTarget.NOTICE -> communicationViewModel.deleteAnnouncement(del.id)
                }
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    if (showCreateFaculty) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        SguConfirmDialog(
            title = bi("Create Faculty", "إضافة كلية"),
            confirmLabel = bi("Create", "إنشاء"),
            confirmEnabled = code.isNotBlank() && name.isNotBlank(),
            onConfirm = {
                adminViewModel.adminCreateFaculty(code.trim().uppercase(), name.trim())
                showCreateFaculty = false
            },
            onDismiss = { showCreateFaculty = false }
        ) {
            SguTextField(value = code, onValueChange = { code = it }, label = bi("Code (e.g. FCI)", "الكود (مثال: FCI)"))
            SguTextField(value = name, onValueChange = { name = it }, label = bi("Faculty Name", "اسم الكلية"))
        }
    }

    if (showCreateDepartment) {
        CreateDepartmentDialog(
            faculties = uiState.data.faculties,
            isArabic = uiState.isArabic,
            onCreate = { facultyId, code, name ->
                adminViewModel.adminCreateDepartment(facultyId, code, name)
                showCreateDepartment = false
            },
            onDismiss = { showCreateDepartment = false }
        )
    }

    if (showCreateCourse) {
        CreateCourseDialog(
            departments = uiState.data.departments,
            isArabic = uiState.isArabic,
            onCreate = { departmentId, code, title, credits ->
                adminViewModel.adminCreateCourse(departmentId, code, title, credits)
                showCreateCourse = false
            },
            onDismiss = { showCreateCourse = false }
        )
    }
}

@Composable
private fun CreateUserDialog(
    isArabic: Boolean,
    onCreate: (name: String, nameAr: String?, email: String, phone: String?, password: String, role: UserRole) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var nameAr by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.STUDENT) }

    val trimmedEmail = email.trim()
    val emailValid = trimmedEmail.contains("@") && trimmedEmail.substringAfter("@").contains(".")
    val passwordTooShort = password.isNotEmpty() && password.length < 8

    SguConfirmDialog(
        title = bi("Create User", "إضافة مستخدم"),
        confirmLabel = bi("Create", "إنشاء"),
        confirmEnabled = name.isNotBlank() && emailValid && password.length >= 8,
        onConfirm = {
            onCreate(
                name.trim(),
                nameAr.trim().takeIf { it.isNotBlank() },
                trimmedEmail,
                phone.trim().takeIf { it.isNotBlank() },
                password,
                selectedRole
            )
        },
        onDismiss = onDismiss
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SguTextField(value = name, onValueChange = { name = it }, label = bi("Full Name (EN)", "الاسم بالإنجليزية"))
            SguTextField(value = nameAr, onValueChange = { nameAr = it }, label = bi("Arabic Name (Optional)", "الاسم بالعربية (اختياري)"))
            SguTextField(
                value = email,
                onValueChange = { email = it },
                label = bi("Email", "البريد الإلكتروني"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )
            SguTextField(
                value = phone,
                onValueChange = { phone = it },
                label = bi("Phone (Optional)", "رقم الهاتف (اختياري)"),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
            )
            SguTextField(
                value = password,
                onValueChange = { password = it },
                label = bi("Password (min 8 chars)", "كلمة المرور (8 أحرف على الأقل)"),
                visualTransformation = PasswordVisualTransformation(),
                errorText = if (passwordTooShort) bi("Minimum 8 characters required", "الحد الأدنى 8 أحرف") else null
            )
            SguDropdownField(
                label = bi("Role", "الدور"),
                options = UserRole.entries,
                selectedOption = selectedRole,
                onOptionSelected = { selectedRole = it },
                optionLabel = { bi(it.displayNameEn, it.displayNameAr, isArabic) }
            )
        }
    }
}

@Composable
private fun CreateDepartmentDialog(
    faculties: List<FacultyItem>,
    isArabic: Boolean,
    onCreate: (facultyId: String, code: String, name: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedFaculty by remember { mutableStateOf(faculties.firstOrNull()) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }

    SguConfirmDialog(
        title = bi("Create Department", "إضافة قسم"),
        confirmLabel = bi("Create", "إنشاء"),
        confirmEnabled = selectedFaculty != null && code.isNotBlank() && name.isNotBlank(),
        onConfirm = { onCreate(selectedFaculty!!.id, code.trim().uppercase(), name.trim()) },
        onDismiss = onDismiss
    ) {
        SguDropdownField(
            label = bi("Faculty", "الكلية"),
            options = faculties,
            selectedOption = selectedFaculty,
            onOptionSelected = { selectedFaculty = it },
            optionLabel = { "${it.code} — ${if (isArabic) it.nameAr else it.nameEn}" },
            placeholder = bi("Create a faculty first", "أنشئ كلية أولاً"),
            enabled = faculties.isNotEmpty()
        )
        SguTextField(value = code, onValueChange = { code = it }, label = bi("Code (e.g. CS)", "الكود (مثال: CS)"))
        SguTextField(value = name, onValueChange = { name = it }, label = bi("Department Name", "اسم القسم"))
    }
}

@Composable
private fun CreateCourseDialog(
    departments: List<DepartmentItem>,
    isArabic: Boolean,
    onCreate: (departmentId: String, code: String, title: String, credits: Double) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedDepartment by remember { mutableStateOf(departments.firstOrNull()) }
    var code by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var creditsText by remember { mutableStateOf("3") }
    val parsedCredits = creditsText.toDoubleOrNull()

    SguConfirmDialog(
        title = bi("Create Course", "إضافة مقرر"),
        confirmLabel = bi("Create", "إنشاء"),
        confirmEnabled = selectedDepartment != null && code.isNotBlank() && title.isNotBlank() &&
            parsedCredits != null && parsedCredits in 1.0..12.0,
        onConfirm = { onCreate(selectedDepartment!!.id, code.trim().uppercase(), title.trim(), parsedCredits!!) },
        onDismiss = onDismiss
    ) {
        SguDropdownField(
            label = bi("Department", "القسم"),
            options = departments,
            selectedOption = selectedDepartment,
            onOptionSelected = { selectedDepartment = it },
            optionLabel = { "${it.code} — ${if (isArabic) it.nameAr else it.nameEn}" },
            placeholder = bi("Create a department first", "أنشئ قسماً أولاً"),
            enabled = departments.isNotEmpty()
        )
        SguTextField(value = code, onValueChange = { code = it }, label = bi("Code (e.g. CS201)", "الكود (مثال: CS201)"))
        SguTextField(value = title, onValueChange = { title = it }, label = bi("Course Title", "اسم المقرر"))
        SguTextField(
            value = creditsText,
            onValueChange = { creditsText = it },
            label = bi("Credit Hours (1–12)", "الساعات المعتمدة (1–12)"),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
    }
}
