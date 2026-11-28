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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import com.sgu.app.model.RolePermissionItem
import com.sgu.app.model.UserRole
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.cards.CampusDataTable
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.bi

/**
 * Module N / P – RBAC Roles & Permissions Matrix across all 7 university roles.
 */
@Composable
fun RolesPermissionsScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var selectedRoleIndex by remember { mutableIntStateOf(0) }
    var pendingAdminGuardToggle by remember { mutableStateOf<Pair<RolePermissionItem, String>?>(null) }

    val roleTabs = remember(uiState.isArabic) {
        listOf(bi("All 7 roles", "جميع الأدوار (٧)", uiState.isArabic)) +
            UserRole.entries.map { it.displayName(uiState.isArabic) }
    }
    val selectedRole = if (selectedRoleIndex == 0) null else UserRole.entries.getOrNull(selectedRoleIndex - 1)

    val permissions = uiState.data.rolePermissions
    val filteredPermissions = remember(permissions, selectedRole) {
        permissions.filter { selectedRole == null || it.role == selectedRole }
    }

    AdminRoleGuard(
        title = bi("Roles & permissions", "الأدوار والصلاحيات"),
        subtitle = bi("Interactive RBAC access control matrix", "مصفوفة التحكم بالوصول حسب الدور"),
        appState = appState,
        uiState = uiState
    ) { contentModifier ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && permissions.isEmpty(),
            isOffline = uiState.isOffline && permissions.isEmpty(),
            errorMessage = bi(uiState.screenErrorEn.orEmpty(), uiState.screenErrorAr.orEmpty()).ifBlank { null },
            isEmpty = permissions.isEmpty(),
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("Role permissions unavailable", "لا تتوفر مصفوفة الصلاحيات"),
            emptyDescription = bi(
                "The backend /roles endpoint did not return an interactive permission matrix.",
                "لم تُعد نقطة الربط /roles مصفوفة صلاحيات تفاعلية من الخادم."
            ),
            onRetry = { appState.refreshFromBackend() }
        ) {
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

                // Role Filter Strip
                item {
                    CampusFilterChipRow(
                        options = roleTabs,
                        selectedIndex = selectedRoleIndex,
                        onSelected = { selectedRoleIndex = it }
                    )
                }

                // Quick Overview Matrix Table across all 7 roles
                item {
                    val headers = listOf(
                        bi("Role", "الدور"),
                        bi("View", "عرض"),
                        bi("Create", "إنشاء"),
                        bi("Edit", "تعديل"),
                        bi("Approve", "اعتماد"),
                        bi("Delete", "حذف")
                    )
                    val yes = bi("Yes", "نعم")
                    val no = bi("—", "—")
                    val rows = UserRole.entries.map { role ->
                        val itemsForRole = permissions.filter { it.role == role }
                        listOf(
                            role.displayName(uiState.isArabic),
                            if (itemsForRole.any { it.canView }) yes else no,
                            if (itemsForRole.any { it.canCreate }) yes else no,
                            if (itemsForRole.any { it.canEdit }) yes else no,
                            if (itemsForRole.any { it.canApprove }) yes else no,
                            if (itemsForRole.any { it.canDelete }) yes else no
                        )
                    }
                    GlassContainer(
                        title = bi("Role capability summary", "ملخص صلاحيات الأدوار"),
                        subtitle = bi("Institutional privileges across all 7 roles", "ملخص الصلاحيات عبر الأدوار السبعة"),
                        intensity = GlassIntensity.Regular
                    ) {
                        CampusDataTable(headers = headers, rows = rows)
                    }
                }

                item {
                    AdminSectionHeader(
                        title = bi("Permission matrix (read-only)", "مصفوفة الصلاحيات (للعرض فقط)")
                    )
                }

                items(filteredPermissions, key = { it.id }) { perm ->
                    RolePermissionControlCard(
                        item = perm,
                        isArabic = uiState.isArabic,
                        onToggle = { appState.adminToggleRolePermission(perm.id, it) }
                    )
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    pendingAdminGuardToggle?.let { (perm, field) ->
        CampusConfirmationDialog(
            title = bi("Modify System Admin permission?", "تعديل صلاحية مدير النظام؟"),
            message = bi(
                "You are changing the '$field' privilege on '${perm.moduleEn}' for System Admin. Every RBAC change is recorded in Audit Logs.",
                "أنت بصدد تعديل صلاحية '$field' لوحدة '${perm.moduleAr}' لدور مدير النظام. يتم توثيق جميع التغييرات في سجل التدقيق."
            ),
            confirmLabel = bi("Update permission", "تحديث الصلاحية"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.adminToggleRolePermission(perm.id, field)
                pendingAdminGuardToggle = null
            },
            onDismiss = { pendingAdminGuardToggle = null }
        )
    }
}

@Composable
private fun RolePermissionControlCard(
    item: RolePermissionItem,
    isArabic: Boolean,
    onToggle: (String) -> Unit
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = bi(item.moduleEn, item.moduleAr),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            CampusTagChip(text = item.role.displayName(isArabic))
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(4.dp))
        PermissionSwitchRow(
            label = bi("View records", "عرض السجلات"),
            checked = item.canView,
            onCheckedChange = { onToggle("view") }
        )
        PermissionSwitchRow(
            label = bi("Create new items", "إنشاء عناصر جديدة"),
            checked = item.canCreate,
            onCheckedChange = { onToggle("create") }
        )
        PermissionSwitchRow(
            label = bi("Edit existing records", "تعديل السجلات"),
            checked = item.canEdit,
            onCheckedChange = { onToggle("edit") }
        )
        PermissionSwitchRow(
            label = bi("Approve & publish workflows", "اعتماد ونشر المعاملات"),
            checked = item.canApprove,
            onCheckedChange = { onToggle("approve") }
        )
        PermissionSwitchRow(
            label = bi("Delete / remove data", "حذف البيانات"),
            checked = item.canDelete,
            onCheckedChange = { onToggle("delete") }
        )
    }
}

@Composable
private fun PermissionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val extended = CampusTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (checked) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (checked) extended.success else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
