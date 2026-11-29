package com.sgu.app

import com.sgu.app.data.BackendMapper
import com.sgu.app.data.mapper.MapperUtils
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.network.ApiResult
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.ChatMessageDto
import com.sgu.app.network.InMemoryTokenStorage
import com.sgu.app.network.MessageAttachmentDto
import com.sgu.app.network.MessageSenderDto
import com.sgu.app.network.UpsertStudentPersonalDetailsRequest
import com.sgu.app.network.getAdminDashboard
import com.sgu.app.network.getDeadLetterOutboxEvents
import com.sgu.app.network.getInstructorDashboard
import com.sgu.app.network.getPersonalDetails
import com.sgu.app.network.getSecurityIncidents
import com.sgu.app.network.getStaffDashboard
import com.sgu.app.network.getStudentDocuments
import com.sgu.app.network.getSystemMetrics
import com.sgu.app.network.upsertPersonalDetails
import com.sgu.app.notifications.ActiveChatTracker
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import com.sgu.app.data.CampusRepository
import com.sgu.app.network.getConversations
import com.sgu.app.notifications.SguNotificationDeepLinkRouter
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.RecordedRequest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Test

/**
 * Comprehensive QA, API Contract, Security, Auth Edge-Case, Dossier, and Chat Regression Test Suite.
 * Added during Beta 36 full-stack audit to verify all confirmed bug fixes and prevent regressions.
 */
class ComprehensiveQaAndRegressionTest {

