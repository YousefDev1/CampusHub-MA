package com.sgu.app

import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.features.admin.AdminViewModel
import com.sgu.app.features.auth.AuthViewModel
import com.sgu.app.features.notifications.NotificationsViewModel
import com.sgu.app.features.profile.ProfileViewModel
import com.sgu.app.features.profile.SecurityViewModel
import com.sgu.app.features.services.ServicesViewModel

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.*
import com.sgu.app.core.data.SguSnapshotCacheCodec
import com.sgu.app.core.model.AdminRequest
import com.sgu.app.core.model.Assignment
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.ComplaintItem
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.FaqItem
import com.sgu.app.core.model.NotificationItem
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.SupportTicket
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.core.network.*
import com.sgu.app.core.network.InMemoryAppPreferences
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.notifications.SguServerUpdateBus
import com.sgu.app.state.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.TimeZone
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class StateAndActionsAuditTest {

    private fun commVm(s: SguAppState) =
        NotificationsViewModel(s.syncService, s.repository, s.userSessionStore)
    private fun servicesVm(s: SguAppState) =
        ServicesViewModel(s.syncService, s.repository, s.userSessionStore)

    private fun adminVm(s: SguAppState) =
        AdminViewModel(s.syncService, s.repository, s.userSessionStore)
    private fun academicVm(s: SguAppState) =
        AcademicViewModel(s.syncService, s.repository, s.userSessionStore)

    private fun profileVm(s: SguAppState) =
        ProfileViewModel(s.syncService!!, s.repository, s.appPreferences, s.userSessionStore)
    private fun authVm(s: SguAppState) =
        AuthViewModel(s.syncService, s.repository, s.appPreferences, s.userSessionStore)

    private val mainDispatcher = UnconfinedTestDispatcher()
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        Dispatchers.setMain(mainDispatcher)
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    private fun awaitCondition(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(15)
        }
        assertTrue("Timed out waiting for async state condition", condition())
    }

    private fun sampleUser(role: UserRole = UserRole.ADMIN, avatarLocalPath: String? = null) = User(
        id = "u-1",
        nameEn = "Omar Ahmed",
        nameAr = "عمر أحمد",
        email = "omar@sgu.edu.eg",
        role = role,
        universityId = "260001",
        facultyEn = "CS",
        facultyAr = "حاسبات",
        departmentEn = "SE",
        departmentAr = "هندسة برمجيات",
        avatarInitials = "OA",
        avatarLocalPath = avatarLocalPath,
        isActive = true,
    )

    private fun newConnectedAppState(
        storage: InMemoryTokenStorage = InMemoryTokenStorage("tok-init", "ref-init"),
        prefs: InMemoryAppPreferences = InMemoryAppPreferences(),
        initialData: SguDataSnapshot = SguDataSnapshot(),
        initialDeviceId: String? = null,
    ): SguAppState {
        val client = SguApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
        )
        return SguAppState(
            repository = SguRepository(initialData),
            syncService = SguRemoteSyncService(client, storage),
            appPreferences = prefs,
            initialDeviceId = initialDeviceId,
        )
    }

    // -----------------------------------------------------------------------
    // 1. T-012 & T-013: updateDataSnapshot + all 6 broken actions + info_requested
    // -----------------------------------------------------------------------

    @Test
    fun sixFixedActions_updateUiStateDataImmediately_andInfoRequestedUsesCorrectSlug() {
        val capturedRequestBodies = CopyOnWriteArrayList<Pair<String, String>>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                val body = request.body.readUtf8()
                capturedRequestBodies += path to body
                return when {
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-1","name":"Admin","email":"admin@sgu.edu.eg","roles":[{"id":1,"slug":"admin","name":"Admin"}]}}"""
                    )
                    path.endsWith("/service-requests/sr-1/status") && request.method == "PATCH" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"id":"sr-1","status":"info_requested"}}""")
                    path.endsWith("/complaints/cmp-1/status") && request.method == "PATCH" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"id":"cmp-1","subject":"Lab AC","status":"resolved","resolution_note":"Fixed"}}""")
                    path.endsWith("/support-tickets/tkt-1/status") && request.method == "PATCH" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"id":"tkt-1","subject":"Wifi","status":"resolved"}}""")
                    path.endsWith("/support-tickets/tkt-1/rate") && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"id":"tkt-1","subject":"Wifi","status":"resolved","rating":5,"feedback":"Great"}}""")
                    path.endsWith("/faqs/faq-1/helpful") && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"helpful_count":42,"not_helpful_count":1}}""")
                    path.endsWith("/notifications/notif-1") && request.method == "DELETE" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"deleted":true,"id":"notif-1"}}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val seed = SguDataSnapshot(
            adminRequests = listOf(
                AdminRequest(
                    id = "sr-1", titleEn = "Transcript", titleAr = "بيان درجات",
                    typeEn = "Academic", typeAr = "أكاديمي",
                    requesterNameEn = "Student", requesterNameAr = "طالب", requesterId = "s-1",
                    status = RequestStatus.PENDING, createdAt = "2026-12-01 10:00",
                    updatedAt = "2026-12-01 10:00", descriptionEn = "Need copy", descriptionAr = "نسخة",
                    timeline = emptyList(),
                )
            ),
            complaints = listOf(
                ComplaintItem(
                    id = "cmp-1", subjectEn = "Lab AC", subjectAr = "تكييف المعمل",
                    categoryEn = "Facilities", categoryAr = "مرافق",
                    descriptionEn = "Broken", descriptionAr = "معطل",
                    isAnonymous = false, status = RequestStatus.PENDING,
                    submittedAt = "2026-12-01 10:00", updatedAt = "2026-12-01 10:00",
                    targetDepartmentEn = "IT", targetDepartmentAr = "IT",
                )
            ),
            supportTickets = listOf(
                SupportTicket(
                    id = "tkt-1", subjectEn = "Wifi", subjectAr = "واي فاي",
                    categoryEn = "IT", categoryAr = "تقنية",
                    descriptionEn = "Cannot connect", descriptionAr = "تعذر الاتصال",
                    status = TicketStatus.OPEN, priority = TicketPriority.HIGH,
                    createdAt = "2026-12-01 10:00", updatedAt = "2026-12-01 10:00",
                    assignedToEn = "Support", assignedToAr = "الدعم",
                    requesterNameEn = "Omar", requesterNameAr = "عمر",
                    messages = emptyList(),
                )
            ),
            faqs = listOf(
                FaqItem(
                    id = "faq-1", categoryEn = "General", categoryAr = "عام",
                    questionEn = "How?", questionAr = "كيف؟",
                    answerEn = "Like this", answerAr = "هكذا",
                    helpfulCount = 41, isMarkedHelpful = false,
                )
            ),
            notifications = listOf(
                NotificationItem(
                    id = "notif-1", titleEn = "Alert", titleAr = "تنبيه",
                    bodyEn = "Body", bodyAr = "نص", timestamp = "2026-12-01 10:00",
                    category = "system", isRead = false,
                )
            ),
        )

        val state = newConnectedAppState(initialData = seed)
        awaitCondition { state.uiState.value.isAuthenticated }
        // Re-seed after initial hydration replaces empty mock responses
        state.updateDataSnapshot { seed }
        assertEquals(state.repository.current(), state.uiState.value.data)

        // 1. updateRequestStatus(INFO_REQUESTED)
        servicesVm(state).updateRequestStatus("sr-1", RequestStatus.INFO_REQUESTED, "Attach ID")
        awaitCondition { state.uiState.value.data.adminRequests.first().status == RequestStatus.INFO_REQUESTED }
        val reqPatchBody = capturedRequestBodies.first { it.first.endsWith("/service-requests/sr-1/status") }.second
        assertTrue("Expected info_requested slug, got $reqPatchBody", reqPatchBody.contains("info_requested"))
        assertFalse("Must not send payment_pending", reqPatchBody.contains("payment_pending"))

        // 2. updateComplaintStatus
        servicesVm(state).updateComplaintStatus("cmp-1", RequestStatus.APPROVED, "Resolved now")
        awaitCondition { state.uiState.value.data.complaints.first().status == RequestStatus.APPROVED }
        assertEquals("Resolved now", state.uiState.value.data.complaints.first().resolutionNoteEn)

        // 3. updateTicketStatus
        servicesVm(state).updateTicketStatus("tkt-1", TicketStatus.RESOLVED)
        awaitCondition { state.uiState.value.data.supportTickets.first().status == TicketStatus.RESOLVED }

        // 4. rateSupportTicket
        servicesVm(state).rateSupportTicket("tkt-1", 5, "Fast help")
        awaitCondition { state.uiState.value.data.supportTickets.first().rating == 5 }
        assertEquals("Fast help", state.uiState.value.data.supportTickets.first().ratingFeedbackEn)

        // 5. toggleFaqHelpful
        servicesVm(state).toggleFaqHelpful("faq-1")
        awaitCondition { state.uiState.value.data.faqs.first().isMarkedHelpful }
        assertEquals(42, state.uiState.value.data.faqs.first().helpfulCount)

        // 6. deleteNotification
        commVm(state).deleteNotification("notif-1")
        awaitCondition { state.uiState.value.data.notifications.isEmpty() }

        // Repository and uiState.data remain strictly identical
        assertEquals(state.repository.current(), state.uiState.value.data)
    }

    // -----------------------------------------------------------------------
    // 2. T-005: logout() clears keys/repo/cache and guards against async logout race
    // -----------------------------------------------------------------------

    @Test
    fun logout_clearsSessionStateImmediately_andSlowLogoutDoesNotWipeSubsequentLogin() {
        val loginCounter = AtomicInteger(0)
        val logoutCompleted = AtomicBoolean(false)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/login") && request.method == "POST" -> {
                        val n = loginCounter.incrementAndGet()
                        MockResponse().setResponseCode(200).setBody(
                            """
                            {
                              "data": {
                                "user": {"id": "u-$n", "name": "User $n", "email": "u$n@sgu.edu.eg"},
                                "access_token": "tok-user-$n",
                                "refresh_token": "ref-user-$n"
                              }
                            }
                            """.trimIndent()
                        )
                    }
                    path.endsWith("/auth/me") -> {
                        val n = loginCounter.get().coerceAtLeast(1)
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"u-$n","name":"User $n","email":"u$n@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                        )
                    }
                    path.endsWith("/auth/logout") -> {
                        logoutCompleted.set(true)
                        MockResponse()
                            .setResponseCode(200)
                            .setBodyDelay(350, TimeUnit.MILLISECONDS)
                            .setBody("{}")
                    }
                    path.endsWith("/courses") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"c-1","code":"CS101","title":"Intro CS","credits":3}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val storage = InMemoryTokenStorage()
        val prefs = InMemoryAppPreferences()
        val state = newConnectedAppState(storage = storage, prefs = prefs)

        // Login as user 1
        val auth = authVm(state)
        assertTrue(auth.loginWithCredentials("u1@sgu.edu.eg", "Secret123!"))
        awaitCondition { state.uiState.value.isAuthenticated && state.uiState.value.currentUser.id == "u-1" }
        assertNotNull(prefs.getCachedUserJson())

        // Navigate so sessionLoadedRouteKeys contains "courses"
        assertTrue(state.navigateTo(SguRoute.CoursesList))
        awaitCondition { state.uiState.value.data.courses.isNotEmpty() }

        // Logout with slow network /auth/logout, then immediately log in as user 2
        state.logout()
        assertFalse(state.uiState.value.isAuthenticated)
        assertTrue(state.repository.current().courses.isEmpty())
        assertNull(prefs.getCachedUserJson())
        assertNull(prefs.getCachedSnapshotJson())

        assertTrue(auth.loginWithCredentials("u2@sgu.edu.eg", "Secret123!"))
        awaitCondition(timeoutMs = 5_000) {
            state.uiState.value.isAuthenticated && state.uiState.value.currentUser.id == "u-2"
        }
        Thread.sleep(450)

        assertTrue("Slow /auth/logout should have completed before/without clearing user 2", logoutCompleted.get())
        assertEquals("tok-user-2", storage.getAccessToken())
        assertTrue(state.uiState.value.isAuthenticated)

        // Clear courses locally and verify sessionLoadedRouteKeys was cleared on logout so navigation reloads them
        state.updateDataSnapshot { it.copy(courses = emptyList()) }
        assertTrue(state.navigateTo(SguRoute.CoursesList))
        awaitCondition { state.uiState.value.data.courses.isNotEmpty() }
    }

    // -----------------------------------------------------------------------
    // 3. T-006: ProfileViewModel.changePassword supports 2FA challenge and refreshes currentUser
    // -----------------------------------------------------------------------

    @Test
    fun changePassword_withTwoFactorRequired_transitionsToTwoFactorChallengeInsteadOfLogout() {
        val logoutCalls = AtomicInteger(0)
        val loginCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-1","name":"Omar","email":"omar@sgu.edu.eg","two_factor_enabled":true,"roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/auth/change-password") -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"message":"Password updated"}}""")
                    path.endsWith("/auth/login") -> {
                        loginCalls.incrementAndGet()
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":{"two_factor_required":true,"challenge_token":"chk-2fa-99"}}"""
                        )
                    }
                    path.endsWith("/auth/2fa/login") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"access_token":"tok-after-2fa","refresh_token":"ref-after-2fa"}}"""
                    )
                    path.endsWith("/auth/logout") -> {
                        logoutCalls.incrementAndGet()
                        MockResponse().setResponseCode(200).setBody("{}")
                    }
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val prefs = InMemoryAppPreferences()
        val sessionStore = UserSessionStore("dev-2fa-test")
        val client = SguApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString())
        val syncService = SguRemoteSyncService(client, storage)
        val repo = SguRepository()
        val auth = AuthViewModel(syncService, repo, prefs, sessionStore)
        val state = SguAppState(repository = repo, syncService = syncService, appPreferences = prefs, userSessionStore = sessionStore)
        awaitCondition { state.uiState.value.isAuthenticated }

        var completed = false
        SecurityViewModel(state.syncService!!, state.repository, state.appPreferences, state.userSessionStore).changePassword("OldPass123!", "NewPass456!") { completed = it }
        awaitCondition { completed && state.uiState.value.pendingTwoFactorChallengeToken == "chk-2fa-99" }

        assertEquals(0, logoutCalls.get())
        assertEquals(1, loginCalls.get())
        assertEquals(SguRoute.Login, state.uiState.value.currentRoute)
        assertFalse(state.uiState.value.isAuthenticated)

        auth.submitTwoFactorLoginCode("123456")
        awaitCondition { state.uiState.value.isAuthenticated }
        assertEquals("tok-after-2fa", storage.getAccessToken())
        assertNull(state.uiState.value.pendingTwoFactorChallengeToken)
    }

    @Test
    fun changePassword_withoutTwoFactor_refreshesCurrentUserAndPersistsSession() {
        val meCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/me") -> {
                        val n = meCalls.incrementAndGet()
                        val name = if (n == 1) "Omar Old" else "Omar Refreshed"
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"u-1","name":"$name","email":"omar@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                        )
                    }
                    path.endsWith("/auth/change-password") -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"message":"ok"}}""")
                    path.endsWith("/auth/login") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"access_token":"tok-fresh","refresh_token":"ref-fresh"}}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val storage = InMemoryTokenStorage("tok-1", "ref-1")
        val prefs = InMemoryAppPreferences()
        val sessionStore = UserSessionStore("dev-2fa-test")
        val client = SguApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString())
        val syncService = SguRemoteSyncService(client, storage)
        val repo = SguRepository()
        val auth = AuthViewModel(syncService, repo, prefs, sessionStore)
        val state = SguAppState(repository = repo, syncService = syncService, appPreferences = prefs, userSessionStore = sessionStore)
        awaitCondition { state.uiState.value.currentUser.nameEn == "Omar Old" }

        var okResult = false
        SecurityViewModel(state.syncService!!, state.repository, state.appPreferences, state.userSessionStore).changePassword("OldPass123!", "NewPass456!") { okResult = it }
        awaitCondition { okResult && state.uiState.value.currentUser.nameEn == "Omar Refreshed" }

        assertEquals("tok-fresh", storage.getAccessToken())
        assertTrue(state.uiState.value.isAuthenticated)
    }

    // -----------------------------------------------------------------------
    // 4. T-016 & T-017: CoursesList silent load, empty 200 [], mergePreservingLoadedData, syncDelta persist
    // -----------------------------------------------------------------------

    @Test
    fun silentCoursesListLoad_empty200ResponseClearsStaleData_andSyncDeltaPersistsSnapshot() {
        val returnEmptyCourses = AtomicBoolean(false)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-1","name":"Student","email":"s@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/courses") -> {
                        if (returnEmptyCourses.get()) {
                            MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                        } else {
                            MockResponse().setResponseCode(200).setBody(
                                """{"data":[{"id":"c-1","code":"CS101","title":"Intro CS","credits":3}]}"""
                            )
                        }
                    }
                    path.endsWith("/sync/delta") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {
                          "data": {
                            "server_time": "2026-12-01T12:00:00Z",
                            "entities": {
                              "announcements": [{"id":"ann-delta","title":"Delta Notice","body":"Updated"}]
                            }
                          }
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val prefs = InMemoryAppPreferences()
        val state = newConnectedAppState(prefs = prefs)
        awaitCondition { state.uiState.value.isAuthenticated }

        // Silent navigation to CoursesList loads courses (T-017)
        state.updateDataSnapshot { it.copy(courses = emptyList()) }
        assertTrue(state.navigateTo(SguRoute.CoursesList))
        awaitCondition { state.uiState.value.data.courses.size == 1 }

        // Manual refresh when server returns 200 OK [] clears stale courses (T-016)
        returnEmptyCourses.set(true)
        state.refreshCurrentScreen(silent = false)
        awaitCondition { !state.uiState.value.isSyncing && state.uiState.value.data.courses.isEmpty() }

        // mergePreservingLoadedData preserves ONLY failed endpoints while honoring 200 OK [] on succeeded endpoints
        val existing = SguDataSnapshot(
            courses = listOf(
                Course(
                    id = "c-old", code = "CS1", nameEn = "Old", nameAr = "قديم",
                    credits = 3, instructorEn = "", instructorAr = "",
                    departmentEn = "", departmentAr = "", semesterEn = "", semesterAr = "",
                    enrolledCount = 1, capacity = 30, progress = 0f,
                )
            ),
            timetable = listOf(
                TimetableEntry(
                    id = "tt-old", courseId = "c-old", courseCode = "CS1",
                    courseNameEn = "Old", courseNameAr = "قديم",
                    dayOfWeekEn = "Monday", dayOfWeekAr = "الاثنين",
                    startTime = "09:00", endTime = "10:00", room = "R1",
                    buildingEn = "B1", buildingAr = "B1", typeEn = "Lec", typeAr = "محاضرة",
                    instructorEn = "Dr", instructorAr = "د", dayIndex = 2,
                )
            )
        )
        val merged = state.mergePreservingLoadedData(
            existing = existing,
            incoming = SguDataSnapshot(),
            syncWarnings = listOf("/class-sessions: 500 Internal Server Error"),
        )
        assertTrue("Succeeded /courses [] must clear stale courses", merged.courses.isEmpty())
        assertEquals("Failed /class-sessions must preserve timetable", 1, merged.timetable.size)

        // syncDelta persists updated snapshot
        prefs.setCachedSnapshotJson(null)
        state.syncDelta()
        awaitCondition { state.uiState.value.data.announcements.any { it.id == "ann-delta" } }
        awaitCondition {
            val cached = SguSnapshotCacheCodec.decode(prefs.getCachedSnapshotJson())
            cached?.announcements?.any { it.id == "ann-delta" } == true
        }
    }

    // -----------------------------------------------------------------------
    // 5. T-019 & T-025: Local timezone conversion & SguServerUpdateBus delta sync
    // -----------------------------------------------------------------------

    @Test
    fun realtimeTimestamp_convertsUtcToLocalTime_andServerUpdateBusTriggersSyncDelta() {
        val prevTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Africa/Cairo")) // UTC+2
            val state = SguAppState()
            assertEquals("2026-12-01 12:30", state.formatIsoToLocalTimestamp("2026-12-01T10:30:00Z"))
            assertEquals("2026-12-01 12:30", state.formatIsoToLocalTimestamp("2026-12-01T10:30:00.000000Z"))
            assertEquals("2026-12-01 12:30", state.formatIsoToLocalTimestamp("2026-12-01T10:30:00+00:00"))
        } finally {
            TimeZone.setDefault(prevTz)
        }

        val deltaCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-1","name":"Student","email":"s@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/sync/delta") -> {
                        val call = deltaCalls.incrementAndGet()
                        val body = if (call >= 2) {
                            """{"data":{"server_time":"2026-12-01T14:00:00Z","entities":{"notifications":[{"id":"n-push","title":"Push","body":"Arrived"}]}}}"""
                        } else {
                            """{"data":{"server_time":"2026-12-01T12:00:00Z","entities":{}}}"""
                        }
                        MockResponse().setResponseCode(200).setBody(body)
                    }
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val connected = newConnectedAppState()
        awaitCondition { connected.uiState.value.isAuthenticated }
        SguServerUpdateBus.notifyUpdate("notification")
        awaitCondition { connected.uiState.value.data.notifications.any { it.id == "n-push" } }
    }

    // -----------------------------------------------------------------------
    // 6. T-020: Notification pagination perPage consistency
    // -----------------------------------------------------------------------

    @Test
    fun notificationPagination_usesConsistentPerPageBetweenInitialAndLoadMore() {
        val requestedPages = CopyOnWriteArrayList<Pair<String?, String?>>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val url = request.requestUrl!!
                val path = url.encodedPath
                return when {
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-1","name":"Student","email":"s@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/notifications") -> {
                        val page = url.queryParameter("page")
                        val perPage = url.queryParameter("per_page")
                        requestedPages += page to perPage
                        if (page == "2") {
                            MockResponse().setResponseCode(200).setBody(
                                """{"data":[{"id":"n-51","title":"P2","body":"B2"}],"meta":{"current_page":2,"last_page":2}}"""
                            )
                        } else {
                            MockResponse().setResponseCode(200).setBody(
                                """{"data":[{"id":"n-1","title":"P1","body":"B1"}],"meta":{"current_page":1,"last_page":2}}"""
                            )
                        }
                    }
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val state = newConnectedAppState()
        awaitCondition { state.uiState.value.isAuthenticated }
        requestedPages.clear()

        state.navigateTo(SguRoute.NotificationsCenter)
        awaitCondition { !state.uiState.value.isSyncing }
        state.refreshCurrentScreen(silent = false)
        awaitCondition { requestedPages.any { it.first == "1" } && !state.uiState.value.isSyncing }
        val cVm = commVm(state)
        cVm.loadMoreNotifications()
        awaitCondition { state.uiState.value.data.notifications.any { it.id == "n-51" } }

        val p1 = requestedPages.first { it.first == "1" }
        val p2 = requestedPages.first { it.first == "2" }
        assertEquals(p1.second, p2.second)
        assertEquals("50", p2.second)
        assertFalse(cVm.uiState.value.notificationsHasMore)
    }

    // -----------------------------------------------------------------------
    // 7. T-021 & T-022: No enrollmentId fallback + MANAGE_ATTENDANCE check
    // -----------------------------------------------------------------------

    @Test
    fun dropCourseAndCreateGrade_neverFallbackEnrollmentId_andSaveAttendanceChecksManageAttendance() {
        val recordedCalls = CopyOnWriteArrayList<Pair<String, String>>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                val body = request.body.readUtf8()
                recordedCalls += "${request.method} $path" to body
                return when {
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-ta","name":"TA","email":"ta@sgu.edu.eg","roles":[{"id":2,"slug":"instructor","name":"Instructor"}]}}"""
                    )
                    path.endsWith("/offerings/off-1/roster") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"student_id":"stu-1","name":"Ali","enrollment_id":"enr-real-1"}]}"""
                    )
                    path.endsWith("/grades") && request.method == "POST" -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":"gr-1","enrollment_id":"enr-real-1","course_offering_id":"off-1","student_id":"stu-1","numeric_score":91,"letter_grade":"A","status":"draft"}}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val state = newConnectedAppState()
        awaitCondition { state.uiState.value.isAuthenticated }
        recordedCalls.clear()

        // Drop course without enrollmentRecord must fail closed without DELETE /enrollments/c-missing
        val dropVm = academicVm(state)
        dropVm.dropCourse("c-missing")
        assertTrue(dropVm.uiState.value.isBannerError)
        assertFalse(recordedCalls.any { it.first.contains("/enrollments/") })

        // Create grade without enrollmentRecord and without roster match must fail closed
        var failedOk: Boolean? = null
        academicVm(state).createGrade("off-missing", "stu-1", 90.0) { failedOk = it }
        awaitCondition { failedOk != null }
        assertEquals(false, failedOk)
        assertFalse(recordedCalls.any { it.first.startsWith("POST ") && it.first.endsWith("/grades") })

        // Create grade resolves real enrollment_id from /offerings/off-1/roster
        var createdOk: Boolean? = null
        academicVm(state).createGrade("off-1", "stu-1", 91.0) { createdOk = it }
        awaitCondition { createdOk == true }
        val gradePost = recordedCalls.first { it.first.startsWith("POST ") && it.first.endsWith("/grades") }
        assertTrue(gradePost.second.contains("enr-real-1"))

        // Student cannot save attendance session (MANAGE_ATTENDANCE check)
        val studentState = SguAppState(
            repository = SguRepository(),
            syncService = null,
        )
        studentState.updateDataSnapshot(
            updateUi = { s, snap -> s.copy(currentUser = sampleUser(UserRole.STUDENT), data = snap) }
        ) { it }
        var attOk: Boolean? = null
        val attVm = academicVm(studentState)
        attVm.saveAttendanceSession("cls-1", listOf("stu-1" to AttendanceStatus.PRESENT)) { attOk = it }
        assertEquals(false, attOk)
        assertTrue(attVm.uiState.value.isBannerError)
    }

    // -----------------------------------------------------------------------
    // 8. T-023 & T-011: No "Just now", old avatar deleted, device UUID persisted
    // -----------------------------------------------------------------------

    @Test
    fun noHardcodedJustNow_oldAvatarDeletedOnUpdateAndLogout_andDeviceUuidReused() {
        val oldAvatarFile = File.createTempFile("old_avatar_", ".jpg").apply { writeText("old") }
        val newAvatarFile = File.createTempFile("new_avatar_", ".png").apply { writeText("new") }
        try {
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/auth/me") && request.method == "GET" -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"u-1","name":"Student","email":"s@sgu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                        )
                        path.endsWith("/auth/me") && request.method == "PATCH" -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"u-1","name":"Student","email":"s@sgu.edu.eg","avatar_media_id":"med-1","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                        )
                        path.endsWith("/media/upload-init") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"med-1","media_public_id":"med-1","upload_url":"${server.url("/r2/put")}"}}"""
                        )
                        path.startsWith("/r2/put") -> MockResponse().setResponseCode(200)
                        path.endsWith("/media/confirm") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"med-1","media_public_id":"med-1"}}"""
                        )
                        path.endsWith("/media/med-1/download") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"download_url":"https://cdn.example.com/avatar.png"}}"""
                        )
                        path.endsWith("/assignments/a-1/submit") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"sub-1","assignment_id":"a-1","student_id":"u-1","status":"submitted","submitted_at":"2026-12-01T10:00:00Z"}}"""
                        )
                        path.endsWith("/support-tickets/t-1/reply") -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"id":"msg-1","ticket_id":"t-1","body":"Hello"}}"""
                        )
                        else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    }
                }
            }

            val seed = SguDataSnapshot(
                assignments = listOf(
                    Assignment(
                        id = "a-1", courseId = "c-1", courseCode = "CS101",
                        titleEn = "HW1", titleAr = "واجب 1",
                        descriptionEn = "", descriptionAr = "",
                        dueDate = "2026-12-10",
                        status = AssignmentStatus.PENDING,
                        maxScore = 100,
                    )
                ),
                supportTickets = listOf(
                    SupportTicket(
                        id = "t-1", subjectEn = "Help", subjectAr = "مساعدة",
                        categoryEn = "IT", categoryAr = "IT",
                        descriptionEn = "Need help", descriptionAr = "أحتاج مساعدة",
                        status = TicketStatus.OPEN, priority = TicketPriority.MEDIUM,
                        createdAt = "2026-12-01 09:00", updatedAt = "2026-12-01 09:00",
                        assignedToEn = "Support", assignedToAr = "الدعم",
                        requesterNameEn = "Omar", requesterNameAr = "عمر",
                        messages = emptyList(),
                    )
                ),
            )

            val state = newConnectedAppState(
                initialData = seed,
                initialDeviceId = "persisted-device-uuid-777",
            )
            assertEquals("persisted-device-uuid-777", state.sessionDeviceId)
            awaitCondition { state.uiState.value.isAuthenticated }

            // Re-seed assignment & ticket, and attach oldAvatarFile to currentUser
            state.updateDataSnapshot(
                updateUi = { s, snap -> s.copy(currentUser = s.currentUser.copy(avatarLocalPath = oldAvatarFile.absolutePath), data = snap) }
            ) { seed }

            state.userSessionStore.update { it.copy(currentUser = it.currentUser.copy(avatarLocalPath = oldAvatarFile.absolutePath)) }
            // 1. submitAssignment uses formatted timestamp (not "Just now")
            var subOk = false
            academicVm(state).submitAssignment("a-1", "Done") { subOk = it }
            awaitCondition { subOk }
            val submittedAt = state.uiState.value.data.assignments.first().submittedAt.orEmpty()
            assertFalse("Must not use hardcoded Just now", submittedAt.contains("Just now", ignoreCase = true))
            assertTrue(submittedAt.isNotBlank())

            // 2. replyToSupportTicket uses formatted local timestamp (not "Just now")
            servicesVm(state).replyToSupportTicket("t-1", "Hello")
            awaitCondition { state.uiState.value.data.supportTickets.first().messages.isNotEmpty() }
            val replyTs = state.uiState.value.data.supportTickets.first().messages.first().timestamp
            assertFalse("Must not use hardcoded Just now", replyTs.contains("Just now", ignoreCase = true))
            assertTrue(replyTs.isNotBlank())

            // 3. updateProfileAvatar deletes oldAvatarFile and keeps newAvatarFile
            var avatarOk = false
            profileVm(state).updateProfileAvatar(
                localPath = newAvatarFile.absolutePath,
                bytes = byteArrayOf(1, 2, 3, 4),
                filename = "avatar.png",
                mimeType = "image/png",
            ) { avatarOk = it }
            awaitCondition { avatarOk }
            assertFalse("Old avatar file should be deleted", oldAvatarFile.exists())
            assertTrue("New avatar file should remain while signed in", newAvatarFile.exists())

            // 4. logout deletes current avatarLocalPath file
            state.logout()
            assertFalse("Active avatar file should be deleted on logout", newAvatarFile.exists())
        } finally {
            oldAvatarFile.delete()
            newAvatarFile.delete()
        }
    }

    @Test
    fun courseRegistration_syncsCoursesAndEnrollmentsAndRejectsBlankOfferingEnroll() {
        val enrollPostCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/courses") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"c-open","code":"CS101","title":"Intro CS","credits":3},{"id":"c-no-off","code":"CS499","title":"Seminar","credits":2}]}"""
                    )
                    path.endsWith("/offerings") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"off-101","course_id":"c-open","term_id":"t-1","capacity":30,"enrolled_count":10,"status":"open"}]}"""
                    )
                    path.endsWith("/enrollments") && request.method == "POST" -> {
                        enrollPostCalls.incrementAndGet()
                        MockResponse().setResponseCode(201).setBody("""{"data":{"id":"enr-new","student_id":"1","course_offering_id":"off-101","status":"enrolled"}}""")
                    }
                    path.endsWith("/enrollments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"enr-101","student_id":"1","course_offering_id":"off-101","status":"enrolled"}]}"""
                    )
                    path.endsWith("/terms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"t-1","name":"Fall 2026","code":"F26","is_current":true}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val state = newConnectedAppState()
        val student = sampleUser(role = UserRole.STUDENT).copy(studentNumericId = "1")
        state.updateDataSnapshot(
            updateUi = { s, snap -> s.copy(isAuthenticated = true, currentUser = student, data = snap) }
        ) { SguDataSnapshot() }

        assertTrue(state.navigateTo(SguRoute.CourseRegistration))
        awaitCondition { state.uiState.value.data.courses.size == 2 && state.uiState.value.data.enrollmentRecords.size == 1 }

        // Course with blank offeringId must be rejected cleanly without calling POST /enrollments
        val enrollVm = academicVm(state)
        enrollVm.enrollInCourse("c-no-off")
        assertTrue(enrollVm.uiState.value.isBannerError)
        assertEquals(0, enrollPostCalls.get())
    }
}
