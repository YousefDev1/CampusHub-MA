package com.sgu.app.core.data

import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope


suspend fun SguRemoteSyncService.registerEvent(eventPublicId: String): ApiResult<EventRegistrationDto> =
    apiClient.registerForEvent(eventPublicId)

suspend fun SguRemoteSyncService.unregisterEvent(eventPublicId: String): ApiResult<Unit> =
    apiClient.unregisterEvent(eventPublicId)

suspend fun SguRemoteSyncService.markNotificationRead(notificationPublicId: String): ApiResult<Unit> =
    apiClient.markNotificationRead(notificationPublicId)

suspend fun SguRemoteSyncService.markAllNotificationsRead(): ApiResult<Unit> =
    apiClient.markAllNotificationsRead()

suspend fun SguRemoteSyncService.markAnnouncementRead(id: String): ApiResult<Unit> = apiClient.markAnnouncementRead(id)

// -----------------------------------------------------------------------
// Announcements authoring (Instructor / Admin)
// -----------------------------------------------------------------------

suspend fun SguRemoteSyncService.createAndPublishAnnouncement(
    title: String,
    body: String,
    priority: String,
    publishImmediately: Boolean = true,
    titleAr: String? = null,
    bodyAr: String? = null,
    scope: String? = null,
    courseOfferingId: String? = null,
): ApiResult<Announcement> {
    val created = apiClient.createAnnouncement(
        CreateAnnouncementRequest(
            title = title,
            body = body,
            priority = priority,
            title_ar = titleAr,
            body_ar = bodyAr,
            scope = scope,
            course_offering_id = courseOfferingId,
        )
    )
    if (created !is ApiResult.Success) return created.map { SguBackendMapper.mapAnnouncement(it) }
    val finalDto = if (publishImmediately) {
        val id = created.data.effectiveId.orEmpty()
        if (id.isNotBlank()) {
            (apiClient.publishAnnouncement(id) as? ApiResult.Success)?.data ?: created.data
        } else {
            created.data
        }
    } else {
        created.data
    }
    return ApiResult.Success(
        SguBackendMapper.mapAnnouncement(finalDto),
        created.statusCode,
        created.requestId,
    )
}

suspend fun SguRemoteSyncService.editAnnouncement(
    id: String,
    title: String?,
    body: String?,
    priority: String? = null,
    isPinned: Boolean? = null,
    titleAr: String? = null,
    bodyAr: String? = null,
    scope: String? = null,
    courseOfferingId: String? = null,
): ApiResult<Announcement> = apiClient.editAnnouncement(
    id,
    UpdateAnnouncementRequest(
        title = title,
        body = body,
        priority = priority,
        is_pinned = isPinned,
        title_ar = titleAr,
        body_ar = bodyAr,
        scope = scope,
        course_offering_id = courseOfferingId,
    ),
).map { SguBackendMapper.mapAnnouncement(it) }

suspend fun SguRemoteSyncService.deleteAnnouncement(id: String): ApiResult<Unit> =
    apiClient.deleteAnnouncement(id)

suspend fun SguRemoteSyncService.togglePinAnnouncement(id: String): ApiResult<TogglePinResponseDto> =
    apiClient.togglePinAnnouncement(id)

// -----------------------------------------------------------------------
// Events authoring (Instructor / Admin)
// -----------------------------------------------------------------------

suspend fun SguRemoteSyncService.createEvent(
    title: String,
    description: String?,
    location: String?,
    startsAt: String,
    endsAt: String?,
    capacity: Int?,
): ApiResult<SguEvent> = apiClient.createEvent(
    CreateEventRequest(
        title = title,
        description = description,
        location = location,
        starts_at = startsAt,
        ends_at = endsAt,
        capacity = capacity,
    ),
).map { SguBackendMapper.mapEvent(it) }

suspend fun SguRemoteSyncService.editEvent(
    id: String,
    title: String?,
    description: String?,
    location: String?,
    startsAt: String?,
    endsAt: String?,
    capacity: Int?,
): ApiResult<SguEvent> = apiClient.updateEvent(
    id,
    UpdateEventRequest(
        title = title,
        description = description,
        location = location,
        starts_at = startsAt,
        ends_at = endsAt,
        capacity = capacity,
    ),
).map { SguBackendMapper.mapEvent(it) }

suspend fun SguRemoteSyncService.deleteEvent(id: String): ApiResult<Unit> =
    apiClient.deleteEvent(id)

