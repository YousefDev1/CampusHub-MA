package com.sgu.app.network

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray



suspend fun SguApiClient.getSupportTickets(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SupportTicketDto>> = executeJson(
    method = "GET",
    path = "/support-tickets",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SupportTicketDto.serializer()),
)

suspend fun SguApiClient.getSupportTicketDetail(ticketId: String): ApiResult<SupportTicketDetailData> = executeJson(
    method = "GET",
    path = "/support-tickets/$ticketId",
    deserializer = ApiResponse.serializer(SupportTicketDetailData.serializer()),
).map { it.data }

suspend fun SguApiClient.createSupportTicket(
    request: CreateSupportTicketRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<SupportTicketDto> = executeJson(
    method = "POST",
    path = "/support-tickets",
    jsonBody = json.encodeToString(CreateSupportTicketRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(SupportTicketDto.serializer()),
).map { it.data }

suspend fun SguApiClient.replySupportTicket(ticketId: String, body: String): ApiResult<SupportTicketMessageDto> = executeJson(
    method = "POST",
    path = "/support-tickets/$ticketId/reply",
    jsonBody = json.encodeToString(ReplySupportTicketRequest.serializer(), ReplySupportTicketRequest(body)),
    deserializer = ApiResponse.serializer(SupportTicketMessageDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getComplaints(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ComplaintDto>> = executeJson(
    method = "GET",
    path = "/complaints",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ComplaintDto.serializer()),
)

suspend fun SguApiClient.createComplaint(
    request: CreateComplaintRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ComplaintDto> = executeJson(
    method = "POST",
    path = "/complaints",
    jsonBody = json.encodeToString(CreateComplaintRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(ComplaintDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getServiceCatalogue(): ApiResult<List<ServiceCatalogueDto>> = executeJson(
    method = "GET",
    path = "/service-catalogue",
    deserializer = ApiResponse.serializer(ListSerializer(ServiceCatalogueDto.serializer())),
).map { it.data }

suspend fun SguApiClient.getServiceRequests(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ServiceRequestDto>> = executeJson(
    method = "GET",
    path = "/service-requests",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ServiceRequestDto.serializer()),
)

suspend fun SguApiClient.createServiceRequest(
    request: CreateServiceRequestBody,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ServiceRequestDto> = executeJson(
    method = "POST",
    path = "/service-requests",
    jsonBody = json.encodeToString(CreateServiceRequestBody.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(ServiceRequestDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateServiceRequest(
    requestId: String,
    request: UpdateServiceRequestBody,
): ApiResult<ServiceRequestDto> = executeJson(
    method = "PATCH",
    path = "/service-requests/$requestId",
    jsonBody = json.encodeToString(UpdateServiceRequestBody.serializer(), request),
    deserializer = ApiResponse.serializer(ServiceRequestDto.serializer()),
).map { it.data }

suspend fun SguApiClient.uploadServiceRequestDocument(
    requestId: String,
    mediaFileId: String,
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/service-requests/$requestId/documents",
    jsonBody = json.encodeToString(UploadServiceDocumentBody.serializer(), UploadServiceDocumentBody(mediaFileId)),
)

suspend fun SguApiClient.getFaqs(category: String? = null): ApiResult<List<FaqDto>> {
    val query = if (!category.isNullOrBlank()) mapOf("category" to category) else emptyMap()
    return executeJson(
        method = "GET",
        path = "/faqs",
        queryParams = query,
        deserializer = ApiResponse.serializer(ListSerializer(FaqDto.serializer())),
    ).map { it.data }
}

suspend fun SguApiClient.getFaculties(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<FacultyDto>> = executeJson(
    method = "GET",
    path = "/faculties",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(FacultyDto.serializer()),
)

suspend fun SguApiClient.createFaculty(
    request: CreateFacultyRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<FacultyDto> = executeJson(
    method = "POST",
    path = "/faculties",
    jsonBody = json.encodeToString(CreateFacultyRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(FacultyDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteFaculty(facultyId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/faculties/$facultyId")

suspend fun SguApiClient.getDepartments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<DepartmentDto>> = executeJson(
    method = "GET",
    path = "/departments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(DepartmentDto.serializer()),
)

suspend fun SguApiClient.createDepartment(
    request: CreateDepartmentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DepartmentDto> = executeJson(
    method = "POST",
    path = "/departments",
    jsonBody = json.encodeToString(CreateDepartmentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(DepartmentDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteDepartment(departmentId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/departments/$departmentId")

suspend fun SguApiClient.getRooms(
    page: Int = 1,
    perPage: Int = 100,
): ApiResult<PaginatedApiResponse<RoomDto>> = executeJson(
    method = "GET",
    path = "/rooms",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(RoomDto.serializer()),
)

suspend fun SguApiClient.getPrograms(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ProgramDto>> = executeJson(
    method = "GET",
    path = "/programs",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ProgramDto.serializer()),
)

suspend fun SguApiClient.getTerms(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<TermDto>> = executeJson(
    method = "GET",
    path = "/terms",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(TermDto.serializer()),
)

suspend fun SguApiClient.createAuditLog(request: CreateAuditLogRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/audit-logs",
    jsonBody = json.encodeToString(CreateAuditLogRequest.serializer(), request),
)

suspend fun SguApiClient.search(
    query: String,
    type: String = "all",
    limit: Int = 20,
): ApiResult<SearchResponseData> = executeJson(
    method = "GET",
    path = "/search",
    queryParams = mapOf(
        "q" to query,
        "type" to type,
        "limit" to limit.coerceIn(1, 50).toString(),
    ),
    deserializer = ApiResponse.serializer(SearchResponseData.serializer()),
).map { it.data }

suspend fun SguApiClient.getAnalytics(): ApiResult<AnalyticsDto> = executeJson(
    method = "GET",
    path = "/analytics",
    deserializer = ApiResponse.serializer(AnalyticsDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getDashboard(path: String = "/me/dashboard"): ApiResult<RoleDashboardDto> = executeJson(
    method = "GET",
    path = path,
    deserializer = ApiResponse.serializer(RoleDashboardDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateSystemSetting(
    key: String,
    request: UpdateSystemSettingRequest,
): ApiResult<SystemSettingDto> = executeJson(
    method = "PUT",
    path = "/system-settings/$key",
    jsonBody = json.encodeToString(UpdateSystemSettingRequest.serializer(), request),
    deserializer = ApiResponse.serializer(SystemSettingDto.serializer()),
).map { it.data }

suspend fun SguApiClient.checkHealth(): ApiResult<Unit> = executeUnit(
    method = "GET",
    path = "/health",
    requiresAuth = false,
)

// -----------------------------------------------------------------------
// Newly Added Backend Workflow Endpoints (Beta 20)
// -----------------------------------------------------------------------

suspend fun SguApiClient.deleteNotification(notificationId: String): ApiResult<DeleteNotificationResponseDto> =
    executeJson(
        method = "DELETE",
        path = "/notifications/$notificationId",
        deserializer = ApiResponse.serializer(DeleteNotificationResponseDto.serializer()),
    ).map { it.data }

suspend fun SguApiClient.updateServiceRequestStatus(
    requestId: String,
    status: String,
    staffNote: String? = null,
): ApiResult<ServiceRequestDto> = executeJson(
    method = "PATCH",
    path = "/service-requests/$requestId/status",
    jsonBody = json.encodeToString(
        UpdateServiceRequestStatusBody.serializer(),
        UpdateServiceRequestStatusBody(status = status, staff_note = staffNote)
    ),
    deserializer = ApiResponse.serializer(ServiceRequestDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateComplaintStatus(
    complaintId: String,
    status: String,
    resolutionNote: String? = null,
): ApiResult<ComplaintDto> = executeJson(
    method = "PATCH",
    path = "/complaints/$complaintId/status",
    jsonBody = json.encodeToString(
        UpdateComplaintStatusBody.serializer(),
        UpdateComplaintStatusBody(status = status, resolution_note = resolutionNote)
    ),
    deserializer = ApiResponse.serializer(ComplaintDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateSupportTicketStatus(
    ticketId: String,
    status: String,
): ApiResult<SupportTicketDto> = executeJson(
    method = "PATCH",
    path = "/support-tickets/$ticketId/status",
    jsonBody = json.encodeToString(
        UpdateTicketStatusBody.serializer(),
        UpdateTicketStatusBody(status = status)
    ),
    deserializer = ApiResponse.serializer(SupportTicketDto.serializer()),
).map { it.data }

suspend fun SguApiClient.rateSupportTicket(
    ticketId: String,
    rating: Int,
    feedback: String? = null,
): ApiResult<SupportTicketDto> = executeJson(
    method = "POST",
    path = "/support-tickets/$ticketId/rate",
    jsonBody = json.encodeToString(
        RateSupportTicketBody.serializer(),
        RateSupportTicketBody(rating = rating, feedback = feedback)
    ),
    deserializer = ApiResponse.serializer(SupportTicketDto.serializer()),
).map { it.data }

suspend fun SguApiClient.voteFaqHelpful(
    faqId: String,
    isHelpful: Boolean = true,
): ApiResult<FaqHelpfulResponseDto> = executeJson(
    method = "POST",
    path = "/faqs/$faqId/helpful",
    jsonBody = json.encodeToString(
        FaqHelpfulBody.serializer(),
        FaqHelpfulBody(is_helpful = isHelpful)
    ),
    deserializer = ApiResponse.serializer(FaqHelpfulResponseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.createGroupPost(
    groupId: String,
    content: String,
): ApiResult<CommunityPostDto> = executeJson(
    method = "POST",
    path = "/community/groups/$groupId/posts",
    jsonBody = json.encodeToString(
        CreateCommunityPostRequest.serializer(),
        CreateCommunityPostRequest(content = content, group_id = groupId)
    ),
    deserializer = ApiResponse.serializer(CommunityPostDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getMyEvents(): ApiResult<List<EventDto>> = executeJson(
    method = "GET",
    path = "/me/events",
    deserializer = ApiResponse.serializer(ListSerializer(EventDto.serializer())),
).map { it.data }


// -----------------------------------------------------------------------
// Student Personal Dossier, Staff Documents, Role Dashboards & Admin Ops
// -----------------------------------------------------------------------

suspend fun SguApiClient.getPersonalDetails(): ApiResult<StudentPersonalDetailsDto?> = executeJson(
    method = "GET",
    path = "/me/personal-details",
    deserializer = ApiResponse.serializer(StudentPersonalDetailsDto.serializer().nullable),
).map { it.data }

suspend fun SguApiClient.upsertPersonalDetails(
    request: UpsertStudentPersonalDetailsRequest,
): ApiResult<StudentPersonalDetailsDto?> = executeJson(
    method = "PUT",
    path = "/me/personal-details",
    jsonBody = json.encodeToString(UpsertStudentPersonalDetailsRequest.serializer(), request),
    deserializer = ApiResponse.serializer(StudentPersonalDetailsDto.serializer().nullable),
).map { it.data }

suspend fun SguApiClient.getStudentDocuments(studentId: String): ApiResult<List<StudentDocumentDto>> = executeJson(
    method = "GET",
    path = "/students/$studentId/documents",
    deserializer = ApiResponse.serializer(kotlinx.serialization.builtins.ListSerializer(StudentDocumentDto.serializer())),
).map { it.data }

suspend fun SguApiClient.getMediaDownloadUrlPost(mediaId: String): ApiResult<MediaDownloadUrlDto> = executeJson(
    method = "POST",
    path = "/media/$mediaId/download-url",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(MediaDownloadUrlDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getInstructorDashboard(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/instructor/dashboard",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun SguApiClient.getStaffDashboard(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/staff/dashboard",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun SguApiClient.getAdminDashboard(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/admin/dashboard",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun SguApiClient.getSystemMetrics(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/metrics",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun SguApiClient.getDeadLetterOutboxEvents(): ApiResult<List<OutboxDeadLetterDto>> = executeJson(
    method = "GET",
    path = "/outbox-events/dead-letter",
    deserializer = ApiResponse.serializer(kotlinx.serialization.builtins.ListSerializer(OutboxDeadLetterDto.serializer())),
).map { it.data }

suspend fun SguApiClient.getSecurityIncidents(): ApiResult<List<SecurityIncidentDto>> = executeJson(
    method = "GET",
    path = "/security/incidents",
    deserializer = ApiResponse.serializer(kotlinx.serialization.builtins.ListSerializer(SecurityIncidentDto.serializer())),
).map { it.data }
