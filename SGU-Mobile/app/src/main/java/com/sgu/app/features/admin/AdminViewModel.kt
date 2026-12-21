package com.sgu.app.features.admin

import androidx.compose.runtime.Immutable
import androidx.lifecycle.*
import com.sgu.app.core.common.*
import com.sgu.app.core.data.*
import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class AdminUiState(
    val isMutating: Boolean = false,
    val usersPage: Int = 1,
    val usersHasMore: Boolean = true,
    val isLoadingMoreUsers: Boolean = false,
    val enrollmentsPage: Int = 1,
    val enrollmentsHasMore: Boolean = true,
    val isLoadingMoreEnrollments: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)

/** Feature ViewModel for System Administration directory management. */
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

    fun syncEnrollmentsPagination(hasMore: Boolean) {
        _uiState.update { it.copy(enrollmentsPage = 1, enrollmentsHasMore = hasMore) }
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

    private fun reportSuccess(en: String, ar: String) {
        setBanner(en, ar, isError = false)
    }

    /**
     * Shared guarded mutation pipeline: offline pre-flight, in-flight dedup,
     * session-generation guard and [isMutating] toggling.
     * [onComplete] receives whether the operation succeeded.
     */
    private fun runMutation(
        actionKey: String,
        onComplete: (Boolean) -> Unit = {},
        block: suspend (opGeneration: Long) -> Boolean,
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = actionKey,
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            val ok = try {
                block(opGeneration)
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
            onComplete(ok)
        }
    }

    // -----------------------------------------------------------------------
    // Users
    // -----------------------------------------------------------------------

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
                            data.copy(users = MapperUtils.upsertById(data.users, items) { it.id })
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

    fun createUser(
        name: String,
        email: String,
        password: String,
        nameAr: String? = null,
        phone: String? = null,
        roleSlug: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = runMutation("create_user_$email", onComplete) { opGeneration ->
        when (val res = syncService!!.createUser(
            name = name,
            email = email,
            password = password,
            nameAr = nameAr,
            phone = phone,
            roleSlug = roleSlug,
        )) {
            is ApiResult.Success -> {
                if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                val created = res.data
                snapshotStore.update { data ->
                    data.copy(users = MapperUtils.upsertById(data.users, listOf(created)) { it.id })
                }
                reportSuccess("User created.", "تم إنشاء المستخدم.")
                true
            }
            else -> {
                if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                false
            }
        }
    }

    fun updateUser(
        userId: String,
        name: String? = null,
        nameAr: String? = null,
        phone: String? = null,
        status: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = runMutation("update_user_$userId", onComplete) { opGeneration ->
        when (val res = syncService!!.updateUser(
            userId = userId,
            name = name,
            nameAr = nameAr,
            phone = phone,
            status = status,
        )) {
            is ApiResult.Success -> {
                if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                val updated = res.data
                snapshotStore.update { data ->
                    data.copy(users = MapperUtils.upsertById(data.users, listOf(updated)) { it.id })
                }
                reportSuccess("User updated.", "تم تحديث المستخدم.")
                true
            }
            else -> {
                if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                false
            }
        }
    }

    fun deleteUser(userId: String, onComplete: (Boolean) -> Unit = {}) =
        runMutation("delete_user_$userId", onComplete) { opGeneration ->
            when (val res = syncService!!.deleteUser(userId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                    snapshotStore.update { data ->
                        data.copy(users = data.users.filterNot { it.id == userId })
                    }
                    reportSuccess("User deleted.", "تم حذف المستخدم.")
                    true
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    false
                }
            }
        }

    fun assignUserRole(userId: String, roleSlug: String, onComplete: (Boolean) -> Unit = {}) =
        runMutation("assign_role_${userId}_$roleSlug", onComplete) { opGeneration ->
            when (val res = syncService!!.assignUserRole(userId, roleSlug)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                    reportSuccess("Role assigned.", "تم تعيين الدور.")
                    true
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    false
                }
            }
        }

    // -----------------------------------------------------------------------
    // Courses
    // -----------------------------------------------------------------------

    fun createCourse(
        code: String,
        title: String,
        credits: Double = 0.0,
        departmentId: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = runMutation("create_course_$code", onComplete) { opGeneration ->
        when (val res = syncService!!.createCourse(
            code = code,
            title = title,
            credits = credits,
            departmentId = departmentId,
        )) {
            is ApiResult.Success -> {
                if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                val created = res.data
                snapshotStore.update { data ->
                    data.copy(courses = MapperUtils.upsertById(data.courses, listOf(created)) { it.id })
                }
                reportSuccess("Course created.", "تم إنشاء المقرر.")
                true
            }
            else -> {
                if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                false
            }
        }
    }

    fun updateCourse(
        courseId: String,
        code: String? = null,
        title: String? = null,
        credits: Double? = null,
        departmentId: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = runMutation("update_course_$courseId", onComplete) { opGeneration ->
        when (val res = syncService!!.updateCourse(
            courseId = courseId,
            code = code,
            title = title,
            credits = credits,
            departmentId = departmentId,
        )) {
            is ApiResult.Success -> {
                if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                val updated = res.data
                snapshotStore.update { data ->
                    data.copy(courses = MapperUtils.upsertById(data.courses, listOf(updated)) { it.id })
                }
                reportSuccess("Course updated.", "تم تحديث المقرر.")
                true
            }
            else -> {
                if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                false
            }
        }
    }

    fun deleteCourse(courseId: String, onComplete: (Boolean) -> Unit = {}) =
        runMutation("delete_course_$courseId", onComplete) { opGeneration ->
            when (val res = syncService!!.deleteCourse(courseId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                    snapshotStore.update { data ->
                        val target = data.courses.firstOrNull { it.id == courseId }?.copy(isArchived = true)
                        data.copy(
                            courses = data.courses.filterNot { it.id == courseId },
                            archivedCourses = if (target != null) {
                                MapperUtils.upsertById(data.archivedCourses, listOf(target), prependNew = true) { it.id }
                            } else data.archivedCourses,
                        )
                    }
                    reportSuccess("Course archived.", "تم أرشفة المقرر.")
                    true
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    false
                }
            }
        }

    fun restoreCourse(courseId: String, onComplete: (Boolean) -> Unit = {}) =
        runMutation("restore_course_$courseId", onComplete) { opGeneration ->
            when (val res = syncService!!.restoreCourse(courseId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                    val restored = res.data.copy(isArchived = false)
                    snapshotStore.update { data ->
                        data.copy(
                            archivedCourses = data.archivedCourses.filterNot { it.id == courseId },
                            courses = MapperUtils.upsertById(data.courses, listOf(restored), prependNew = true) { it.id },
                        )
                    }
                    reportSuccess("Course restored.", "تمت استعادة المقرر.")
                    true
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    false
                }
            }
        }

    // -----------------------------------------------------------------------
    // Enrollments
    // -----------------------------------------------------------------------

    fun loadMoreEnrollments() {
        val state = _uiState.value
        if (state.isLoadingMoreEnrollments || !state.enrollmentsHasMore) return
        val nextPage = state.enrollmentsPage + 1
        executor.launch(
            scope = viewModelScope,
            actionKey = "load_more_enrollments_$nextPage",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isLoadingMoreEnrollments = true) }
            try {
                when (val res = syncService!!.getEnrollmentsPage(page = nextPage, perPage = 50)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val (items, hasMore) = res.data
                        snapshotStore.update { data ->
                            data.copy(enrollmentRecords = MapperUtils.upsertById(data.enrollmentRecords, items) { it.id })
                        }
                        _uiState.update { it.copy(enrollmentsPage = nextPage, enrollmentsHasMore = hasMore, isLoadingMoreEnrollments = false) }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isLoadingMoreEnrollments = false) }
            }
        }
    }

    fun createEnrollment(
        studentId: String,
        courseOfferingId: String,
        institutionId: String? = null,
        courseSectionId: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) = runMutation("create_enrollment_${studentId}_$courseOfferingId", onComplete) { opGeneration ->
        when (val res = syncService!!.adminCreateEnrollment(
            studentId = studentId,
            courseOfferingId = courseOfferingId,
            institutionId = institutionId,
            courseSectionId = courseSectionId,
        )) {
            is ApiResult.Success -> {
                if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                val created = res.data
                snapshotStore.update { data ->
                    data.copy(enrollmentRecords = MapperUtils.upsertById(data.enrollmentRecords, listOf(created)) { it.id })
                }
                reportSuccess("Enrollment created.", "تم إنشاء التسجيل.")
                true
            }
            else -> {
                if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                false
            }
        }
    }

    fun deleteEnrollment(enrollmentId: String, onComplete: (Boolean) -> Unit = {}) =
        runMutation("delete_enrollment_$enrollmentId", onComplete) { opGeneration ->
            when (val res = syncService!!.deleteEnrollment(enrollmentId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@runMutation true
                    snapshotStore.update { data ->
                        data.copy(enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId })
                    }
                    reportSuccess("Enrollment removed.", "تم حذف التسجيل.")
                    true
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    false
                }
            }
        }
}
