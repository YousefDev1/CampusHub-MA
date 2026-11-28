package com.sgu.app.ui.screens.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusDestructiveButton
import com.sgu.app.ui.components.inputs.CampusDropdownField
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.navigation.CampusModalBottomSheet
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.feedback.SearchNoResultsView
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTextStyles
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

/**
 * Module N / P – User Management Directory:
 * Searchable, role-filterable list, Create User modal, Edit/Change Role, Activate/Suspend, Delete User confirmation.
 */
@Composable
fun UserManagementScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var roleFilterIndex by remember { mutableIntStateOf(0) }
    var statusFilterIndex by remember { mutableIntStateOf(0) }
    var showCreateUserSheet by remember { mutableStateOf(false) }
    var editRoleTarget by remember { mutableStateOf<User?>(null) }
    var deleteUserTarget by remember { mutableStateOf<User?>(null) }

    val roleOptions = remember(uiState.isArabic) {
        listOf(bi("All roles", "جميع الأدوار", uiState.isArabic)) +
            UserRole.entries.map { it.displayName(uiState.isArabic) }
    }
    val statusOptions = listOf(
        bi("All", "الكل"),
        bi("Active", "نشط"),
        bi("Suspended", "موقوف")
    )

    val users = uiState.data.users
    val filteredUsers = remember(users, searchQuery, roleFilterIndex, statusFilterIndex) {
        val selectedRole = if (roleFilterIndex == 0) null else UserRole.entries.getOrNull(roleFilterIndex - 1)
        users.filter { user ->
            val matchesQuery = searchQuery.isBlank() ||
                user.nameEn.contains(searchQuery, ignoreCase = true) ||
                user.nameAr.contains(searchQuery, ignoreCase = true) ||
                user.email.contains(searchQuery, ignoreCase = true) ||
                user.universityId.contains(searchQuery, ignoreCase = true) ||
                user.departmentEn.contains(searchQuery, ignoreCase = true)
            val matchesRole = selectedRole == null || user.role == selectedRole
            val matchesStatus = when (statusFilterIndex) {
                1 -> user.isActive
                2 -> !user.isActive
                else -> true
            }
            matchesQuery && matchesRole && matchesStatus
        }
    }

    AdminRoleGuard(
        title = bi("User management", "إدارة المستخدمين"),
        subtitle = bi("${users.size} institutional accounts", "${users.size} حساب جامعي"),
        appState = appState,
        uiState = uiState,
        showBack = uiState.backStack.size > 1,
        actions = {
            IconButton(
                onClick = { showCreateUserSheet = true },
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PersonAdd,
                    contentDescription = bi("Create user account", "إنشاء حساب مستخدم")
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateUserSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(
                    imageVector = Icons.Filled.PersonAdd,
                    contentDescription = bi("Create user", "إنشاء مستخدم")
                )
            }
        }
    ) { contentModifier ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && users.isEmpty(),
            isOffline = uiState.isOffline && users.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = users.isEmpty(),
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No users found", "لا يوجد مستخدمون"),
            emptyDescription = bi(
                "Create a new institutional account to grant access.",
                "أنشئ حساباً جامعياً جديداً لمنح صلاحية الدخول."
            ),
            onRetry = { appState.refreshFromBackend() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.screenVertical,
                    bottom = 84.dp + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Summary Strip
                item {
                    val activeCount = users.count { it.isActive }
                    val suspendedCount = users.count { !it.isActive }
                    GlassCard(
                        intensity = GlassIntensity.Hero,
                        accentGlow = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            UserSummaryMetric(bi("Total", "الإجمالي"), users.size.toString())
                            UserSummaryMetric(bi("Active", "نشط"), activeCount.toString())
                            UserSummaryMetric(bi("Suspended", "موقوف"), suspendedCount.toString())
                            UserSummaryMetric(
                                bi("2FA enabled", "تحقق بخطوتين"),
                                users.count { it.twoFactorEnabled }.toString()
                            )
                        }
                    }
                }

                // Search & Filters
                item {
                    CampusSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = bi("Search name, email, ID, or department...", "ابحث بالاسم أو البريد أو الرقم الجامعي...")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CampusFilterChipRow(
                        options = roleOptions,
                        selectedIndex = roleFilterIndex,
                        onSelected = { roleFilterIndex = it }
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    CampusFilterChipRow(
                        options = statusOptions,
                        selectedIndex = statusFilterIndex,
                        onSelected = { statusFilterIndex = it }
                    )
                }

                if (filteredUsers.isEmpty()) {
                    item {
                        SearchNoResultsView(
                            query = searchQuery.ifBlank { roleOptions[roleFilterIndex] },
                            onClearSearch = {
                                searchQuery = ""
                                roleFilterIndex = 0
                                statusFilterIndex = 0
                            }
                        )
                    }
                } else {
                    items(filteredUsers, key = { it.id }) { user ->
                        val isSelf = user.id == uiState.currentUser.id
                        AdminUserRowCard(
                            user = user,
                            isArabic = uiState.isArabic,
                            isSelf = isSelf,
                            onInspect = { appState.navigateTo(CampusRoute.UserDetailAdmin(user.id)) },
                            onChangeRole = { editRoleTarget = user },
                            onToggleActive = { appState.adminToggleUserActive(user.id) },
                            onDelete = { deleteUserTarget = user }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(72.dp)) }
            }
        }
    }

    if (showCreateUserSheet) {
        CreateUserModalSheet(
            uiState = uiState,
            onDismiss = { showCreateUserSheet = false },
            onCreate = { name, email, password, role ->
                appState.adminCreateUser(
                    name = name,
                    email = email,
                    password = password,
                    role = role
                ) { created ->
                    if (created != null) {
                        showCreateUserSheet = false
                    }
                }
            }
        )
    }

    editRoleTarget?.let { target ->
        ChangeUserRoleModalSheet(
            user = target,
            isArabic = uiState.isArabic,
            onDismiss = { editRoleTarget = null },
            onSaveRole = { newRole ->
                appState.adminUpdateUserRole(target.id, newRole)
                editRoleTarget = null
            }
        )
    }

    deleteUserTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Delete user account?", "حذف حساب المستخدم؟"),
            message = bi(
                "Permanently remove ${target.nameEn} (${target.universityId}) from SGU. This action is logged in the audit trail and cannot be undone.",
                "سيتم حذف حساب ${target.nameAr} (${target.universityId}) نهائياً من منصة الجامعة وتوثيق الإجراء في سجل التدقيق."
            ),
            confirmLabel = bi("Delete user", "حذف المستخدم"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.adminDeleteUser(target.id)
                deleteUserTarget = null
            },
            onDismiss = { deleteUserTarget = null }
        )
    }
}

