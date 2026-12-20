package com.sgu.app.state

import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.*
import com.sgu.app.core.model.*
import com.sgu.app.core.network.ApiResult
import com.sgu.app.navigation.SguRoute
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun SguAppState.execRefreshCurrentScreen(silent: Boolean = false) {
        if (!silent && _uiState.value.isManualRefreshing) return
        val service = requireBackendService() ?: return
        if (isCurrentlyOffline()) {
            if (!silent) {
                setBanner(
                    en = "No internet connection. Check your network and try again.",
                    ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                    isError = true,
                )
                _uiState.update { it.copy(isOffline = true, isSyncing = false, isManualRefreshing = false) }
            }
            return
        }
        val route = _uiState.value.currentRoute
        val role = _uiState.value.currentUser.role
        val showManualSpinner = !silent
        val opGeneration = authSessionGeneration.get()
        suspend fun <T> runFetch(block: suspend () -> T): T =
            if (!silent) service.withCacheBypass(block) else block()

        when (route) {
            SguRoute.StudentHome -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val user = _uiState.value.currentUser
                        val usersById = _uiState.value.data.users.associateBy { it.id }
                        when (val res = runFetch { service.fetchStudentHomeSummary(user, usersById) }) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val summary = res.data
                                val nextUser = summary.updatedUser ?: user
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(
                                            currentUser = nextUser,
                                            data = mergedSnap,
                                            isOffline = false,
                                            screenErrorEn = null,
                                            screenErrorAr = null,
                                        )
                                    }
                                ) { data ->
                                    data.copy(
                                        timetable = summary.timetable ?: data.timetable,
                                        notifications = summary.notifications ?: data.notifications,
                                    )
                                }
                                persistCachedUser(nextUser)
                                persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                            }
                            else -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                handleBackendFailure(res)
                            }
                        }
                    } finally {
                        finishSync(showManualSpinner)
                    }
                }
            }
            SguRoute.AdminDashboard,
            SguRoute.AdminHome -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        coroutineScope {
                            val summaryD = async { runFetch { service.fetchAdminDashboardSummary() } }
                            val res = summaryD.await()
                            when (res) {
                                is ApiResult.Success -> {
                                    if (authSessionGeneration.get() != opGeneration) return@coroutineScope
                                    val (analytics, faculties) = res.data
                                    val snap = updateDataSnapshot(
                                        updateUi = { it, mergedSnap ->
                                            it.copy(
                                                data = mergedSnap,
                                                isOffline = false,
                                                screenErrorEn = null,
                                                screenErrorAr = null,
                                            )
                                        }
                                    ) { data ->
                                        data.copy(
                                            analyticsSummary = analytics ?: data.analyticsSummary,
                                            faculties = faculties ?: data.faculties,
                                        )
                                    }
                                    persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                }
                                else -> {
                                    if (authSessionGeneration.get() != opGeneration) return@coroutineScope
                                    handleBackendFailure(res)
                                }
                            }
                        }
                    } finally {
                        finishSync(showManualSpinner)
                    }
                }
            }
            SguRoute.InstructorHome,
            SguRoute.StaffHome,
            SguRoute.RoleManage -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val currentUser = _uiState.value.currentUser
                        when (role) {
                            UserRole.ADMIN -> {
                                when (val res = service.fetchAdminManageData()) {
                                    is ApiResult.Success -> {
                                        if (authSessionGeneration.get() != opGeneration) return@launch
                                        val bundle = res.data
                                        val snap = updateDataSnapshot(
                                            updateUi = { it, mergedSnap ->
                                                it.copy(
                                                    data = mergedSnap,
                                                    usersPage = 1,
                                                    usersHasMore = bundle.usersHasMore,
                                                    announcementsPage = 1,
                                                    announcementsHasMore = bundle.announcementsHasMore,
                                                    isOffline = false,
                                                )
                                            }
                                        ) { data ->
                                            data.copy(
                                                users = if (bundle.hasUsers) bundle.users else data.users,
                                                faculties = if (bundle.hasFaculties) bundle.faculties else data.faculties,
                                                departments = if (bundle.hasDepartments) bundle.departments else data.departments,
                                                courses = if (bundle.hasCourses) bundle.courses else data.courses,
                                                announcements = if (bundle.hasAnnouncements) bundle.announcements else data.announcements,
                                            )
                                        }
                                        persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                    }
                                    else -> {
                                        if (authSessionGeneration.get() != opGeneration) return@launch
                                        handleBackendFailure(res)
                                    }
                                }
                            }
                            UserRole.TEACHING_ASSISTANT,
                            UserRole.STAFF_DEPT_HEAD,
                            UserRole.STAFF_ACADEMIC_AFFAIRS -> {
                                coroutineScope {
                                    val coursesD = async { service.fetchCoursesOnly(currentUser) }
                                    val gradesD = async { service.fetchGradesOnly(currentUser) }
                                    val coursesRes = coursesD.await()
                                    val gradesRes = gradesD.await()
                                    if (authSessionGeneration.get() != opGeneration) return@coroutineScope
                                    if (gradesRes is ApiResult.Success || coursesRes is ApiResult.Success) {
                                        val snap = updateDataSnapshot(
                                            updateUi = { it, mergedSnap ->
                                                it.copy(data = mergedSnap, isOffline = false)
                                            }
                                        ) { data ->
                                            val updatedCourses = (coursesRes as? ApiResult.Success)?.data ?: data.courses
                                            val gradePair = (gradesRes as? ApiResult.Success)?.data
                                            data.copy(
                                                courses = updatedCourses,
                                                grades = gradePair?.first ?: data.grades,
                                                studentGradeRows = gradePair?.second ?: data.studentGradeRows,
                                            )
                                        }
                                        persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                    } else {
                                        handleBackendFailure(gradesRes)
                                    }
                                }
                            }
                            UserRole.STAFF_STUDENT_AFFAIRS -> Unit
                            UserRole.STAFF_SUPPORT -> Unit
                            UserRole.STAFF_FINANCE -> Unit
                            UserRole.STAFF_GENERAL -> {
                                val res = runFetch { service.getAnnouncementsPage(page = 1, perPage = 25) }
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                if (res is ApiResult.Success) {
                                    val (items, hasMore) = res.data
                                    val snap = updateDataSnapshot(
                                        updateUi = { it, mergedSnap ->
                                            it.copy(
                                                data = mergedSnap,
                                                announcementsPage = 1,
                                                announcementsHasMore = hasMore,
                                                isOffline = false,
                                                screenErrorEn = null,
                                                screenErrorAr = null,
                                            )
                                        }
                                    ) { it.copy(announcements = items) }
                                    persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                } else {
                                    handleBackendFailure(res)
                                }
                            }
                            UserRole.STUDENT -> Unit
                        }
                    } finally {
                        finishSync(showManualSpinner)
                    }
                }
            }
            SguRoute.NotificationsCenter -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        when (val res = runFetch { service.getNotificationsPage(page = 1, perPage = NOTIFICATIONS_PAGE_SIZE) }) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(
                                            data = mergedSnap,
                                            notificationsPage = 1,
                                            notificationsHasMore = res.data.hasMore && res.data.items.isNotEmpty(),
                                            isOffline = false
                                        )
                                    }
                                ) { it.copy(notifications = res.data.items) }
                                persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                            }
                            else -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                handleBackendFailure(res)
                            }
                        }
                    } finally {
                        finishSync(showManualSpinner)
                    }
                }
            }
            SguRoute.AnnouncementsFeed -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        when (val res = runFetch { service.getAnnouncementsPage(page = 1, perPage = 25) }) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val (items, hasMore) = res.data
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(
                                            data = mergedSnap,
                                            announcementsPage = 1,
                                            announcementsHasMore = hasMore,
                                            isOffline = false
                                        )
                                    }
                                ) { it.copy(announcements = items) }
                                persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                            }
                            else -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                handleBackendFailure(res)
                            }
                        }
                    } finally {
                        finishSync(showManualSpinner)
                    }
                }
            }
            SguRoute.CoursesList,
            is SguRoute.CourseDetail -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchCourseRegistrationBundle(_uiState.value.currentUser) },
                    reduce = { data, (courses, enrollments) ->
                        data.copy(courses = courses, enrollmentRecords = enrollments)
                    }
                )
            }
            SguRoute.GradesOverview,
            is SguRoute.CourseGradesDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchGradesOnly(_uiState.value.currentUser) },
                    reduce = { data, (grades, rows) ->
                        val published = grades.filter { it.status == GradeStatus.PUBLISHED }
                        val updatedTranscript = if (published.isNotEmpty()) {
                            published.map { grade ->
                                val credits = data.courses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 0
                                SguBackendMapper.mapTranscriptEntry(grade, credits)
                            }
                        } else {
                            data.transcriptEntries
                        }
                        data.copy(
                            grades = grades,
                            studentGradeRows = rows,
                            transcriptEntries = updatedTranscript
                        )
                    }
                )
            }
            SguRoute.Timetable -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchTimetableOnly() },
                    reduce = { data, entries -> data.copy(timetable = entries) }
                )
            }
            SguRoute.EventsList,
            is SguRoute.EventDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchEventsOnly(_uiState.value.currentUser) },
                    reduce = { data, events -> data.copy(events = events) }
                )
            }
            SguRoute.ActiveSessions -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchSessionsOnly(sessionDeviceId) },
                    reduce = { data, sessions -> data.copy(activeSessions = sessions) }
                )
            }
            else -> refreshFromBackend()
        }
    }

    internal inline fun <T> SguAppState.executeScopedRefresh(
        silent: Boolean = false,
        crossinline call: suspend () -> ApiResult<T>,
        crossinline reduce: (SguDataSnapshot, T) -> SguDataSnapshot,
    ) {
        val opGeneration = authSessionGeneration.get()
        val showManualSpinner = !silent
        viewModelScope.launch {
            beginSync(showManualSpinner)
            try {
                val res = if (!silent && syncService != null) {
                    syncService.withCacheBypass { call() }
                } else {
                    call()
                }
                when (res) {
                    is ApiResult.Success -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        val snap = updateDataSnapshot(
                            updateUi = { it, mergedSnap ->
                                it.copy(
                                    data = mergedSnap,
                                    isOffline = false,
                                    screenErrorEn = null,
                                    screenErrorAr = null,
                                )
                            }
                        ) { data -> reduce(data, res.data) }
                        persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                    }
                    else -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        handleBackendFailure(res)
                    }
                }
            } finally {
                finishSync(showManualSpinner)
            }
        }
    }
