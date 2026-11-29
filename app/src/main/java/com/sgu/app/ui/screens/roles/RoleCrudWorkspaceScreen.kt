package com.sgu.app.ui.screens.roles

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.sgu.app.ui.components.feedback.EmptyStateView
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
    modifier: Modifier = Modifier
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
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Users, 1=Faculties, 2=Announcements
    var query by remember { mutableStateOf("") }
    var showCreateUser by remember { mutableStateOf(false) }
    var showCreateFaculty by remember { mutableStateOf(false) }
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl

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
            item(key = "tabs") {
                Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; query = "" },
                        label = { Text(bi("Users (${uiState.data.users.size})", "المستخدمون (${uiState.data.users.size})")) }
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; query = "" },
                        label = { Text(bi("Faculties (${uiState.data.faculties.size})", "الكليات (${uiState.data.faculties.size})")) }
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2; query = "" },
                        label = { Text(bi("Notices (${uiState.data.announcements.size})", "الإعلانات (${uiState.data.announcements.size})")) }
                    )
                }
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
                    val filtered = uiState.data.users.filter {
                        val q = query.trim().lowercase()
                        q.isEmpty() || it.nameEn.lowercase().contains(q) || it.nameAr.contains(query.trim()) || it.email.lowercase().contains(q)
                    }
                    if (filtered.isEmpty()) {
                        item(key = "empty_users") {
                            EmptyStateView(
                                title = bi("No users found", "لا يوجد مستخدمون"),
                                description = bi("Tap + to create a user or pull down to refresh.", "اضغط + لإضافة مستخدم أو اسحب للتحديث.")
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { user ->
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
                                        TextButton(onClick = { appState.adminToggleUserActive(user.id) }) {
                                            Text(
                                                text = if (user.isActive) bi("Disable", "تعطيل") else bi("Enable", "تفعيل"),
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                        if (user.id != uiState.currentUser.id) {
                                            IconButton(onClick = { appState.adminDeleteUser(user.id) }) {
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
                    }
                }
                1 -> {
                    val filtered = uiState.data.faculties.filter {
                        val q = query.trim().lowercase()
                        q.isEmpty() || it.nameEn.lowercase().contains(q) || it.nameAr.contains(query.trim()) || it.code.lowercase().contains(q)
                    }
                    if (filtered.isEmpty()) {
                        item(key = "empty_fac") {
                            EmptyStateView(
                                title = bi("No faculties found", "لا توجد كليات"),
                                description = bi("Tap + to add a faculty.", "اضغط + لإضافة كلية.")
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { fac ->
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
                                    IconButton(onClick = { appState.adminDeleteFaculty(fac.id) }) {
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
                    val filtered = uiState.data.announcements.filter {
                        val q = query.trim().lowercase()
                        q.isEmpty() || it.titleEn.lowercase().contains(q) || it.titleAr.contains(query.trim())
                    }
                    if (filtered.isEmpty()) {
                        item(key = "empty_ann") {
                            EmptyStateView(
                                title = bi("No announcements", "لا توجد إعلانات"),
                                description = bi("Tap + to publish an announcement.", "اضغط + لنشر إعلان جديد.")
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { ann ->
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
                                    IconButton(onClick = { appState.deleteAnnouncement(ann.id) }) {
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
            }
        }
    }

    if (showCreateUser) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(UserRole.STUDENT) }
        AlertDialog(
            onDismissRequest = { showCreateUser = false },
            title = { Text(bi("Create User", "إضافة مستخدم")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(bi("Full Name", "الاسم الكامل")) }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(bi("Email", "البريد الإلكتروني")) }, singleLine = true)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text(bi("Password (min 8)", "كلمة المرور (8 أحرف+)")) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(UserRole.STUDENT, UserRole.TEACHING_ASSISTANT, UserRole.STAFF_STUDENT_AFFAIRS).forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(bi(r.displayNameEn.take(8), r.displayNameAr.take(8)), maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && email.contains("@") && password.length >= 6,
                    onClick = {
                        appState.adminCreateUser(name.trim(), email.trim(), password, role)
                        showCreateUser = false
                    }
                ) { Text(bi("Create", "إنشاء")) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateUser = false }) { Text(bi("Cancel", "إلغاء")) }
            }
        )
    }

    if (showCreateFaculty) {
        var code by remember { mutableStateOf("") }
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFaculty = false },
            title = { Text(bi("Create Faculty", "إضافة كلية")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text(bi("Code (e.g. FCI)", "الكود (مثال: FCI)")) }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(bi("Faculty Name", "اسم الكلية")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = code.isNotBlank() && name.isNotBlank(),
                    onClick = {
                        appState.adminCreateFaculty(code.trim().uppercase(), name.trim())
                        showCreateFaculty = false
                    }
                ) { Text(bi("Create", "إنشاء")) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFaculty = false }) { Text(bi("Cancel", "إلغاء")) }
            }
        )
    }
}

// ----------------------------------------------------------------------------
// 2. INSTRUCTOR / TA: Simple Courses & Grades CRUD
// ----------------------------------------------------------------------------
@Composable
private fun InstructorSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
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
            if (uiState.data.studentGradeRows.isEmpty()) {
                item(key = "empty_grades") {
                    EmptyStateView(
                        title = bi("No grade records yet", "لا توجد سجلات درجات حالياً"),
                        description = bi("Tap + to add a grade or pull down to refresh.", "اضغط + لإضافة درجة أو اسحب للتحديث.")
                    )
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
                                TextButton(onClick = { appState.submitGradeForApproval(row.id) }) {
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
        AlertDialog(
            onDismissRequest = { showAddGrade = false },
            title = { Text(bi("Record Grade", "رصد درجة")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                    OutlinedTextField(value = courseId, onValueChange = { courseId = it }, label = { Text(bi("Course ID", "رقم المقرر")) }, singleLine = true)
                    OutlinedTextField(value = studentId, onValueChange = { studentId = it }, label = { Text(bi("Student ID", "رقم الطالب")) }, singleLine = true)
                    OutlinedTextField(value = scoreText, onValueChange = { scoreText = it }, label = { Text(bi("Score (0–100)", "الدرجة (0–100)")) }, singleLine = true)
                }
            },
            confirmButton = {
                val parsed = scoreText.toDoubleOrNull()
                TextButton(
                    enabled = courseId.isNotBlank() && studentId.isNotBlank() && parsed != null && parsed in 0.0..100.0,
                    onClick = {
                        appState.createGrade(courseId.trim(), studentId.trim(), parsed!!)
                        showAddGrade = false
                    }
                ) { Text(bi("Save", "حفظ")) }
            },
            dismissButton = {
                TextButton(onClick = { showAddGrade = false }) { Text(bi("Cancel", "إلغاء")) }
            }
        )
    }
}

// ----------------------------------------------------------------------------
// 3. STUDENT AFFAIRS: Requests & Complaints Status CRUD
// ----------------------------------------------------------------------------
@Composable
private fun StudentAffairsSimpleCrudContent(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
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
        item(key = "tabs") {
            Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text(bi("Requests (${uiState.data.adminRequests.size})", "الطلبات (${uiState.data.adminRequests.size})")) }
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text(bi("Complaints (${uiState.data.complaints.size})", "الشكاوى (${uiState.data.complaints.size})")) }
                )
            }
        }
        if (selectedTab == 0) {
            if (uiState.data.adminRequests.isEmpty()) {
                item(key = "empty_req") {
                    EmptyStateView(
                        title = bi("No requests", "لا توجد طلبات"),
                        description = bi("Pull down to refresh requests.", "اسحب لتحت لتحديث الطلبات.")
                    )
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
                                    TextButton(onClick = { appState.updateRequestStatus(req.id, RequestStatus.APPROVED) }) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" " + bi("Approve", "قبول"))
                                    }
                                    TextButton(onClick = { appState.updateRequestStatus(req.id, RequestStatus.REJECTED) }) {
                                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(" " + bi("Reject", "رفض"))
                                    }
                                } else if (req.status == RequestStatus.APPROVED) {
                                    TextButton(onClick = { appState.updateRequestStatus(req.id, RequestStatus.COMPLETED) }) {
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
                    EmptyStateView(
                        title = bi("No complaints", "لا توجد شكاوى"),
                        description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                    )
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
                                    TextButton(onClick = { appState.updateComplaintStatus(comp.id, RequestStatus.COMPLETED, null) }) {
                                        Text(bi("Resolve", "تم الحل"))
                                    }
                                    TextButton(onClick = { appState.updateComplaintStatus(comp.id, RequestStatus.REJECTED, null) }) {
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
    modifier: Modifier = Modifier
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    val publishable = uiState.data.studentGradeRows.filter { it.status == GradeStatus.APPROVED || it.status == GradeStatus.PUBLISHED }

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
        if (publishable.isEmpty()) {
            item(key = "empty_pub") {
                EmptyStateView(
                    title = bi("No grades ready to publish", "لا توجد درجات جاهزة للنشر"),
                    description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                )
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
                            TextButton(onClick = { appState.publishGrade(row.id) }) {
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
    modifier: Modifier = Modifier
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    val queue = uiState.data.studentGradeRows.filter { it.status == GradeStatus.SUBMITTED || it.status == GradeStatus.APPROVED }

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
        if (queue.isEmpty()) {
            item(key = "empty_app") {
                EmptyStateView(
                    title = bi("No pending grade approvals", "لا توجد درجات بانتظار الاعتماد"),
                    description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                )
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
                                TextButton(onClick = { appState.approveGrade(row.id) }) {
                                    Text(bi("Approve", "اعتماد"))
                                }
                                TextButton(onClick = { appState.rejectGradeToDraft(row.id, "Returned for review") }) {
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
    modifier: Modifier = Modifier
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
        if (uiState.data.supportTickets.isEmpty()) {
            item(key = "empty_tkt") {
                EmptyStateView(
                    title = bi("No support tickets", "لا توجد تذاكر دعم"),
                    description = bi("Pull down to refresh.", "اسحب لتحت للتحديث.")
                )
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
                                TextButton(onClick = { appState.updateTicketStatus(ticket.id, TicketStatus.IN_PROGRESS) }) {
                                    Text(bi("In Progress", "قيد المعالجة"))
                                }
                            }
                            if (ticket.status != TicketStatus.RESOLVED && ticket.status != TicketStatus.CLOSED) {
                                TextButton(onClick = { appState.updateTicketStatus(ticket.id, TicketStatus.RESOLVED) }) {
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
        AlertDialog(
            onDismissRequest = { replyTicketId = null },
            title = { Text(bi("Reply to Ticket", "الرد على التذكرة")) },
            text = {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    label = { Text(bi("Your reply", "اكتب ردك")) },
                    minLines = 2
                )
            },
            confirmButton = {
                TextButton(
                    enabled = replyText.isNotBlank(),
                    onClick = {
                        appState.replyToSupportTicket(tid, replyText.trim())
                        replyTicketId = null
                    }
                ) { Text(bi("Send", "إرسال")) }
            },
            dismissButton = {
                TextButton(onClick = { replyTicketId = null }) { Text(bi("Cancel", "إلغاء")) }
            }
        )
    }
}