@Composable
private fun UserSummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = CampusTextStyles.tabularMetric,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AdminUserRowCard(
    user: User,
    isArabic: Boolean,
    isSelf: Boolean,
    onInspect: () -> Unit,
    onChangeRole: () -> Unit,
    onToggleActive: () -> Unit,
    onDelete: () -> Unit
) {
    CampusCard(
        variant = CampusCardVariant.Outlined,
        onClick = onInspect
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampusAvatar(
                initials = user.avatarInitials,
                size = 44.dp,
                isOnline = user.isActive,
                avatarRes = user.avatarRes,
                avatarPath = user.avatarLocalPath,
                avatarUrl = user.avatarUrl
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(user.nameEn, user.nameAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${user.universityId} · ${user.email}",
                    style = CampusTextStyles.tabularLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            UserAccountStatusBadge(isActive = user.isActive)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusTagChip(text = user.role.displayName(isArabic))
            Text(
                text = bi(user.departmentEn, user.departmentAr),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusOutlinedButton(
                text = bi("Change role", "تغيير الدور"),
                onClick = onChangeRole,
                modifier = Modifier.weight(1f)
            )
            CampusOutlinedButton(
                text = if (user.isActive) bi("Suspend", "إيقاف") else bi("Activate", "تفعيل"),
                onClick = onToggleActive,
                enabled = !isSelf,
                modifier = Modifier.weight(0.9f)
            )
            IconButton(
                onClick = onDelete,
                enabled = !isSelf,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = bi("Delete ${user.nameEn}", "حذف ${user.nameAr}"),
                    tint = if (isSelf) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/**
 * Module N / P – User Detail & Governance Screen.
 */
@Composable
fun UserDetailAdminScreen(
    userId: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val user = uiState.data.users.firstOrNull { it.id == userId }
    var selectedRole by remember(user?.role) { mutableStateOf(user?.role ?: UserRole.STUDENT) }
    var showRoleConfirm by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    AdminRoleGuard(
        title = bi("User details", "تفاصيل المستخدم"),
        subtitle = user?.universityId,
        appState = appState,
        uiState = uiState
    ) { contentModifier ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && user == null,
            isOffline = uiState.isOffline && user == null,
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = false,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.refreshFromBackend() }
        ) {
            if (user == null) {
                EmptyStateView(
                    title = bi("User account not found", "لم يتم العثور على الحساب"),
                    description = bi(
                        "This account may have been removed from the directory.",
                        "قد يكون تم حذف هذا الحساب من الدليل."
                    ),
                    icon = Icons.Filled.ManageAccounts,
                    actionLabel = bi("Back to users", "العودة للمستخدمين"),
                    onAction = { appState.navigateBack() }
                )
            } else {
                val isSelf = user.id == uiState.currentUser.id
                val rolePerms = uiState.data.rolePermissions.filter { it.role == user.role }
                val userAudits = uiState.data.auditLogs.filter {
                    it.actorNameEn.equals(user.nameEn, ignoreCase = true) ||
                        it.targetEn.contains(user.universityId, ignoreCase = true)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.screenVertical
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    item {
                        AdminBannerStrip(
                            uiState = uiState,
                            onDismiss = { appState.clearBannerMessage() }
                        )
                    }

                    // Profile Overview Card
                    item {
                        CampusCard(variant = CampusCardVariant.Tonal) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CampusAvatar(
                                    initials = user.avatarInitials,
                                    size = 56.dp,
                                    isOnline = user.isActive,
                                    avatarRes = user.avatarRes,
                                    avatarPath = user.avatarLocalPath,
                                    avatarUrl = user.avatarUrl
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi(user.nameEn, user.nameAr),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = user.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CampusTagChip(text = user.role.displayName(uiState.isArabic))
                                        UserAccountStatusBadge(isActive = user.isActive)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(10.dp))
                            DetailKeyValueRow(bi("University ID", "الرقم الجامعي"), user.universityId)
                            DetailKeyValueRow(bi("Faculty", "الكلية"), bi(user.facultyEn, user.facultyAr))
                            DetailKeyValueRow(bi("Department", "القسم"), bi(user.departmentEn, user.departmentAr))
                            DetailKeyValueRow(bi("Phone", "الهاتف"), user.phone)
                            DetailKeyValueRow(
                                bi("Two-factor auth", "التحقق بخطوتين"),
                                if (user.twoFactorEnabled) bi("Enabled", "مُفعل") else bi("Disabled", "غير مُفعل")
                            )
                        }
                    }

                    // Account Activation Switch
                    item {
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("Account access enabled", "تفعيل دخول الحساب"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (isSelf) {
                                            bi("You cannot suspend your own active admin account.", "لا يمكنك إيقاف حسابك الإداري الحالي.")
                                        } else {
                                            bi("Suspended accounts are blocked from signing in.", "يُمنع الحساب الموقوف من تسجيل الدخول.")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = user.isActive,
                                    onCheckedChange = {
                                        if (!isSelf) appState.adminToggleUserActive(user.id)
                                    },
                                    enabled = !isSelf
                                )
                            }
                        }
                    }

                    // Role Assignment
                    item {
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Text(
                                text = bi("Role assignment", "تعيين الدور الوظيفي"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            CampusDropdownField(
                                label = bi("Institutional role", "الدور المؤسسي"),
                                options = UserRole.entries,
                                selectedOption = selectedRole,
                                onOptionSelected = { selectedRole = it },
                                optionLabel = { it.displayName(uiState.isArabic) }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            CampusPrimaryButton(
                                text = bi("Update role", "تحديث الدور"),
                                onClick = { showRoleConfirm = true },
                                enabled = selectedRole != user.role,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Effective Role Permissions
                    if (rolePerms.isNotEmpty()) {
                        item {
                            AdminSectionHeader(
                                title = bi("Effective permissions", "الصلاحيات الفعالة"),
                                actionLabel = bi("Edit RBAC", "تعديل الصلاحيات"),
                                onAction = { appState.navigateTo(CampusRoute.RolesPermissions) }
                            )
                        }
                        items(rolePerms, key = { it.id }) { perm ->
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Security,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = bi(perm.moduleEn, perm.moduleAr),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                val granted = buildList {
                                    if (perm.canView) add(bi("View", "عرض"))
                                    if (perm.canCreate) add(bi("Create", "إنشاء"))
                                    if (perm.canEdit) add(bi("Edit", "تعديل"))
                                    if (perm.canApprove) add(bi("Approve", "اعتماد"))
                                    if (perm.canDelete) add(bi("Delete", "حذف"))
                                }.joinToString(" · ")
                                Text(
                                    text = granted.ifBlank { bi("No privileges enabled", "لا توجد صلاحيات مفعلة") },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Related Audit Trail
                    if (userAudits.isNotEmpty()) {
                        item {
                            AdminSectionHeader(title = bi("Recent audit history", "أحدث سجل تدقيق"))
                        }
                        items(userAudits.take(3), key = { it.id }) { log ->
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = bi(log.actionEn, log.actionAr),
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    AuditSeverityBadge(severity = log.severity)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${log.timestamp} · ${log.ipAddress}",
                                    style = CampusTextStyles.tabularLabel,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Danger Zone
                    item {
                        CampusCard(variant = CampusCardVariant.Outlined) {
                            Text(
                                text = bi("Danger zone", "إجراءات حساسة"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isSelf) {
                                    bi("Signed-in admin accounts cannot be deleted.", "لا يمكن حذف حساب مدير النظام المسجل حالياً.")
                                } else {
                                    bi("Deleting this account permanently revokes portal access.", "حذف هذا الحساب يلغي الوصول للمنصة نهائياً.")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            CampusDestructiveButton(
                                text = bi("Delete account", "حذف الحساب"),
                                onClick = { showDeleteConfirm = true },
                                enabled = !isSelf,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }

                if (showRoleConfirm) {
                    CampusConfirmationDialog(
                        title = bi("Change user role?", "تغيير دور المستخدم؟"),
                        message = bi(
                            "Reassign ${user.nameEn} from ${user.role.displayNameEn} to ${selectedRole.displayNameEn}. Access permissions take effect immediately.",
                            "تغيير دور ${user.nameAr} من ${user.role.displayNameAr} إلى ${selectedRole.displayNameAr}. تُطبّق الصلاحيات الجديدة فوراً."
                        ),
                        confirmLabel = bi("Change role", "تغيير الدور"),
                        dismissLabel = bi("Cancel", "إلغاء"),
                        onConfirm = {
                            appState.adminUpdateUserRole(user.id, selectedRole)
                            showRoleConfirm = false
                        },
                        onDismiss = { showRoleConfirm = false }
                    )
                }

                if (showDeleteConfirm) {
                    CampusConfirmationDialog(
                        title = bi("Delete ${user.nameEn}?", "حذف حساب ${user.nameAr}؟"),
                        message = bi(
                            "This permanently removes the user record (${user.universityId}) and logs a warning audit entry.",
                            "سيتم حذف سجل المستخدم (${user.universityId}) نهائياً وتوثيق الإجراء في سجل التدقيق."
                        ),
                        confirmLabel = bi("Delete user", "حذف المستخدم"),
                        dismissLabel = bi("Cancel", "إلغاء"),
                        isDestructive = true,
                        onConfirm = {
                            appState.adminDeleteUser(user.id)
                            showDeleteConfirm = false
                            appState.navigateBack()
                        },
                        onDismiss = { showDeleteConfirm = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = CampusTextStyles.tabularBody,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CreateUserModalSheet(
    uiState: CampusUiState,
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        email: String,
        password: String,
        role: UserRole
    ) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.STUDENT) }
    var errorText by remember { mutableStateOf<String?>(null) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Create institutional account", "إنشاء حساب جامعي جديد")
    ) {
        CampusTextField(
            value = fullName,
            onValueChange = {
                fullName = it
                errorText = null
            },
            label = bi("Full name", "الاسم الكامل"),
            placeholder = bi("Enter user's full name", "أدخل الاسم الكامل")
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = email,
            onValueChange = {
                email = it
                errorText = null
            },
            label = bi("Email address", "البريد الإلكتروني"),
            placeholder = "user@university.edu"
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusTextField(
            value = password,
            onValueChange = {
                password = it
                errorText = null
            },
            label = bi("Initial password", "كلمة المرور المبدئية"),
            placeholder = bi("At least 6 characters", "6 أحرف على الأقل")
        )
        Spacer(modifier = Modifier.height(8.dp))
        CampusDropdownField(
            label = bi("Role", "الدور"),
            options = UserRole.entries,
            selectedOption = selectedRole,
            onOptionSelected = { selectedRole = it },
            optionLabel = { it.displayName(uiState.isArabic) }
        )
        if (errorText != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = errorText!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(
                text = bi("Cancel", "إلغاء"),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            CampusPrimaryButton(
                text = bi("Create user", "إنشاء الحساب"),
                onClick = {
                    when {
                        fullName.trim().length < 2 -> errorText = bi(
                            "Enter the user's full name.",
                            "يرجى إدخال الاسم الكامل للمستخدم.",
                            uiState.isArabic
                        )
                        !email.contains("@") -> errorText = bi(
                            "Enter a valid email address.",
                            "يرجى إدخال بريد إلكتروني صحيح.",
                            uiState.isArabic
                        )
                        password.length < 6 -> errorText = bi(
                            "Password must be at least 6 characters.",
                            "يجب أن تكون كلمة المرور 6 أحرف على الأقل.",
                            uiState.isArabic
                        )
                        else -> onCreate(
                            fullName.trim(),
                            email.trim(),
                            password,
                            selectedRole
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChangeUserRoleModalSheet(
    user: User,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSaveRole: (UserRole) -> Unit
) {
    var chosenRole by remember(user.id) { mutableStateOf(user.role) }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Change user role", "تغيير دور المستخدم")
    ) {
        Text(
            text = "${bi(user.nameEn, user.nameAr)} (${user.universityId})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(12.dp))
        CampusDropdownField(
            label = bi("New institutional role", "الدور المؤسسي الجديد"),
            options = UserRole.entries,
            selectedOption = chosenRole,
            onOptionSelected = { chosenRole = it },
            optionLabel = { it.displayName(isArabic) }
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusOutlinedButton(
                text = bi("Cancel", "إلغاء"),
                onClick = onDismiss,
                modifier = Modifier.weight(1f)
            )
            CampusPrimaryButton(
                text = bi("Save role", "حفظ الدور"),
                onClick = { onSaveRole(chosenRole) },
                enabled = chosenRole != user.role,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