suspend fun SguRemoteSyncService.uploadMediaToR2(
    filename: String,
    mimeType: String,
    bytes: ByteArray,
    category: String,
): ApiResult<MediaConfirmResponse> {
    val allowedCategories = setOf(
        "users", "avatars", "profile", "courses", "assignments",
        "assignment_submission", "announcements", "events",
        "administrative-documents", "community", "support", "general"
    )
    val rawCat = category.trim().lowercase()
    val normalizedCategory = when {
        rawCat in allowedCategories -> rawCat
        rawCat == "assignment" -> "assignments"
        rawCat == "avatar" || rawCat == "profile_avatar" -> "avatars"
        rawCat == "materials" -> "courses"
        rawCat == "chat" -> "general"
        else -> "general"
    }

    val initResult = apiClient.mediaUploadInit(
        MediaUploadInitRequest(
            filename = filename,
            mime_type = mimeType,
            size_bytes = bytes.size.toLong(),
            category = normalizedCategory,
        )
    )
    val initData = when (initResult) {
        is ApiResult.Success -> initResult.data
        is ApiResult.HttpError -> return initResult
        is ApiResult.NetworkError -> return initResult
    }

    val presignedUrl = initData.upload_url
    if (presignedUrl.isNullOrBlank()) {
        return ApiResult.HttpError(
            statusCode = 502,
            code = "R2_UPLOAD_URL_MISSING",
            message = "Backend /media/upload-init did not return a presigned upload_url for Cloudflare R2.",
        )
    }

    val uploadResult = apiClient.uploadBinaryToPresignedUrl(
        uploadUrl = presignedUrl,
        bytes = bytes,
        contentType = mimeType,
    )
    when (uploadResult) {
        is ApiResult.Success -> Unit
        is ApiResult.HttpError -> return uploadResult
        is ApiResult.NetworkError -> return uploadResult
    }

    val mediaId = initData.effectiveMediaId
    if (mediaId.isBlank()) {
        return ApiResult.HttpError(
            statusCode = 502,
            code = "MEDIA_ID_MISSING",
            message = "Backend /media/upload-init did not return a media identifier.",
        )
    }
    return apiClient.mediaConfirm(
        MediaConfirmRequest(
            media_id = mediaId,
            media_public_id = initData.media_public_id,
        )
    )
}

suspend fun SguRemoteSyncService.getMediaDownloadUrl(mediaId: String): ApiResult<String> {
    val getRes = apiClient.getMediaDownloadUrl(mediaId).map { it.download_url }
    if (getRes is ApiResult.Success && getRes.data.isNotBlank()) return getRes
    return apiClient.getMediaDownloadUrlPost(mediaId).map { it.download_url }
}

suspend fun SguRemoteSyncService.deleteNotification(notificationId: String): ApiResult<Unit> =
    apiClient.deleteNotification(notificationId).map { Unit }


suspend fun SguRemoteSyncService.getAnnouncementsPage(
    page: Int,
    perPage: Int = 25,
    courseId: String? = null,
): ApiResult<Pair<List<Announcement>, Boolean>> {
    return apiClient.getAnnouncements(page = page, perPage = perPage, courseId = courseId).map { res ->
        val current = res.meta?.current_page ?: page
        val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
        res.data.map { SguBackendMapper.mapAnnouncement(it) } to (current < last)
    }
}

suspend fun SguRemoteSyncService.getNotificationsPage(
    page: Int,
    perPage: Int = 20,
): ApiResult<PaginatedNotificationsPage> {
    return apiClient.getNotifications(page = page, perPage = perPage).map { res ->
        val current = res.meta?.current_page ?: page
        val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
        PaginatedNotificationsPage(
            items = res.data.map { SguBackendMapper.mapNotification(it) },
            currentPage = current,
            lastPage = last,
        )
    }
}


suspend fun SguRemoteSyncService.fetchEventsOnly(currentUser: User): ApiResult<List<SguEvent>> = coroutineScope {
    val allD = async { apiClient.getEvents(page = 1, perPage = 50) }
    val myD = async { apiClient.getMyEvents() }
    val registeredIds = (myD.await() as? ApiResult.Success)?.data?.mapNotNull { it.effectiveId }?.toSet().orEmpty()
    allD.await().map { res ->
        res.data.map { dto ->
            val ev = SguBackendMapper.mapEvent(dto)
            if (ev.id in registeredIds) ev.copy(isRegistered = true) else ev
        }
    }
}


