package com.sgu.app.state

import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.model.*
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.network.ApiResult
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun CampusAppState.execRefreshCurrentScreen(silent: Boolean = false) {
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
        if (!silent) {
            service.clearCache()
        }
        val showManualSpinner = !silent
        val opGeneration = authSessionGeneration.get()

        when (route) {
            CampusRoute.StudentHome -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val user = _uiState.value.currentUser
                        val usersById = _uiState.value.data.users.associateBy { it.id }
                        when (val res = service.fetchStudentHomeSummary(user, usersById)) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val summary = res.data
                                val nextUser = summary.updatedUser ?: user
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(
                                            currentUser = nextUser,
                                            data = mergedSnap,
                                            isOffline = false
                                        )
                                    }
                                ) { data ->
                                    data.copy(
                                        timetable = summary.timetable,
                                        conversations = summary.conversations,
                                        notifications = summary.notifications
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
            CampusRoute.AdminDashboard,
            CampusRoute.AdminHome -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        when (val res = service.fetchAdminDashboardSummary()) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val (analytics, faculties) = res.data
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, isOffline = false)
                                    }
                                ) { data ->
                                    data.copy(
                                        analyticsSummary = analytics ?: data.analyticsSummary,
                                        faculties = faculties
                                    )
                                }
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
            CampusRoute.RoleManage -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        when (role) {
                            UserRole.ADMIN -> {
                                val (users, facs, anns) = service.fetchAdminManageBundle()
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, usersPage = 1, announcementsPage = 1, isOffline = false)
                                    }
                                ) { data ->
                                    data.copy(
                                        users = users,
                                        faculties = facs,
                                        announcements = anns
                                    )
                                }
                                persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                            }
                            UserRole.TEACHING_ASSISTANT,
                            UserRole.STAFF_DEPT_HEAD,
                            UserRole.STAFF_ACADEMIC_AFFAIRS -> {
                                val res = service.fetchGradesOnly(_uiState.value.currentUser)
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                if (res is ApiResult.Success) {
                                    val (items, rows) = res.data
                                    val snap = updateDataSnapshot(
                                        updateUi = { it, mergedSnap ->
                                            it.copy(data = mergedSnap, isOffline = false)
                                        }
                                    ) { it.copy(grades = items, studentGradeRows = rows) }
                                    persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                } else {
                                    handleBackendFailure(res)
                                }
                            }
                            UserRole.STAFF_STUDENT_AFFAIRS -> {
                                val res = service.fetchServicesOnly(_uiState.value.currentUser)
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                if (res is ApiResult.Success) {
                                    val (svcs, reqs) = res.data
                                    val snap = updateDataSnapshot(
                                        updateUi = { it, mergedSnap ->
                                            it.copy(data = mergedSnap, isOffline = false)
                                        }
                                    ) { it.copy(universityServices = svcs, adminRequests = reqs) }
                                    persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                } else {
                                    handleBackendFailure(res)
                                }
                            }
                            UserRole.STAFF_SUPPORT -> {
                                val res = service.fetchSupportOnly(_uiState.value.currentUser)
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                if (res is ApiResult.Success) {
                                    val (tkts, cmps) = res.data
                                    val snap = updateDataSnapshot(
                                        updateUi = { it, mergedSnap ->
                                            it.copy(data = mergedSnap, isOffline = false)
                                        }
                                    ) { it.copy(supportTickets = tkts, complaints = cmps) }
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
            CampusRoute.ChatList -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val user = _uiState.value.currentUser
                        val usersById = _uiState.value.data.users.associateBy { it.id }
                        when (val res = service.getConversations(user, usersById)) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, isOffline = false)
                                    }
                                ) { it.copy(conversations = res.data) }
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
            CampusRoute.NotificationsCenter -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        when (val res = service.getNotificationsPage(page = 1, perPage = NOTIFICATIONS_PAGE_SIZE)) {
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
            CampusRoute.AnnouncementsFeed -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        when (val res = service.getAnnouncementsPage(page = 1, perPage = 25)) {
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
            CampusRoute.CommunityFeed,
            CampusRoute.StudentGroups,
            CampusRoute.UniversityClubs -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val usersById = _uiState.value.data.users.associateBy { it.id }
                        val savedIds = _uiState.value.data.savedPostIds
                        when (val res = service.getCommunityPostsMapped(usersById, savedIds)) {
                            is ApiResult.Success -> {
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                val snap = updateDataSnapshot(
                                    updateUi = { it, mergedSnap ->
                                        it.copy(data = mergedSnap, isOffline = false)
                                    }
                                ) { it.copy(socialPosts = res.data) }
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
            CampusRoute.CoursesList,
            is CampusRoute.CourseDetail,
            CampusRoute.CourseRegistration -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchCourseRegistrationBundle(_uiState.value.currentUser) },
                    reduce = { data, (courses, enrollments) ->
                        data.copy(courses = courses, enrollmentRecords = enrollments)
                    }
                )
            }
            CampusRoute.GradesOverview,
            is CampusRoute.CourseGradesDetail,
            CampusRoute.TranscriptView -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchGradesOnly(_uiState.value.currentUser) },
                    reduce = { data, (grades, rows) ->
                        val published = grades.filter { it.status == GradeStatus.PUBLISHED }
                        val updatedTranscript = if (published.isNotEmpty()) {
                            published.map { grade ->
                                val credits = data.courses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 3
                                BackendMapper.mapTranscriptEntry(grade, credits)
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
            CampusRoute.Timetable,
            CampusRoute.ExamsSchedule -> {
                executeScopedRefresh(silent = silent, 
                    call = {
                        coroutineScope {
                            val ttDeferred = async { service.fetchTimetableOnly() }
                            val exDeferred = async { service.fetchExamsOnly() }
                            val ttRes = ttDeferred.await()
                            val exRes = exDeferred.await()
                            val res: ApiResult<Pair<List<TimetableEntry>?, List<ExamItem>?>> = when {
                                ttRes is ApiResult.Success && exRes is ApiResult.Success ->
                                    ApiResult.Success(ttRes.data to exRes.data)
                                ttRes is ApiResult.Success ->
                                    ApiResult.Success(ttRes.data to null)
                                exRes is ApiResult.Success ->
                                    ApiResult.Success(null to exRes.data)
                                ttRes is ApiResult.HttpError -> ttRes
                                ttRes is ApiResult.NetworkError -> ttRes
                                exRes is ApiResult.HttpError -> exRes
                                exRes is ApiResult.NetworkError -> exRes
                                else -> ApiResult.Success(null to null)
                            }
                            res
                        }
                    },
                    reduce = { data, (entries, exams) ->
                        data.copy(
                            timetable = entries ?: data.timetable,
                            exams = exams ?: data.exams
                        )
                    }
                )
            }

            is CampusRoute.ExamDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchExamsOnly() },
                    reduce = { data, exams -> data.copy(exams = exams) }
                )
            }
            CampusRoute.AttendanceOverview -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchAttendanceOnly() },
                    reduce = { data, att -> data.copy(attendanceRecords = att) }
                )
            }
            CampusRoute.EventsList,
            is CampusRoute.EventDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchEventsOnly(_uiState.value.currentUser) },
                    reduce = { data, events -> data.copy(campusEvents = events) }
                )
            }
            CampusRoute.LibraryCatalog,
            CampusRoute.MyBorrowedBooks,
            is CampusRoute.BookDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchLibraryBooksOnly() },
                    reduce = { data, books -> data.copy(libraryBooks = books) }
                )
            }
            CampusRoute.ServiceCatalog,
            CampusRoute.MyRequests,
            is CampusRoute.RequestDetail -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchServicesOnly(_uiState.value.currentUser) },
                    reduce = { data, (svcs, reqs) ->
                        data.copy(universityServices = svcs, adminRequests = reqs)
                    }
                )
            }
            CampusRoute.SupportHome,
            CampusRoute.SupportTickets,
            CampusRoute.ComplaintsList -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchSupportOnly(_uiState.value.currentUser) },
                    reduce = { data, (tkts, cmps) -> data.copy(supportTickets = tkts, complaints = cmps) }
                )
            }
            CampusRoute.ActiveSessions -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchSessionsOnly(sessionDeviceId) },
                    reduce = { data, sessions -> data.copy(activeSessions = sessions) }
                )
            }
            else -> refreshFromBackend()
        }
    }

    internal inline fun <T> CampusAppState.executeScopedRefresh(
        silent: Boolean = false,
        crossinline call: suspend () -> ApiResult<T>,
        crossinline reduce: (CampusDataSnapshot, T) -> CampusDataSnapshot,
    ) {
        val opGeneration = authSessionGeneration.get()
        val showManualSpinner = !silent
        viewModelScope.launch {
            beginSync(showManualSpinner)
            try {
                when (val res = call()) {
                    is ApiResult.Success -> {
                        if (authSessionGeneration.get() != opGeneration) return@launch
                        val snap = updateDataSnapshot(
                            updateUi = { it, mergedSnap ->
                                it.copy(data = mergedSnap, isOffline = false)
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
internal fun CampusAppState.execRefreshFromBackend() {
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

internal fun CampusAppState.execSyncDelta() {
        runDeltaSync(silent = false)
    }

internal fun CampusAppState.runDeltaSync(silent: Boolean) {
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
