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

suspend fun SguRemoteSyncService.getEventAttendees(eventPublicId: String): ApiResult<List<EventAttendeeDto>> =
    apiClient.getEventAttendees(eventPublicId).map { it.data }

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

suspend fun SguRemoteSyncService.createCommunityPost(
    content: String,
    visibility: String = "public",
): ApiResult<SocialPost> {
    return apiClient.createCommunityPost(
        CreateCommunityPostRequest(
            content = content,
            visibility = visibility,
        )
    ).map { dto -> SguBackendMapper.mapCommunityPost(dto) }
}

suspend fun SguRemoteSyncService.togglePostLike(postId: String): ApiResult<LikeToggleResponse> =
    apiClient.togglePostLike(postId)

suspend fun SguRemoteSyncService.togglePostSave(postId: String): ApiResult<SavePostResponse> =
    apiClient.togglePostSave(postId)

suspend fun SguRemoteSyncService.getPostComments(postId: String, usersById: Map<String, User> = emptyMap()): ApiResult<List<PostComment>> =
    apiClient.getPostComments(postId).map { page ->
        page.data.map { SguBackendMapper.mapPostComment(it, usersById) }
    }

suspend fun SguRemoteSyncService.addPostComment(postId: String, body: String, usersById: Map<String, User> = emptyMap()): ApiResult<PostComment> =
    apiClient.addPostComment(postId, body).map { SguBackendMapper.mapPostComment(it, usersById) }

suspend fun SguRemoteSyncService.deleteSocialPost(postId: String): ApiResult<Unit> = apiClient.deleteSocialPost(postId)

suspend fun SguRemoteSyncService.borrowBook(bookId: String): ApiResult<LibraryLoanDto> =
    apiClient.createLibraryLoan(CreateLibraryLoanRequest(book_id = bookId))

suspend fun SguRemoteSyncService.returnBook(loanId: String): ApiResult<Unit> = apiClient.returnBook(loanId)

suspend fun SguRemoteSyncService.reserveBook(bookId: String): ApiResult<LibraryReservationDto> =
    apiClient.reserveBook(bookId)

suspend fun SguRemoteSyncService.cancelReservation(reservationId: String): ApiResult<Unit> =
    apiClient.cancelReservation(reservationId)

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

suspend fun SguRemoteSyncService.getCommunityPostsMapped(
    usersById: Map<String, User>,
    savedPostIds: Set<String>,
): ApiResult<List<SocialPost>> = apiClient.getCommunityPosts(perPage = 50).map { page ->
    page.data.map { SguBackendMapper.mapCommunityPost(it, usersById, savedPostIds) }
}

suspend fun SguRemoteSyncService.getPersonalDetails(): ApiResult<StudentPersonalDetailsDto?> =
    apiClient.getPersonalDetails()

suspend fun SguRemoteSyncService.upsertPersonalDetails(
    request: UpsertStudentPersonalDetailsRequest,
): ApiResult<StudentPersonalDetailsDto?> =
    apiClient.upsertPersonalDetails(request)

suspend fun SguRemoteSyncService.getConversations(
    currentUser: User? = null,
    usersById: Map<String, User> = emptyMap(),
): ApiResult<List<ChatConversation>> {
    return apiClient.getConversations().map { page ->
        page.data.map { dto ->
            SguBackendMapper.mapConversation(dto, usersById, currentUser?.id)
        }
    }
}

suspend fun SguRemoteSyncService.getConversationMessages(
    conversationId: String,
    currentUser: User? = null,
    usersById: Map<String, User> = emptyMap(),
    cursor: String? = null,
    beforeId: String? = null,
    limit: Int = 30,
): ApiResult<List<ChatMessage>> {
    return apiClient.getConversationMessages(
        conversationId = conversationId,
        cursor = cursor,
        beforeId = beforeId,
        limit = limit,
    ).map { page ->
        page.data
            .asReversed()
            .map { dto ->
                SguBackendMapper.mapChatMessage(dto, conversationId, currentUser, usersById)
            }
            .sortedWith(compareBy<ChatMessage>({ it.timestamp }, { it.id }))
    }
}

