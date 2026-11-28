package com.sgu.app

import com.sgu.app.data.BackendMapper
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.network.AnnouncementDto
import com.sgu.app.network.ApiErrorResponse
import com.sgu.app.network.ApiResponse
import com.sgu.app.network.ApiResult
import com.sgu.app.network.AuthMeDto
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.network.*
import com.sgu.app.notifications.SguNotificationDeepLinkRouter
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.CommunityPostDto
import com.sgu.app.network.CourseDto
import com.sgu.app.network.CreateEnrollmentRequest
import com.sgu.app.network.DeltaSyncResponseData
import com.sgu.app.network.DirectoryUserDto
import com.sgu.app.network.InMemoryTokenStorage
import com.sgu.app.network.LoginResponseData
import com.sgu.app.network.PaginatedApiResponse
import com.sgu.app.network.RefreshResponseData
import com.sgu.app.network.campusApiJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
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
import java.util.concurrent.atomic.AtomicInteger

class NetworkAndApiClientTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    // -----------------------------------------------------------------------
    // 1. Live JSON Payload Deserialization (#5)
    // -----------------------------------------------------------------------

    @Test
    fun deserializeLiveLoginPayload() {
        val json = """
            {
              "data": {
                "user": {
                  "id": "01JQX7A1B2C3D4E5F6G7H8J9K0",
                  "name": "Omar Ahmed",
                  "email": "student@cu.edu.eg",
                  "phone": "+201000000001",
                  "status": "active",
                  "last_login_at": "2026-11-27T17:50:00Z",
                  "created_at": "2026-09-01T10:00:00Z",
                  "updated_at": "2026-11-27T17:50:00Z"
                },
                "access_token": "eyJhbGciOiJIUzI1NiJ9.payload.sig",
                "refresh_token": "01JQX7A1B2C3D4E5F6G7H8J9K1.0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef",
                "token_type": "Bearer",
                "expires_in": 900
              },
              "meta": {
                "request_id": "req-login-001",
                "timestamp": "2026-11-27T17:50:00Z"
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(
            ApiResponse.serializer(LoginResponseData.serializer()),
            json,
        )

        assertEquals("01JQX7A1B2C3D4E5F6G7H8J9K0", parsed.data.user?.effectiveId)
        assertEquals("Omar Ahmed", parsed.data.user?.name)
        assertEquals("student@cu.edu.eg", parsed.data.user?.email)
        assertEquals("active", parsed.data.user?.status)
        assertEquals("Bearer", parsed.data.token_type)
        assertEquals(900, parsed.data.expires_in)
        assertTrue(parsed.data.refresh_token?.contains(".") == true)
        assertEquals("req-login-001", parsed.meta?.request_id)
    }

    @Test
    fun deserializeTwoFactorRequiredLoginChallenge() {
        val json = """
            {
              "data": {
                "two_factor_required": true,
                "challenge_token": "chal-tok-xyz",
                "temp_token": "chal-tok-xyz",
                "user_id": "01JQX7A1B2C3D4E5F6G7H8J9K0",
                "message": "Two-factor authentication code required."
              }
            }
        """.trimIndent()
        val parsed = campusApiJson.decodeFromString(
            ApiResponse.serializer(LoginResponseData.serializer()),
            json,
        )
        assertTrue(parsed.data.two_factor_required)
        assertEquals("chal-tok-xyz", parsed.data.effectiveChallengeToken)
        assertNull(parsed.data.access_token)
        assertNull(parsed.data.refresh_token)
        assertNull(parsed.data.user)
    }

    @Test
    fun deserializeLiveAuthMePayload() {
        val json = """
            {
              "data": {
                "id": "01JQX7A1B2C3D4E5F6G7H8J9K0",
                "name": "Omar Ahmed",
                "email": "student@cu.edu.eg",
                "phone": "+201000000001",
                "status": "active",
                "institution": {
                  "id": "01JQX000000000000000000001",
                  "name": "Cairo University",
                  "code": "CU",
                  "status": "active",
                  "timezone": "Africa/Cairo",
                  "default_locale": "en",
                  "settings": { "grading_scale": "4.0" },
                  "created_at": "2026-01-01T00:00:00Z",
                  "updated_at": "2026-01-01T00:00:00Z"
                },
                "roles": [
                  {
                    "id": "01JQX000000000000000000010",
                    "slug": "student",
                    "name": "Student",
                    "scope_level": "institution",
                    "is_system": true
                  }
                ],
                "last_login_at": "2026-11-27T17:50:00Z",
                "created_at": "2026-09-01T10:00:00Z",
                "updated_at": "2026-11-27T17:50:00Z"
              },
              "meta": {
                "request_id": "req-me-001",
                "timestamp": "2026-11-27T17:51:00Z"
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(
            ApiResponse.serializer(AuthMeDto.serializer()),
            json,
        )

        assertEquals("01JQX7A1B2C3D4E5F6G7H8J9K0", parsed.data.effectiveId)
        assertEquals("Cairo University", parsed.data.institution?.name)
        assertEquals("CU", parsed.data.institution?.code)
        assertEquals(1, parsed.data.roles.size)
        assertEquals("student", parsed.data.roles.first().slug)
        assertTrue(parsed.data.roles.first().is_system)
    }

    @Test
    fun deserializeLiveRefreshPayload() {
        val json = """
            {
              "data": {
                "access_token": "new.access.token",
                "refresh_token": "01JQX7A1B2C3D4E5F6G7H8J9K2.fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210",
                "token_type": "Bearer",
                "expires_in": 900
              },
              "meta": {
                "request_id": "req-refresh-001",
                "timestamp": "2026-11-27T17:52:00Z"
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(
            ApiResponse.serializer(RefreshResponseData.serializer()),
            json,
        )

        assertEquals("new.access.token", parsed.data.access_token)
        assertTrue(parsed.data.refresh_token.startsWith("01JQX7A1B2C3D4E5F6G7H8J9K2."))
        assertEquals("Bearer", parsed.data.token_type)
        assertEquals(900, parsed.data.expires_in)
    }

    @Test
    fun deserializeLaravelLinksAndMetaPagination() {
        val json = """
            {
              "data": [
                {
                  "id": "01JQXANN000000000000000001",
                  "title": "Midterm Schedule Published",
                  "body": "Check your timetable for updated exam halls.",
                  "priority": "high",
                  "status": "published",
                  "published_at": "2026-11-20T09:00:00Z",
                  "created_at": "2026-11-20T08:55:00Z"
                }
              ],
              "links": {
                "first": "https://ro2ya-tech.com/api/api/v1/announcements?page=1",
                "last": "https://ro2ya-tech.com/api/api/v1/announcements?page=3",
                "prev": null,
                "next": "https://ro2ya-tech.com/api/api/v1/announcements?page=2"
              },
              "meta": {
                "current_page": 1,
                "from": 1,
                "last_page": 3,
                "links": [
                  { "url": null, "label": "&laquo; Previous", "active": false },
                  { "url": "https://ro2ya-tech.com/api/api/v1/announcements?page=1", "label": "1", "active": true }
                ],
                "path": "https://ro2ya-tech.com/api/api/v1/announcements",
                "per_page": 20,
                "to": 1,
                "total": 45
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(
            PaginatedApiResponse.serializer(AnnouncementDto.serializer()),
            json,
        )

        assertEquals(1, parsed.data.size)
        assertEquals("01JQXANN000000000000000001", parsed.data.first().effectiveId)
        assertEquals("high", parsed.data.first().priority)
        assertNotNull(parsed.links?.next)
        assertNull(parsed.meta?.request_id)
        val pagination = parsed.effectivePagination()
        assertEquals(1, pagination.current_page)
        assertEquals(20, pagination.per_page)
        assertEquals(45, pagination.total)
        assertEquals(3, pagination.last_page)
    }

    @Test
    fun deserializeCustomMetaPaginationWithIntegerFks() {
        val json = """
            {
              "data": [
                {
                  "id": "01JQXCRS000000000000000001",
                  "institution_id": 1,
                  "department_id": 4,
                  "code": "CS301",
                  "title": "Algorithms & Data Structures",
                  "credits": 3,
                  "is_active": true,
                  "created_at": "2026-09-01T08:00:00Z",
                  "updated_at": "2026-09-01T08:00:00Z"
                }
              ],
              "meta": {
                "request_id": "req-courses-001",
                "timestamp": "2026-11-27T17:55:00Z",
                "pagination": {
                  "current_page": 2,
                  "per_page": 15,
                  "total": 32,
                  "last_page": 3
                }
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(
            PaginatedApiResponse.serializer(CourseDto.serializer()),
            json,
        )

        assertEquals(1, parsed.data.size)
        val course = parsed.data.first()
        assertEquals("01JQXCRS000000000000000001", course.effectiveId)
        assertEquals("1", course.institution_id)
        assertEquals("4", course.department_id)
        assertEquals("CS301", course.code)
        assertNull(parsed.links)
        assertEquals("req-courses-001", parsed.meta?.request_id)
        val pagination = parsed.effectivePagination()
        assertEquals(2, pagination.current_page)
        assertEquals(15, pagination.per_page)
        assertEquals(32, pagination.total)
        assertEquals(3, pagination.last_page)
    }

    @Test
    fun deserializeSyncDeltaRawEloquentEntities() {
        val json = """
            {
              "data": {
                "since": "2026-11-26 00:00:00",
                "server_time": "2026-11-27 17:56:00",
                "entities": {
                  "enrollments": [
                    {
                      "id": 12,
                      "public_id": "01JQXENR000000000000000012",
                      "institution_id": 1,
                      "student_id": 42,
                      "course_offering_id": 7,
                      "course_section_id": 3,
                      "status": "enrolled",
                      "enrolled_at": "2026-09-15 10:00:00",
                      "dropped_at": null,
                      "created_at": "2026-09-15 10:00:00",
                      "updated_at": "2026-09-15 10:00:00"
                    }
                  ],
                  "timetable_events": [],
                  "assignments": [],
                  "announcements": [
                    {
                      "id": 99,
                      "public_id": "01JQXANN000000000000000099",
                      "institution_id": 1,
                      "author_id": 5,
                      "title": "Campus Maintenance",
                      "body": "Library west wing closes at 18:00.",
                      "priority": "normal",
                      "status": "published",
                      "published_at": "2026-11-27 12:00:00",
                      "created_at": "2026-11-27 11:50:00",
                      "updated_at": "2026-11-27 12:00:00"
                    }
                  ],
                  "notifications": []
                }
              },
              "meta": {
                "request_id": "req-sync-001",
                "timestamp": "2026-11-27T17:56:00Z"
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(
            ApiResponse.serializer(DeltaSyncResponseData.serializer()),
            json,
        )

        assertEquals("2026-11-27 17:56:00", parsed.data.effectiveSyncTimestamp)
        assertEquals(1, parsed.data.entities.enrollments.size)
        val enrollment = parsed.data.entities.enrollments.first()
        assertEquals("12", enrollment.id)
        assertEquals("01JQXENR000000000000000012", enrollment.effectiveId)
        assertEquals("42", enrollment.student_id)
        assertEquals("2026-09-15 10:00:00", enrollment.enrolled_at)

        assertEquals(1, parsed.data.entities.announcements.size)
        val ann = parsed.data.entities.announcements.first()
        assertEquals("99", ann.id)
        assertEquals("01JQXANN000000000000000099", ann.effectiveId)
        assertEquals("5", ann.author_id)
    }

    @Test
    fun deserializeApiErrorResponse() {
        val json = """
            {
              "error": {
                "code": "VALIDATION_ERROR",
                "message": "The given data was invalid.",
                "details": {
                  "email": "The email field is required."
                },
                "request_id": "req-err-422"
              }
            }
        """.trimIndent()

        val parsed = campusApiJson.decodeFromString(ApiErrorResponse.serializer(), json)

        assertEquals("VALIDATION_ERROR", parsed.error?.code)
        assertEquals("The given data was invalid.", parsed.error?.message)
        assertEquals(
            "The email field is required.",
            parsed.error?.details?.get("email")?.jsonPrimitive?.content,
        )
        assertEquals("req-err-422", parsed.error?.request_id)
    }

    // -----------------------------------------------------------------------
    // 2. InMemoryTokenStorage
    // -----------------------------------------------------------------------

    @Test
    fun inMemoryTokenStorageSaveGetClearAndSyncTimestamp() {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "init-access",
            initialRefreshToken = "init-refresh",
            initialLastSyncTimestamp = "2026-11-26 00:00:00",
        )

        assertEquals("init-access", storage.getAccessToken())
        assertEquals("init-refresh", storage.getRefreshToken())
        assertEquals("2026-11-26 00:00:00", storage.getLastSyncTimestamp())

        storage.saveTokens("access-2", "refresh-2")
        storage.saveLastSyncTimestamp("2026-11-27 18:00:00")

        assertEquals("access-2", storage.getAccessToken())
        assertEquals("refresh-2", storage.getRefreshToken())
        assertEquals("2026-11-27 18:00:00", storage.getLastSyncTimestamp())

        storage.clear()

        assertNull(storage.getAccessToken())
        assertNull(storage.getRefreshToken())
        assertNull(storage.getLastSyncTimestamp())
    }

    // -----------------------------------------------------------------------
    // 3. CampusApiClient + MockWebServer
    // -----------------------------------------------------------------------

    @Test
    fun sendsRequiredHeadersAndIdempotencyKeyOnTransactionalPost() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "token-abc",
            initialRefreshToken = "refresh-abc",
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(201)
                .setBody(
                    """
                    {
                      "data": {
                        "id": "01JQXENR000000000000000050",
                        "status": "enrolled"
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
        )

        val result = client.createEnrollment(
            request = CreateEnrollmentRequest(
                institution_id = "inst-1",
                student_id = "01JQXSTU01",
                course_offering_id = "01JQXOFF01",
                course_section_id = "01JQXSEC01",
            ),
            idempotencyKey = "idem-key-123",
        )

        assertTrue(result is ApiResult.Success)
        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals("/api/api/v1/enrollments", recorded.path)
        assertEquals("application/json", recorded.getHeader("Accept"))
        assertFalse(recorded.getHeader("X-Request-ID").isNullOrBlank())
        assertEquals("Bearer token-abc", recorded.getHeader("Authorization"))
        assertEquals("idem-key-123", recorded.getHeader("Idempotency-Key"))
    }

    @Test
    fun on401RefreshesTokenUpdatesStorageAndRetriesOnceWithNewToken() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "expired-access",
            initialRefreshToken = "rt-1.old",
        )

        // 1) Original request -> 401
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Token expired."}}""")
        )
        // 2) Refresh request -> 200 with rotated refresh_token
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "access_token": "fresh-access",
                        "refresh_token": "rt-2.rotated",
                        "token_type": "Bearer",
                        "expires_in": 900
                      }
                    }
                    """.trimIndent()
                )
        )
        // 3) Retried original request -> 200
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "id": "01JQX7A1B2C3D4E5F6G7H8J9K0",
                        "name": "Omar Ahmed",
                        "email": "student@cu.edu.eg"
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
        )

        val result = client.me()
        assertTrue(result is ApiResult.Success)
        assertEquals("Omar Ahmed", (result as ApiResult.Success).data.name)
        assertEquals("fresh-access", storage.getAccessToken())
        assertEquals("rt-2.rotated", storage.getRefreshToken())

        val req1 = server.takeRequest()
        assertEquals("/api/api/v1/auth/me", req1.path)
        assertEquals("Bearer expired-access", req1.getHeader("Authorization"))

        val req2 = server.takeRequest()
        assertEquals("/api/api/v1/auth/refresh", req2.path)
        assertEquals("POST", req2.method)
        assertTrue(req2.body.readUtf8().contains("rt-1.old"))

        val req3 = server.takeRequest()
        assertEquals("/api/api/v1/auth/me", req3.path)
        assertEquals("Bearer fresh-access", req3.getHeader("Authorization"))
    }

    @Test
    fun concurrent401sTriggerOnlySingleRefreshCall() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "stale-token",
            initialRefreshToken = "single-use-rt",
        )
        val refreshCount = AtomicInteger(0)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                return when (request.path) {
                    "/api/api/v1/auth/refresh" -> {
                        val count = refreshCount.incrementAndGet()
                        if (count == 1) {
                            MockResponse()
                                .setResponseCode(200)
                                .setBody(
                                    """
                                    {
                                      "data": {
                                        "access_token": "rotated-access",
                                        "refresh_token": "rotated-rt",
                                        "token_type": "Bearer",
                                        "expires_in": 900
                                      }
                                    }
                                    """.trimIndent()
                                )
                        } else {
                            // Replay would fail with 401
                            MockResponse().setResponseCode(401)
                        }
                    }
                    "/api/api/v1/auth/me" -> {
                        val auth = request.getHeader("Authorization")
                        if (auth == "Bearer rotated-access") {
                            MockResponse()
                                .setResponseCode(200)
                                .setBody("""{"data":{"id":"u1","name":"Omar","email":"student@cu.edu.eg"}}""")
                        } else {
                            MockResponse()
                                .setResponseCode(401)
                                .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Expired"}}""")
                        }
                    }
                    else -> MockResponse().setResponseCode(404)
                }
            }
        }

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
        )

        val results = (1..4).map {
            async(Dispatchers.IO) { client.me() }
        }.awaitAll()

        assertEquals(1, refreshCount.get())
        assertTrue(results.all { it is ApiResult.Success })
        assertEquals("rotated-access", storage.getAccessToken())
        assertEquals("rotated-rt", storage.getRefreshToken())
    }

    @Test
    fun whenRefreshFailsWith401ClearsTokensAndInvokesOnSessionExpired() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "expired-access",
            initialRefreshToken = "revoked-rt",
        )
        val sessionExpiredCount = AtomicInteger(0)

        // 1) Initial request -> 401
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Token expired."}}""")
        )
        // 2) Refresh request -> 401
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"error":{"code":"UNAUTHENTICATED","message":"Refresh token revoked."}}""")
        )

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
            onSessionExpired = { sessionExpiredCount.incrementAndGet() },
        )

        val result = client.me()

        assertTrue(result is ApiResult.HttpError)
        assertEquals(401, (result as ApiResult.HttpError).statusCode)
        assertNull(storage.getAccessToken())
        assertNull(storage.getRefreshToken())
        assertEquals(1, sessionExpiredCount.get())
    }

    @Test
    fun parsesBackendApiErrorResponseIntoHttpError() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "valid-access",
            initialRefreshToken = "valid-rt",
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(404)
                .addHeader("X-Request-ID", "hdr-req-999")
                .setBody(
                    """
                    {
                      "error": {
                        "code": "NOT_FOUND",
                        "message": "Conversation not found.",
                        "details": {
                          "resource": "conversation"
                        },
                        "request_id": "body-req-404"
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
        )

        val result = client.getConversationMessages("01UNKNOWN")

        assertTrue(result is ApiResult.HttpError)
        val err = result as ApiResult.HttpError
        assertEquals(404, err.statusCode)
        assertEquals("NOT_FOUND", err.code)
        assertEquals("Conversation not found.", err.message)
        assertEquals("conversation", err.details?.get("resource")?.jsonPrimitive?.content)
        assertEquals("body-req-404", err.requestId)
    }

    @Test
    fun uploadMediaToR2FailsClosedWhenUploadUrlIsMissing() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "valid-access",
            initialRefreshToken = "valid-rt",
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "id": "01M8EZ34RB9Z2FT7R31G5GDZJ6",
                        "original_name": "avatar.jpg",
                        "mime_type": "image/jpeg",
                        "size_bytes": 1024,
                        "scan_status": "pending"
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
        )
        val syncService = RemoteCampusSyncService(client, storage)
        val result = syncService.uploadMediaToR2(
            filename = "avatar.jpg",
            mimeType = "image/jpeg",
            bytes = byteArrayOf(1, 2, 3, 4),
            category = "profile_avatar",
        )

        assertTrue(result is ApiResult.HttpError)
        val err = result as ApiResult.HttpError
        assertEquals(502, err.statusCode)
        assertEquals("R2_UPLOAD_URL_MISSING", err.code)

        val initReq = server.takeRequest()
        assertTrue(initReq.body.readUtf8().contains(""""category":"avatars""""))
        assertEquals(1, server.requestCount)
    }

    @Test
    fun uploadMediaToR2UploadsToPresignedUrlAndConfirmsWhenUploadUrlPresent() = runBlocking {
        val storage = InMemoryTokenStorage(
            initialAccessToken = "valid-access",
            initialRefreshToken = "valid-rt",
        )
        val presignedPutUrl = server.url("/r2-presigned/avatar.jpg").toString()
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "id": "01M8EZ34RB9Z2FT7R31G5GDZJ6",
                        "original_name": "avatar.jpg",
                        "mime_type": "image/jpeg",
                        "size_bytes": 4,
                        "upload_url": "$presignedPutUrl",
                        "scan_status": "pending"
                      }
                    }
                    """.trimIndent()
                )
        )
        server.enqueue(MockResponse().setResponseCode(200))
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    {
                      "data": {
                        "id": "01M8EZ34RB9Z2FT7R31G5GDZJ6",
                        "scan_status": "clean"
                      }
                    }
                    """.trimIndent()
                )
        )

        val client = CampusApiClient(
            tokenStorage = storage,
            baseUrl = server.url("/api/api/v1").toString(),
        )
        val syncService = RemoteCampusSyncService(client, storage)
        val result = syncService.uploadMediaToR2(
            filename = "avatar.jpg",
            mimeType = "image/jpeg",
            bytes = byteArrayOf(1, 2, 3, 4),
            category = "profile_avatar",
        )

        assertTrue(result is ApiResult.Success)
        val confirmed = (result as ApiResult.Success).data
        assertEquals("01M8EZ34RB9Z2FT7R31G5GDZJ6", confirmed.effectiveMediaId)
        assertEquals("clean", confirmed.scan_status)

        val initReq = server.takeRequest()
        assertTrue(initReq.body.readUtf8().contains(""""category":"avatars""""))
        val putReq = server.takeRequest()
        assertEquals("PUT", putReq.method)
        val confirmReq = server.takeRequest()
        assertTrue(confirmReq.body.readUtf8().contains(""""media_id":"01M8EZ34RB9Z2FT7R31G5GDZJ6""""))
    }

    @Test
    fun deserializesNullableCommunityPostAndDirectoryUsers() {
        val postJson = """
            {
              "data": [
                {"id": "01M8ES231M13MA3WFSKF1PBGZ4", "group_id": null, "author_id": 3, "content": null, "likes_count": 0, "comments_count": 0}
              ],
              "meta": {"pagination": {"current_page": 1, "per_page": 20, "total": 1, "last_page": 1}}
            }
        """.trimIndent()
        val parsedPosts = campusApiJson.decodeFromString(
            PaginatedApiResponse.serializer(CommunityPostDto.serializer()),
            postJson,
        )
        assertEquals(1, parsedPosts.data.size)
        assertEquals("", BackendMapper.mapCommunityPost(parsedPosts.data.first()).contentEn)

        val userJson = """
            {
              "data": [
                {"id": "01M8ES22SYK90126EJVPFSXKYF", "name": "Dr. Sara Hassan", "email": "instructor@cu.edu.eg", "phone": null, "status": "active", "roles": [{"id": 6, "slug": "instructor", "name": "Instructor"}]}
              ]
            }
        """.trimIndent()
        val parsedUsers = campusApiJson.decodeFromString(
            PaginatedApiResponse.serializer(DirectoryUserDto.serializer()),
            userJson,
        )
        val mapped = BackendMapper.mapDirectoryUser(parsedUsers.data.first())
        assertEquals("Dr. Sara Hassan", mapped.nameEn)
        assertEquals(com.sgu.app.model.UserRole.TEACHING_ASSISTANT, mapped.role)
        assertTrue(mapped.isActive)
    }

    @Test
    fun parsesStringCreditsAndUpdatedOtpResetAndGradeAndLoanReturnContracts() = runBlocking {
        val courseJson = """
            {
              "data": [
                {"id": "01M8C1", "institution_id": 1, "department_id": 1, "code": "CS101", "title": "Intro to CS", "credits": "3.00"}
              ]
            }
        """.trimIndent()
        val parsedCourses = campusApiJson.decodeFromString(
            PaginatedApiResponse.serializer(CourseDto.serializer()),
            courseJson,
        )
        assertEquals(3, BackendMapper.mapCourse(parsedCourses.data.first()).credits)

        val storage = InMemoryTokenStorage(initialAccessToken = "tok-1")
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":{"reset_token":"rst-abc-999","expires_in":900}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":{"message":"Password reset"}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":{"id":"gr-1","public_id":"gr-1","numeric_score":91.5,"letter_grade":"A-","status":"submitted"}}""")
        )
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"data":{"id":"loan-7","book_id":"bk-1","status":"returned","returned_at":"2026-11-27T18:00:00Z"}}""")
        )

        val client = CampusApiClient(tokenStorage = storage, baseUrl = server.url("/api/api/v1").toString())
        val otpRes = client.verifyOtp("student@cu.edu.eg", "123456")
        assertTrue(otpRes is ApiResult.Success<*>)
        assertEquals("rst-abc-999", (otpRes as ApiResult.Success).data.reset_token)

        val resetRes = client.resetPassword("rst-abc-999", "NewPass123!")
        assertTrue(resetRes is ApiResult.Success<*>)

        val gradeRes = client.updateGrade("gr-1", com.sgu.app.network.UpdateGradeRequest(status = "submitted"))
        assertTrue(gradeRes is ApiResult.Success<*>)
        assertEquals("submitted", (gradeRes as ApiResult.Success).data.status)

        val returnRes = client.returnBook("loan-7")
        assertTrue(returnRes is ApiResult.Success<*>)

        val req1 = server.takeRequest()
        assertEquals("/api/api/v1/auth/verify-otp", req1.path)
        val req2 = server.takeRequest()
        assertEquals("/api/api/v1/auth/reset-password", req2.path)
        assertTrue(req2.body.readUtf8().contains(""""reset_token":"rst-abc-999""""))
        val req3 = server.takeRequest()
        assertEquals("PUT", req3.method)
        assertEquals("/api/api/v1/grades/gr-1", req3.path)
        val req4 = server.takeRequest()
        assertEquals("POST", req4.method)
        assertEquals("/api/api/v1/library/loans/loan-7/return", req4.path)
    }

    @Test
    fun resolveNotificationDeepLinkRoutes() {
        assertEquals(
            CampusRoute.ChatRoom("conv-123"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("type" to "chat", "conversation_id" to "conv-123"))
        )
        assertEquals(
            CampusRoute.RequestDetail("req-456"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("service_request_id" to "req-456"))
        )
        assertEquals(
            CampusRoute.TicketDetail("tkt-789"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("ticket_id" to "tkt-789"))
        )
        assertEquals(
            CampusRoute.ComplaintsList,
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("complaint_id" to "cmp-1"))
        )
        assertEquals(
            CampusRoute.AnnouncementDetail("ann-42"),
            SguNotificationDeepLinkRouter.resolveRouteFromData(mapOf("announcement_id" to "ann-42"))
        )
    }

    @Test
    fun registerDeviceExplicitlySendsPlatformAndPushToken() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(201)
                    .setBody("""{"data":{"id":"01JDEV01","device_uuid":"android-abc","platform":"android","push_token":"real-fcm-token-123"}}""")
            )
            val storage = InMemoryTokenStorage(initialAccessToken = "jwt-token-xyz")
            val client = CampusApiClient(
                baseUrl = server.url("/api/v1").toString(),
                tokenStorage = storage,
            )
            val res = client.registerDevice(
                RegisterDeviceRequest(
                    device_uuid = "android-abc",
                    platform = "android",
                    push_token = "real-fcm-token-123",
                    device_name = "Pixel 9",
                )
            )
            assertTrue(res is ApiResult.Success)
            val recorded = server.takeRequest()
            assertEquals("POST", recorded.method)
            assertEquals("/api/v1/devices", recorded.path)
            assertEquals("Bearer jwt-token-xyz", recorded.getHeader("Authorization"))
            val bodyStr = recorded.body.readUtf8()
            assertTrue("Expected platform in body: $bodyStr", bodyStr.contains("\"platform\":\"android\""))
            assertTrue("Expected device_uuid in body: $bodyStr", bodyStr.contains("\"device_uuid\":\"android-abc\""))
            assertTrue("Expected push_token in body: $bodyStr", bodyStr.contains("\"push_token\":\"real-fcm-token-123\""))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun parsePusherMessageSentAndCreateDirectConversation() = runBlocking {
        val pusher = PusherChatClient()
        val payload = """
            {
              "id": "01M8MSG0000000000000000001",
              "conversation_id": "01M8CONV000000000000000001",
              "sender_id": "01M8USER000000000000000001",
              "sender_name": "Omar Ahmed",
              "sender_avatar": null,
              "body": "Hello from Pusher!",
              "message_type": "text",
              "created_at": "2026-11-28T21:45:00.000000Z"
            }
        """.trimIndent()
        val parsed = pusher.parseMessageSentPayload(payload)
        assertNotNull(parsed)
        assertEquals("01M8MSG0000000000000000001", parsed?.id)
        assertEquals("Omar Ahmed", parsed?.sender_name)
        assertEquals("Hello from Pusher!", parsed?.body)

        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse()
                    .setResponseCode(201)
                    .setBody("""{"data":{"id":"01M8CONV000000000000000001","type":"direct","title":"Dr. Sara"}}""")
            )
            val client = CampusApiClient(
                baseUrl = server.url("/api/v1").toString(),
                tokenStorage = InMemoryTokenStorage(initialAccessToken = "jwt-chat-1"),
            )
            val res = client.createConversation(
                CreateConversationRequest(type = "direct", recipient_id = "01M8USER000000000000000002")
            )
            assertTrue(res is ApiResult.Success)
            val recorded = server.takeRequest()
            val bodyStr = recorded.body.readUtf8()
            assertTrue("Expected type=direct in body: $bodyStr", bodyStr.contains("\"type\":\"direct\""))
            assertTrue("Expected recipient_id in body: $bodyStr", bodyStr.contains("\"recipient_id\":\"01M8USER000000000000000002\""))
        } finally {
            server.shutdown()
        }
    }
}
