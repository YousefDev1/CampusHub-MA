package com.sgu.app.features.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.*
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.common.SguPermissionHelper
import com.sgu.app.core.common.SguTimeFormatters
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.DepartmentItem
import com.sgu.app.core.model.FacultyItem
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Authoritative feature ViewModel for System Administration CRUD (users & faculties).
 */
@HiltViewModel
class AdminViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()

    private val _uiState = MutableStateFlow(
        AdminUiState(isOffline = userSessionStore.state.value.isOffline)
    )
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        AdminUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    private fun isOffline(): Boolean =
        syncService == null || userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    fun syncUsersPagination(hasMore: Boolean) {
        _uiState.update { it.copy(usersPage = 1, usersHasMore = hasMore) }
    }

    private fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private fun resolveInstitutionNumericId(): String {
        val snap = snapshotStore.current()
        return snap.institutionNumericId
            .ifBlank { userSessionStore.state.value.currentUser.institutionNumericId }
            .ifBlank { snap.institutionId }
    }

    private fun requireAdmin(): Boolean {
        if (userSessionStore.state.value.currentUser.role == UserRole.ADMIN) return true
        setBanner(
            en = "System administrator permission required.",
            ar = "يتطلب هذا الإجراء صلاحية مدير النظام.",
            isError = true,
        )
        return false
    }

    private fun roleToBackendSlug(role: UserRole): String = role.backendSlug

    fun adminCreateUser(
        name: String,
        email: String,
        password: String,
        role: UserRole,
        nameAr: String? = null,
        phone: String? = null,
        onResult: (User?) -> Unit = {},
    ) {
        if (!requireAdmin()) {
            onResult(null)
            return
        }
        val institutionIntId = resolveInstitutionNumericId().toIntOrNull()
        val roleSlug = roleToBackendSlug(role)
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_create_user_${email.trim().lowercase()}",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (
                    val res = syncService!!.createUser(
                        name = name.trim(),
                        nameAr = nameAr?.trim()?.takeIf { it.isNotBlank() },
                        email = email.trim(),
                        password = password,
                        roleSlug = roleSlug,
                        institutionId = institutionIntId,
                        phone = phone?.trim()?.takeIf { it.isNotBlank() },
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(null)
                            return@launch
                        }
                        val created = res.data
                        snapshotStore.update { data ->
                            data.copy(
                                users = listOf(created) + data.users.filterNot { it.id == created.id },
                                analyticsSummary = data.analyticsSummary?.let { s ->
                                    s.copy(totalUsers = s.totalUsers + 1)
                                },
                            )
                        }
                        setBanner("User ${created.nameEn} created.", "تم إنشاء حساب ${created.nameAr}.")
                        onResult(created)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onResult(null)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun adminAssignUserRole(
        userId: String,
        role: UserRole,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!requireAdmin()) {
            onComplete(false)
            return
        }
        val institutionIntId = resolveInstitutionNumericId().toIntOrNull()
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_assign_role_$userId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.assignUserRole(userId, role.backendSlug, institutionIntId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val updated = res.data
                        snapshotStore.update { data ->
                            data.copy(
                                users = data.users.map { existing ->
                                    if (existing.id == userId) existing.copy(role = role)
                                    else existing
                                },
                            )
                        }
                        setBanner(
                            en = "Role updated to ${role.displayNameEn}.",
                            ar = "تم تحديث الدور إلى ${role.displayNameAr}.",
                        )
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun adminToggleUserActive(userId: String) {
        if (!requireAdmin()) return
        val target = snapshotStore.current().users.firstOrNull { it.id == userId } ?: return
        val nextActive = !target.isActive
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_toggle_user_$userId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.toggleUserActive(userId, nextActive)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(users = data.users.map { if (it.id == userId) it.copy(isActive = nextActive) else it })
                    }
                    setBanner(
                        en = if (nextActive) "${target.nameEn} activated." else "${target.nameEn} suspended.",
                        ar = if (nextActive) "تم تفعيل حساب ${target.nameAr}." else "تم إيقاف حساب ${target.nameAr}.",
                    )
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun adminDeleteUser(userId: String) {
        val currentUser = userSessionStore.state.value.currentUser
        if (!requireAdmin()) return
        if (userId == currentUser.id) {
            setBanner(
                en = "You cannot delete the currently signed-in account.",
                ar = "لا يمكنك حذف الحساب المستخدم حالياً.",
                isError = true,
            )
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_delete_user_$userId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.deleteUser(userId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            users = data.users.filterNot { it.id == userId },
                            analyticsSummary = data.analyticsSummary?.let { s ->
                                s.copy(totalUsers = (s.totalUsers - 1).coerceAtLeast(0))
                            },
                        )
                    }
                    setBanner("User deleted.", "تم حذف الحساب.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun adminCreateFaculty(code: String, name: String, onResult: (FacultyItem?) -> Unit = {}) {
        if (!requireAdmin()) {
            onResult(null)
            return
        }
        val institutionId = resolveInstitutionNumericId()
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_create_faculty_${code.trim().uppercase()}",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.createFaculty(institutionId, name.trim(), code.uppercase().trim())) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(null)
                            return@launch
                        }
                        val created = res.data
                        snapshotStore.update { data ->
                            data.copy(faculties = listOf(created) + data.faculties.filterNot { it.id == created.id })
                        }
                        setBanner("Faculty ${created.code} created.", "تم إنشاء كلية ${created.nameAr}.")
                        onResult(created)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onResult(null)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun adminDeleteFaculty(facultyId: String) {
        if (!requireAdmin()) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_delete_faculty_$facultyId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.deleteFaculty(facultyId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(faculties = data.faculties.filterNot { it.id == facultyId })
                    }
                    setBanner("Faculty deleted.", "تم حذف الكلية.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun adminCreateDepartment(
        facultyId: String,
        code: String,
        name: String,
        onResult: (DepartmentItem?) -> Unit = {},
    ) {
        if (!requireAdmin()) {
            onResult(null)
            return
        }
        val cleanCode = code.trim().uppercase()
        val cleanName = name.trim()
        if (facultyId.isBlank() || cleanCode.isBlank() || cleanName.isBlank()) {
            onResult(null)
            return
        }
        val institutionId = resolveInstitutionNumericId()
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_create_department_${facultyId}_$cleanCode",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.createDepartment(institutionId, facultyId, cleanName, cleanCode)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(null)
                            return@launch
                        }
                        val created = res.data
                        snapshotStore.update { data ->
                            val parentFaculty = data.faculties.firstOrNull { it.id == facultyId }
                            val enriched = created.copy(
                                facultyId = created.facultyId.ifBlank { facultyId },
                                facultyNameEn = created.facultyNameEn.ifBlank { parentFaculty?.nameEn.orEmpty() },
                                facultyNameAr = created.facultyNameAr.ifBlank { parentFaculty?.nameAr.orEmpty() },
                            )
                            data.copy(
                                departments = listOf(enriched) + data.departments.filterNot { it.id == enriched.id },
                                faculties = data.faculties.map {
                                    if (it.id == facultyId) it.copy(departmentsCount = it.departmentsCount + 1) else it
                                },
                            )
                        }
                        setBanner("Department $cleanCode created.", "تم إنشاء قسم $cleanName.")
                        onResult(created)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onResult(null)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun adminDeleteDepartment(departmentId: String) {
        if (!requireAdmin()) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_delete_department_$departmentId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.deleteDepartment(departmentId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(departments = data.departments.filterNot { it.id == departmentId })
                    }
                    setBanner("Department deleted.", "تم حذف القسم.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun adminCreateCourse(
        departmentId: String,
        code: String,
        title: String,
        credits: Double,
        onResult: (Course?) -> Unit = {},
    ) {
        if (!requireAdmin()) {
            onResult(null)
            return
        }
        val cleanCode = code.trim().uppercase()
        val cleanTitle = title.trim()
        if (departmentId.isBlank() || cleanCode.isBlank() || cleanTitle.isBlank()) {
            onResult(null)
            return
        }
        val institutionId = resolveInstitutionNumericId()
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_create_course_$cleanCode",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.createCourse(institutionId, departmentId, cleanCode, cleanTitle, credits)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(null)
                            return@launch
                        }
                        val created = res.data
                        snapshotStore.update { data ->
                            data.copy(courses = listOf(created) + data.courses.filterNot { it.id == created.id })
                        }
                        setBanner("Course ${created.code} created.", "تم إنشاء مقرر ${created.nameAr}.")
                        onResult(created)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onResult(null)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun adminDeleteCourse(courseId: String) {
        if (!requireAdmin()) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "admin_delete_course_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.deleteCourse(courseId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(courses = data.courses.filterNot { it.id == courseId })
                    }
                    setBanner("Course deleted.", "تم حذف المقرر.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun loadMoreUsers() {
        val state = _uiState.value
        if (state.isLoadingMoreUsers || !state.usersHasMore) return
        val nextPage = state.usersPage + 1
        executor.launch(
            scope = viewModelScope,
            actionKey = "load_more_users_$nextPage",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isLoadingMoreUsers = true) }
            try {
                when (val res = syncService!!.getUsersPage(page = nextPage, perPage = 50)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val (items, hasMore) = res.data
                        snapshotStore.update { data ->
                            data.copy(users = com.sgu.app.core.data.SguBackendMapper.upsertById(data.users, items) { it.id })
                        }
                        _uiState.update { it.copy(usersPage = nextPage, usersHasMore = hasMore, isLoadingMoreUsers = false) }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isLoadingMoreUsers = false) }
            }
        }
    }
}
