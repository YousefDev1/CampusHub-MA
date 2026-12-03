package com.sgu.app

import com.sgu.app.feature.academic.AcademicViewModel

import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.model.AdminRequest
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.navigation.bottomNavTabsForRole
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.network.*
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.InMemoryTokenStorage
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.theme.bi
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class WorkflowAndLocalizationTest {

    private fun servicesVm(s: CampusAppState) =
        com.sgu.app.feature.services.ServicesViewModel(s.syncService, s.repository, s.userSessionStore)

    private fun adminVm(s: CampusAppState) =
        com.sgu.app.feature.admin.AdminViewModel(s.syncService, s.repository, s.userSessionStore)
    private fun academicVm(s: CampusAppState) =
        AcademicViewModel(s.syncService, s.repository, s.userSessionStore)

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

    private fun buildConnectedState(
        roleSlug: String = "student",
        serviceRequestResponse: MockResponse = MockResponse()
            .setResponseCode(201)
            .setBody(
                """
                {
                  "data": {
                    "id": "sr-1",
                    "public_id": "SR-2026-001",
                    "service_catalogue_id": "svc-cert",
                    "title": "Enrollment Certificate",
                    "status": "pending",
                    "notes": "Embassy visa"
                  }
                }
                """.trimIndent()
            )
    ): CampusAppState {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/login") && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "data": {
                                "user": {
                                  "id": "u-1",
                                  "public_id": "01JU1",
                                  "name": "Yousef Mansour",
                                  "email": "yousef@sgu.edu.eg"
                                },
                                "access_token": "acc-1",
                                "refresh_token": "ref-1"
                              }
                            }
                            """.trimIndent()
                        )
                    path.endsWith("/auth/me") && request.method == "GET" -> MockResponse()
                        .setResponseCode(200)
                        .setBody(
                            """
                            {
                              "data": {
                                "id": "u-1",
                                "public_id": "01JU1",
                                "name": "Yousef Mansour",
                                "email": "yousef@sgu.edu.eg",
                                "roles": [{"id": "1", "slug": "$roleSlug", "name": "$roleSlug"}]
                              }
                            }
                            """.trimIndent()
                        )
                    path.endsWith("/auth/logout") && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("{}")
                    path.endsWith("/sync/delta") -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"server_time":"2026-11-27T18:00:00Z","entities":{}}}""")
                    path.endsWith("/service-requests") && request.method == "POST" -> serviceRequestResponse
                    else -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":[]}""")
                }
            }
        }
        val tokens = InMemoryTokenStorage()
        val apiClient = CampusApiClient(
            tokenStorage = tokens,
            baseUrl = server.url("/api/api/v1").toString()
        )
        return CampusAppState(
            repository = CampusRepository(),
            syncService = RemoteCampusSyncService(apiClient, tokens)
        )
    }

    @Test
    fun appState_startsUnauthenticatedWithEmptySnapshotAndFailsClosedWithoutBackend() {
        val state = CampusAppState()
        val initial = state.uiState.value

        assertFalse(initial.isAuthenticated)
        assertEquals(CampusRoute.Splash, initial.currentRoute)
        assertTrue(initial.data.courses.isEmpty())
        assertTrue(initial.data.grades.isEmpty())
        assertTrue(initial.data.announcements.isEmpty())
        assertTrue(initial.data.adminRequests.isEmpty())
        assertTrue(initial.data.users.isEmpty())
        assertTrue(initial.data.socialPosts.isEmpty())

        assertFalse(state.navigateTo(CampusRoute.CoursesList))
        assertEquals(CampusRoute.Welcome, state.uiState.value.currentRoute)

        var createdRequest: AdminRequest? = null
        var requestCallbackCalled = false
        val srvVm1 = servicesVm(state)
        srvVm1.submitServiceRequest("svc-cert", "Need letter") { req ->
            requestCallbackCalled = true
            createdRequest = req
        }
        assertTrue(requestCallbackCalled)
        assertNull(createdRequest)
        assertTrue(srvVm1.uiState.value.isBannerError)

        var assignmentSubmitted: Boolean? = null
        academicVm(state).submitAssignment("a-1", "Submission note") { ok -> assignmentSubmitted = ok }
        assertEquals(false, assignmentSubmitted)

        var adminCreated: Any? = Unit
        adminVm(state).adminCreateUser("Test", "test@sgu.edu.eg", "Pass123!", UserRole.STUDENT) { u ->
            adminCreated = u
        }
        assertNull(adminCreated)
    }

    @Test
    fun loginAndServiceRequest_hydrateLiveBackendStateAndClearOnLogout() {
        val state = buildConnectedState(roleSlug = "student")

        assertTrue(state.loginWithCredentials("yousef@sgu.edu.eg", "Secret123!"))
        awaitCondition { state.uiState.value.isAuthenticated }

        val authed = state.uiState.value
        assertEquals("01JU1", authed.currentUser.id)
        assertEquals(UserRole.STUDENT, authed.currentUser.role)
        assertEquals(CampusRoute.StudentHome, authed.currentRoute)
        assertFalse(authed.isBannerError)

        val latch = CountDownLatch(1)
        var submitted: AdminRequest? = null
        servicesVm(state).submitServiceRequest("svc-cert", "Embassy visa") { req ->
            submitted = req
            latch.countDown()
        }
        assertTrue("Service request callback timed out", latch.await(5, TimeUnit.SECONDS))
        assertNotNull(submitted)
        awaitCondition { state.uiState.value.data.adminRequests.size == 1 }
        assertEquals(1, state.uiState.value.data.adminRequests.size)
        assertFalse(state.uiState.value.isBannerError)

        state.logout()
        val loggedOut = state.uiState.value
        assertFalse(loggedOut.isAuthenticated)
        assertEquals(CampusRoute.Welcome, loggedOut.currentRoute)
        assertTrue(loggedOut.data.adminRequests.isEmpty())
        assertTrue(loggedOut.currentUser.id.isBlank())
    }

    @Test
    fun failedBackendRequest_surfacesErrorBannerAndDoesNotMutateLocalData() {
        val errorResponse = MockResponse()
            .setResponseCode(422)
            .setBody("""{"error":{"code":"VALIDATION_ERROR","message":"Service catalogue item is invalid."}}""")
        val state = buildConnectedState(roleSlug = "student", serviceRequestResponse = errorResponse)

        assertTrue(state.loginWithCredentials("yousef@sgu.edu.eg", "Secret123!"))
        awaitCondition { state.uiState.value.isAuthenticated }

        val latch = CountDownLatch(1)
        var submitted: AdminRequest? = AdminRequest(
            id = "sentinel",
            titleEn = "",
            titleAr = "",
            typeEn = "",
            typeAr = "",
            requesterNameEn = "",
            requesterNameAr = "",
            requesterId = "",
            status = com.sgu.app.model.RequestStatus.PENDING,
            createdAt = "",
            updatedAt = "",
            descriptionEn = "",
            descriptionAr = "",
            timeline = emptyList()
        )
        val srvVm2 = servicesVm(state)
        srvVm2.submitServiceRequest("bad-id", "Embassy visa") { req ->
            submitted = req
            latch.countDown()
        }
        assertTrue("Failure callback timed out", latch.await(5, TimeUnit.SECONDS))
        assertNull(submitted)
        assertTrue(srvVm2.uiState.value.isBannerError)
        assertEquals("Service catalogue item is invalid.", srvVm2.uiState.value.bannerMessageEn)
        assertTrue(state.uiState.value.data.adminRequests.isEmpty())
    }

    @Test
    fun rbacNavigationAndBilingualLocalization_allRolesProtectedAndBiSelectsLocale() {
        assertTrue(CampusRbac.isAuthRoute(CampusRoute.Splash))
        assertTrue(CampusRbac.isAuthRoute(CampusRoute.Login))
        assertFalse(CampusRbac.isAuthRoute(CampusRoute.StudentHome))
        assertFalse(CampusRbac.isAuthRoute(CampusRoute.AdminDashboard))

        assertTrue(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.StudentHome))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.AdminDashboard))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.RoleManage))
        assertTrue(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.RoleManage))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_DEPT_HEAD, CampusRoute.StaffHome))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_ACADEMIC_AFFAIRS, CampusRoute.StaffHome))
        assertTrue(CampusRbac.canAccessRoute(UserRole.ADMIN, CampusRoute.AdminDashboard))

        UserRole.entries.forEach { role ->
            val tabs = bottomNavTabsForRole(role)
            if (role == UserRole.STUDENT) {
                assertEquals("Expected 5 tabs for STUDENT", 5, tabs.size)
                assertEquals("Home tab should sit at center index 2 for STUDENT", homeRouteForRole(role), tabs[2].route)
            } else {
                assertEquals("Expected 3 lightweight tabs for $role", 3, tabs.size)
                assertEquals("Home tab should sit at center index 1 for $role", homeRouteForRole(role), tabs[1].route)
            }
        }

        assertEquals("Courses", bi("Courses", "المقررات", isArabic = false))
        assertEquals("المقررات", bi("Courses", "المقررات", isArabic = true))
    }
}
