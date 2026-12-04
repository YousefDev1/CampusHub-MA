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
import com.sgu.app.ui.components.inputs.SguTextField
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
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.buttons.SguPrimaryButton
import com.sgu.app.ui.components.cards.SguSurfaceCard
import com.sgu.app.ui.components.cards.SguCardVariant
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.feedback.SguInputDialog
import com.sgu.app.ui.components.inputs.SguFilterChipRow
import com.sgu.app.ui.components.feedback.SguConfirmDialog
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.inputs.SguSearchBar
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

/**
 * Simple, backend-backed CRUD workspace for all non-student roles.
 * Replaces the 18 heavy legacy admin/instructor/staff screens with focused,
 * direct Create / Read / Update / Delete controls per role.
 */
@Composable
fun RoleCrudWorkspaceScreen(
    appState: SguAppState,
    uiState: SguUiState,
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
    appState: SguAppState,
    uiState: SguUiState,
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
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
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
                item(key = "offline_banner") {
                    OfflineBanner()
                }
            }
            item(key = "tabs") {
                val usersTotal = uiState.data.analyticsSummary?.totalUsers?.takeIf { it > 0 } ?: uiState.data.users.size
                val noticesTotal = uiState.data.analyticsSummary?.announcementsPublished?.takeIf { it > 0 } ?: uiState.data.announcements.size
                SguFilterChipRow(
                    options = listOf(
                        bi("Users ($usersTotal)", "المستخدمون ($usersTotal)"),
                        bi("Faculties (${uiState.data.faculties.size})", "الكليات (${uiState.data.faculties.size})"),
                        bi("Notices ($noticesTotal)", "الإعلانات ($noticesTotal)")
                    ),
                    selectedIndex = selectedTab,
                    onSelected = { selectedTab = it; query = "" }
                )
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
                            SguSurfaceCard(variant = SguCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(SguSpacing.md),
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
                                SguOutlinedButton(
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
                            SguSurfaceCard(variant = SguCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(SguSpacing.md),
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
                            SguSurfaceCard(variant = SguCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(SguSpacing.md),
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
                                SguOutlinedButton(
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
        SguConfirmDialog(
            title = bi("Create User", "إضافة مستخدم"),
            confirmLabel = bi("Create", "إنشاء"),
            confirmEnabled = name.isNotBlank() && email.contains("@") && password.length >= 6,
            onConfirm = {
                adminViewModel.adminCreateUser(name.trim(), email.trim(), password, role)
                showCreateUser = false
            },
            onDismiss = { showCreateUser = false }
        ) {
                    SguTextField(value = name, onValueChange = { name = it }, label = bi("Full Name", "الاسم الكامل"), singleLine = true)
                    SguTextField(value = email, onValueChange = { email = it }, label = bi("Email", "البريد الإلكتروني"), singleLine = true)
                    SguTextField(value = password, onValueChange = { password = it }, label = bi("Password (min 8)", "كلمة المرور (8 أحرف+)"), singleLine = true)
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
            SguTextField(value = code, onValueChange = { code = it }, label = bi("Code (e.g. FCI)", "الكود (مثال: FCI)"), singleLine = true)
            SguTextField(value = name, onValueChange = { name = it }, label = bi("Faculty Name", "اسم الكلية"), singleLine = true)
        }
    }
}

// ----------------------------------------------------------------------------
// 2. INSTRUCTOR / TA: Simple Courses & Grades CRUD
// ----------------------------------------------------------------------------
@Composable
private fun InstructorSimpleCrudContent(
    appState: SguAppState,
    uiState: SguUiState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
    servicesViewModel: ServicesViewModel = viewModel(),
    adminViewModel: AdminViewModel = viewModel(),
    communicationViewModel: AnnouncementsEventsViewModel = viewModel()
) {
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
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
                start = SguSpacing.md,
                end = SguSpacing.md,
                top = SguSpacing.md,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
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
                    SguSurfaceCard(variant = SguCardVariant.Outlined) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(SguSpacing.md),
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
        SguConfirmDialog(
            title = bi("Record Grade", "رصد درجة"),
            confirmLabel = bi("Save", "حفظ"),
            confirmEnabled = courseId.isNotBlank() && studentId.isNotBlank() && parsed != null && parsed in 0.0..100.0,
            onConfirm = {
                academicViewModel.createGrade(courseId.trim(), studentId.trim(), parsed!!)
                showAddGrade = false
            },
            onDismiss = { showAddGrade = false }
        ) {
            SguTextField(value = courseId, onValueChange = { courseId = it }, label = bi("Course ID", "رقم المقرر"), singleLine = true)
            SguTextField(value = studentId, onValueChange = { studentId = it }, label = bi("Student ID", "رقم الطالب"), singleLine = true)
            SguTextField(value = scoreText, onValueChange = { scoreText = it }, label = bi("Score (0–100)", "الدرجة (0–100)"), singleLine = true)
        }
    }
}

// ----------------------------------------------------------------------------
// 3. STUDENT AFFAIRS: Requests & Complaints Status CRUD
// ----------------------------------------------------------------------------
