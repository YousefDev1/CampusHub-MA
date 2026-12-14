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
                                        conversations = summary.conversations ?: data.conversations,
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
                            val supportD = async { runFetch { service.fetchSupportOnly(_uiState.value.currentUser) } }
                            val res = summaryD.await()
                            val supportRes = supportD.await()
                            when (res) {
                                is ApiResult.Success -> {
                                    if (authSessionGeneration.get() != opGeneration) return@coroutineScope
                                    val (analytics, faculties) = res.data
                                    val supportPair = (supportRes as? ApiResult.Success)?.data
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
                                            supportTickets = supportPair?.first ?: data.supportTickets,
                                            complaints = supportPair?.second ?: data.complaints,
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
                                    val servicesD = if (role == UserRole.STAFF_ACADEMIC_AFFAIRS) {
                                        async { service.fetchServicesOnly(currentUser) }
                                    } else null
                                    val coursesRes = coursesD.await()
                                    val gradesRes = gradesD.await()
                                    val servicesRes = servicesD?.await()
                                    if (authSessionGeneration.get() != opGeneration) return@coroutineScope
                                    if (gradesRes is ApiResult.Success || coursesRes is ApiResult.Success || servicesRes is ApiResult.Success) {
                                        val snap = updateDataSnapshot(
                                            updateUi = { it, mergedSnap ->
                                                it.copy(data = mergedSnap, isOffline = false)
                                            }
                                        ) { data ->
                                            val updatedCourses = (coursesRes as? ApiResult.Success)?.data ?: data.courses
                                            val gradePair = (gradesRes as? ApiResult.Success)?.data
                                            val svcPair = (servicesRes as? ApiResult.Success)?.data
                                            data.copy(
                                                courses = updatedCourses,
                                                grades = gradePair?.first ?: data.grades,
                                                studentGradeRows = gradePair?.second ?: data.studentGradeRows,
                                                universityServices = svcPair?.first ?: data.universityServices,
                                                adminRequests = svcPair?.second ?: data.adminRequests,
                                            )
                                        }
                                        persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                    } else {
                                        handleBackendFailure(gradesRes)
                                    }
                                }
                            }
                            UserRole.STAFF_STUDENT_AFFAIRS -> {
                                coroutineScope {
                                    val svcsD = async { service.fetchServicesOnly(currentUser) }
                                    val supD = async { service.fetchSupportOnly(currentUser) }
                                    val svcsRes = svcsD.await()
                                    val supRes = supD.await()
                                    if (authSessionGeneration.get() != opGeneration) return@coroutineScope
                                    if (svcsRes is ApiResult.Success || supRes is ApiResult.Success) {
                                        val snap = updateDataSnapshot(
                                            updateUi = { it, mergedSnap ->
                                                it.copy(data = mergedSnap, isOffline = false)
                                            }
                                        ) { data ->
                                            val svcPair = (svcsRes as? ApiResult.Success)?.data
                                            val supPair = (supRes as? ApiResult.Success)?.data
                                            data.copy(
                                                universityServices = svcPair?.first ?: data.universityServices,
                                                adminRequests = svcPair?.second ?: data.adminRequests,
                                                supportTickets = supPair?.first ?: data.supportTickets,
                                                complaints = supPair?.second ?: data.complaints,
                                            )
                                        }
                                        persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                    } else {
                                        handleBackendFailure(svcsRes)
                                    }
                                }
                            }
                            UserRole.STAFF_SUPPORT -> {
                                val res = runFetch { service.fetchSupportOnly(currentUser) }
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                if (res is ApiResult.Success) {
                                    val (tkts, cmps) = res.data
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
                                            supportTickets = tkts ?: data.supportTickets,
                                            complaints = cmps ?: data.complaints,
                                        )
                                    }
                                    persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                } else {
                                    handleBackendFailure(res)
                                }
                            }
                            UserRole.STAFF_FINANCE -> {
                                val res = runFetch { service.fetchFinanceBundleOnly() }
                                if (authSessionGeneration.get() != opGeneration) return@launch
                                if (res is ApiResult.Success) {
                                    val bundle = res.data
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
                                            financeAssessments = bundle.assessments ?: data.financeAssessments,
                                            paymentTransactions = bundle.transactions ?: data.paymentTransactions,
                                        )
                                    }
                                    persistCachedSnapshot(snap, expectedGeneration = opGeneration)
                                } else {
                                    handleBackendFailure(res)
                                }
                            }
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
            SguRoute.ChatList -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val user = _uiState.value.currentUser
                        val usersById = _uiState.value.data.users.associateBy { it.id }
                        when (val res = runFetch { service.getConversations(user, usersById) }) {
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
            SguRoute.CommunityFeed -> {
                viewModelScope.launch {
                    beginSync(showManualSpinner)
                    try {
                        val usersById = _uiState.value.data.users.associateBy { it.id }
                        val savedIds = _uiState.value.data.savedPostIds
                        when (val res = runFetch { service.getCommunityPostsMapped(usersById, savedIds) }) {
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
            SguRoute.CoursesList,
            is SguRoute.CourseDetail,
            SguRoute.CourseRegistration -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchCourseRegistrationBundle(_uiState.value.currentUser) },
                    reduce = { data, (courses, enrollments) ->
                        data.copy(courses = courses, enrollmentRecords = enrollments)
                    }
                )
            }
            SguRoute.GradesOverview,
            is SguRoute.CourseGradesDetail,
            SguRoute.TranscriptView -> {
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
            SguRoute.Timetable,
            SguRoute.ExamsSchedule -> {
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

            is SguRoute.ExamDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchExamsOnly() },
                    reduce = { data, exams -> data.copy(exams = exams) }
                )
            }
            SguRoute.AttendanceOverview -> {
                executeScopedRefresh(silent = silent, 
                    call = { runFetch { service.fetchAttendanceOnly() } },
                    reduce = { data, att -> data.copy(attendanceRecords = att) }
                )
            }
            SguRoute.InstructorAttendance -> {
                executeScopedRefresh(
                    silent = silent,
                    call = { runFetch { service.fetchInstructorAttendanceBundle() } },
                    reduce = { data, bundle ->
                        data.copy(
                            timetable = bundle.timetable ?: data.timetable,
                            attendanceRecords = bundle.attendanceRecords ?: data.attendanceRecords,
                            attendanceExcuses = bundle.excuses ?: data.attendanceExcuses,
                        )
                    },
                )
            }
            SguRoute.FinanceHub,
            SguRoute.FinanceTransactions -> {
                executeScopedRefresh(
                    silent = silent,
                    call = { runFetch { service.fetchFinanceBundleOnly() } },
                    reduce = { data, bundle ->
                        data.copy(
                            financeAssessments = bundle.assessments ?: data.financeAssessments,
                            paymentTransactions = bundle.transactions ?: data.paymentTransactions,
                        )
                    },
                )
            }
            SguRoute.EventsList,
            is SguRoute.EventDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchEventsOnly(_uiState.value.currentUser) },
                    reduce = { data, events -> data.copy(events = events) }
                )
            }
            SguRoute.LibraryCatalog,
            SguRoute.MyBorrowedBooks,
            is SguRoute.BookDetail -> {
                executeScopedRefresh(silent = silent, 
                    call = { service.fetchLibraryBooksOnly() },
                    reduce = { data, books -> data.copy(libraryBooks = books) }
                )
            }
            SguRoute.ServiceCatalog,
            SguRoute.MyRequests,
            is SguRoute.RequestDetail -> {
                executeScopedRefresh(silent = silent,
                    call = { service.fetchServicesOnly(_uiState.value.currentUser) },
                    reduce = { data, (svcs, reqs) ->
                        data.copy(universityServices = svcs, adminRequests = reqs)
                    }
                )
            }
            SguRoute.SupportHome,
            SguRoute.SupportTickets,
            SguRoute.ComplaintsList -> {
                executeScopedRefresh(silent = silent, 
                    call = { runFetch { service.fetchSupportOnly(_uiState.value.currentUser) } },
                    reduce = { data, (tkts, cmps) ->
                        data.copy(
                            supportTickets = tkts ?: data.supportTickets,
                            complaints = cmps ?: data.complaints,
                        )
                    }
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
