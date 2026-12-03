package com.sgu.app.feature.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.CampusSnapshotStore
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.common.GuardedMutationExecutor
import com.sgu.app.feature.common.CampusErrorFormatter
import com.sgu.app.feature.common.CampusPermissionHelper
import com.sgu.app.feature.common.CampusTimeFormatters
import com.sgu.app.model.FacultyItem
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
import com.sgu.app.network.ApiResult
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
    private val syncService: RemoteCampusSyncService?,
    private val snapshotStore: CampusSnapshotStore,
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

    private fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = CampusErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private fun resolveInstitutionNumericId(): String {
        val snap = snapshotStore.current()
        return snap.institutionNumericId
            .ifBlank { userSessionStore.state.value.currentUser.institutionNumericId }
            .ifBlank { snap.institutionId }
    }

    private fun roleToBackendSlug(role: UserRole): String = when (role) {
        UserRole.ADMIN -> "university_admin"
        UserRole.TEACHING_ASSISTANT -> "instructor"
        UserRole.STAFF_ACADEMIC_AFFAIRS -> "academic_affairs"
        UserRole.STAFF_STUDENT_AFFAIRS -> "student_affairs_staff"
        UserRole.STAFF_DEPT_HEAD -> "department_head"
        else -> role.name.lowercase()
    }

    fun adminCreateUser(
        name: String,
        email: String,
        password: String,
        role: UserRole,
        nameAr: String? = null,
        phone: String? = null,
        onResult: (User?) -> Unit = {},
    ) {
        if (userSessionStore.state.value.currentUser.role != UserRole.ADMIN) {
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
                        snapshotStore.update { data -> data.copy(users = listOf(created) + data.users) }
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

    fun adminToggleUserActive(userId: String) {
        if (userSessionStore.state.value.currentUser.role != UserRole.ADMIN) return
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
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun adminDeleteUser(userId: String) {
        val currentUser = userSessionStore.state.value.currentUser
        if (currentUser.role != UserRole.ADMIN || userId == currentUser.id) return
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
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun adminCreateFaculty(code: String, name: String, onResult: (FacultyItem?) -> Unit = {}) {
        if (userSessionStore.state.value.currentUser.role != UserRole.ADMIN) {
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
            when (val res = syncService!!.createFaculty(institutionId, name.trim(), code.uppercase().trim())) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) {
                        onResult(null)
                        return@launch
                    }
                    val created = res.data
                    snapshotStore.update { data -> data.copy(faculties = listOf(created) + data.faculties) }
                    onResult(created)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun adminDeleteFaculty(facultyId: String) {
        if (userSessionStore.state.value.currentUser.role != UserRole.ADMIN) return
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
                when (val res = syncService!!.getUsersPage(page = nextPage, perPage = 25)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val (items, hasMore) = res.data
                        snapshotStore.update { data ->
                            data.copy(users = com.sgu.app.data.BackendMapper.upsertById(data.users, items) { it.id })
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
