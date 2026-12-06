package com.sgu.app

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.core.data.*
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.features.auth.AuthViewModel
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import com.sgu.app.navigation.bottomNavTabsForRole
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.BackendConfig
import com.sgu.app.core.network.getFaculties
import com.sgu.app.core.network.*
import com.sgu.app.core.network.InMemoryAppPreferences
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.network.ConversationDto
import com.sgu.app.core.network.ConversationMemberDto
import com.sgu.app.state.*
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.network.LoginRequest
import com.sgu.app.core.network.login
import com.sgu.app.core.network.updateProfile
import com.sgu.app.core.network.UpdateProfileRequest
import com.sgu.app.core.designsystem.theme.WindowWidthClass
import com.sgu.app.core.designsystem.theme.computeResponsiveMetrics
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * End-to-end integration tests covering:
 * - 6-digit user_code AND email login contract
 * - Laravel 422 top-level `errors` validation extraction
 * - Suspended (260029) & Inactive (260030) account rejection
 * - All 14+ role mappings & RBAC route/action permission matrix
 * - Cross-institution tenant isolation (CU vs ANU 268001–268003)
 * - Zero fake/optimistic local state mutation on server failure
 * - Responsive phone/foldable/tablet breakpoint metrics
 */
class AuthRbacResponsiveE2ETest {

    private lateinit var server: MockWebServer
    private lateinit var storage: InMemoryTokenStorage
    private lateinit var client: SguApiClient
    private lateinit var syncService: SguRemoteSyncService

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        storage = InMemoryTokenStorage()
        client = SguApiClient(
            baseUrl = server.url("/api/v1").toString(),
            tokenStorage = storage,
        )
        syncService = SguRemoteSyncService(client, storage)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // -----------------------------------------------------------------------
    // 1. Login Contract: 6-digit user_code vs email + Laravel 422 errors
    // -----------------------------------------------------------------------