suspend fun SguRemoteSyncService.sendConversationMessage(
    conversationId: String,
    body: String?,
    mediaIds: List<String>? = null,
    replyToMessageId: String? = null,
    clientMessageId: String? = null,
    currentUser: User? = null,
): ApiResult<ChatMessage> {
    val messageType = if (!mediaIds.isNullOrEmpty()) "media" else "text"
    return apiClient.sendConversationMessage(
        conversationId = conversationId,
        request = SendMessageRequest(
            body = body,
            client_message_id = clientMessageId,
            message_type = messageType,
            media_ids = mediaIds?.takeIf { it.isNotEmpty() },
            reply_to_message_id = replyToMessageId,
        ),
    ).map { dto ->
        SguBackendMapper.mapChatMessage(dto, conversationId, currentUser)
    }
}

suspend fun SguRemoteSyncService.createDirectConversation(
    recipientId: String,
    usersById: Map<String, User>,
    currentUserId: String? = null,
): ApiResult<ChatConversation> {
    return apiClient.createConversation(
        CreateConversationRequest(type = "direct", recipient_id = recipientId)
    ).map { SguBackendMapper.mapConversation(it, usersById, currentUserId) }
}

suspend fun SguRemoteSyncService.createGroupConversation(
    title: String,
    memberIds: List<String>,
    usersById: Map<String, User>,
    currentUserId: String? = null,
): ApiResult<ChatConversation> {
    return apiClient.createConversation(
        CreateConversationRequest(type = "group", title = title, member_ids = memberIds)
    ).map { SguBackendMapper.mapConversation(it, usersById, currentUserId) }
}

suspend fun SguRemoteSyncService.editMessage(messageId: String, body: String, conversationId: String, currentUser: User?): ApiResult<ChatMessage> =
    apiClient.editMessage(messageId, body).map {
        SguBackendMapper.mapChatMessage(it, conversationId, currentUser)
    }

suspend fun SguRemoteSyncService.deleteMessage(messageId: String): ApiResult<Unit> = apiClient.deleteMessage(messageId)

suspend fun SguRemoteSyncService.addMessageReaction(messageId: String, emoji: String): ApiResult<Unit> =
    apiClient.addMessageReaction(messageId, emoji)

suspend fun SguRemoteSyncService.removeMessageReaction(messageId: String, reactionCode: String): ApiResult<Unit> =
    apiClient.removeMessageReaction(messageId, reactionCode)

suspend fun SguRemoteSyncService.markConversationRead(conversationId: String, lastMessageId: String? = null): ApiResult<Unit> =
    apiClient.markConversationRead(conversationId, lastMessageId)

suspend fun SguRemoteSyncService.blockUser(userId: String): ApiResult<Unit> = apiClient.blockUser(userId)

suspend fun SguRemoteSyncService.unblockUser(userId: String): ApiResult<Unit> = apiClient.unblockUser(userId)

suspend fun SguRemoteSyncService.reportContent(
    targetType: String,
    targetId: String,
    reason: String,
    details: String? = null,
): ApiResult<Unit> = apiClient.reportContent(
    StoreContentReportRequest(targetType, targetId, reason, details)
)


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

suspend fun SguRemoteSyncService.fetchLibraryBooksOnly(): ApiResult<List<LibraryBook>> = coroutineScope {
    val booksD = async { apiClient.getLibraryBooks(page = 1, perPage = 50) }
    val resD = async { apiClient.getLibraryReservations(page = 1, perPage = 50) }
    val histD = async { apiClient.getLibraryHistory(page = 1, perPage = 50) }
    val reservationsByBook = (resD.await() as? ApiResult.Success)?.data?.data
        ?.filter { it.status.equals("active", ignoreCase = true) || it.status.equals("reserved", ignoreCase = true) }
        ?.mapNotNull { r -> r.book_id?.let { it to r } }?.toMap().orEmpty()
    val activeLoansByBook = (histD.await() as? ApiResult.Success)?.data?.data
        ?.filter { !it.status.equals("returned", ignoreCase = true) }
        ?.associateBy { it.book?.effectiveId ?: it.book_id.orEmpty() }
        .orEmpty()
    booksD.await().map { page ->
        page.data.map { dto ->
            SguBackendMapper.mapLibraryBook(
                dto = dto,
                activeLoan = activeLoansByBook[dto.effectiveId] ?: activeLoansByBook[dto.id],
                reservation = reservationsByBook[dto.effectiveId] ?: reservationsByBook[dto.id],
            )
        }
    }
}

