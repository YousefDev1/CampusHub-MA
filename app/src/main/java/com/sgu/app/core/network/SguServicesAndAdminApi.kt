package com.sgu.app.core.network

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray



suspend fun SguApiClient.getFaculties(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<FacultyDto>> = executeJson(
    method = "GET",
    path = "/faculties",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(FacultyDto.serializer()),
)

suspend fun SguApiClient.getDepartments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<DepartmentDto>> = executeJson(
    method = "GET",
    path = "/departments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(DepartmentDto.serializer()),
)

suspend fun SguApiClient.getDepartmentContacts(): ApiResult<List<DepartmentDto>> = executeJson(
    method = "GET",
    path = "/departments/contacts",
    deserializer = ApiResponse.serializer(ListSerializer(DepartmentDto.serializer())),
).map { it.data }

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

suspend fun SguApiClient.getPlatformSettings(): ApiResult<List<SystemSettingDto>> = executeJson(
    method = "GET",
    path = "/platform/settings",
    requiresAuth = false,
    deserializer = ApiResponse.serializer(ListSerializer(SystemSettingDto.serializer())),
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

suspend fun SguApiClient.getMyEvents(): ApiResult<List<EventDto>> = executeJson(
    method = "GET",
    path = "/me/events",
    deserializer = ApiResponse.serializer(ListSerializer(EventDto.serializer())),
).map { it.data }


// -----------------------------------------------------------------------
// Student Personal Dossier, Staff Documents, Role Dashboards & Admin Ops
// -----------------------------------------------------------------------

suspend fun SguApiClient.getMediaDownloadUrlPost(mediaId: String): ApiResult<MediaDownloadUrlDto> = executeJson(
    method = "POST",
    path = "/media/$mediaId/download-url",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(MediaDownloadUrlDto.serializer()),
).map { it.data }
