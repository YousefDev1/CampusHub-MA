package com.example.sgumobile.network

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Typed network result wrapper for all [CampusApiClient] calls.
 */
sealed interface ApiResult<out T> {
    data class Success<T>(
        val data: T,
        val statusCode: Int = 200,
        val requestId: String? = null,
    ) : ApiResult<T>

    data class HttpError(
        val statusCode: Int,
        val code: String,
        val message: String,
        val details: JsonObject? = null,
        val requestId: String? = null,
    ) : ApiResult<Nothing>

    data class NetworkError(
        val exception: Throwable,
        val message: String = exception.message ?: "Network error",
    ) : ApiResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.data

    fun <R> map(transform: (T) -> R): ApiResult<R> = when (this) {
        is Success -> Success(transform(data), statusCode, requestId)
        is HttpError -> this
        is NetworkError -> this
    }
}

/**
 * Thread-safe OkHttp + kotlinx.serialization client for the Campus Hub REST API.
 *
 * Implements:
 * - `Accept: application/json`, `X-Request-ID` (UUID v4), `Authorization: Bearer <token>`,
 *   and `X-Idempotency-Key` on transactional POST requests.
 * - Synchronized single-use 401 refresh-token rotation lock so concurrent 401 responses
 *   never replay the same refresh token and trigger family revocation.
 * - Direct binary PUT uploads to Cloudflare R2 presigned URLs.
 */
