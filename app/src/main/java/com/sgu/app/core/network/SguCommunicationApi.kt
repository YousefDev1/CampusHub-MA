package com.sgu.app.core.network

import kotlinx.serialization.builtins.ListSerializer

// -----------------------------------------------------------------------
// Notifications, Announcements & Events (`/notifications`, `/announcements`, `/events`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getNotifications(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<NotificationDto>> = executeJson(
    method = "GET",
    path = "/notifications",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(NotificationDto.serializer()),
)

suspend fun SguApiClient.markNotificationRead(notificationPublicId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/notifications/$notificationPublicId/read",
    jsonBody = "{}",
)

suspend fun SguApiClient.markAllNotificationsRead(): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/notifications/read-all",
    jsonBody = "{}",
)

suspend fun SguApiClient.getNotificationPreferences(): ApiResult<List<NotificationPreferenceRowDto>> = executeJson(
    method = "GET",
    path = "/notifications/preferences",
    deserializer = ApiResponse.serializer(ListSerializer(NotificationPreferenceRowDto.serializer())),
).map { it.data }

suspend fun SguApiClient.updateNotificationPreferences(
    request: NotificationPreferencesRequest,
): ApiResult<Unit> = executeUnit(
    method = "PUT",
    path = "/notifications/preferences",
    jsonBody = json.encodeToString(NotificationPreferencesRequest.serializer(), request),
)

suspend fun SguApiClient.getAnnouncements(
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

suspend fun SguApiClient.markAnnouncementRead(id: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/announcements/$id/read",
    jsonBody = "{}",
)

suspend fun SguApiClient.getEvents(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<EventDto>> = executeJson(
    method = "GET",
    path = "/events",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(EventDto.serializer()),
)

suspend fun SguApiClient.registerForEvent(
    eventPublicId: String,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<EventRegistrationDto> = executeJson(
    method = "POST",
    path = "/events/$eventPublicId/register",
    jsonBody = "{}",
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(EventRegistrationDto.serializer()),
).map { it.data }

suspend fun SguApiClient.unregisterEvent(eventId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/events/$eventId/register")

suspend fun SguApiClient.submitEventFeedback(eventId: String, request: EventFeedbackRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/events/$eventId/feedback",
    jsonBody = json.encodeToString(EventFeedbackRequest.serializer(), request),
)

// -----------------------------------------------------------------------
// Media & Cloudflare R2 / Local Fallback Binary Upload (`/media/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.mediaUploadInit(
    request: MediaUploadInitRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<MediaUploadInitResponse> = executeJson(
    method = "POST",
    path = "/media/upload-init",
    jsonBody = json.encodeToString(MediaUploadInitRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(MediaUploadInitResponse.serializer()),
).map { it.data }

suspend fun SguApiClient.mediaConfirm(
    request: MediaConfirmRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<MediaConfirmResponse> = executeJson(
    method = "POST",
    path = "/media/confirm",
    jsonBody = json.encodeToString(MediaConfirmRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(MediaConfirmResponse.serializer()),
).map { it.data }

suspend fun SguApiClient.getMediaDownloadUrl(mediaId: String): ApiResult<MediaDownloadUrlDto> = executeJson(
    method = "GET",
    path = "/media/$mediaId/download",
    deserializer = ApiResponse.serializer(MediaDownloadUrlDto.serializer()),
).map { it.data }
