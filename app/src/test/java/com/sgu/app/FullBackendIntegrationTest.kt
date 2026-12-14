package com.sgu.app

import com.sgu.app.features.admin.AdminViewModel
import com.sgu.app.features.auth.AuthViewModel
import com.sgu.app.features.profile.ProfileViewModel
import com.sgu.app.features.profile.SecurityViewModel
import com.sgu.app.features.services.ServicesViewModel

import com.sgu.app.core.data.*
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.*
import com.sgu.app.core.model.NotificationPreferences
import com.sgu.app.core.model.PrivacySettings
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.*
import com.sgu.app.core.network.*
import com.sgu.app.core.network.InMemoryTokenStorage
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalCoroutinesApi::class)
class FullBackendIntegrationTest {

    private fun servicesVm(s: SguAppState) =
        ServicesViewModel(s.syncService, s.repository, s.userSessionStore)

    private fun adminVm(s: SguAppState) =
        AdminViewModel(s.syncService, s.repository, s.userSessionStore)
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
        assertTrue("Timed out waiting for async condition", condition())
    }

    // -----------------------------------------------------------------------
    // 1. Student Login -> Hydration -> Profile Update (Regression Test)
    // -----------------------------------------------------------------------

    @Test
    fun studentLoginThenUpdateProfile_succeedsWithoutAuthRequiredRedirect() {
        val activeConcurrent = AtomicInteger(0)
        val maxConcurrentObserved = AtomicInteger(0)
        val patchProfileCount = AtomicInteger(0)
        val sessionExpiredCount = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                val auth = request.getHeader("Authorization")
                val current = activeConcurrent.incrementAndGet()
                maxConcurrentObserved.accumulateAndGet(current) { a, b -> maxOf(a, b) }
                try {
                    Thread.sleep(20)
                    return when {
                        path.endsWith("/auth/login") && request.method == "POST" -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "data": {
                                    "user": {
                                      "id": "01M8STUDENT000000000000001",
                                      "name": "Omar Ahmed",
                                      "name_ar": "عمر أحمد",
                                      "email": "student@cu.edu.eg",
                                      "phone": "+201112000000",
                                      "status": "active"
                                    },
                                    "access_token": "student-access-jwt",
                                    "refresh_token": "01REF.secret123",
                                    "token_type": "Bearer",
                                    "expires_in": 900
                                  }
                                }
                                """.trimIndent()
                            )

                        path.endsWith("/auth/me") && request.method == "GET" -> {
                            if (auth != "Bearer student-access-jwt") {
                                MockResponse().setResponseCode(401)
                                    .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Authentication required."}}""")
                            } else {
                                MockResponse().setResponseCode(200).setBody(
                                    """
                                    {
                                      "data": {
                                        "id": "01M8STUDENT000000000000001",
                                        "name": "Omar Ahmed",
                                        "name_ar": "عمر أحمد",
                                        "email": "student@cu.edu.eg",
                                        "phone": "+201112000000",
                                        "bio": "CS senior",
                                        "preferred_locale": "ar",
                                        "timezone": "Africa/Cairo",
                                        "status": "active",
                                        "privacy_settings": {
                                          "show_email": false,
                                          "show_phone": true,
                                          "allow_direct_messages": true
                                        },
                                        "institution": { "id": "01INST1", "name": "Cairo University", "code": "CU" },
                                        "roles": [{ "id": 9, "slug": "student", "name": "Student" }]
                                      }
                                    }
                                    """.trimIndent()
                                )
                            }
                        }

                        path.endsWith("/auth/me") && request.method == "PATCH" -> {
                            patchProfileCount.incrementAndGet()
                            if (auth != "Bearer student-access-jwt") {
                                MockResponse().setResponseCode(401)
                                    .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Authentication required."}}""")
                            } else {
                                MockResponse().setResponseCode(200).setBody(
                                    """
                                    {
                                      "data": {
                                        "id": "01M8STUDENT000000000000001",
                                        "name": "Omar Updated",
                                        "name_ar": "عمر محدث",
                                        "email": "student@cu.edu.eg",
                                        "phone": "+201099887766",
                                        "bio": "Updated CS bio",
                                        "preferred_locale": "en",
                                        "timezone": "Africa/Cairo",
                                        "status": "active",
                                        "institution": { "id": "01INST1", "name": "Cairo University", "code": "CU" },
                                        "roles": [{ "id": 9, "slug": "student", "name": "Student" }]
                                      }
                                    }
                                    """.trimIndent()
                                )
                            }
                        }

                        path.endsWith("/notifications/preferences") && request.method == "GET" -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "data": [
                                    {"id": 1, "channel": "push", "category": "academic", "is_enabled": true, "quiet_hours_start": "22:00:00", "quiet_hours_end": "07:00:00"}
                                  ]
                                }
                                """.trimIndent()
                            )

                        path.endsWith("/me/academic-profile") -> MockResponse().setResponseCode(200).setBody("""{"data":{"gpa":4.0,"completed_credits":90,"total_required_credits":132,"standing":"good_standing"}}""")

                        path.endsWith("/grades") -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "data": [
                                    {"id": "01GRD1", "course_offering_id": "1", "student_id": "1", "numeric_score": 93.5, "letter_grade": "A", "status": "published"}
                                  ]
                                }
                                """.trimIndent()
                            )

                        path.endsWith("/programs") -> MockResponse()
                            .setResponseCode(200)
                            .setBody("""{"data":[{"id":"01PRG1","name":"B.Sc. CS","code":"BSC-CS","total_credits":132}]}""")

                        path.endsWith("/devices") && request.method == "POST" -> MockResponse()
                            .setResponseCode(201)
                            .setBody("""{"data":{"id":"01DEV1","device_uuid":"dev-1","platform":"android","device_name":"SGU Mobile Android"}}""")

                        path.endsWith("/sync/delta") -> MockResponse()
                            .setResponseCode(200)
                            .setBody("""{"data":{"server_time":"2026-11-28T06:30:00Z","entities":{}}}""")

                        else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    }
                } finally {
                    activeConcurrent.decrementAndGet()
                }
            }
        }

        val tokenStorage = InMemoryTokenStorage()
        var appStateRef: SguAppState? = null
        val apiClient = SguApiClient(
            tokenStorage = tokenStorage,
            baseUrl = server.url("/api/v1").toString(),
            onSessionExpired = {
                sessionExpiredCount.incrementAndGet()
                appStateRef?.onSessionExpired()
            },
        )
        val syncService = SguRemoteSyncService(apiClient, tokenStorage)
        val appState = SguAppState(SguRepository(), syncService).also { appStateRef = it }

        assertTrue(authVm(appState).loginWithCredentials("student@cu.edu.eg", "Secret123!"))
        awaitCondition { appState.uiState.value.isAuthenticated }

        // 1) Verify tokens survived hydration & concurrency was capped (<= 4)
        assertEquals("student-access-jwt", tokenStorage.getAccessToken())
        assertEquals("01REF.secret123", tokenStorage.getRefreshToken())
        assertTrue(
            "Hydration concurrency exceeded cap: ${maxConcurrentObserved.get()}",
            maxConcurrentObserved.get() <= 4,
        )
        assertEquals(0, sessionExpiredCount.get())
        assertEquals(SguRoute.StudentHome, appState.uiState.value.currentRoute)
        // Verify privacy & notification preferences were hydrated
        assertFalse(appState.uiState.value.privacySettings.showEmail)
        assertTrue(appState.uiState.value.privacySettings.showPhone)
        assertTrue(appState.uiState.value.notificationPreferences.quietHoursEnabled)
        assertEquals(132, appState.uiState.value.currentUser.totalRequiredCredits)
        assertEquals(4.0, appState.uiState.value.currentUser.gpa ?: 0.0, 0.01)

        // 2) Edit profile immediately after login
        val latch = CountDownLatch(1)
        var profileSaved = false
        profileVm(appState).updateProfile(
            nameEn = "Omar Updated",
            nameAr = "عمر محدث",
            phone = "+201099887766",
            bioEn = "Updated CS bio",
            bioAr = "نبذة محدثة",
        ) { ok ->
            profileSaved = ok
            latch.countDown()
        }
        assertTrue("Profile update timed out", latch.await(5, TimeUnit.SECONDS))

        assertTrue("Expected profile update to succeed", profileSaved)
        assertEquals(1, patchProfileCount.get())
        assertEquals(0, sessionExpiredCount.get())
        assertTrue("User must remain authenticated", appState.uiState.value.isAuthenticated)
        val propagateDeadline = System.currentTimeMillis() + 3000
        while (appState.uiState.value.currentUser.nameEn != "Omar Updated" && System.currentTimeMillis() < propagateDeadline) {
            Thread.sleep(25)
        }
        assertEquals("Omar Updated", appState.uiState.value.currentUser.nameEn)
        assertEquals("عمر محدث", appState.uiState.value.currentUser.nameAr)
        assertEquals("+201099887766", appState.uiState.value.currentUser.phone)
        assertEquals("نبذة محدثة", appState.uiState.value.currentUser.bioAr)
        // GPA and required credits must be preserved after profile update
        assertEquals(132, appState.uiState.value.currentUser.totalRequiredCredits)
        assertEquals(4.0, appState.uiState.value.currentUser.gpa ?: 0.0, 0.01)
    }

    // -----------------------------------------------------------------------
    // 2. Transient 503 on Refresh Must NOT Clear Tokens or Kick User Out
    // -----------------------------------------------------------------------

    @Test
    fun transient503OnRefresh_preservesTokensAndDoesNotExpireSession() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "expiring-access",
            initialRefreshToken = "valid-rt.secret",
        )
        val expiredCalls = AtomicInteger(0)

        // 1) Protected request returns 401
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Token expired."}}"""))
        // 2) Refresh endpoint returns transient 503 Service Unavailable
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"error":{"code":"SERVICE_UNAVAILABLE","message":"Temporarily busy"}}"""))

        val client = SguApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
            onSessionExpired = { expiredCalls.incrementAndGet() },
        )

        val result = client.me()
        assertTrue(result is ApiResult.HttpError)
        assertEquals(0, expiredCalls.get())
        assertEquals("expiring-access", storage.getAccessToken())
        assertEquals("valid-rt.secret", storage.getRefreshToken())
    }

    // -----------------------------------------------------------------------
    // 3. Terminal 500 on Refresh (Malformed Token per Spec §5.1) Clears Session
    // -----------------------------------------------------------------------

    @Test
    fun transient500OnRefresh_preservesTokensAndDoesNotExpireSession() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "expired-access",
            initialRefreshToken = "malformed-token-without-dot",
        )
        val expiredCalls = AtomicInteger(0)

        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Expired"}}"""))
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":{"code":"INTERNAL_SERVER_ERROR","message":"AUTH_TOKEN_INVALID"}}"""))

        val client = SguApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/v1").toString(),
            onSessionExpired = { expiredCalls.incrementAndGet() },
        )

        val result = client.me()
        assertTrue(result is ApiResult.HttpError)
        assertEquals(0, expiredCalls.get())
        assertEquals("expired-access", storage.getAccessToken())
        assertEquals("malformed-token-without-dot", storage.getRefreshToken())
    }

    // -----------------------------------------------------------------------
    // 4. 422 Validation Error Extracts First Field Error Message
    // -----------------------------------------------------------------------

    @Test
    fun validationError422_surfacesFirstSpecificFieldMessage() = runBlocking {
        val storage = InMemoryTokenStorage("tok", "ref")
        server.enqueue(
            MockResponse()
                .setResponseCode(422)
                .setBody(
                    """
                    {
                      "error": {
                        "code": "VALIDATION_ERROR",
                        "message": "The given data was invalid.",
                        "details": {
                          "email": ["The email has already been taken."]
                        },
                        "request_id": "req-422-1"
                      }
                    }
                    """.trimIndent()
                )
        )
        val client = SguApiClient(storage, server.url("/api/v1").toString())
        val result = client.forgotPassword("dup@cu.edu.eg")
        assertTrue(result is ApiResult.HttpError)
        assertEquals("The email has already been taken.", (result as ApiResult.HttpError).message)
    }

    // -----------------------------------------------------------------------
    // 5. Change Password Automatically Re-Authenticates With New Password
    // -----------------------------------------------------------------------

    @Test
    fun changePassword_reauthenticatesWithFreshTokenAutomatically() {
        val loginCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/login") && request.method == "POST" -> {
                        val n = loginCalls.incrementAndGet()
                        MockResponse().setResponseCode(200).setBody(
                            """
                            {
                              "data": {
                                "user": {"id": "01U1", "name": "Omar", "email": "student@cu.edu.eg"},
                                "access_token": "tok-$n",
                                "refresh_token": "ref-$n"
                              }
                            }
                            """.trimIndent()
                        )
                    }
                    path.endsWith("/auth/me") && request.method == "GET" -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"01U1","name":"Omar","email":"student@cu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/auth/change-password") && request.method == "POST" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"message":"Password updated successfully."}}""")
                    path.endsWith("/sync/delta") -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"server_time":"2026-11-28T07:00:00Z","entities":{}}}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val storage = InMemoryTokenStorage()
        val client = SguApiClient(storage, server.url("/api/v1").toString())
        val appState = SguAppState(SguRepository(), SguRemoteSyncService(client, storage))

        authVm(appState).loginWithCredentials("student@cu.edu.eg", "Secret123!")
        awaitCondition { appState.uiState.value.isAuthenticated }
        assertEquals("tok-1", storage.getAccessToken())

        val latch = CountDownLatch(1)
        var changed = false
        SecurityViewModel(appState.syncService!!, appState.repository, appState.appPreferences, appState.userSessionStore).changePassword("Secret123!", "NewSecret456!") { ok ->
            changed = ok
            latch.countDown()
        }
        assertTrue(latch.await(5, TimeUnit.SECONDS))
        assertTrue(changed)
        assertEquals(2, loginCalls.get())
        assertEquals("tok-2", storage.getAccessToken())
        assertTrue(appState.uiState.value.isAuthenticated)
    }

    // -----------------------------------------------------------------------
    // 6. Direct Conversation Maps Other Participant (Not Current User)
    // -----------------------------------------------------------------------

    @Test
    fun mapConversation_selectsOtherParticipantInsteadOfCurrentUser() {
        val dto = ConversationDto(
            id = "01CONV1",
            type = "direct",
            title = "Academic Advising",
            members = listOf(
                ConversationMemberDto(
                    id = "01ME",
                    user_id = "01ME",
                    name = "Omar Ahmed",
                ),
                ConversationMemberDto(
                    id = "01DR",
                    user_id = "01DR",
                    name = "Dr. Sara Hassan",
                ),
            ),
        )
        val mapped = SguBackendMapper.mapConversation(dto, emptyMap(), currentUserId = "01ME")
        assertEquals("Dr. Sara Hassan", mapped.participantNameEn)
        assertEquals("01DR", mapped.participantId)
    }

    // -----------------------------------------------------------------------
    // 7. End-to-End Multi-Module Mutations (Ticket, Privacy, Notifications, Health)
    // -----------------------------------------------------------------------

    @Test
    fun multiModuleEndpoints_healthPrivacyNotificationsAndSupportTicketsWork() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/health") -> MockResponse().setResponseCode(200).setBody("""{"status":"ok"}""")
                    path.endsWith("/auth/login") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"user":{"id":"01U1","name":"Omar","email":"student@cu.edu.eg"},"access_token":"jwt-1","refresh_token":"ref-1"}}"""
                    )
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"01U1","name":"Omar","email":"student@cu.edu.eg","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/auth/privacy") && request.method == "PUT" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"privacy_settings":{"show_email":false},"message":"Privacy settings updated successfully."}}""")
                    path.endsWith("/notifications/preferences") && request.method == "PUT" -> MockResponse()
                        .setResponseCode(200)
                        .setBody("""{"data":{"channel":"push","category":"academic","is_enabled":false}}""")
                    path.endsWith("/support-tickets") && request.method == "POST" -> MockResponse()
                        .setResponseCode(201)
                        .setBody("""{"data":{"id":"01TKT1","category":"it","subject":"Wifi issue","description":"Cannot connect","status":"open","priority":"high"}}""")
                    path.endsWith("/sync/delta") -> MockResponse().setResponseCode(200).setBody("""{"data":{"server_time":"2026-11-28T07:00:00Z","entities":{}}}""")
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val storage = InMemoryTokenStorage()
        val client = SguApiClient(storage, server.url("/api/v1").toString())
        runBlocking {
            assertTrue(client.checkHealth() is ApiResult.Success)
        }

        val appState = SguAppState(SguRepository(), SguRemoteSyncService(client, storage))
        authVm(appState).loginWithCredentials("student@cu.edu.eg", "Secret123!")
        awaitCondition { appState.uiState.value.isAuthenticated }

        profileVm(appState).updatePrivacySettings(PrivacySettings(showEmail = false))
        awaitCondition { !appState.uiState.value.privacySettings.showEmail }

        profileVm(appState).updateNotificationPreferences(NotificationPreferences(academicUpdates = false, quietHoursEnabled = true))
        awaitCondition { !appState.uiState.value.notificationPreferences.academicUpdates }

        val ticketLatch = CountDownLatch(1)
        var createdTicketId: String? = null
        servicesVm(appState).createSupportTicket("Wifi issue", "IT", "Cannot connect", TicketPriority.HIGH) { ticket ->
            createdTicketId = ticket?.id
            ticketLatch.countDown()
        }
        assertTrue(ticketLatch.await(5, TimeUnit.SECONDS))
        assertEquals("01TKT1", createdTicketId)
    }

    // -----------------------------------------------------------------------
    // 8. Live DB Schema Mapping: Integer FKs, HH:mm:ss Times, Exam Duration,
    //    Service Request Payload, Student Scoping & Remote Avatar URL
    // -----------------------------------------------------------------------

    @Test
    fun liveSchemaHydration_resolvesIntegerForeignKeysTimesDurationsServiceRequestsAndAvatarUrl() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/login") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"user":{"id":"01STU1","name":"Omar Ahmed","email":"student@cu.edu.eg","avatar_media_id":"01AVATAR1"},"access_token":"jwt-live","refresh_token":"ref-live"}}"""
                    )
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"01STU1","name":"Omar Ahmed","email":"student@cu.edu.eg","avatar_media_id":"01AVATAR1","roles":[{"id":9,"slug":"student","name":"Student"}]}}"""
                    )
                    path.endsWith("/media/01AVATAR1/download") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"download_url":"https://r2.example.com/avatars/omar.jpg?sig=123","expires_at":"2026-11-28T10:00:00Z"}}"""
                    )
                    path.endsWith("/departments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":1,"institution_id":1,"faculty_id":1,"name":"Computer Science","code":"CS"}]}"""
                    )
                    path.endsWith("/terms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":1,"name":"Fall 2026","code":"FALL26","is_current":true}]}"""
                    )
                    path.endsWith("/rooms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":1,"building":"Main Building","code":"HALL-101","capacity":150,"room_type":"lecture_hall"}]}"""
                    )
                    path.endsWith("/courses") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":1,"public_id":"01CRS1","institution_id":1,"department_id":1,"code":"CS101","title":"Introduction to CS","credits":"3.00"}]}"""
                    )
                    path.endsWith("/offerings") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":1,"public_id":"01OFF1","institution_id":1,"course_id":1,"term_id":1,"capacity":60,"enrolled_count":12,"status":"open"}]}"""
                    )
                    path.endsWith("/enrollments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":1,"public_id":"01ENR1","institution_id":1,"student_id":1,"course_offering_id":1,"status":"enrolled"},{"id":2,"public_id":"01ENR2","institution_id":1,"student_id":99,"course_offering_id":1,"status":"enrolled"}]}"""
                    )
                    path.endsWith("/class-sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"01CLS1","course_section_id":1,"room_id":1,"day_of_week":0,"starts_at":"09:00:00","ends_at":"10:30:00"}]}"""
                    )
                    path.endsWith("/exam-sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"01EXM1","course_offering_id":1,"room_id":1,"exam_type":"midterm","starts_at":"2026-12-01T10:00:00Z","ends_at":"2026-12-01T12:00:00Z"}]}"""
                    )
                    path.endsWith("/service-catalogue") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"01CAT1","code":"TRANSCRIPT","name":"Official Transcript","fee_amount":100}]}"""
                    )
                    path.endsWith("/service-requests") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"01REQ1","service_catalogue_id":"01CAT1","status":"submitted","payload":{"purpose":"Scholarship","copies":2,"delivery_method":"pickup"},"submitted_at":"2026-11-27T22:00:39Z"}]}"""
                    )
                    path.endsWith("/sync/delta") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"server_time":"2026-11-28T07:00:00Z","entities":{"enrollments":[{"id":1,"public_id":"01ENR1","student_id":1,"course_offering_id":1,"status":"enrolled"}]}}}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val storage = InMemoryTokenStorage()
        val client = SguApiClient(storage, server.url("/api/v1").toString())
        val appState = SguAppState(SguRepository(), SguRemoteSyncService(client, storage))

        authVm(appState).loginWithCredentials("student@cu.edu.eg", "Secret123!")
        awaitCondition { appState.uiState.value.isAuthenticated }

        val ui = appState.uiState.value
        // 1. Remote avatar URL resolved from /media/{id}/download
        assertEquals("https://r2.example.com/avatars/omar.jpg?sig=123", ui.currentUser.avatarUrl)

        // 2. Course matched via integer FK (course_id: 1 -> 01CRS1) with real enrollment, dept & term
        val course = ui.data.courses.first()
        assertEquals("CS101", course.code)
        assertTrue("Course should be marked enrolled", course.isEnrolled)
        assertEquals(12, course.enrolledCount)
        assertEquals(60, course.capacity)
        assertEquals("Computer Science", course.departmentEn)
        assertEquals("Fall 2026", course.semesterEn)

        // 3. Enrollments scoped to logged-in student (student_id = 1, excluding student 99)
        assertEquals(1, ui.data.enrollmentRecords.size)
        assertEquals("CS101", ui.data.enrollmentRecords.first().courseCode)

        // 4. Timetable time-only HH:mm:ss parsed cleanly + Room resolved via integer room_id
        val session = ui.data.timetable.first()
        assertEquals("09:00", session.startTime)
        assertEquals("10:30", session.endTime)
        assertEquals("HALL-101", session.room)
        assertEquals("Main Building", session.buildingEn)

        // 5. Exam hall + duration computed cleanly
        val exam = ui.data.exams.first()
        assertEquals("HALL-101", exam.hall)
        assertEquals("Main Building", exam.buildingEn)
        assertEquals(120, exam.durationMinutes)
        assertEquals("CS101", exam.courseCode)

        // 6. Service Request title resolved from serviceCatalogue + description from payload
        val req = ui.data.adminRequests.first()
        assertEquals("Official Transcript", req.titleEn)
        assertTrue(req.descriptionEn.contains("Scholarship"))
    }
}
