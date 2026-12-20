package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull


suspend fun SguRemoteSyncService.registerEvent(eventPublicId: String): ApiResult<EventRegistrationDto> =
    apiClient.registerForEvent(eventPublicId)

suspend fun SguRemoteSyncService.unregisterEvent(eventPublicId: String): ApiResult<Unit> =
    apiClient.unregisterEvent(eventPublicId)

suspend fun SguRemoteSyncService.submitEventFeedback(eventPublicId: String, rating: Int, comment: String?): ApiResult<Unit> =
    apiClient.submitEventFeedback(eventPublicId, EventFeedbackRequest(rating, comment))

suspend fun SguRemoteSyncService.markNotificationRead(notificationPublicId: String): ApiResult<Unit> =
    apiClient.markNotificationRead(notificationPublicId)

suspend fun SguRemoteSyncService.markAllNotificationsRead(): ApiResult<Unit> =
    apiClient.markAllNotificationsRead()

suspend fun SguRemoteSyncService.updateNotificationPreferences(
    channel: String,
    category: String,
    isEnabled: Boolean,
    quietHoursStart: String? = null,
    quietHoursEnd: String? = null,
): ApiResult<Unit> {
    return apiClient.updateNotificationPreferences(
        NotificationPreferencesRequest(
            channel = channel,
            category = category,
            is_enabled = isEnabled,
            quiet_hours_start = quietHoursStart,
            quiet_hours_end = quietHoursEnd,
        )
    )
}


suspend fun SguRemoteSyncService.markAnnouncementRead(id: String): ApiResult<Unit> = apiClient.markAnnouncementRead(id)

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
): ApiResult<Pair<List<Announcement>, Boolean>> {
    return apiClient.getAnnouncements(page = page, perPage = perPage).map { res ->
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