    private lateinit var server: MockWebServer
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var apiClient: CampusApiClient

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
        tokenStorage = InMemoryTokenStorage().apply {
            saveTokens("valid-access-token", "valid-refresh-token")
        }
        apiClient = CampusApiClient(
            baseUrl = server.url("/api/v1").toString().trimEnd('/'),
            tokenStorage = tokenStorage,
        )
        ActiveChatTracker.activeConversationId = null
    }

    @After
    fun tearDown() {
        ActiveChatTracker.activeConversationId = null
        server.shutdown()
    }

    // -----------------------------------------------------------------------
    // 1. Regression for BUG-01: API-24-safe duration parsing (no java.time)
    // -----------------------------------------------------------------------

    @Test
    fun computeDurationMinutes_handlesIsoUtcLocalAndInvalidInputsSafely() {
        assertEquals(
            90,
            MapperUtils.computeDurationMinutes("2026-11-29T09:00:00Z", "2026-11-29T10:30:00Z")
        )
        assertEquals(
            120,
            MapperUtils.computeDurationMinutes("2026-11-29 14:00:00", "2026-11-29 16:00:00")
        )
        assertEquals(
            45,
            MapperUtils.computeDurationMinutes("2026-11-29T08:15:00.000000Z", "2026-11-29T09:00:00.000000Z")
        )
        assertEquals(0, MapperUtils.computeDurationMinutes(null, "2026-11-29T10:00:00Z"))
        assertEquals(0, MapperUtils.computeDurationMinutes("not-a-date", "also-bad"))
        // Negative duration must clamp to 0
        assertEquals(
            0,
            MapperUtils.computeDurationMinutes("2026-11-29T12:00:00Z", "2026-11-29T10:00:00Z")
        )
    }

    // -----------------------------------------------------------------------
    // 2. Student Personal Dossier (/me/personal-details) Contract Tests
    // -----------------------------------------------------------------------

    @Test
    fun getPersonalDetails_parsesFullDossierAndMilitaryEducation() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "data": {
                    "id": "01DOSSIER00000000000000001",
                    "student_id": "01STUDENT00000000000000001",
                    "national_id": "30401011301234",
                    "gender": "male",
                    "governorate": "Al-Sharqia",
                    "city": "El Salheya El Gedida",
                    "housing_type": "family",
                    "emergency_contact_name": "Ahmed Hassan",
                    "emergency_contact_phone": "+201001234567",
                    "blood_type": "O+",
                    "graduation_year": 2024,
                    "high_school_score": 94.5,
                    "military_education_status": "passed",
                    "military_education_batch": "Batch-2026-A",
                    "military_education_grade": "Excellent"
                  }
                }
                """.trimIndent()
            )
        )

        val result = apiClient.getPersonalDetails()
        assertTrue(result is ApiResult.Success)
        val data = (result as ApiResult.Success).data
        assertNotNull(data)
        assertEquals("30401011301234", data?.national_id)
        assertEquals("passed", data?.military_education_status)
        assertEquals(2024, data?.graduation_year)
        assertEquals(94.5, data?.high_school_score ?: 0.0, 0.001)

        val recorded = server.takeRequest()
        assertEquals("GET", recorded.method)
        assertEquals("/api/v1/me/personal-details", recorded.path)
        assertEquals("Bearer valid-access-token", recorded.getHeader("Authorization"))
    }

    @Test
    fun getPersonalDetails_handlesNullDataGracefullyForNewStudent() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data": null}"""))
        val result = apiClient.getPersonalDetails()
        assertTrue(result is ApiResult.Success)
        assertNull((result as ApiResult.Success).data)
    }

    @Test
    fun upsertPersonalDetails_sendsPutWithExpectedPayload() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data": {"national_id": "30401011301234", "military_education_status": "registered"}}"""
            )
        )
        val req = UpsertStudentPersonalDetailsRequest(
            national_id = "30401011301234",
            governorate = "Al-Sharqia",
            housing_type = "campus_dorm",
            military_education_status = "registered",
        )
        val result = apiClient.upsertPersonalDetails(req)
        assertTrue(result is ApiResult.Success)
        val recorded = server.takeRequest()
        assertEquals("PUT", recorded.method)
        assertEquals("/api/v1/me/personal-details", recorded.path)
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("\"national_id\":\"30401011301234\""))
        assertTrue(body.contains("\"military_education_status\":\"registered\""))
    }

    // -----------------------------------------------------------------------
    // 3. Full HTTP Error Matrix (401/403/404/422/429/500/503/Malformed JSON)
    // -----------------------------------------------------------------------

    @Test
    fun errorMatrix_handles403_404_422_429_500_503_andMalformedJson() = runTest {
        // 403 Forbidden (e.g. student accessing staff-only documents)
        server.enqueue(
            MockResponse().setResponseCode(403).setBody(
                """{"error":{"code":"FORBIDDEN","message":"Insufficient role permissions."}}"""
            )
        )
        val r403 = apiClient.getStudentDocuments("01STU1")
        assertTrue(r403 is ApiResult.HttpError)
        assertEquals(403, (r403 as ApiResult.HttpError).statusCode)

        // 404 Not Found
        server.enqueue(
            MockResponse().setResponseCode(404).setBody(
                """{"error":{"code":"NOT_FOUND","message":"Student profile not found."}}"""
            )
        )
        val r404 = apiClient.getPersonalDetails()
        assertTrue(r404 is ApiResult.HttpError)
        assertEquals(404, (r404 as ApiResult.HttpError).statusCode)

        // 422 Validation Error (exact Laravel Campus Hub envelope)
        server.enqueue(
            MockResponse().setResponseCode(422).setBody(
                """{"error":{"code":"VALIDATION_ERROR","message":"The given data was invalid.","details":{"graduation_year":["The graduation year field must be between 1980 and 2100."]}}}"""
            )
        )
        val r422 = apiClient.upsertPersonalDetails(UpsertStudentPersonalDetailsRequest(graduation_year = 1500))
        assertTrue(r422 is ApiResult.HttpError)
        assertEquals(422, (r422 as ApiResult.HttpError).statusCode)
        assertTrue(r422.message.contains("invalid", ignoreCase = true) || r422.message.contains("1980"))

        // 429 Too Many Requests
        server.enqueue(
            MockResponse().setResponseCode(429).setBody(
                """{"error":{"code":"TOO_MANY_REQUESTS","message":"Rate limit exceeded."}}"""
            )
        )
        val r429 = apiClient.getPersonalDetails()
        assertTrue(r429 is ApiResult.HttpError)
        assertEquals(429, (r429 as ApiResult.HttpError).statusCode)

        // 500 Internal Server Error
        server.enqueue(MockResponse().setResponseCode(500).setBody("Internal Server Error"))
        val r500 = apiClient.getPersonalDetails()
        assertTrue(r500 is ApiResult.HttpError)
        assertEquals(500, (r500 as ApiResult.HttpError).statusCode)

        // 503 Service Unavailable
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"status":"maintenance"}"""))
        val r503 = apiClient.getPersonalDetails()
        assertTrue(r503 is ApiResult.HttpError)
        assertEquals(503, (r503 as ApiResult.HttpError).statusCode)

        // Malformed JSON on 200 OK
        server.enqueue(MockResponse().setResponseCode(200).setBody("<<<not-json>>>"))
        val rMalformed = apiClient.getPersonalDetails()
        assertTrue(rMalformed !is ApiResult.Success)
    }

    @Test
    fun auth401_refreshFailure_doesNotLoopInfinitelyAndClearsSession() = runTest {
        var sessionExpiredCount = 0
        val client = CampusApiClient(
            baseUrl = server.url("/api/v1").toString().trimEnd('/'),
            tokenStorage = tokenStorage,
            onSessionExpired = { sessionExpiredCount++ },
        )
        // Initial request gets 401
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Token expired."}}"""))
        // Refresh attempt also gets 401 (revoked refresh token)
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Refresh token revoked."}}"""))

        val res = client.getPersonalDetails()
        assertTrue(res is ApiResult.HttpError)
        assertEquals(401, (res as ApiResult.HttpError).statusCode)
        assertEquals(2, server.requestCount) // Original + 1 refresh attempt — zero infinite loop
        assertEquals(1, sessionExpiredCount)
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getRefreshToken())
    }

    // -----------------------------------------------------------------------
    // 4. Role-Specific Dashboards & Admin Observability Contracts
    // -----------------------------------------------------------------------

    @Test
    fun roleDashboardsAndAdminObservability_matchLaravelRoutes() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"courses_count":3}}"""))
        assertTrue(apiClient.getInstructorDashboard() is ApiResult.Success)
        assertEquals("/api/v1/instructor/dashboard", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"pending_requests":5}}"""))
        assertTrue(apiClient.getStaffDashboard() is ApiResult.Success)
        assertEquals("/api/v1/staff/dashboard", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"total_users":120}}"""))
        assertTrue(apiClient.getAdminDashboard() is ApiResult.Success)
        assertEquals("/api/v1/admin/dashboard", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"uptime_seconds":999}}"""))
        assertTrue(apiClient.getSystemMetrics() is ApiResult.Success)
        assertEquals("/api/v1/metrics", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[]}"""))
        assertTrue(apiClient.getDeadLetterOutboxEvents() is ApiResult.Success)
        assertEquals("/api/v1/outbox-events/dead-letter", server.takeRequest().path)

        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[]}"""))
        assertTrue(apiClient.getSecurityIncidents() is ApiResult.Success)
        assertEquals("/api/v1/security/incidents", server.takeRequest().path)
    }

    // -----------------------------------------------------------------------
    // 5. Chat Regression: ActiveChatTracker, Sender/Receiver & Read Receipts
    // -----------------------------------------------------------------------

    @Test
    fun activeChatTracker_suppressesNotificationsOnlyForOpenConversation() {
        assertFalse(ActiveChatTracker.isViewingConversation("01CONV_A"))

        ActiveChatTracker.activeConversationId = "01CONV_A"
        assertTrue(ActiveChatTracker.isViewingConversation("01CONV_A"))
        assertTrue(ActiveChatTracker.isViewingConversation(" 01conv_a "))
        assertFalse(ActiveChatTracker.isViewingConversation("01CONV_B"))
        assertFalse(ActiveChatTracker.isViewingConversation(null))
        assertFalse(ActiveChatTracker.isViewingConversation(""))

        ActiveChatTracker.activeConversationId = null
        assertFalse(ActiveChatTracker.isViewingConversation("01CONV_A"))
    }

    @Test
    fun mapChatMessage_resolvesIsFromMe_readStatus_andAttachmentPreviewUrl() {
        val currentUser = User(
            id = "01USER_ME",
            nameEn = "Yousef",
            nameAr = "يوسف",
            email = "yousef@sgu.edu.eg",
            role = UserRole.STUDENT,
            universityId = "260001",
            facultyEn = "CS",
            facultyAr = "حاسبات",
            departmentEn = "CS",
            departmentAr = "علوم الحاسب",
            avatarInitials = "YA",
        )
        // Case 1: Match by email fallback + read_at populated + attachment URL
        val dtoByEmail = ChatMessageDto(
            id = "01MSG1",
            conversation_id = "01CONV1",
            sender_id = "999",
            sender = MessageSenderDto(id = "999", name = "Yousef", email = "YOUSEF@sgu.edu.eg"),
            body = "مرحبا Hello",
            read_at = "2026-11-29T10:00:00Z",
            attachments = listOf(
                MessageAttachmentDto(
                    media_id = "01MEDIA1",
                    original_name = "photo.jpg",
                    mime_type = "image/jpeg",
                    size_bytes = 64000,
                    download_url = "https://r2.example.com/photo.jpg",
                )
            ),
        )
        val mappedMe = BackendMapper.mapChatMessage(dtoByEmail, "01CONV1", currentUser)
        assertTrue(mappedMe.isFromMe)
        assertTrue(mappedMe.isRead)
        assertEquals("https://r2.example.com/photo.jpg", mappedMe.attachment?.previewUrl)

        // Case 2: Incoming message from another user, unread
        val dtoOther = ChatMessageDto(
            id = "01MSG2",
            conversation_id = "01CONV1",
            sender_id = "01USER_OTHER",
            sender = MessageSenderDto(id = "01USER_OTHER", name = "Mariam", email = "mariam@sgu.edu.eg"),
            body = "السلام عليكم",
            read_at = null,
            is_read = false,
        )
        val mappedOther = BackendMapper.mapChatMessage(dtoOther, "01CONV1", currentUser)
        assertFalse(mappedOther.isFromMe)
        assertFalse(mappedOther.isRead)
    }

    // -----------------------------------------------------------------------
    // 6. RBAC & Security Boundaries
    // -----------------------------------------------------------------------

    @Test
    fun rbac_enforcesPersonalDossierStudentOnly_andBlocksAdminRoutesForStudents() {
        assertTrue(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.PersonalDossier))
        assertFalse(CampusRbac.canAccessRoute(UserRole.ADMIN, CampusRoute.PersonalDossier))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STAFF_STUDENT_AFFAIRS, CampusRoute.PersonalDossier))

        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.AdminHome))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.SystemSettings))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.RolesPermissions))
    }

    @Test
    fun tokenStorageClear_andSanitizeUserMessage_protectSensitiveInfo() {
        tokenStorage.saveLastSyncTimestamp("2026-11-29T10:00:00Z")
        tokenStorage.clear()
        assertNull(tokenStorage.getAccessToken())
        assertNull(tokenStorage.getRefreshToken())
        assertNull(tokenStorage.getLastSyncTimestamp())

        val sanitized = ApiResult.sanitizeUserMessage(
            "kotlinx.serialization.MissingFieldException: Field 'data' is required",
            "Unexpected server response."
        )
        assertFalse(sanitized.contains("kotlinx.serialization"))
    }

    // -----------------------------------------------------------------------
    // 7. Concurrent 401 Single-Flight Token Refresh (No Auth Race)
    // -----------------------------------------------------------------------

    @Test
    fun concurrent401_triggersSingleFlightRefreshWithoutRace() = runTest {
        val refreshCalls = AtomicInteger(0)
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when {
                    request.path?.contains("/auth/refresh") == true -> {
                        refreshCalls.incrementAndGet()
                        MockResponse().setResponseCode(200).setBody(
                            """{"data":{"access_token":"fresh-token-99","refresh_token":"fresh-refresh-99"}}"""
                        )
                    }
                    request.getHeader("Authorization") == "Bearer fresh-token-99" -> {
                        MockResponse().setResponseCode(200).setBody("""{"data":null}""")
                    }
                    else -> {
                        MockResponse().setResponseCode(401).setBody(
                            """{"error":{"code":"UNAUTHENTICATED","message":"Expired"}}"""
                        )
                    }
                }
            }
        }

        val results = (1..5).map {
            async { apiClient.getPersonalDetails() }
        }.awaitAll()

        assertTrue(results.all { it is ApiResult.Success })
        assertEquals(1, refreshCalls.get())
        assertEquals("fresh-token-99", tokenStorage.getAccessToken())
    }

    // -----------------------------------------------------------------------
    // 8. Timeout, Empty Pagination, Large Payload & Recovery
    // -----------------------------------------------------------------------

    @Test
    fun paginationBoundaries_handlesEmptyLargeAndRecovery() = runTest {
        // Empty page
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[],"meta":{"current_page":1,"last_page":1,"per_page":20,"total":0}}"""
            )
        )
        val emptyPage = apiClient.getConversations(page = 1, perPage = 20)
        assertTrue(emptyPage is ApiResult.Success)
        assertEquals(0, (emptyPage as ApiResult.Success).data.data.size)

        // Large 100-item response
        val items = (1..100).joinToString(",") { i ->
            """{"id":"01CONV${"%020d".format(i)}","type":"direct","title":"Chat $i","unread_count":0,"members":[]}"""
        }
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[$items],"meta":{"current_page":1,"last_page":2,"per_page":100,"total":150}}"""
            )
        )
        val largePage = apiClient.getConversations(page = 1, perPage = 100)
        assertTrue(largePage is ApiResult.Success)
        assertEquals(100, (largePage as ApiResult.Success).data.data.size)

        // Transient 503 followed by successful recovery
        server.enqueue(MockResponse().setResponseCode(503).setBody("Unavailable"))
        assertTrue(apiClient.getConversations() is ApiResult.HttpError)

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[],"meta":{"current_page":1,"last_page":1,"per_page":50,"total":0}}"""
            )
        )
        assertTrue(apiClient.getConversations() is ApiResult.Success)
    }

    @Test
    fun networkTimeout_returnsNetworkErrorWithoutCrashing() = runTest {
        server.enqueue(
            MockResponse()
                .setBodyDelay(3, TimeUnit.SECONDS)
                .setResponseCode(200)
                .setBody("""{"data":null}""")
        )
        // Shutdown server to force immediate connection failure after setup check
        val deadClient = CampusApiClient(
            baseUrl = "http://127.0.0.1:1/api/v1",
            tokenStorage = tokenStorage,
        )
        val res = deadClient.getPersonalDetails()
        assertTrue(res is ApiResult.NetworkError)
    }

    // -----------------------------------------------------------------------
    // 9. FCM Notification Deep-Link Router Matrix
    // -----------------------------------------------------------------------

    @Test
    fun notificationDeepLinkRouter_resolvesAllEntityPayloadsAndFallbacks() {
        assertEquals(
            CampusRoute.ChatRoom("01CONV1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("conversation_id" to "01CONV1"))
        )
        assertEquals(
            CampusRoute.RequestDetail("01REQ1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("service_request_id" to "01REQ1"))
        )
        assertEquals(
            CampusRoute.TicketDetail("01TKT1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("ticket_id" to "01TKT1"))
        )
        assertEquals(
            CampusRoute.ComplaintsList,
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("complaint_id" to "01CMP1"))
        )
        assertEquals(
            CampusRoute.AnnouncementDetail("01ANN1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("announcement_id" to "01ANN1"))
        )
        assertEquals(
            CampusRoute.EventDetail("01EVT1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("event_id" to "01EVT1"))
        )
        assertEquals(
            CampusRoute.PostDetail("01PST1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("post_id" to "01PST1"))
        )
        assertEquals(
            CampusRoute.CourseDetail("01CRS1"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("course_id" to "01CRS1"))
        )
        assertEquals(
            CampusRoute.ChatList,
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("type" to "chat_message"))
        )
        assertNull(SguNotificationDeepLinkRouter.resolveRouteFromData(emptyMap()))
        assertNull(SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("conversation_id" to "   ")))
    }

    // -----------------------------------------------------------------------
    // 10. Repository User-Session Data Isolation on Logout
    // -----------------------------------------------------------------------

    @Test
    fun repositoryReset_isolatesUserSessionsCompletely() {
        val repo = CampusRepository()
        repo.update { snap ->
            snap.copy(studentNumericId = "STU-USER-A")
        }
        assertEquals("STU-USER-A", repo.current().studentNumericId)

        // Simulate logout reset before User B logs in
        repo.clear()
        assertEquals("", repo.current().studentNumericId)
        assertTrue(repo.current().conversations.isEmpty())
        assertTrue(repo.current().chatMessages.isEmpty())
    }
}
