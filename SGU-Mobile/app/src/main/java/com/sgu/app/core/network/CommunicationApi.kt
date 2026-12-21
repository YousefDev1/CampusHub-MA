package com.sgu.app.core.network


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



suspend fun SguApiClient.getAnnouncements(
    priority: String? = null,
    courseId: String? = null,
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<AnnouncementDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (!priority.isNullOrBlank()) put("priority", priority)
        if (!courseId.isNullOrBlank()) put("courseId", courseId)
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

// -----------------------------------------------------------------------
// Announcements authoring (`POST/PATCH/DELETE /announcements/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.createAnnouncement(
    request: CreateAnnouncementRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<AnnouncementDto> = executeJson(
    method = "POST",
    path = "/announcements",
    jsonBody = json.encodeToString(CreateAnnouncementRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun SguApiClient.publishAnnouncement(id: String): ApiResult<AnnouncementDto> = executeJson(
    method = "POST",
    path = "/announcements/$id/publish",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun SguApiClient.editAnnouncement(
    id: String,
    request: UpdateAnnouncementRequest,
): ApiResult<AnnouncementDto> = executeJson(
    method = "PATCH",
    path = "/announcements/$id",
    jsonBody = json.encodeToString(UpdateAnnouncementRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteAnnouncement(id: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/announcements/$id",
)

suspend fun SguApiClient.togglePinAnnouncement(id: String): ApiResult<TogglePinResponseDto> = executeJson(
    method = "POST",
    path = "/announcements/$id/pin",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(TogglePinResponseDto.serializer()),
).map { it.data }

// -----------------------------------------------------------------------
// Events authoring (`POST/PATCH/DELETE /events/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.createEvent(
    request: CreateEventRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<EventDto> = executeJson(
    method = "POST",
    path = "/events",
    jsonBody = json.encodeToString(CreateEventRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(EventDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateEvent(
    id: String,
    request: UpdateEventRequest,
): ApiResult<EventDto> = executeJson(
    method = "PATCH",
    path = "/events/$id",
    jsonBody = json.encodeToString(UpdateEventRequest.serializer(), request),
    deserializer = ApiResponse.serializer(EventDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteEvent(id: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/events/$id",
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
    path = "/events/$eventPublicId/rsvp",
    jsonBody = """{"status":"going"}""",
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(EventRegistrationDto.serializer()),
).map { it.data }

suspend fun SguApiClient.unregisterEvent(eventId: String): ApiResult<Unit> =
    executeUnit(method = "POST", path = "/events/$eventId/rsvp", jsonBody = """{"status":"not_going"}""")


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