    @Test
    fun login_withSixDigitUserCode_sendsUserCodeFieldWithoutNullEmail() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "user": {
                      "id": 1,
                      "public_id": "01JSTU260001",
                      "user_code": "260001",
                      "name": "Omar Ahmed",
                      "name_ar": "عمر أحمد",
                      "email": "student@cu.edu.eg",
                      "status": "active",
                      "institution_id": 1
                    },
                    "access_token": "tok_cu_260001",
                    "refresh_token": "ref_cu_260001",
                    "token_type": "Bearer",
                    "expires_in": 900
                  }
                }
                """.trimIndent()
            )
        )

        val res = client.login("260001", "Secret123!", "SGU Android")
        assertTrue(res is ApiResult.Success)
        val recorded = server.takeRequest()
        val body = recorded.body.readUtf8()
        assertTrue("Expected user_code in payload: $body", body.contains("\"user_code\":\"260001\""))
        assertFalse("Must not send null email field: $body", body.contains("\"email\""))
        assertEquals("tok_cu_260001", storage.getAccessToken())
    }

    @Test
    fun login_withEmail_sendsEmailFieldAndParsesLaravel422TopLevelErrors() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(422).setBody(
                """
                {
                  "message": "The user code field is required.",
                  "errors": {
                    "user_code": ["The user code field is required."]
                  }
                }
                """.trimIndent()
            )
        )

        val res = client.login("student@cu.edu.eg", "Secret123!")
        assertTrue(res is ApiResult.HttpError)
        val err = res as ApiResult.HttpError
        assertEquals(422, err.statusCode)
        assertEquals("The user code field is required.", err.message)
        assertTrue(err.details?.containsKey("user_code") == true)
        assertNull(storage.getAccessToken())
    }

    // -----------------------------------------------------------------------
    // 2. Suspended (260029) & Inactive (260030) Accounts Must Be Rejected
    // -----------------------------------------------------------------------

    @Test
    fun login_suspendedAccount260029_rejectedOn403AndNeverStoresToken() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(403).setBody(
                """{"error":{"code":"ACCOUNT_SUSPENDED","message":"Account is suspended."}}"""
            )
        )

        val res = syncService.login("260029", "Secret123!", "dev-1", "Pixel")
        assertTrue(res is ApiResult.HttpError)
        assertEquals(403, (res as ApiResult.HttpError).statusCode)
        assertNull(storage.getAccessToken())
    }

    @Test
    fun login_inactiveAccount260030_rejectedEvenIfMeReturnsInactiveStatus() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "user": {
                      "id": 30,
                      "user_code": "260030",
                      "name": "Aya Mamdouh",
                      "email": "student29@cu.edu.eg",
                      "status": "inactive"
                    },
                    "access_token": "tok_should_be_cleared",
                    "refresh_token": "ref_should_be_cleared"
                  }
                }
                """.trimIndent()
            )
        )
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "id": 30,
                    "user_code": "260030",
                    "name": "Aya Mamdouh",
                    "email": "student29@cu.edu.eg",
                    "status": "inactive",
                    "roles": [{"id": 1, "slug": "student", "name": "Student"}]
                  }
                }
                """.trimIndent()
            )
        )

        val res = syncService.login("260030", "Secret123!", "dev-1", "Pixel")
        assertTrue("Inactive user must fail login", res is ApiResult.HttpError)
        val err = res as ApiResult.HttpError
        assertEquals(403, err.statusCode)
        assertEquals("ACCOUNT_INACTIVE", err.code)
        assertNull("Tokens must be cleared for inactive accounts", storage.getAccessToken())
    }

    // -----------------------------------------------------------------------
    // 3. All 14+ Roles Mapping & RBAC Permission Matrix
    // -----------------------------------------------------------------------

    @Test
    fun roleMapping_coversAll14StaffFacultyAndStudentRoles() {
        assertEquals(UserRole.ADMIN, SguBackendMapper.mapRoleSlug("super_admin"))
        assertEquals(UserRole.ADMIN, SguBackendMapper.mapRoleSlug("university_admin"))
        assertEquals(UserRole.ADMIN, SguBackendMapper.mapRoleSlug("campus_admin"))
        assertEquals(UserRole.ADMIN, SguBackendMapper.mapRoleSlug("dean"))
        assertEquals(UserRole.ADMIN, SguBackendMapper.mapRoleSlug("faculty_admin"))
        assertEquals(UserRole.STAFF_DEPT_HEAD, SguBackendMapper.mapRoleSlug("department_head"))
        assertEquals(UserRole.TEACHING_ASSISTANT, SguBackendMapper.mapRoleSlug("instructor"))
        assertEquals(UserRole.TEACHING_ASSISTANT, SguBackendMapper.mapRoleSlug("teaching_assistant"))
        assertEquals(UserRole.STAFF_ACADEMIC_AFFAIRS, SguBackendMapper.mapRoleSlug("registrar"))
        assertEquals(UserRole.STAFF_ACADEMIC_AFFAIRS, SguBackendMapper.mapRoleSlug("finance_officer"))
        assertEquals(UserRole.STAFF_STUDENT_AFFAIRS, SguBackendMapper.mapRoleSlug("student_affairs_staff"))
        assertEquals(UserRole.STAFF_SUPPORT, SguBackendMapper.mapRoleSlug("support_agent"))
        assertEquals(UserRole.STAFF_SUPPORT, SguBackendMapper.mapRoleSlug("it_support"))
        assertEquals(UserRole.STUDENT, SguBackendMapper.mapRoleSlug("student"))
    }

    @Test
    fun rbacMatrix_strictlyEnforcesRoleBoundariesAcrossRoutesAndActions() {
        // Student blocked from all privileged actions & admin/staff/instructor routes
        assertFalse(SguRbac.canPerform(UserRole.STUDENT, SguPermission.MANAGE_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.STUDENT, SguPermission.APPROVE_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.STUDENT, SguPermission.PUBLISH_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.STUDENT, SguPermission.MANAGE_ATTENDANCE))
        assertFalse(SguRbac.canPerform(UserRole.STUDENT, SguPermission.POST_OFFICIAL_ANNOUNCEMENTS))
        assertFalse(SguRbac.canPerform(UserRole.STUDENT, SguPermission.ADMIN_GOVERNANCE))
        assertFalse(SguRbac.canAccessRoute(UserRole.STUDENT, SguRoute.AdminDashboard))
        assertFalse(SguRbac.canAccessRoute(UserRole.STUDENT, SguRoute.RoleManage))

        // Instructor / TA can manage grades, attendance, events, but NOT approve/publish/admin
        assertTrue(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.MANAGE_GRADES))
        assertTrue(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.MANAGE_ATTENDANCE))
        assertTrue(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.CHECK_IN_EVENTS))
        assertFalse(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.APPROVE_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.PUBLISH_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.ADMIN_GOVERNANCE))

        // Department Head can approve grades, not publish or admin
        assertTrue(SguRbac.canPerform(UserRole.STAFF_DEPT_HEAD, SguPermission.APPROVE_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.STAFF_DEPT_HEAD, SguPermission.PUBLISH_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.STAFF_DEPT_HEAD, SguPermission.ADMIN_GOVERNANCE))

        // Registrar / Academic Affairs can publish grades
        assertTrue(SguRbac.canPerform(UserRole.STAFF_ACADEMIC_AFFAIRS, SguPermission.PUBLISH_GRADES))
        assertFalse(SguRbac.canPerform(UserRole.STAFF_ACADEMIC_AFFAIRS, SguPermission.ADMIN_GOVERNANCE))

        // Support agent can manage tickets, not admin governance
        assertTrue(SguRbac.canPerform(UserRole.STAFF_SUPPORT, SguPermission.MANAGE_SUPPORT_TICKETS))
        assertFalse(SguRbac.canPerform(UserRole.STAFF_SUPPORT, SguPermission.ADMIN_GOVERNANCE))

        // Admin has full governance & audit rights
        SguPermission.entries.forEach { perm ->
            assertTrue("Admin should have $perm", SguRbac.canPerform(UserRole.ADMIN, perm))
        }
    }

    // -----------------------------------------------------------------------
    // 4. Cross-Institution Tenant Isolation (CU vs ANU 268003)
    // -----------------------------------------------------------------------

    @Test
    fun tenantIsolation_anuStudentHydratesOnlyAnuInstitutionAndUserCode() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.path.orEmpty()
                return when {
                    path.startsWith("/api/v1/auth/login") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {
                          "data": {
                            "user": {
                              "id": 903,
                              "public_id": "01JANU268003",
                              "user_code": "268003",
                              "name": "ANU Student",
                              "email": "student@anu.edu.eg",
                              "status": "active",
                              "institution_id": 2
                            },
                            "access_token": "tok_anu_268003",
                            "refresh_token": "ref_anu_268003"
                          }
                        }
                        """.trimIndent()
                    )
                    path.startsWith("/api/v1/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """
                        {
                          "data": {
                            "id": 903,
                            "public_id": "01JANU268003",
                            "user_code": "268003",
                            "name": "ANU Student",
                            "email": "student@anu.edu.eg",
                            "status": "active",
                            "institution": {"id": 2, "name": "Alamein International University", "code": "ANU"},
                            "roles": [{"id": 1, "slug": "student", "name": "Student"}]
                          }
                        }
                        """.trimIndent()
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[],"meta":{"current_page":1,"last_page":1,"total":0}}""")
                }
            }
        }

        val res = syncService.login("268003", "Secret123!", "dev-anu", "Tablet")
        assertTrue(res is ApiResult.Success)
        val hydration = (res as ApiResult.Success).data
        assertEquals("268003", hydration.user.universityId)
        assertEquals("Alamein International University", hydration.user.facultyEn)
        assertEquals("2", hydration.snapshot.institutionId)
    }

    // -----------------------------------------------------------------------
    // 5. Server-Authoritative Guard: Failed Mutation Never Reports Success
    // -----------------------------------------------------------------------

    @Test
    fun serverAuthoritativeMutation_profileUpdateFailureReturnsHttpError() = runBlocking {
        storage.saveTokens("valid_tok", "valid_ref")
        server.enqueue(
            MockResponse().setResponseCode(422).setBody(
                """{"message":"The phone field must be a valid phone number.","errors":{"phone":["The phone field must be a valid phone number."]}}"""
            )
        )
        val res = client.updateProfile(UpdateProfileRequest(phone = "invalid"))
        assertTrue(res is ApiResult.HttpError)
        assertEquals(422, (res as ApiResult.HttpError).statusCode)
        assertEquals("The phone field must be a valid phone number.", (res as ApiResult.HttpError).message)
    }

    // -----------------------------------------------------------------------
    // 6. Responsive Phone, Foldable & Tablet Breakpoints
    // -----------------------------------------------------------------------

    @Test
    fun responsiveMetrics_preservesCompactPhoneAndAdaptsMediumAndExpandedTablets() {
        val phone = computeResponsiveMetrics(screenWidthDp = 390, screenHeightDp = 844)
        assertEquals(WindowWidthClass.COMPACT, phone.widthClass)
        assertFalse(phone.isTablet)
        assertEquals(Dp.Unspecified, phone.contentMaxWidth)
        assertEquals(Dp.Unspecified, phone.navBarMaxWidth)
        assertEquals(2, phone.gridColumns)

        val foldable = computeResponsiveMetrics(screenWidthDp = 720, screenHeightDp = 1024)
        assertEquals(WindowWidthClass.MEDIUM, foldable.widthClass)
        assertTrue(foldable.isTablet)
        assertEquals(680.dp, foldable.contentMaxWidth)
        assertEquals(560.dp, foldable.navBarMaxWidth)
        assertEquals(3, foldable.gridColumns)

        val tabletLandscape = computeResponsiveMetrics(screenWidthDp = 1280, screenHeightDp = 800)
        assertEquals(WindowWidthClass.EXPANDED, tabletLandscape.widthClass)
        assertTrue(tabletLandscape.isTablet)
        assertTrue(tabletLandscape.isLandscape)
        assertEquals(840.dp, tabletLandscape.contentMaxWidth)
        assertEquals(620.dp, tabletLandscape.navBarMaxWidth)
        assertEquals(4, tabletLandscape.gridColumns)
    }

    // -----------------------------------------------------------------------
    // 7. GET Response TTL Caching, Mutation Invalidation & Beta Config
    // -----------------------------------------------------------------------

    @Test
    fun httpCaching_deduplicatesRepeatedGetsAndInvalidatesOnWrite() = runBlocking {
        storage.saveTokens("tok_cache", "ref_cache")
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"data\":[]}"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"data\":{\"id\":1,\"name\":\"Omar\",\"email\":\"student@cu.edu.eg\"}}"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"data\":[]}"))

        val first = client.getFaculties()
        val second = client.getFaculties()
        assertTrue(first is ApiResult.Success)
        assertTrue(second is ApiResult.Success)
        assertEquals("Second GET within TTL must be served from cache", 1, server.requestCount)

        // Any mutating write invalidates GET cache
        client.updateProfile(UpdateProfileRequest(phone = "+201000000000"))
        assertEquals(2, server.requestCount)

        val third = client.getFaculties()
        assertTrue(third is ApiResult.Success)
        assertEquals("GET after write must hit network for fresh data", 3, server.requestCount)
    }

    @Test
    fun betaReleaseConfig_exposesSguBetaMetadata() {
        assertEquals("SGU", BackendConfig.APP_NAME)
        assertTrue(BackendConfig.IS_BETA)
        assertEquals("beta", BackendConfig.APP_CHANNEL)
        assertTrue(BackendConfig.APP_VERSION_NAME.contains("beta"))
    }

    @Test
    fun offlineMode_servesCachedGetAndFastFailsUncachedCalls() = runBlocking {
        var online = true
        val offlineAwareClient = SguApiClient(
            baseUrl = server.url("/api/v1").toString(),
            tokenStorage = storage,
            isNetworkAvailable = { online },
        )
        storage.saveTokens("tok_off", "ref_off")
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"data\":[]}"))

        // Populate GET cache while online
        val onlineRes = offlineAwareClient.getFaculties()
        assertTrue(onlineRes is ApiResult.Success)
        assertEquals(1, server.requestCount)

        // Go offline: cached GET still succeeds without touching network
        online = false
        val cachedOfflineRes = offlineAwareClient.getFaculties()
        assertTrue("Cached GET must still succeed offline", cachedOfflineRes is ApiResult.Success)
        assertEquals(1, server.requestCount)

        // Uncached write while offline fast-fails instantly with NetworkError
        val writeOfflineRes = offlineAwareClient.updateProfile(UpdateProfileRequest(phone = "+201000000000"))
        assertTrue("Uncached mutation offline must fast-fail with NetworkError", writeOfflineRes is ApiResult.NetworkError)
        assertEquals(1, server.requestCount)
    }

    // -----------------------------------------------------------------------
    // 8. Language Persistence, Session Restore & Real Live Chat Tests
    // -----------------------------------------------------------------------

    @Test
    fun languagePreference_persistsAcrossAppRestarts() {
        val prefs = InMemoryAppPreferences()
        val firstLaunch = SguAppState(repository = SguRepository(), syncService = null, appPreferences = prefs)
        assertFalse(firstLaunch.uiState.value.isArabic)

        firstLaunch.setArabic(true)
        assertTrue(firstLaunch.uiState.value.isArabic)
        assertEquals(true, prefs.getIsArabic())

        // Simulate killing and reopening the app with the same persisted storage
        val secondLaunch = SguAppState(repository = SguRepository(), syncService = null, appPreferences = prefs)
        assertTrue("Arabic preference must be restored synchronously on cold start", secondLaunch.uiState.value.isArabic)
    }

    @Test
    fun sessionRestore_detectsSavedTokenSynchronouslyToPreventLoginFlash() {
        assertFalse(syncService.hasSavedSession())
        storage.saveTokens("saved_access", "saved_refresh")
        assertTrue(syncService.hasSavedSession())
    }

    @Test
    fun liveChat_bypassesStaleCacheAndUsesRealGroupTitle() = runBlocking {
        storage.saveTokens("tok_chat", "ref_chat")
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"data\":[]}"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("{\"data\":[]}"))

        val r1 = syncService.getConversationMessages("conv_1")
        val r2 = syncService.getConversationMessages("conv_1")
        assertTrue(r1 is ApiResult.Success)
        assertTrue(r2 is ApiResult.Success)
        assertEquals("Live chat polling must always fetch fresh messages from server", 2, server.requestCount)

        val groupDto = ConversationDto(
            id = "grp_1",
            type = "group",
            title = "CS401 Algorithms Study Group",
            is_group = true,
            members = listOf(ConversationMemberDto(id = "m1", user_id = "u2", name = "Random Member"))
        )
        val mapped = SguBackendMapper.mapConversation(groupDto, emptyMap(), currentUserId = "u1")
        assertEquals("CS401 Algorithms Study Group", mapped.participantNameEn)
        assertTrue(mapped.isGroup)
    }

    @Test
    fun darkModePreference_persistsAcrossAppRestarts() {
        val prefs = InMemoryAppPreferences()
        val first = SguAppState(repository = SguRepository(), syncService = null, appPreferences = prefs)
        assertFalse(first.uiState.value.isDarkTheme)

        first.setDarkTheme(true)
        assertTrue(first.uiState.value.isDarkTheme)
        assertEquals(true, prefs.getIsDarkTheme())

        val reopened = SguAppState(repository = SguRepository(), syncService = null, appPreferences = prefs)
        assertTrue("Dark Mode preference must persist across app restarts", reopened.uiState.value.isDarkTheme)
    }

    @Test
    fun networkError_neverExposesInternalHostname() {
        val err = ApiResult.NetworkError(
            java.net.UnknownHostException("Unable to resolve host \"ro2ya-tech.com\": No address associated with hostname")
        )
        assertFalse("Must never expose hostname", err.message.contains("ro2ya-tech.com", ignoreCase = true))
        assertFalse("Must never expose raw DNS text", err.message.contains("Unable to resolve host", ignoreCase = true))
        assertTrue(err.message.contains("internet connection", ignoreCase = true))
    }

    @Test
    fun instantColdStart_opensDirectlyToHomeWhenCachedUserExists() {
        val prefs = InMemoryAppPreferences()
        val first = SguAppState(repository = SguRepository(), syncService = null, appPreferences = prefs)
        val cachedUser = User(
            id = "u_260002",
            nameEn = "Mariam Tarek",
            nameAr = "مريم طارق",
            email = "student01@cu.edu.eg",
            role = UserRole.STUDENT,
            universityId = "260002",
            facultyEn = "Cairo University",
            facultyAr = "جامعة القاهرة",
            departmentEn = "AI",
            departmentAr = "الذكاء الاصطناعي",
            avatarInitials = "MT",
            gpa = 3.80,
            isActive = true
        )
        first.persistCachedUser(cachedUser)
        storage.saveTokens("tok_saved", "ref_saved")

        // Next cold start opens IMMEDIATELY to StudentHome with zero restoring-session blocker
        val reopened = SguAppState(repository = SguRepository(), syncService = syncService, appPreferences = prefs)
        assertTrue(reopened.uiState.value.isAuthenticated)
        assertFalse(reopened.uiState.value.isRestoringSession)
        assertEquals(SguRoute.StudentHome, reopened.uiState.value.currentRoute)
        assertEquals("Mariam Tarek", reopened.uiState.value.currentUser.nameEn)
    }

    @Test
    fun academicProfileRoute_isRestrictedToStudentsOnly() {
        assertTrue(SguRbac.canAccessRoute(UserRole.STUDENT, SguRoute.AcademicProfile))
        assertFalse(SguRbac.canAccessRoute(UserRole.ADMIN, SguRoute.AcademicProfile))
        assertFalse(SguRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, SguRoute.AcademicProfile))
        assertFalse(SguRbac.canAccessRoute(UserRole.STAFF_SUPPORT, SguRoute.AcademicProfile))
    }

    @Test
    fun sguRoute_containsNoGroupsOrClubsRoutes() {
        val routeNames = SguRoute::class.java.declaredClasses.map { it.simpleName }.toSet()
        assertFalse("StudentGroups must be removed from SguRoute", "StudentGroups" in routeNames)
        assertFalse("GroupDetail must be removed from SguRoute", "GroupDetail" in routeNames)
        assertFalse("UniversityClubs must be removed from SguRoute", "UniversityClubs" in routeNames)
        assertFalse("ClubDetail must be removed from SguRoute", "ClubDetail" in routeNames)

        val studentTabs = bottomNavTabsForRole(UserRole.STUDENT).map { it.route::class.java.simpleName }
        assertFalse(studentTabs.any { it.contains("Group") || it.contains("Club") })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun authViewModel_handles2FaCancel_recovery_registration_errorClear_andAppStateSessionLifecycle() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            var return2Fa = true
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/auth/login") && request.method == "POST" -> {
                            if (return2Fa) {
                                MockResponse().setResponseCode(200).setBody(
                                    """{"data":{"two_factor_required":true,"challenge_token":"chk-auth-1"}}"""
                                )
                            } else {
                                MockResponse().setResponseCode(200).setBody(
                                    """{"data":{"user":{"id":"u-ta-1","name":"Dr. Nadia","email":"nadia@sgu.edu.eg"},"access_token":"tok-ta","refresh_token":"ref-ta"}}"""
                                )
                            }
                        }
                        path.endsWith("/auth/2fa/login") && request.method == "POST" -> MockResponse().setResponseCode(200).setBody(
                            """{"data":{"user":{"id":"u-ta-1","name":"Dr. Nadia","email":"nadia@sgu.edu.eg"},"access_token":"tok-2fa","refresh_token":"ref-2fa"}}"""
                        )
                        path.endsWith("/auth/register") && request.method == "POST" -> MockResponse().setResponseCode(201).setBody(
                            """{"data":{"user":{"id":"u-reg-1","name":"New Student","email":"new@sgu.edu.eg"},"access_token":"tok-reg","refresh_token":"ref-reg"}}"""
                        )
                        path.endsWith("/auth/me") && request.method == "GET" -> {
                            val token = request.getHeader("Authorization").orEmpty()
                            if (token.contains("tok-reg")) {
                                MockResponse().setResponseCode(200).setBody(
                                    """{"data":{"id":"u-reg-1","name":"New Student","email":"new@sgu.edu.eg","roles":[{"id":1,"slug":"student","name":"Student"}]}}"""
                                )
                            } else {
                                MockResponse().setResponseCode(200).setBody(
                                    """{"data":{"id":"u-ta-1","name":"Dr. Nadia","email":"nadia@sgu.edu.eg","roles":[{"id":6,"slug":"instructor","name":"Instructor"}]}}"""
                                )
                            }
                        }
                        path.endsWith("/auth/forgot-password") -> MockResponse().setResponseCode(200).setBody("""{"data":{"message":"Sent"}}""")
                        path.endsWith("/auth/verify-otp") -> MockResponse().setResponseCode(200).setBody("""{"data":{"reset_token":"rst-777"}}""")
                        path.endsWith("/auth/reset-password") -> MockResponse().setResponseCode(200).setBody("""{"data":{"message":"Reset"}}""")
                        path.endsWith("/auth/logout") -> MockResponse().setResponseCode(200).setBody("{}")
                        else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    }
                }
            }

            fun awaitUntil(condition: () -> Boolean) {
                val deadline = System.currentTimeMillis() + 5_000
                while (System.currentTimeMillis() < deadline) {
                    if (condition()) return
                    Thread.sleep(15)
                }
                assertTrue("Timed out waiting for AuthViewModel/SguAppState condition", condition())
            }

            val prefs = InMemoryAppPreferences()
            val sessionStore = UserSessionStore("dev-auth-e2e")
            val repo = SguRepository()
            val appState = SguAppState(
                repository = repo,
                syncService = syncService,
                appPreferences = prefs,
                userSessionStore = sessionStore,
            )
            val authVm = AuthViewModel(syncService, prefs, sessionStore)

            // 1. Validation error & clearAuthError
            assertFalse(authVm.loginWithCredentials("", "secret"))
            assertTrue(!authVm.uiState.value.authError.isNullOrBlank())
            authVm.clearAuthError()
            assertNull(authVm.uiState.value.authError)

            // 2. 2FA challenge -> cancelTwoFactorChallenge
            assertTrue(authVm.loginWithCredentials("nadia@sgu.edu.eg", "Secret123!"))
            awaitUntil { authVm.uiState.value.pendingTwoFactorChallengeToken == "chk-auth-1" }
            authVm.cancelTwoFactorChallenge()
            assertNull(authVm.uiState.value.pendingTwoFactorChallengeToken)
            assertFalse(appState.uiState.value.isAuthenticated)

            // 3. 2FA challenge -> submitTwoFactorLoginCode -> RefreshFullSnapshot(navigateToHome = true) -> InstructorHome
            assertTrue(authVm.loginWithCredentials("nadia@sgu.edu.eg", "Secret123!"))
            awaitUntil { authVm.uiState.value.pendingTwoFactorChallengeToken == "chk-auth-1" }
            var twoFaCallback = false
            authVm.submitTwoFactorLoginCode("654321") { twoFaCallback = true }
            awaitUntil { twoFaCallback && appState.uiState.value.isAuthenticated }
            assertEquals(homeRouteForRole(UserRole.TEACHING_ASSISTANT), appState.uiState.value.currentRoute)
            assertEquals("Dr. Nadia", appState.uiState.value.currentUser.nameEn)

            // 4. SguAppState.logout + restoreSession
            appState.logout()
            assertFalse(appState.uiState.value.isAuthenticated)
            assertEquals(SguRoute.Welcome, appState.uiState.value.currentRoute)
            awaitUntil { !syncService.hasSavedSession() }

            return2Fa = false
            storage.saveTokens("tok-ta", "ref-ta")
            appState.restoreSession()
            awaitUntil { appState.uiState.value.isAuthenticated }
            assertEquals("u-ta-1", appState.uiState.value.currentUser.id)

            // 5. Password recovery (requestPasswordReset -> verifyOtp -> resetPassword)
            var forgotOk = false
            authVm.requestPasswordReset("nadia@sgu.edu.eg") { forgotOk = true }
            awaitUntil { forgotOk && authVm.uiState.value.pendingResetEmail == "nadia@sgu.edu.eg" }

            var otpOk = false
            authVm.verifyOtp("123456") { otpOk = true }
            awaitUntil { otpOk && authVm.uiState.value.pendingResetToken == "rst-777" }

            var resetOk = false
            authVm.resetPassword("NewStrongPass123!") { resetOk = true }
            awaitUntil { resetOk && authVm.uiState.value.pendingResetToken.isEmpty() }

            // 6. registerAccount hydrates and navigates to StudentHome
            appState.logout()
            var registerOk = false
            authVm.registerAccount(
                name = "New Student",
                email = "new@sgu.edu.eg",
                password = "Password123!",
            ) { ok -> registerOk = ok }
            awaitUntil { registerOk && appState.uiState.value.isAuthenticated }
            assertEquals(SguRoute.StudentHome, appState.uiState.value.currentRoute)
            assertEquals("New Student", appState.uiState.value.currentUser.nameEn)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
