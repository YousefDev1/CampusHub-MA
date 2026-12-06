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
        assertEquals("student", UserRole.STUDENT.backendSlug)
    }

    @Test
    fun adminCreateUser_withStaffSupportRole_sendsSupportAgentSlugAndUpdatesSnapshot() {
        val capturedBodies = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                if (request.method == "POST" && path.endsWith("/users")) {
                    capturedBodies += request.body.readUtf8()
                    return MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":"u-sup-new","name":"Heba Desk","name_ar":"هبة الدعم","email":"heba@sgu.edu.eg","status":"active","roles":[{"id":7,"slug":"support_agent","name":"Support Agent"}]}}"""
                    )
                }
                return MockResponse().setResponseCode(404)
            }
        }

        val repo = SguRepository(
            SguDataSnapshot(
                institutionNumericId = "1",
                analyticsSummary = AnalyticsSummary(
                    totalUsers = 10,
                    totalCourses = 4,
                    totalEnrollments = 20,
                    openSupportTickets = 2,
                    announcementsPublished = 3,
                ),
            )
        )
        val vm = AdminViewModel(newSyncService(), repo, newSessionStore(UserRole.ADMIN))

        var created: User? = null
        vm.adminCreateUser(
            name = "Heba Desk",
            email = "heba@sgu.edu.eg",
            password = "Password123!",
            role = UserRole.STAFF_SUPPORT,
            nameAr = "هبة الدعم",
        ) { created = it }

        awaitCondition { created != null }
        assertEquals(1, capturedBodies.size)
        assertTrue(capturedBodies.first().contains(""""role_slug":"support_agent""""))
        assertFalse(capturedBodies.first().contains("staff_support"))
        assertEquals(UserRole.STAFF_SUPPORT, created?.role)
        assertEquals(UserRole.STAFF_SUPPORT, repo.current().users.first().role)
        assertEquals(11, repo.current().analyticsSummary?.totalUsers)
        assertFalse(vm.uiState.value.isBannerError)
    }

    @Test
    fun adminAssignUserRole_andOrgCrud_workEndToEndAndRespectAdminRbac() {
        val requests = CopyOnWriteArrayList<Pair<String, String>>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                val body = request.body.readUtf8()
                requests += "${request.method} $path" to body
                return when {
                    request.method == "POST" && path.endsWith("/users/u-2/roles") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"u-2","name":"Tariq Ali","email":"tariq@sgu.edu.eg","status":"active","roles":[{"id":6,"slug":"department_head","name":"Department Head"}]}}"""
                    )
                    request.method == "POST" && path.endsWith("/departments") -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":5,"institution_id":1,"faculty_id":2,"name":"Artificial Intelligence","code":"AI"}}"""
                    )
                    request.method == "POST" && path.endsWith("/courses") -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":9,"public_id":"crs-ai-101","institution_id":1,"department_id":5,"code":"AI101","title":"Intro to AI","credits":"3.00"}}"""
                    )
                    request.method == "DELETE" && path.endsWith("/courses/crs-ai-101") -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                    request.method == "DELETE" && path.endsWith("/departments/5") -> MockResponse().setResponseCode(200).setBody("""{"data":{}}""")
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val initialFaculty = FacultyItem("2", "FCI", "Computers & Info", "الحاسبات والمعلومات", "Dean", "عميد", 1, 100, 10)
        val targetUser = User.empty().copy(id = "u-2", nameEn = "Tariq Ali", nameAr = "طارق علي", email = "tariq@sgu.edu.eg", role = UserRole.TEACHING_ASSISTANT)
        val repo = SguRepository(
            SguDataSnapshot(
                institutionNumericId = "1",
                users = listOf(targetUser),
                faculties = listOf(initialFaculty),
            )
        )
        val vm = AdminViewModel(newSyncService(), repo, newSessionStore(UserRole.ADMIN))

        var roleOk = false
        vm.adminAssignUserRole("u-2", UserRole.STAFF_DEPT_HEAD) { roleOk = it }
        awaitCondition { roleOk }
        assertEquals(UserRole.STAFF_DEPT_HEAD, repo.current().users.first().role)
        assertTrue(requests.any { it.first.endsWith("/users/u-2/roles") && it.second.contains("department_head") })

        vm.clearBanner()
        assertNull(vm.uiState.value.bannerMessageEn)

        var deptId = ""
        vm.adminCreateDepartment("2", "ai", "Artificial Intelligence") { deptId = it?.id.orEmpty() }
        awaitCondition { deptId.isNotBlank() }
        assertEquals(1, repo.current().departments.size)
        assertEquals(2, repo.current().faculties.first().departmentsCount)

        var courseId = ""
        vm.adminCreateCourse(deptId, "ai101", "Intro to AI", 3.0) { courseId = it?.id.orEmpty() }
        awaitCondition { courseId.isNotBlank() }
        assertEquals(1, repo.current().courses.size)

        vm.adminDeleteCourse(courseId)
        awaitCondition { repo.current().courses.isEmpty() }

        vm.adminDeleteDepartment(deptId)
        awaitCondition { repo.current().departments.isEmpty() }

        // Non-admin RBAC denial
        val blockedCountBefore = requests.size
        val deniedVm = AdminViewModel(newSyncService(), repo, newSessionStore(UserRole.STAFF_SUPPORT))
        var deniedOk = true
        deniedVm.adminAssignUserRole("u-2", UserRole.ADMIN) { deniedOk = it }
        assertFalse(deniedOk)
        assertTrue(deniedVm.uiState.value.isBannerError)
        assertEquals(blockedCountBefore, requests.size)
    }

    @Test
    fun instructorCreateAndUpdateGrade_updatesGradesAndStudentGradeRowsImmediately() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    request.method == "POST" && path.endsWith("/grades") -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":"grd-new-1","enrollment_id":"enr-1","course_offering_id":"off-1","student_id":"stu-1","numeric_score":"92.0","letter_grade":"A","status":"draft"}}"""
                    )
                    request.method == "PUT" && path.endsWith("/grades/grd-new-1") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"grd-new-1","enrollment_id":"enr-1","course_offering_id":"off-1","student_id":"stu-1","numeric_score":"96.5","letter_grade":"A+","status":"draft"}}"""
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val repo = SguRepository(
            SguDataSnapshot(
                courses = listOf(
                    Course(
                        id = "crs-1",
                        code = "CS201",
                        nameEn = "Algorithms",
                        nameAr = "الخوارزميات",
                        credits = 3,
                        instructorEn = "Dr. Sara",
                        instructorAr = "د. سارة",
                        departmentEn = "CS",
                        departmentAr = "علوم الحاسب",
                        semesterEn = "Fall",
                        semesterAr = "الخريف",
                        enrolledCount = 1,
                        capacity = 40,
                        progress = 0.5f,
                        offeringId = "off-1",
                    )
                ),
                enrollmentRecords = listOf(
                    EnrollmentRecord(
                        id = "enr-1",
                        courseId = "crs-1",
                        courseCode = "CS201",
                        courseNameEn = "Algorithms",
                        courseNameAr = "الخوارزميات",
                        studentId = "stu-1",
                        studentNameEn = "Salma Nabil",
                        studentNameAr = "سلمى نبيل",
                        semesterEn = "Fall",
                        semesterAr = "الخريف",
                        credits = 3,
                        statusEn = "Enrolled",
                        statusAr = "مسجل",
                        enrolledAt = "2026-09-01",
                    )
                ),
            )
        )
        val vm = AcademicViewModel(newSyncService(), repo, newSessionStore(UserRole.TEACHING_ASSISTANT))

        var createOk = false
        vm.createGrade("crs-1", "stu-1", 92.0) { createOk = it }
        awaitCondition { createOk }

        val snapAfterCreate = repo.current()
        assertEquals(1, snapAfterCreate.grades.size)
        assertEquals(1, snapAfterCreate.studentGradeRows.size)
        val row = snapAfterCreate.studentGradeRows.first()
        assertEquals("grd-new-1", row.id)
        assertEquals("CS201", row.courseCode)
        assertEquals("Salma Nabil", row.studentNameEn)
        assertEquals("A", row.letterGrade)
        assertEquals(GradeStatus.DRAFT, row.status)

        var editOk = false
        vm.instructorUpdateGrade("grd-new-1", 96.5) { editOk = it }
        awaitCondition { editOk }

        assertEquals("A+", repo.current().grades.first().letterGrade)
        assertEquals(96.5, repo.current().grades.first().score, 0.01)
        assertEquals("A+", repo.current().studentGradeRows.first().letterGrade)
        assertEquals(96.5, repo.current().studentGradeRows.first().totalScore, 0.01)
    }

    @Test
    fun batchUpdateGrades_enforcesPerTargetStatusRbacAndFiltersEligibleIds() {
        val batchBodies = CopyOnWriteArrayList<String>()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                if (request.method == "POST" && path.endsWith("/grades/batch")) {
                    val body = request.body.readUtf8()
                    batchBodies += body
                    return MockResponse().setResponseCode(200).setBody("""{"data":{"updated_count":1}}""")
                }
                return MockResponse().setResponseCode(404)
            }
        }

        val draftGrade = GradeItem("g-draft", "crs-1", "CS201", "Algo", "خوارزميات", "Final", "النهائي", 88.0, 100.0, 100, "B+", GradeStatus.DRAFT, "Fall", "خريف", "", studentId = "s-1")
        val publishedGrade = GradeItem("g-pub", "crs-1", "CS201", "Algo", "خوارزميات", "Final", "النهائي", 95.0, 100.0, 100, "A+", GradeStatus.PUBLISHED, "Fall", "خريف", "", studentId = "s-2")
        val draftRow = StudentGradeRow("g-draft", "crs-1", "CS201", "s-1", "Student 1", "طالب 1", "Final", "نهائي", 0.0, 0.0, 88.0, 88.0, 100.0, "B+", GradeStatus.DRAFT, "", "", "")
        val pubRow = StudentGradeRow("g-pub", "crs-1", "CS201", "s-2", "Student 2", "طالب 2", "Final", "نهائي", 0.0, 0.0, 95.0, 95.0, 100.0, "A+", GradeStatus.PUBLISHED, "", "", "")

        val repo = SguRepository(SguDataSnapshot(grades = listOf(draftGrade, publishedGrade), studentGradeRows = listOf(draftRow, pubRow)))

        // 1. TA is blocked from APPROVE and PUBLISH
        val taVm = AcademicViewModel(newSyncService(), repo, newSessionStore(UserRole.TEACHING_ASSISTANT))
        taVm.batchUpdateGrades("crs-1", GradeStatus.APPROVED)
        assertTrue(taVm.uiState.value.isBannerError)
        taVm.clearBanner()
        assertNull(taVm.uiState.value.bannerMessageEn)

        taVm.batchUpdateGrades("crs-1", GradeStatus.PUBLISHED)
        assertTrue(taVm.uiState.value.isBannerError)
        assertTrue(batchBodies.isEmpty())

        // 2. TA submits only DRAFT grades (does NOT touch PUBLISHED)
        taVm.batchUpdateGrades("crs-1", GradeStatus.SUBMITTED)
        awaitCondition {
            batchBodies.size == 1 &&
                repo.current().studentGradeRows.first { it.id == "g-draft" }.status == GradeStatus.SUBMITTED
        }
        assertTrue(batchBodies.first().contains("g-draft"))
        assertFalse(batchBodies.first().contains("g-pub"))
        assertEquals(GradeStatus.SUBMITTED, repo.current().studentGradeRows.first { it.id == "g-draft" }.status)
        assertEquals(GradeStatus.PUBLISHED, repo.current().studentGradeRows.first { it.id == "g-pub" }.status)

        // 3. Dept Head can batch APPROVE, cannot batch PUBLISH
        val headVm = AcademicViewModel(newSyncService(), repo, newSessionStore(UserRole.STAFF_DEPT_HEAD))
        headVm.batchUpdateGrades("crs-1", GradeStatus.PUBLISHED)
        assertTrue(headVm.uiState.value.isBannerError)
        assertEquals(1, batchBodies.size)

        headVm.batchUpdateGrades("crs-1", GradeStatus.APPROVED)
        awaitCondition {
            batchBodies.size == 2 &&
                repo.current().studentGradeRows.first { it.id == "g-draft" }.status == GradeStatus.APPROVED
        }
        assertEquals(GradeStatus.APPROVED, repo.current().studentGradeRows.first { it.id == "g-draft" }.status)

        // 4. Academic Affairs can batch PUBLISH
        val affairsVm = AcademicViewModel(newSyncService(), repo, newSessionStore(UserRole.STAFF_ACADEMIC_AFFAIRS))
        affairsVm.batchUpdateGrades("crs-1", GradeStatus.PUBLISHED)
        awaitCondition {
            batchBodies.size == 3 &&
                repo.current().studentGradeRows.first { it.id == "g-draft" }.status == GradeStatus.PUBLISHED
        }
        assertEquals(GradeStatus.PUBLISHED, repo.current().studentGradeRows.first { it.id == "g-draft" }.status)
    }

    @Test
    fun studentAffairsAndSupport_actionsSetFeedbackBannersAndUpdateState() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    request.method == "PATCH" && path.endsWith("/complaints/cmp-1/status") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"cmp-1","subject":"Lab hours","status":"resolved"}}"""
                    )
                    request.method == "POST" && path.endsWith("/support-tickets/tkt-1/reply") -> MockResponse().setResponseCode(201).setBody(
                        """{"data":{"id":"msg-9","body":"Password reset link sent","created_at":"2026-12-04T12:00:00Z"}}"""
                    )
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val repo = SguRepository(
            SguDataSnapshot(
                complaints = listOf(
                    ComplaintItem("cmp-1", "Lab hours", "ساعات المعمل", "Facility", "مرافق", "Extend closing", "تمديد العمل", false, RequestStatus.PENDING, "", "", "IT", "تكنولوجيا")
                ),
                supportTickets = listOf(
                    SupportTicket("tkt-1", "Portal Login", "دخول البوابة", "Auth", "حساب", "Cannot sign in", "لا استطيع الدخول", TicketStatus.OPEN, TicketPriority.HIGH, "", "", "", "", "Nada", "ندى")
                ),
            )
        )

        val affairsServicesVm = ServicesViewModel(newSyncService(), repo, newSessionStore(UserRole.STAFF_STUDENT_AFFAIRS))
        affairsServicesVm.updateComplaintStatus("cmp-1", RequestStatus.COMPLETED, "Extended until 9 PM")
        awaitCondition { repo.current().complaints.first().status == RequestStatus.COMPLETED }
        assertEquals("Extended until 9 PM", repo.current().complaints.first().resolutionNoteEn)
        assertNotNull(affairsServicesVm.uiState.value.bannerMessageEn)
        affairsServicesVm.clearBanner()
        assertNull(affairsServicesVm.uiState.value.bannerMessageEn)

        val supportVm = ServicesViewModel(newSyncService(), repo, newSessionStore(UserRole.STAFF_SUPPORT))
        supportVm.replyToSupportTicket("tkt-1", "Password reset link sent")
        awaitCondition { repo.current().supportTickets.first().messages.size == 1 }
        assertEquals(TicketStatus.IN_PROGRESS, repo.current().supportTickets.first().status)
        assertNotNull(supportVm.uiState.value.bannerMessageEn)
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
