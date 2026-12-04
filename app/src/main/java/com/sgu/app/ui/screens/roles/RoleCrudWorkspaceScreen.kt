package com.sgu.app.ui.screens.roles

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.AnnouncementsEventsViewModel

import com.sgu.app.feature.services.ServicesViewModel
import com.sgu.app.feature.admin.AdminViewModel

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.academic.AcademicViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Reply
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.sgu.app.ui.components.inputs.CampusTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.RequestStatus
import com.sgu.app.model.TicketStatus
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.feedback.CampusInputDialog
import com.sgu.app.ui.components.feedback.CampusFilterChipRow
import com.sgu.app.ui.components.feedback.CampusConfirmDialog
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

/**
 * Simple, backend-backed CRUD workspace for all non-student roles.
 * Replaces the 18 heavy legacy admin/instructor/staff screens with focused,
 * direct Create / Read / Update / Delete controls per role.
 */
@Composable
fun RoleCrudWorkspaceScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val role = uiState.currentUser.role
    when (role) {
        UserRole.ADMIN -> AdminSimpleCrudContent(appState, uiState, modifier)
        UserRole.TEACHING_ASSISTANT -> InstructorSimpleCrudContent(appState, uiState, modifier)
        UserRole.STAFF_STUDENT_AFFAIRS -> StudentAffairsSimpleCrudContent(appState, uiState, modifier)
        UserRole.STAFF_ACADEMIC_AFFAIRS -> AcademicAffairsSimpleCrudContent(appState, uiState, modifier)
        UserRole.STAFF_DEPT_HEAD -> DeptHeadSimpleCrudContent(appState, uiState, modifier)
        UserRole.STAFF_SUPPORT -> SupportSimpleCrudContent(appState, uiState, modifier)
        UserRole.STUDENT -> Unit
    }
}