internal fun SguAppState.execRefreshFromBackend() {
        if (_uiState.value.isSyncing) return
        val service = requireBackendService() ?: return
        if (isCurrentlyOffline()) {
            setBanner(
                en = "No internet connection. Check your network and try again.",
                ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                isError = true,
            )
            _uiState.update { it.copy(isOffline = true, isSyncing = false, isManualRefreshing = false) }
            return
        }
        service.clearCache()
        val opGeneration = authSessionGeneration.get()
        viewModelScope.launch {
            beginSync(showManualSpinner = true)
            _uiState.update {
                it.copy(
                    screenErrorEn = null,
                    screenErrorAr = null,
                    isOffline = false
                )
            }
            try {
                when (val result = service.restoreSession(sessionDeviceId)) {
                    is ApiResult.Success -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        val hydration = result.data
                        val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
                            (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                        }
                        val userWithAvatar = if (!avatarUrl.isNullOrBlank()) {
                            hydration.user.copy(avatarUrl = avatarUrl)
                        } else {
                            hydration.user
                        }
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        val mergedSnapshot = updateDataSnapshot(
                            updateUi = { it, mergedSnap ->
                                it.copy(
                                    currentUser = userWithAvatar,
                                    data = mergedSnap,
                                    privacySettings = hydration.privacySettings,
                                    notificationPreferences = hydration.notificationPreferences,
                                    syncWarnings = hydration.syncWarnings,
                                    isOffline = false,
                                    screenErrorEn = null,
                                    screenErrorAr = null
                                )
                            }
                        ) { existing ->
                            mergePreservingLoadedData(
                                existing = existing,
                                incoming = hydration.snapshot,
                                syncWarnings = hydration.syncWarnings
                            )
                        }
                        persistCachedUser(userWithAvatar)
                        persistCachedSnapshot(mergedSnapshot, expectedGeneration = opGeneration)
                    }
                    is ApiResult.HttpError, is ApiResult.NetworkError -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        handleBackendFailure(result)
                    }
                    null -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        onSessionExpired()
                    }
                }
            } finally {
                finishSync(showManualSpinner = true)
            }
        }
    }