class CampusApiClient(
    private val tokenStorage: TokenStorage,
    private val baseUrl: String = BackendConfig.BASE_URL,
    private val json: Json = campusApiJson,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onSessionExpired: () -> Unit = {},
    okHttpClient: OkHttpClient? = null,
) {
    private val normalizedBaseUrl = baseUrl.trimEnd('/')
    private val refreshLock = Any()

    private val client: OkHttpClient = okHttpClient ?: OkHttpClient.Builder()
        .connectTimeout(BackendConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(BackendConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(BackendConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(BackendConfig.CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                redactHeader("Authorization")
                level = HttpLoggingInterceptor.Level.BASIC
            }
        )
        .build()

    // Dedicated client for R2 presigned uploads (no API base headers / auth leakage).
    private val r2UploadClient: OkHttpClient = client.newBuilder()
        .apply { interceptors().clear() }
        .build()

    fun newIdempotencyKey(): String = UUID.randomUUID().toString()

    // -----------------------------------------------------------------------
    // Authentication (`/auth/*`)
    // -----------------------------------------------------------------------

    suspend fun login(
        email: String,
        password: String,
        deviceId: String,
        deviceName: String,
    ): ApiResult<LoginResponseData> {
        val body = json.encodeToString(
            LoginRequest.serializer(),
            LoginRequest(
                email = email,
                password = password,
                device_id = deviceId,
                device_name = deviceName,
            )
        )
        val result = executeJson(
            method = "POST",
            path = "/auth/login",
            jsonBody = body,
            requiresAuth = false,
            deserializer = ApiResponse.serializer(LoginResponseData.serializer()),
        ).map { it.data }

        if (result is ApiResult.Success) {
            tokenStorage.saveTokens(result.data.access_token, result.data.refresh_token)
        }
        return result
    }

    suspend fun refresh(): ApiResult<RefreshResponseData> = withContext(ioDispatcher) {
        synchronized(refreshLock) {
            val currentRefresh = tokenStorage.getRefreshToken()
            if (currentRefresh.isNullOrBlank()) {
                tokenStorage.clear()
                onSessionExpired()
                return@synchronized ApiResult.HttpError(
                    statusCode = 401,
                    code = "UNAUTHENTICATED",
                    message = "No refresh token available.",
                )
            }
            performRefreshLocked(currentRefresh)
        }
    }

    suspend fun register(request: RegisterRequest): ApiResult<LoginResponseData> = executeJson(
        method = "POST",
        path = "/auth/register",
        jsonBody = json.encodeToString(RegisterRequest.serializer(), request),
        requiresAuth = false,
        deserializer = ApiResponse.serializer(LoginResponseData.serializer()),
    ).map { it.data }

    suspend fun forgotPassword(email: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/forgot-password",
        jsonBody = json.encodeToString(ForgotPasswordRequest.serializer(), ForgotPasswordRequest(email)),
        requiresAuth = false,
    )

    suspend fun verifyOtp(email: String, otp: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/verify-otp",
        jsonBody = json.encodeToString(VerifyOtpRequest.serializer(), VerifyOtpRequest(email, otp)),
        requiresAuth = false,
    )

    suspend fun resetPassword(email: String, otp: String, password: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/reset-password",
        jsonBody = json.encodeToString(ResetPasswordRequest.serializer(), ResetPasswordRequest(email, otp, password)),
        requiresAuth = false,
    )

    suspend fun updateProfile(request: UpdateProfileRequest): ApiResult<AuthMeDto> = executeJson(
        method = "PATCH",
        path = "/auth/me",
        jsonBody = json.encodeToString(UpdateProfileRequest.serializer(), request),
        deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
    ).map { it.data }

    suspend fun changePassword(request: ChangePasswordRequest): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/change-password",
        jsonBody = json.encodeToString(ChangePasswordRequest.serializer(), request),
    )

    suspend fun toggleTwoFactor(enabled: Boolean): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/2fa",
        jsonBody = """{"enabled":$enabled}""",
    )

    suspend fun updatePrivacySettings(jsonPayload: String): ApiResult<Unit> = executeUnit(
        method = "PUT",
        path = "/auth/privacy",
        jsonBody = jsonPayload,
    )

    suspend fun requestDataExport(): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/export-data",
        jsonBody = "{}",
    )

    suspend fun requestAccountDeactivation(): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/auth/deactivate",
        jsonBody = "{}",
    )

    suspend fun me(): ApiResult<AuthMeDto> = executeJson(
        method = "GET",
        path = "/auth/me",
        deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
    ).map { it.data }

    suspend fun logout(): ApiResult<Unit> {
        val refreshToken = tokenStorage.getRefreshToken().orEmpty()
        val body = json.encodeToString(LogoutRequest.serializer(), LogoutRequest(refreshToken))
        val result = executeUnit(
            method = "POST",
            path = "/auth/logout",
            jsonBody = body,
        )
        tokenStorage.clear()
        return result
    }

    suspend fun logoutAll(): ApiResult<Unit> {
        val result = executeUnit(
            method = "POST",
            path = "/auth/logout-all",
            jsonBody = "{}",
        )
        tokenStorage.clear()
        return result
    }

    // -----------------------------------------------------------------------
    // Devices (`/devices`)
    // -----------------------------------------------------------------------

    suspend fun getDevices(): ApiResult<List<DeviceDto>> = executeJson(
        method = "GET",
        path = "/devices",
        deserializer = ApiResponse.serializer(ListSerializer(DeviceDto.serializer())),
    ).map { it.data }

    suspend fun registerDevice(
        request: RegisterDeviceRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<DeviceDto> = executeJson(
        method = "POST",
        path = "/devices",
        jsonBody = json.encodeToString(RegisterDeviceRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(DeviceDto.serializer()),
    ).map { it.data }

    suspend fun deleteDevice(devicePublicId: String): ApiResult<Unit> = executeUnit(
        method = "DELETE",
        path = "/devices/$devicePublicId",
    )

    // -----------------------------------------------------------------------
    // Notifications, Announcements & Events
    // -----------------------------------------------------------------------

    suspend fun getNotifications(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<NotificationDto>> = executeJson(
        method = "GET",
        path = "/notifications",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(NotificationDto.serializer()),
    )

    suspend fun markNotificationRead(notificationPublicId: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/notifications/$notificationPublicId/read",
        jsonBody = "{}",
    )

    suspend fun updateNotificationPreferences(
        request: NotificationPreferencesRequest,
    ): ApiResult<Unit> = executeUnit(
        method = "PUT",
        path = "/notifications/preferences",
        jsonBody = json.encodeToString(NotificationPreferencesRequest.serializer(), request),
    )

    suspend fun getAnnouncements(
        priority: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<AnnouncementDto>> {
        val query = buildMap {
            put("page", page.toString())
            put("per_page", perPage.toString())
            if (!priority.isNullOrBlank()) put("priority", priority)
        }
        return executeJson(
            method = "GET",
            path = "/announcements",
            queryParams = query,
            deserializer = PaginatedApiResponse.serializer(AnnouncementDto.serializer()),
        )
    }

    suspend fun getEvents(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<EventDto>> = executeJson(
        method = "GET",
        path = "/events",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(EventDto.serializer()),
    )

    suspend fun registerForEvent(
        eventPublicId: String,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/events/$eventPublicId/register",
        jsonBody = "{}",
        idempotencyKey = idempotencyKey,
    )

    // -----------------------------------------------------------------------
    // Academic Core (`/courses`, `/offerings`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
    // -----------------------------------------------------------------------

    suspend fun getCourses(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<CourseDto>> = executeJson(
        method = "GET",
        path = "/courses",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(CourseDto.serializer()),
    )

    suspend fun getOfferings(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<CourseOfferingDto>> = executeJson(
        method = "GET",
        path = "/offerings",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(CourseOfferingDto.serializer()),
    )

    suspend fun getEnrollments(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<EnrollmentDto>> = executeJson(
        method = "GET",
        path = "/enrollments",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(EnrollmentDto.serializer()),
    )

    suspend fun createEnrollment(
        request: CreateEnrollmentRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<EnrollmentDto> = executeJson(
        method = "POST",
        path = "/enrollments",
        jsonBody = json.encodeToString(CreateEnrollmentRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(EnrollmentDto.serializer()),
    ).map { it.data }

    suspend fun getClassSessions(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<ClassSessionDto>> = executeJson(
        method = "GET",
        path = "/class-sessions",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(ClassSessionDto.serializer()),
    )

    suspend fun getExamSessions(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<ExamSessionDto>> = executeJson(
        method = "GET",
        path = "/exam-sessions",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(ExamSessionDto.serializer()),
    )

    // -----------------------------------------------------------------------
    // Academic Operations (`/attendance`, `/grades`, `/assignments`)
    // -----------------------------------------------------------------------

    suspend fun getAttendance(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<AttendanceRecordDto>> = executeJson(
        method = "GET",
        path = "/attendance",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(AttendanceRecordDto.serializer()),
    )

    suspend fun submitAttendanceExcuse(
        request: AttendanceExcuseRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/attendance/excuses",
        jsonBody = json.encodeToString(AttendanceExcuseRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
    )

    suspend fun getGrades(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<GradeDto>> = executeJson(
        method = "GET",
        path = "/grades",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(GradeDto.serializer()),
    )

    suspend fun getAssignments(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<AssignmentDto>> = executeJson(
        method = "GET",
        path = "/assignments",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(AssignmentDto.serializer()),
    )

    suspend fun submitAssignment(
        assignmentPublicId: String,
        request: SubmitAssignmentRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/assignments/$assignmentPublicId/submit",
        jsonBody = json.encodeToString(SubmitAssignmentRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
    )

    // -----------------------------------------------------------------------
    // Library, Community & Conversations
    // -----------------------------------------------------------------------

    suspend fun getLibraryBooks(
        search: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<LibraryBookDto>> {
        val query = buildMap {
            put("page", page.toString())
            put("per_page", perPage.toString())
            if (!search.isNullOrBlank()) put("search", search)
        }
        return executeJson(
            method = "GET",
            path = "/library/books",
            queryParams = query,
            deserializer = PaginatedApiResponse.serializer(LibraryBookDto.serializer()),
        )
    }

    suspend fun createLibraryLoan(
        request: CreateLibraryLoanRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<LibraryLoanDto> = executeJson(
        method = "POST",
        path = "/library/loans",
        jsonBody = json.encodeToString(CreateLibraryLoanRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(LibraryLoanDto.serializer()),
    ).map { it.data }

    suspend fun getCommunityPosts(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<CommunityPostDto>> = executeJson(
        method = "GET",
        path = "/community/posts",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(CommunityPostDto.serializer()),
    )

    suspend fun createCommunityPost(
        request: CreateCommunityPostRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<CommunityPostDto> = executeJson(
        method = "POST",
        path = "/community/posts",
        jsonBody = json.encodeToString(CreateCommunityPostRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(CommunityPostDto.serializer()),
    ).map { it.data }

    suspend fun getConversationMessages(
        conversationId: String,
        cursor: String? = null,
        limit: Int = 30,
    ): ApiResult<PaginatedApiResponse<ChatMessageDto>> {
        val query = buildMap {
            put("limit", limit.toString())
            if (!cursor.isNullOrBlank()) put("cursor", cursor)
        }
        return executeJson(
            method = "GET",
            path = "/conversations/$conversationId/messages",
            queryParams = query,
            deserializer = PaginatedApiResponse.serializer(ChatMessageDto.serializer()),
        )
    }

    suspend fun sendConversationMessage(
        conversationId: String,
        request: SendMessageRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<ChatMessageDto> = executeJson(
        method = "POST",
        path = "/conversations/$conversationId/messages",
        jsonBody = json.encodeToString(SendMessageRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(ChatMessageDto.serializer()),
    ).map { it.data }

    // -----------------------------------------------------------------------
    // Finance (`/finance/*`)
    // -----------------------------------------------------------------------

    suspend fun getFinanceAssessments(
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<PaginatedApiResponse<FinanceAssessmentDto>> = executeJson(
        method = "GET",
        path = "/finance/assessments",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(FinanceAssessmentDto.serializer()),
    )

    suspend fun createPaymentIntent(
        request: CreatePaymentIntentRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<PaymentIntentDto> = executeJson(
        method = "POST",
        path = "/finance/payment-intents",
        jsonBody = json.encodeToString(CreatePaymentIntentRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(PaymentIntentDto.serializer()),
    ).map { it.data }

    // -----------------------------------------------------------------------
    // Media & Cloudflare R2 Direct Binary Upload (`/media/*`)
    // -----------------------------------------------------------------------

    suspend fun mediaUploadInit(
        request: MediaUploadInitRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<MediaUploadInitResponse> = executeJson(
        method = "POST",
        path = "/media/upload-init",
        jsonBody = json.encodeToString(MediaUploadInitRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(MediaUploadInitResponse.serializer()),
    ).map { it.data }

    suspend fun uploadBinaryToPresignedUrl(
        uploadUrl: String,
        bytes: ByteArray,
        contentType: String,
    ): ApiResult<Unit> = withContext(ioDispatcher) {
        try {
            val request = Request.Builder()
                .url(uploadUrl)
                .put(bytes.toRequestBody(contentType.toMediaType()))
                .header("Content-Type", contentType)
                .build()

            r2UploadClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    ApiResult.Success(Unit, statusCode = response.code)
                } else {
                    ApiResult.HttpError(
                        statusCode = response.code,
                        code = "R2_UPLOAD_FAILED",
                        message = response.body?.string().orEmpty().ifBlank { "Presigned upload failed (${response.code})." },
                    )
                }
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    suspend fun mediaConfirm(
        request: MediaConfirmRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<MediaConfirmResponse> = executeJson(
        method = "POST",
        path = "/media/confirm",
        jsonBody = json.encodeToString(MediaConfirmRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(MediaConfirmResponse.serializer()),
    ).map { it.data }

    // -----------------------------------------------------------------------
    // Directory Users, ServicesSupport & Organization
    // -----------------------------------------------------------------------

    suspend fun getUsers(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<DirectoryUserDto>> = executeJson(
        method = "GET",
        path = "/users",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(DirectoryUserDto.serializer()),
    )

    suspend fun getSupportTickets(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<SupportTicketDto>> = executeJson(
        method = "GET",
        path = "/support-tickets",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(SupportTicketDto.serializer()),
    )

    suspend fun createSupportTicket(
        request: CreateSupportTicketRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<SupportTicketDto> = executeJson(
        method = "POST",
        path = "/support-tickets",
        jsonBody = json.encodeToString(CreateSupportTicketRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(SupportTicketDto.serializer()),
    ).map { it.data }

    suspend fun getComplaints(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<ComplaintDto>> = executeJson(
        method = "GET",
        path = "/complaints",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(ComplaintDto.serializer()),
    )

    suspend fun createComplaint(
        request: CreateComplaintRequest,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<ComplaintDto> = executeJson(
        method = "POST",
        path = "/complaints",
        jsonBody = json.encodeToString(CreateComplaintRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(ComplaintDto.serializer()),
    ).map { it.data }

    suspend fun getServiceRequests(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<ServiceRequestDto>> = executeJson(
        method = "GET",
        path = "/service-requests",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(ServiceRequestDto.serializer()),
    )

    suspend fun createServiceRequest(
        request: CreateServiceRequestBody,
        idempotencyKey: String = newIdempotencyKey(),
    ): ApiResult<ServiceRequestDto> = executeJson(
        method = "POST",
        path = "/service-requests",
        jsonBody = json.encodeToString(CreateServiceRequestBody.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(ServiceRequestDto.serializer()),
    ).map { it.data }

    suspend fun getFaculties(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<FacultyDto>> = executeJson(
        method = "GET",
        path = "/faculties",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(FacultyDto.serializer()),
    )

    suspend fun getDepartments(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<DepartmentDto>> = executeJson(
        method = "GET",
        path = "/departments",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(DepartmentDto.serializer()),
    )

    suspend fun getRooms(
        page: Int = 1,
        perPage: Int = 100,
    ): ApiResult<PaginatedApiResponse<RoomDto>> = executeJson(
        method = "GET",
        path = "/rooms",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(RoomDto.serializer()),
    )

    suspend fun getPrograms(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<ProgramDto>> = executeJson(
        method = "GET",
        path = "/programs",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(ProgramDto.serializer()),
    )

    suspend fun getTerms(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<TermDto>> = executeJson(
        method = "GET",
        path = "/terms",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(TermDto.serializer()),
    )

    suspend fun getAuditLogs(
        page: Int = 1,
        perPage: Int = 50,
    ): ApiResult<PaginatedApiResponse<AuditLogDto>> = executeJson(
        method = "GET",
        path = "/audit-logs",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(AuditLogDto.serializer()),
    )

    suspend fun createUser(request: CreateUserRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<DirectoryUserDto> = executeJson(
        method = "POST",
        path = "/users",
        jsonBody = json.encodeToString(CreateUserRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
    ).map { it.data }

    suspend fun deleteUser(userId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/users/$userId")

    suspend fun updateUserRole(userId: String, roleSlug: String): ApiResult<Unit> = executeUnit(
        method = "PATCH",
        path = "/users/$userId/role",
        jsonBody = """{"role":"$roleSlug"}""",
    )

    suspend fun toggleUserActive(userId: String, active: Boolean): ApiResult<Unit> = executeUnit(
        method = "PATCH",
        path = "/users/$userId/status",
        jsonBody = """{"status":"${if (active) "active" else "inactive"}"}""",
    )

    suspend fun createFaculty(request: CreateFacultyRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<FacultyDto> = executeJson(
        method = "POST",
        path = "/faculties",
        jsonBody = json.encodeToString(CreateFacultyRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(FacultyDto.serializer()),
    ).map { it.data }

    suspend fun deleteFaculty(facultyId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/faculties/$facultyId")

    suspend fun createDepartment(request: CreateDepartmentRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<DepartmentDto> = executeJson(
        method = "POST",
        path = "/departments",
        jsonBody = json.encodeToString(CreateDepartmentRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(DepartmentDto.serializer()),
    ).map { it.data }

    suspend fun deleteDepartment(departmentId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/departments/$departmentId")

    suspend fun createCourse(request: CreateCourseRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<CourseDto> = executeJson(
        method = "POST",
        path = "/courses",
        jsonBody = json.encodeToString(CreateCourseRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(CourseDto.serializer()),
    ).map { it.data }

    suspend fun deleteCourse(courseId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/courses/$courseId")

    suspend fun dropEnrollment(enrollmentId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/enrollments/$enrollmentId")

    suspend fun createAnnouncement(request: CreateAnnouncementRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<AnnouncementDto> = executeJson(
        method = "POST",
        path = "/announcements",
        jsonBody = json.encodeToString(CreateAnnouncementRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
    ).map { it.data }

    suspend fun editAnnouncement(id: String, request: CreateAnnouncementRequest): ApiResult<AnnouncementDto> = executeJson(
        method = "PUT",
        path = "/announcements/$id",
        jsonBody = json.encodeToString(CreateAnnouncementRequest.serializer(), request),
        deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
    ).map { it.data }

    suspend fun deleteAnnouncement(id: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/announcements/$id")

    suspend fun createAttendance(request: CreateAttendanceRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<AttendanceRecordDto> = executeJson(
        method = "POST",
        path = "/attendance",
        jsonBody = json.encodeToString(CreateAttendanceRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(AttendanceRecordDto.serializer()),
    ).map { it.data }

    suspend fun createGrade(request: CreateGradeRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<GradeDto> = executeJson(
        method = "POST",
        path = "/grades",
        jsonBody = json.encodeToString(CreateGradeRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(GradeDto.serializer()),
    ).map { it.data }

    suspend fun submitGrade(gradeId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/grades/$gradeId/submit", jsonBody = "{}")

    suspend fun approveGrade(gradeId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/grades/$gradeId/approve", jsonBody = "{}")

    suspend fun rejectGrade(gradeId: String, note: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/grades/$gradeId/reject",
        jsonBody = """{"note":${json.encodeToString(kotlinx.serialization.serializer<String>(), note)}}""",
    )

    suspend fun publishGrade(gradeId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/grades/$gradeId/publish", jsonBody = "{}")

    suspend fun getConversations(page: Int = 1, perPage: Int = 50): ApiResult<PaginatedApiResponse<ConversationDto>> = executeJson(
        method = "GET",
        path = "/conversations",
        queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
        deserializer = PaginatedApiResponse.serializer(ConversationDto.serializer()),
    )

    suspend fun createConversation(request: CreateConversationRequest, idempotencyKey: String = newIdempotencyKey()): ApiResult<ConversationDto> = executeJson(
        method = "POST",
        path = "/conversations",
        jsonBody = json.encodeToString(CreateConversationRequest.serializer(), request),
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(ConversationDto.serializer()),
    ).map { it.data }

    suspend fun markConversationRead(conversationId: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/conversations/$conversationId/read",
        jsonBody = "{}",
    )

    suspend fun returnBook(loanOrBookId: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/library/returns",
        jsonBody = """{"book_id":"$loanOrBookId"}""",
    )

    suspend fun reserveBook(bookId: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/library/reservations",
        jsonBody = """{"book_id":"$bookId"}""",
    )

    suspend fun unregisterEvent(eventId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/events/$eventId/register")

    suspend fun checkInEvent(eventId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/events/$eventId/check-in", jsonBody = "{}")

    suspend fun submitEventFeedback(eventId: String, request: EventFeedbackRequest): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/events/$eventId/feedback",
        jsonBody = json.encodeToString(EventFeedbackRequest.serializer(), request),
    )

    suspend fun markAllNotificationsRead(): ApiResult<Unit> = executeUnit(method = "POST", path = "/notifications/read-all", jsonBody = "{}")

    suspend fun deleteNotification(notificationId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/notifications/$notificationId")

    suspend fun togglePostLike(postId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/community/posts/$postId/reactions", jsonBody = """{"type":"like"}""")

    suspend fun addPostComment(postId: String, body: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/community/posts/$postId/comments",
        jsonBody = json.encodeToString(CreatePostCommentRequest.serializer(), CreatePostCommentRequest(body)),
    )

    suspend fun deleteSocialPost(postId: String): ApiResult<Unit> = executeUnit(method = "DELETE", path = "/community/posts/$postId")

    suspend fun toggleJoinGroup(groupId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/community/groups/$groupId/join", jsonBody = "{}")

    suspend fun toggleJoinClub(clubId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/community/clubs/$clubId/join", jsonBody = "{}")

    suspend fun replySupportTicket(ticketId: String, message: String): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/support-tickets/$ticketId/reply",
        jsonBody = json.encodeToString(ReplySupportTicketRequest.serializer(), ReplySupportTicketRequest(message)),
    )

    suspend fun updateTicketStatus(ticketId: String, status: String): ApiResult<Unit> = executeUnit(
        method = "PATCH",
        path = "/support-tickets/$ticketId",
        jsonBody = json.encodeToString(UpdateStatusRequest.serializer(), UpdateStatusRequest(status)),
    )

    suspend fun rateSupportTicket(ticketId: String, rating: Int, feedback: String?): ApiResult<Unit> = executeUnit(
        method = "POST",
        path = "/support-tickets/$ticketId/rate",
        jsonBody = json.encodeToString(RateTicketRequest.serializer(), RateTicketRequest(rating, feedback)),
    )

    suspend fun updateComplaintStatus(complaintId: String, status: String, note: String?): ApiResult<Unit> = executeUnit(
        method = "PATCH",
        path = "/complaints/$complaintId",
        jsonBody = json.encodeToString(UpdateStatusRequest.serializer(), UpdateStatusRequest(status, note)),
    )

    suspend fun updateServiceRequestStatus(requestId: String, status: String, note: String?): ApiResult<Unit> = executeUnit(
        method = "PATCH",
        path = "/service-requests/$requestId",
        jsonBody = json.encodeToString(UpdateStatusRequest.serializer(), UpdateStatusRequest(status, note)),
    )

    suspend fun toggleFaqHelpful(faqId: String): ApiResult<Unit> = executeUnit(method = "POST", path = "/faqs/$faqId/helpful", jsonBody = "{}")

    suspend fun toggleRolePermission(permissionId: String, field: String, enabled: Boolean): ApiResult<Unit> = executeUnit(
        method = "PATCH",
        path = "/role-permissions/$permissionId",
        jsonBody = """{"$field":$enabled}""",
    )

    // -----------------------------------------------------------------------
    // Delta Sync (`/sync/delta`)
    // -----------------------------------------------------------------------

    suspend fun syncDelta(
        since: String? = tokenStorage.getLastSyncTimestamp(),
    ): ApiResult<DeltaSyncResponseData> {
        val query = if (!since.isNullOrBlank()) mapOf("since" to since) else emptyMap()
        val result = executeJson(
            method = "GET",
            path = "/sync/delta",
            queryParams = query,
            deserializer = ApiResponse.serializer(DeltaSyncResponseData.serializer()),
        ).map { it.data }

        if (result is ApiResult.Success) {
            result.data.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
        }
        return result
    }

    // -----------------------------------------------------------------------
    // Internal HTTP Execution & Synchronized 401 Token Refresh
    // -----------------------------------------------------------------------

    private suspend fun <T> executeJson(
        method: String,
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        jsonBody: String? = null,
        requiresAuth: Boolean = true,
        idempotencyKey: String? = null,
        deserializer: KSerializer<T>,
    ): ApiResult<T> = executeRaw(
        method = method,
        path = path,
        queryParams = queryParams,
        jsonBody = jsonBody,
        requiresAuth = requiresAuth,
        idempotencyKey = idempotencyKey,
    ) { bodyText, statusCode, requestId ->
        try {
            val parsed = json.decodeFromString(deserializer, bodyText)
            ApiResult.Success(parsed, statusCode = statusCode, requestId = requestId)
        } catch (e: Exception) {
            ApiResult.HttpError(
                statusCode = statusCode,
                code = "DESERIALIZATION_ERROR",
                message = "Failed to parse response: ${e.message}",
                requestId = requestId,
            )
        }
    }

    private suspend fun executeUnit(
        method: String,
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        jsonBody: String? = null,
        requiresAuth: Boolean = true,
        idempotencyKey: String? = null,
    ): ApiResult<Unit> = executeRaw(
        method = method,
        path = path,
        queryParams = queryParams,
        jsonBody = jsonBody,
        requiresAuth = requiresAuth,
        idempotencyKey = idempotencyKey,
    ) { _, statusCode, requestId ->
        ApiResult.Success(Unit, statusCode = statusCode, requestId = requestId)
    }

    private suspend fun <T> executeRaw(
        method: String,
        path: String,
        queryParams: Map<String, String>,
        jsonBody: String?,
        requiresAuth: Boolean,
        idempotencyKey: String?,
        onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
    ): ApiResult<T> = withContext(ioDispatcher) {
        val url = buildUrl(path, queryParams)
            ?: return@withContext ApiResult.NetworkError(IllegalArgumentException("Invalid URL: $normalizedBaseUrl$path"))

        val initialToken = if (requiresAuth) tokenStorage.getAccessToken() else null
        if (requiresAuth && initialToken.isNullOrBlank()) {
            val refreshToken = tokenStorage.getRefreshToken()
            if (refreshToken.isNullOrBlank()) {
                tokenStorage.clear()
                onSessionExpired()
                return@withContext ApiResult.HttpError(
                    statusCode = 401,
                    code = "UNAUTHENTICATED",
                    message = "Authentication required.",
                )
            }
            val refreshRes = synchronized(refreshLock) { performRefreshLocked(refreshToken) }
            val freshToken = when (refreshRes) {
                is ApiResult.Success -> refreshRes.data.access_token
                is ApiResult.HttpError -> {
                    tokenStorage.clear()
                    onSessionExpired()
                    return@withContext refreshRes
                }
                is ApiResult.NetworkError -> return@withContext refreshRes
            }
            val retryReq = buildRequest(url, method, jsonBody, freshToken, idempotencyKey)
            return@withContext try {
                client.newCall(retryReq).execute().use { retryResponse ->
                    parseResponse(retryResponse, onSuccess)
                }
            } catch (e: IOException) {
                ApiResult.NetworkError(e)
            } catch (e: Exception) {
                ApiResult.NetworkError(e)
            }
        }
        val request = buildRequest(url, method, jsonBody, initialToken, idempotencyKey)

        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 401 && requiresAuth) {
                    return@withContext handleUnauthorizedAndRetry(
                        url = url,
                        method = method,
                        jsonBody = jsonBody,
                        failedAccessToken = initialToken,
                        idempotencyKey = idempotencyKey,
                        originalResponse = response,
                        onSuccess = onSuccess,
                    )
                }
                parseResponse(response, onSuccess)
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    private fun <T> handleUnauthorizedAndRetry(
        url: okhttp3.HttpUrl,
        method: String,
        jsonBody: String?,
        failedAccessToken: String?,
        idempotencyKey: String?,
        originalResponse: Response,
        onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
    ): ApiResult<T> {
        var refreshNetworkError: ApiResult.NetworkError? = null
        val refreshedToken: String? = synchronized(refreshLock) {
            val latestToken = tokenStorage.getAccessToken()
            // Another concurrent request already rotated the token; reuse it without replaying refresh_token.
            if (!latestToken.isNullOrBlank() && latestToken != failedAccessToken) {
                return@synchronized latestToken
            }

            val refreshToken = tokenStorage.getRefreshToken()
            if (refreshToken.isNullOrBlank()) {
                tokenStorage.clear()
                onSessionExpired()
                return@synchronized null
            }

            when (val refreshResult = performRefreshLocked(refreshToken)) {
                is ApiResult.Success -> refreshResult.data.access_token
                is ApiResult.HttpError -> {
                    tokenStorage.clear()
                    onSessionExpired()
                    null
                }
                is ApiResult.NetworkError -> {
                    refreshNetworkError = refreshResult
                    null
                }
            }
        }

        if (refreshNetworkError != null) {
            return refreshNetworkError!!
        }
        if (refreshedToken.isNullOrBlank()) {
            return parseResponse(originalResponse, onSuccess)
        }

        val retryRequest = buildRequest(url, method, jsonBody, refreshedToken, idempotencyKey)
        return try {
            client.newCall(retryRequest).execute().use { retryResponse ->
                if (retryResponse.code == 401) {
                    tokenStorage.clear()
                    onSessionExpired()
                }
                parseResponse(retryResponse, onSuccess)
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    /**
     * Must be called while holding [refreshLock].
     */
    private fun performRefreshLocked(refreshToken: String): ApiResult<RefreshResponseData> {
        val url = buildUrl("/auth/refresh", emptyMap())
            ?: return ApiResult.NetworkError(IllegalArgumentException("Invalid refresh URL"))
        val body = json.encodeToString(RefreshRequest.serializer(), RefreshRequest(refreshToken))
        val request = buildRequest(url, "POST", body, accessToken = null, idempotencyKey = null)

        return try {
            client.newCall(request).execute().use { response ->
                val result = parseResponse(response) { bodyText, statusCode, requestId ->
                    val parsed = json.decodeFromString(
                        ApiResponse.serializer(RefreshResponseData.serializer()),
                        bodyText,
                    )
                    ApiResult.Success(parsed.data, statusCode = statusCode, requestId = requestId)
                }
                if (result is ApiResult.Success) {
                    tokenStorage.saveTokens(result.data.access_token, result.data.refresh_token)
                }
                result
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    private fun buildUrl(path: String, queryParams: Map<String, String>): okhttp3.HttpUrl? {
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val parsed = "$normalizedBaseUrl$cleanPath".toHttpUrlOrNull() ?: return null
        if (queryParams.isEmpty()) return parsed
        return parsed.newBuilder().apply {
            queryParams.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
    }

    private fun buildRequest(
        url: okhttp3.HttpUrl,
        method: String,
        jsonBody: String?,
        accessToken: String?,
        idempotencyKey: String?,
    ): Request {
        val requestId = UUID.randomUUID().toString()
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Request-ID", requestId)

        if (!accessToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $accessToken")
        }
        if (!idempotencyKey.isNullOrBlank()) {
            builder.header("X-Idempotency-Key", idempotencyKey)
        }

        val mediaType = JSON_MEDIA_TYPE
        when (method.uppercase()) {
            "GET" -> builder.get()
            "DELETE" -> if (jsonBody != null) builder.delete(jsonBody.toRequestBody(mediaType)) else builder.delete()
            "POST" -> builder.post((jsonBody ?: "{}").toRequestBody(mediaType))
            "PUT" -> builder.put((jsonBody ?: "{}").toRequestBody(mediaType))
            "PATCH" -> builder.patch((jsonBody ?: "{}").toRequestBody(mediaType))
            else -> builder.method(method, jsonBody?.toRequestBody(mediaType))
        }
        return builder.build()
    }

    private fun <T> parseResponse(
        response: Response,
        onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
    ): ApiResult<T> {
        val requestId = response.header("x-request-id") ?: response.header("X-Request-ID")
        val bodyText = response.body?.string().orEmpty()

        if (response.isSuccessful) {
            return onSuccess(bodyText, response.code, requestId)
        }

        val parsedError = try {
            if (bodyText.isNotBlank()) {
                json.decodeFromString(ApiErrorResponse.serializer(), bodyText)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

        val errorDetail = parsedError?.error
        return ApiResult.HttpError(
            statusCode = response.code,
            code = errorDetail?.code ?: defaultErrorCodeForStatus(response.code),
            message = errorDetail?.message
                ?: parsedError?.message
                ?: bodyText.ifBlank { "HTTP ${response.code}" },
            details = errorDetail?.details,
            requestId = errorDetail?.request_id ?: requestId,
        )
    }

    private fun defaultErrorCodeForStatus(statusCode: Int): String = when (statusCode) {
        401 -> "UNAUTHENTICATED"
        403 -> "PERMISSION_DENIED"
        404 -> "NOT_FOUND"
        409 -> "IDEMPOTENT_CONFLICT"
        422 -> "VALIDATION_ERROR"
        in 500..599 -> "INTERNAL_SERVER_ERROR"
        else -> "HTTP_$statusCode"
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