// ----------------------------------------------------------------------------
// 1. ADMIN: Simple Users / Faculties / Announcements CRUD
// ----------------------------------------------------------------------------
@Composable
private fun AdminSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Users, 1=Faculties, 2=Announcements
    var query by remember { mutableStateOf("") }
    var showCreateUser by remember { mutableStateOf(false) }
    var showCreateFaculty by remember { mutableStateOf(false) }
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    val filteredUsers = remember(uiState.data.users, query) {
        val trimmed = query.trim()
        val q = trimmed.lowercase()
        if (q.isEmpty()) uiState.data.users
        else uiState.data.users.filter {
            it.nameEn.lowercase().contains(q) || it.nameAr.contains(trimmed) || it.email.lowercase().contains(q)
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
                onClick = {
                    when (selectedTab) {
                        0 -> showCreateUser = true
                        1 -> showCreateFaculty = true
                        else -> appState.navigateTo(CampusRoute.CreateAnnouncement())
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
                start = CampusSpacing.md,
                end = CampusSpacing.md,
                top = CampusSpacing.md,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
        ) {
            item(key = "title") {
                Text(
                    text = bi("Admin Management", "إدارة النظام"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (uiState.isOffline) {
                item(key = "offline_banner") {
                    OfflineBanner()
                }
            }
            item(key = "tabs") {
                val usersTotal = uiState.data.analyticsSummary?.totalUsers?.takeIf { it > 0 } ?: uiState.data.users.size
                val noticesTotal = uiState.data.analyticsSummary?.announcementsPublished?.takeIf { it > 0 } ?: uiState.data.announcements.size
                CampusFilterChipRow(
                    labels = listOf(
                        bi("Users ($usersTotal)", "المستخدمون ($usersTotal)"),
                        bi("Faculties (${uiState.data.faculties.size})", "الكليات (${uiState.data.faculties.size})"),
                        bi("Notices ($noticesTotal)", "الإعلانات ($noticesTotal)")
                    ),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it; query = "" }
                )
            }
            item(key = "search") {
                CampusSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = bi("Search...", "بحث...")
                )
            }

            when (selectedTab) {
                0 -> {
                    if (filteredUsers.isEmpty()) {
                        item(key = "empty_users") {
                            if (uiState.isOffline && query.isBlank()) {
                                OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            } else {
                                EmptyStateView(
                                    title = bi("No users found", "لا يوجد مستخدمون"),
                                    description = bi("Tap + to create a user or pull down to refresh.", "اضغط + لإضافة مستخدم أو اسحب للتحديث.")
                                )
                            }
                        }
                    } else {
                        items(filteredUsers, key = { it.id }) { user ->
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(CampusSpacing.md),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = user.displayName(uiState.isArabic),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${user.email} • ${bi(user.role.displayNameEn, user.role.displayNameAr)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        TextButton(onClick = { adminViewModel.adminToggleUserActive(user.id) }) {
                                            Text(
                                                text = if (user.isActive) bi("Disable", "تعطيل") else bi("Enable", "تفعيل"),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                        if (user.id != uiState.currentUser.id) {
                                            IconButton(onClick = { adminViewModel.adminDeleteUser(user.id) }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = bi("Delete", "حذف"),
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (uiState.usersHasMore && query.isBlank()) {
                            item(key = "users_load_more") {
                                CampusOutlinedButton(
                                    text = if (uiState.isLoadingMoreUsers) {
                                        bi("Loading more users...", "جاري تحميل المزيد...")
                                    } else {
                                        bi("Load more users", "تحميل المزيد من المستخدمين")
                                    },
                                    enabled = !uiState.isLoadingMoreUsers,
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
                            if (uiState.isOffline && query.isBlank()) {
                                OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            } else {
                                EmptyStateView(
                                    title = bi("No faculties found", "لا توجد كليات"),
                                    description = bi("Tap + to add a faculty.", "اضغط + لإضافة كلية.")
                                )
                            }
                        }
                    } else {
                        items(filteredFaculties, key = { it.id }) { fac ->
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(CampusSpacing.md),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${fac.code} — ${if (uiState.isArabic) fac.nameAr else fac.nameEn}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    IconButton(onClick = { adminViewModel.adminDeleteFaculty(fac.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete", "حذف"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    if (filteredAnnouncements.isEmpty()) {
                        item(key = "empty_ann") {
                            if (uiState.isOffline && query.isBlank()) {
                                OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                            } else {
                                EmptyStateView(
                                    title = bi("No announcements", "لا توجد إعلانات"),
                                    description = bi("Tap + to publish an announcement.", "اضغط + لنشر إعلان جديد.")
                                )
                            }
                        }
                    } else {
                        items(filteredAnnouncements, key = { it.id }) { ann ->
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(CampusSpacing.md),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (uiState.isArabic) ann.titleAr else ann.titleEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ann.timestamp,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { communicationViewModel.deleteAnnouncement(ann.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = bi("Delete", "حذف"),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        if (uiState.announcementsHasMore && query.isBlank()) {
                            item(key = "notices_load_more") {
                                CampusOutlinedButton(
                                    text = if (uiState.isLoadingMoreAnnouncements) {
                                        bi("Loading more notices...", "جاري تحميل المزيد...")
                                    } else {
                                        bi("Load more notices", "تحميل المزيد من الإعلانات")
                                    },
                                    enabled = !uiState.isLoadingMoreAnnouncements,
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
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.STUDENT) }
        CampusConfirmDialog(
            title = bi("Create User", "إضافة مستخدم"),
            confirmLabel = bi("Create", "إنشاء"),
            confirmEnabled = name.isNotBlank() && email.contains("@") && password.length >= 6,
            onConfirm = {
                adminViewModel.adminCreateUser(name.trim(), email.trim(), password, role)
                showCreateUser = false
            },
            onDismiss = { showCreateUser = false }
        ) {
                    CampusTextField(value = name, onValueChange = { name = it }, label = bi("Full Name", "الاسم الكامل"), singleLine = true)
                    CampusTextField(value = email, onValueChange = { email = it }, label = bi("Email", "البريد الإلكتروني"), singleLine = true)
                    CampusTextField(value = password, onValueChange = { password = it }, label = bi("Password (min 8)", "كلمة المرور (8 أحرف+)"), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(UserRole.STUDENT, UserRole.TEACHING_ASSISTANT, UserRole.STAFF_STUDENT_AFFAIRS).forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                border = null,
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                label = { Text(bi(r.displayNameEn.take(8), r.displayNameAr.take(8)), maxLines = 1) }
                            )
                        }
                    }
        }
    }

    if (showCreateFaculty) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        CampusConfirmDialog(
            title = bi("Create Faculty", "إضافة كلية"),
            confirmLabel = bi("Create", "إنشاء"),
            confirmEnabled = code.isNotBlank() && name.isNotBlank(),
            onConfirm = {
                adminViewModel.adminCreateFaculty(code.trim().uppercase(), name.trim())
                showCreateFaculty = false
            },
            onDismiss = { showCreateFaculty = false }
        ) {
            CampusTextField(value = code, onValueChange = { code = it }, label = bi("Code (e.g. FCI)", "الكود (مثال: FCI)"), singleLine = true)
            CampusTextField(value = name, onValueChange = { name = it }, label = bi("Faculty Name", "اسم الكلية"), singleLine = true)
        }
    }
}

// ----------------------------------------------------------------------------
// 2. INSTRUCTOR / TA: Simple Courses & Grades CRUD
// ----------------------------------------------------------------------------
@Composable
private fun InstructorSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    var showAddGrade by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddGrade = true },
                modifier = Modifier.padding(bottom = LocalBottomBarHeight.current)
            ) {
                Icon(Icons.Filled.Add, contentDescription = bi("Add grade", "إضافة درجة"))
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = CampusSpacing.md,
                end = CampusSpacing.md,
                top = CampusSpacing.md,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
        ) {
            item(key = "title") {
                Text(
                    text = bi("Courses & Grades", "المقررات والدرجات"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (uiState.isOffline) {
                item(key = "offline_banner") {
                    OfflineBanner()
                }
            }
            if (uiState.data.studentGradeRows.isEmpty()) {
                item(key = "empty_grades") {
                    if (uiState.isOffline) {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    } else {
                        EmptyStateView(
                            title = bi("No grade records yet", "لا توجد سجلات درجات حالياً"),
                            description = bi("Tap + to add a grade or pull down to refresh.", "اضغط + لإضافة درجة أو اسحب للتحديث.")
                        )
                    }
                }
            } else {
                items(uiState.data.studentGradeRows, key = { it.id }) { row ->
                    CampusCard(variant = CampusCardVariant.Outlined) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(CampusSpacing.md),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${row.totalScore.toInt()}/${row.maxScore.toInt()} (${row.letterGrade}) • ${bi(row.status.labelEn, row.status.labelAr)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (row.status == GradeStatus.DRAFT) {
                                TextButton(onClick = { academicViewModel.submitGradeForApproval(row.id) }) {
                                    Text(bi("Submit", "إرسال"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddGrade) {
        var courseId by remember { mutableStateOf(uiState.data.courses.firstOrNull()?.id.orEmpty()) }
        var studentId by remember { mutableStateOf("") }
        var scoreText by remember { mutableStateOf("") }
        val parsed = scoreText.toDoubleOrNull()
        CampusConfirmDialog(
            title = bi("Record Grade", "رصد درجة"),
            confirmLabel = bi("Save", "حفظ"),
            confirmEnabled = courseId.isNotBlank() && studentId.isNotBlank() && parsed != null && parsed in 0.0..100.0,
            onConfirm = {
                academicViewModel.createGrade(courseId.trim(), studentId.trim(), parsed!!)
                showAddGrade = false
            },
            onDismiss = { showAddGrade = false }
        ) {
            CampusTextField(value = courseId, onValueChange = { courseId = it }, label = bi("Course ID", "رقم المقرر"), singleLine = true)
            CampusTextField(value = studentId, onValueChange = { studentId = it }, label = bi("Student ID", "رقم الطالب"), singleLine = true)
            CampusTextField(value = scoreText, onValueChange = { scoreText = it }, label = bi("Score (0–100)", "الدرجة (0–100)"), singleLine = true)
        }
    }
}

// ----------------------------------------------------------------------------
// 3. STUDENT AFFAIRS: Requests & Complaints Status CRUD
// ----------------------------------------------------------------------------
@Composable
private fun StudentAffairsSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Requests, 1=Complaints
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = CampusSpacing.md,
            end = CampusSpacing.md,
            top = CampusSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Student Affairs Queue", "طلبات وشكاوى الطلاب"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        item(key = "tabs") {
            CampusFilterChipRow(
                labels = listOf(
                    bi("Requests (${uiState.data.adminRequests.size})", "الطلبات (${uiState.data.adminRequests.size})"),
                    bi("Complaints (${uiState.data.complaints.size})", "الشكاوى (${uiState.data.complaints.size})")
                ),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it }
            )
        }
        if (selectedTab == 0) {
            if (uiState.data.adminRequests.isEmpty()) {
                item(key = "empty_req") {
                    if (uiState.isOffline) {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    } else {
                        EmptyStateView(
                            title = bi("No requests", "لا توجد طلبات"),
                            description = bi("Pull down to refresh requests.", "اسحب لتحت لتحديث الطلبات.")
                        )
                    }
                }
            } else {
                items(uiState.data.adminRequests, key = { it.id }) { req ->
                    CampusCard(variant = CampusCardVariant.Outlined) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(CampusSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (uiState.isArabic) req.titleAr else req.titleEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                CampusTagChip(text = bi(req.status.labelEn, req.status.labelAr))
                            }
                            Text(
                                text = if (uiState.isArabic) req.requesterNameAr else req.requesterNameEn,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                                if (req.status == RequestStatus.PENDING || req.status == RequestStatus.IN_REVIEW) {
                                    TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.APPROVED) }) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" " + bi("Approve", "قبول"))
                                    }
                                    TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.REJECTED) }) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" " + bi("Reject", "رفض"))
                                    }
                                } else if (req.status == RequestStatus.APPROVED) {
                                    TextButton(onClick = { servicesViewModel.updateRequestStatus(req.id, RequestStatus.COMPLETED) }) {
                                        Text(bi("Mark Completed", "إكمال الطلب"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            if (uiState.data.complaints.isEmpty()) {
                item(key = "empty_comp") {
                    if (uiState.isOffline) {
                        OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                    } else {
                        EmptyStateView(
                            title = bi("No complaints", "لا توجد شكاوى"),
                            description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                        )
                    }
                }
            } else {
                items(uiState.data.complaints, key = { it.id }) { comp ->
                    CampusCard(variant = CampusCardVariant.Outlined) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(CampusSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (uiState.isArabic) comp.subjectAr else comp.subjectEn,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                CampusTagChip(text = bi(comp.status.labelEn, comp.status.labelAr))
                            }
                            if (comp.status != RequestStatus.COMPLETED && comp.status != RequestStatus.REJECTED) {
                                Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                                    TextButton(onClick = { servicesViewModel.updateComplaintStatus(comp.id, RequestStatus.COMPLETED, null) }) {
                                        Text(bi("Resolve", "تم الحل"))
                                    }
                                    TextButton(onClick = { servicesViewModel.updateComplaintStatus(comp.id, RequestStatus.REJECTED, null) }) {
                                        Text(bi("Reject", "رفض"))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------
// 4. ACADEMIC AFFAIRS: Publish Approved Grades
// ----------------------------------------------------------------------------
@Composable
private fun AcademicAffairsSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    val publishable = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows.filter { it.status == GradeStatus.APPROVED || it.status == GradeStatus.PUBLISHED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = CampusSpacing.md,
            end = CampusSpacing.md,
            top = CampusSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Grade Publishing", "نشر الدرجات"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        if (publishable.isEmpty()) {
            item(key = "empty_pub") {
                if (uiState.isOffline) {
                    OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                } else {
                    EmptyStateView(
                        title = bi("No grades ready to publish", "لا توجد درجات جاهزة للنشر"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(publishable, key = { it.id }) { row ->
                CampusCard(variant = CampusCardVariant.Outlined) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CampusSpacing.md),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${row.totalScore.toInt()} (${row.letterGrade}) • ${bi(row.status.labelEn, row.status.labelAr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (row.status == GradeStatus.APPROVED) {
                            TextButton(onClick = { academicViewModel.publishGrade(row.id) }) {
                                Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" " + bi("Publish", "نشر"))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------
// 5. DEPT HEAD: Approve or Return Submitted Grades
// ----------------------------------------------------------------------------
@Composable
private fun DeptHeadSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    val queue = remember(uiState.data.studentGradeRows) {
        uiState.data.studentGradeRows.filter { it.status == GradeStatus.SUBMITTED || it.status == GradeStatus.APPROVED }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = CampusSpacing.md,
            end = CampusSpacing.md,
            top = CampusSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Grade Approvals", "اعتماد الدرجات"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        if (queue.isEmpty()) {
            item(key = "empty_app") {
                if (uiState.isOffline) {
                    OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                } else {
                    EmptyStateView(
                        title = bi("No pending grade approvals", "لا توجد درجات بانتظار الاعتماد"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(queue, key = { it.id }) { row ->
                CampusCard(variant = CampusCardVariant.Outlined) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CampusSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)
                    ) {
                        Text(
                            text = "${row.courseCode} • ${if (uiState.isArabic) row.studentNameAr else row.studentNameEn}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${row.totalScore.toInt()} (${row.letterGrade}) • ${bi(row.status.labelEn, row.status.labelAr)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (row.status == GradeStatus.SUBMITTED) {
                            Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                                TextButton(onClick = { academicViewModel.approveGrade(row.id) }) {
                                    Text(bi("Approve", "اعتماد"))
                                }
                                TextButton(onClick = { academicViewModel.rejectGradeToDraft(row.id, "Returned for review") }) {
                                    Text(bi("Return", "إرجاع"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------------------
// 6. SUPPORT AGENT: Support Tickets Reply & Status CRUD
// ----------------------------------------------------------------------------
@Composable
private fun SupportSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    var replyTicketId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(
            start = CampusSpacing.md,
            end = CampusSpacing.md,
            top = CampusSpacing.md,
            bottom = bottomPadding
        ),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        item(key = "title") {
            Text(
                text = bi("Support Tickets", "تذاكر الدعم الفني"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        if (uiState.isOffline) {
            item(key = "offline_banner") {
                OfflineBanner()
            }
        }
        if (uiState.data.supportTickets.isEmpty()) {
            item(key = "empty_tkt") {
                if (uiState.isOffline) {
                    OfflineStateView(onRetry = { appState.refreshCurrentScreen() })
                } else {
                    EmptyStateView(
                        title = bi("No support tickets", "لا توجد تذاكر دعم"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
                }
            }
        } else {
            items(uiState.data.supportTickets, key = { it.id }) { ticket ->
                CampusCard(variant = CampusCardVariant.Outlined) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CampusSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (uiState.isArabic) ticket.subjectAr else ticket.subjectEn,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            CampusTagChip(text = bi(ticket.status.labelEn, ticket.status.labelAr))
                        }
                        Text(
                            text = if (uiState.isArabic) ticket.requesterNameAr else ticket.requesterNameEn,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                            TextButton(onClick = { replyTicketId = ticket.id }) {
                                Icon(Icons.Filled.Reply, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(" " + bi("Reply", "رد"))
                            }
                            if (ticket.status == TicketStatus.OPEN) {
                                TextButton(onClick = { servicesViewModel.updateTicketStatus(ticket.id, TicketStatus.IN_PROGRESS) }) {
                                    Text(bi("In Progress", "قيد المعالجة"))
                                }
                            }
                            if (ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED) {
                                TextButton(onClick = { servicesViewModel.updateTicketStatus(ticket.id, TicketStatus.RESOLVED) }) {
                                    Text(bi("Resolve", "تم الحل"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    replyTicketId?.let { tid ->
        var replyText by remember { mutableStateOf("") }
        CampusInputDialog(
            title = bi("Reply to Ticket", "الرد على التذكرة"),
            value = replyText,
            onValueChange = { replyText = it },
            label = bi("Your reply", "اكتب ردك"),
            confirmLabel = bi("Send", "إرسال"),
            onConfirm = {
                servicesViewModel.replyToSupportTicket(tid, replyText.trim())
                replyTicketId = null
            },
            onDismiss = { replyTicketId = null }
        )
    }
}