internal fun SguAppState.execSyncDelta() {
        runDeltaSync(silent = false)
    }

internal fun SguAppState.runDeltaSync(silent: Boolean) {
        val service = if (silent) (syncService ?: return) else (requireBackendService() ?: return)
        if (isCurrentlyOffline()) {
            if (!silent) {
                setBanner(
                    en = "No internet connection. Check your network and try again.",
                    ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
                    isError = true,
                )
                _uiState.update { it.copy(isOffline = true, isSyncing = false, isManualRefreshing = false) }
            }
            return
        }
        val opGeneration = authSessionGeneration.get()
        val showManualSpinner = !silent
        viewModelScope.launch {
            beginSync(showManualSpinner)
            if (!silent) {
                _uiState.update { it.copy(screenErrorEn = null, screenErrorAr = null) }
            }
            try {
                when (val result = service.syncDelta(repository.current())) {
                    is ApiResult.Success -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        val snap = updateDataSnapshot(
                            updateUi = { it, mergedSnap ->
                                it.copy(
                                    data = mergedSnap,
                                    isOffline = false,
                                    screenErrorEn = null,
                                    screenErrorAr = null
                                )
                            }
                        ) { result.data }
                        persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                    }
                    is ApiResult.HttpError, is ApiResult.NetworkError -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        if (!silent) {
                            handleBackendFailure(result)
                        }
                    }
                }
            } finally {
                finishSync(showManualSpinner)
            }
        }
    }
