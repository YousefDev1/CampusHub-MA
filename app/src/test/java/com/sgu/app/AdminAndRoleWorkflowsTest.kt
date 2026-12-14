package com.sgu.app

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.fetchAdminManageData
import com.sgu.app.features.academic.AcademicViewModel
import com.sgu.app.features.admin.AdminViewModel
import com.sgu.app.features.auth.AuthViewModel
import com.sgu.app.features.services.ServicesViewModel
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.model.AnalyticsSummary
import com.sgu.app.core.model.ComplaintItem
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.EnrollmentRecord
import com.sgu.app.core.model.FacultyItem
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.SupportTicket
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.InMemoryAppPreferences
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.network.SguApiClient
import com.sgu.app.state.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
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
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class AdminAndRoleWorkflowsTest {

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
        assertTrue("Timed out waiting for async condition", condition())
    }

    private fun newSessionStore(role: UserRole, userId: String = "u-actor"): UserSessionStore =
        UserSessionStore("dev-role-test").apply {
            update {
                it.copy(
                    isAuthenticated = true,
                    currentUser = User.empty().copy(
                        id = userId,
                        nameEn = "Actor ${role.name}",
                        nameAr = role.displayNameAr,
                        email = "actor@sgu.edu.eg",
                        role = role,
                        institutionNumericId = "1",
                    ),
                )
            }
        }

    private fun newSyncService(): SguRemoteSyncService {
        val storage = InMemoryTokenStorage("tok-role", "ref-role")
        val client = SguApiClient(tokenStorage = storage, baseUrl = server.url("/api/v1").toString())
        return SguRemoteSyncService(client, storage)
    }

    @Test
    fun userRole_backendSlug_mapsAllSevenRolesIncludingSupportAgent() {
        assertEquals("university_admin", UserRole.ADMIN.backendSlug)
        assertEquals("instructor", UserRole.TEACHING_ASSISTANT.backendSlug)
        assertEquals("academic_affairs", UserRole.STAFF_ACADEMIC_AFFAIRS.backendSlug)
        assertEquals("student_affairs_staff", UserRole.STAFF_STUDENT_AFFAIRS.backendSlug)
        assertEquals("department_head", UserRole.STAFF_DEPT_HEAD.backendSlug)
        assertEquals("support_agent", UserRole.STAFF_SUPPORT.backendSlug)
        assertEquals("finance_officer", UserRole.STAFF_FINANCE.backendSlug)
        assertEquals("staff", UserRole.STAFF_GENERAL.backendSlug)
        assertEquals("student", UserRole.STUDENT.backendSlug)
    }

    @Test
    fun instructorAttendanceAndExcuseReview_worksForTeachingAssistantAndBlocksNonTa() {
        val capturedPaths = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                capturedPaths += "${request.method} $path"
                return when {
                    request.method == "POST" && path.endsWith("/attendance/sessions") ->
                        MockResponse().setResponseCode(201).setBody("""{"data":{"id":"att-sess-1"}}""")
                    request.method == "POST" && path.endsWith("/attendance/excuses/exc-1/approve") ->
                        MockResponse().setResponseCode(200).setBody("""{"data":{"id":"exc-1","status":"approved"}}""")
                    request.method == "POST" && path.endsWith("/attendance/excuses/exc-2/reject") ->
                        MockResponse().setResponseCode(200).setBody("""{"data":{"id":"exc-2","status":"rejected"}}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val repo = SguRepository(
            SguDataSnapshot(
                attendanceExcuses = listOf(
                    com.sgu.app.core.model.AttendanceExcuse(
                        id = "exc-1",
                        attendanceRecordId = "att-1",
                        studentId = "stu-1",
                        studentNameEn = "Salma Nabil",
                        studentNameAr = "سلمى نبيل",
                        courseCode = "CS201",
                        courseNameEn = "Algorithms",
                        courseNameAr = "الخوارزميات",
                        sessionDate = "2026-10-05",
                        reason = "Medical report",
                        status = com.sgu.app.core.model.ExcuseStatus.PENDING,
                    ),
                    com.sgu.app.core.model.AttendanceExcuse(
                        id = "exc-2",
                        attendanceRecordId = "att-2",
                        studentId = "stu-2",
                        studentNameEn = "Kareem Adel",
                        studentNameAr = "كريم عادل",
                        courseCode = "CS201",
                        courseNameEn = "Algorithms",
                        courseNameAr = "الخوارزميات",
                        sessionDate = "2026-10-05",
                        reason = "Travel",
                        status = com.sgu.app.core.model.ExcuseStatus.PENDING,
                    ),
                )
            )
        )

        val taVm = AcademicViewModel(newSyncService(), repo, newSessionStore(UserRole.TEACHING_ASSISTANT))
        taVm.saveAttendanceSession(
            classSessionId = "sess-1",
            records = listOf("stu-1" to com.sgu.app.core.model.AttendanceStatus.PRESENT),
            remarks = "Lab 1",
        )
        awaitCondition { capturedPaths.any { it.endsWith("/attendance/sessions") } }

        taVm.approveAttendanceExcuse("exc-1")
        awaitCondition { repo.current().attendanceExcuses.first { it.id == "exc-1" }.status == com.sgu.app.core.model.ExcuseStatus.APPROVED }

        taVm.rejectAttendanceExcuse("exc-2")
        awaitCondition { repo.current().attendanceExcuses.first { it.id == "exc-2" }.status == com.sgu.app.core.model.ExcuseStatus.REJECTED }

        // Student cannot approve excuses
        val studentVm = AcademicViewModel(newSyncService(), repo, newSessionStore(UserRole.STUDENT))
        val countBefore = capturedPaths.size
        studentVm.approveAttendanceExcuse("exc-1")
        assertTrue(studentVm.uiState.value.isBannerError)
        assertEquals(countBefore, capturedPaths.size)
    }

    @Test
    fun roleManageSync_fetchesComplaintsForStudentAffairsAndPreservesAdminCacheOnFailure() {
        val hitPaths = CopyOnWriteArrayList<String>()
        var failAdminEndpoints = false
        var activeLoginRole = "student_affairs_staff"
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                hitPaths += path
                if (path.endsWith("/auth/login")) {
                    return MockResponse().setResponseCode(200).setBody(
                        """{"data":{"user":{"id":"u-actor","name":"Noura Staff","email":"staff@sgu.edu.eg"},"access_token":"jwt-role","refresh_token":"ref-role"}}"""
                    )
                }
                if (path.endsWith("/auth/me")) {
                    return MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-actor","name":"Noura Staff","email":"staff@sgu.edu.eg","roles":[{"id":4,"slug":"$activeLoginRole","name":"Staff"}]}}"""
                    )
                }
                if (failAdminEndpoints) {
                    return MockResponse().setResponseCode(500).setBody("""{"message":"Server error"}""")
                }
                return when {
                    path.endsWith("/users") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"cached-u","name":"Cached User","email":"cached@sgu.edu.eg","status":"active","roles":[{"id":1,"slug":"student","name":"Student"}]}]}"""
                    )
                    path.endsWith("/announcements") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"ann-cached","title":"Cached Notice","body":"Details","scope":"university","status":"published","created_at":"2026-12-01T10:00:00Z"}]}"""
                    )
                    path.endsWith("/service-categories") -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    path.endsWith("/service-requests") -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    path.endsWith("/support-tickets") -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    path.endsWith("/complaints") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"cmp-live","subject":"Schedule clash","category":"academic","description":"Overlap","status":"open","is_anonymous":false}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        // 1. Student Affairs RoleManage refresh hits BOTH service-requests and complaints
        val affairsApp = SguAppState(SguRepository(), newSyncService())
        val affairsAuth = AuthViewModel(affairsApp.syncService, affairsApp.repository, affairsApp.appPreferences, affairsApp.userSessionStore)
        assertTrue(affairsAuth.loginWithCredentials("affairs@sgu.edu.eg", "Secret123!"))
        awaitCondition { affairsApp.uiState.value.isAuthenticated && affairsApp.uiState.value.currentUser.role == UserRole.STAFF_STUDENT_AFFAIRS }
        assertTrue(affairsApp.navigateTo(SguRoute.RoleManage))
        affairsApp.refreshCurrentScreen()
        awaitCondition { affairsApp.uiState.value.data.complaints.any { it.id == "cmp-live" } }
        assertTrue(hitPaths.any { it.endsWith("/service-requests") })
        assertTrue(hitPaths.any { it.endsWith("/complaints") })

        // 2. Admin Manage failure does NOT wipe cached data
        activeLoginRole = "university_admin"
        val adminApp = SguAppState(SguRepository(), newSyncService())
        val adminAuth = AuthViewModel(adminApp.syncService, adminApp.repository, adminApp.appPreferences, adminApp.userSessionStore)
        assertTrue(adminAuth.loginWithCredentials("admin@sgu.edu.eg", "Secret123!"))
        awaitCondition { adminApp.uiState.value.isAuthenticated && adminApp.uiState.value.currentUser.role == UserRole.ADMIN }
        assertTrue(adminApp.navigateTo(SguRoute.RoleManage))
        awaitCondition {
            !adminApp.uiState.value.isSyncing &&
                !adminApp.uiState.value.isLoading &&
                adminApp.uiState.value.data.users.any { it.id == "cached-u" } &&
                adminApp.uiState.value.data.announcements.any { it.id == "ann-cached" }
        }

        val cachedUsersBefore = adminApp.uiState.value.data.users.size
        val cachedAnnsBefore = adminApp.uiState.value.data.announcements.size
        assertTrue(cachedUsersBefore >= 1 && cachedAnnsBefore >= 1)

        failAdminEndpoints = true
        val failedRes = runBlocking {
            val svc = adminApp.syncService!!
            svc.clearCache()
            svc.fetchAdminManageData()
        }
        assertTrue(failedRes is ApiResult.HttpError)

        adminApp.refreshCurrentScreen()
        awaitCondition { !adminApp.uiState.value.isManualRefreshing && adminApp.uiState.value.lastBannerMessageEn != null }
        assertEquals(cachedUsersBefore, adminApp.uiState.value.data.users.size)
        assertTrue(adminApp.uiState.value.data.users.any { it.id == "cached-u" })
        assertEquals(cachedAnnsBefore, adminApp.uiState.value.data.announcements.size)
        assertTrue(adminApp.uiState.value.data.announcements.any { it.id == "ann-cached" })
    }
}
