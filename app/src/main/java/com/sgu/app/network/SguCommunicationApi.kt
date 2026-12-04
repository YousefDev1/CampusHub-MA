package com.sgu.app.network

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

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

suspend fun SguApiClient.editAnnouncement(id: String, request: UpdateAnnouncementRequest): ApiResult<AnnouncementDto> = executeJson(
    method = "PUT",
    path = "/announcements/$id",
    jsonBody = json.encodeToString(UpdateAnnouncementRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteAnnouncement(id: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/announcements/$id",
)

suspend fun SguApiClient.markAnnouncementRead(id: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/announcements/$id/read",
    jsonBody = "{}",
)

suspend fun SguApiClient.togglePinAnnouncement(id: String): ApiResult<TogglePinResponseDto> = executeJson(
    method = "POST",
    path = "/announcements/$id/pin",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(TogglePinResponseDto.serializer()),
).map { it.data }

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

suspend fun SguApiClient.checkInEvent(
    eventId: String,
    request: EventCheckInRequest = EventCheckInRequest(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/events/$eventId/check-in",
    jsonBody = json.encodeToString(EventCheckInRequest.serializer(), request),
)

suspend fun SguApiClient.submitEventFeedback(eventId: String, request: EventFeedbackRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/events/$eventId/feedback",
    jsonBody = json.encodeToString(EventFeedbackRequest.serializer(), request),
)

suspend fun SguApiClient.getEventAttendees(
    eventId: String,
    page: Int = 1,
): ApiResult<PaginatedApiResponse<EventAttendeeDto>> = executeJson(
    method = "GET",
    path = "/events/$eventId/attendees",
    queryParams = mapOf("page" to page.toString()),
    deserializer = PaginatedApiResponse.serializer(EventAttendeeDto.serializer()),
)


// -----------------------------------------------------------------------
// Library (`/library/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getLibraryBooks(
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

suspend fun SguApiClient.createLibraryLoan(
    request: CreateLibraryLoanRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<LibraryLoanDto> = executeJson(
    method = "POST",
    path = "/library/loans",
    jsonBody = json.encodeToString(CreateLibraryLoanRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(LibraryLoanDto.serializer()),
).map { it.data }

suspend fun SguApiClient.returnBook(loanId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/library/loans/$loanId/return",
    jsonBody = "{}",
)

suspend fun SguApiClient.getLibraryReservations(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<LibraryReservationDto>> = executeJson(
    method = "GET",
    path = "/library/reservations",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(LibraryReservationDto.serializer()),
)

suspend fun SguApiClient.reserveBook(bookId: String): ApiResult<LibraryReservationDto> = executeJson(
    method = "POST",
    path = "/library/reservations",
    jsonBody = json.encodeToString(ReserveBookRequest.serializer(), ReserveBookRequest(bookId)),
    deserializer = ApiResponse.serializer(LibraryReservationDto.serializer()),
).map { it.data }

suspend fun SguApiClient.cancelReservation(reservationId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/library/reservations/$reservationId",
)

suspend fun SguApiClient.getLibraryHistory(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<LibraryLoanDto>> = executeJson(
    method = "GET",
    path = "/library/history",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(LibraryLoanDto.serializer()),
)

// -----------------------------------------------------------------------
// Community (`/community/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getCommunityPosts(
    groupId: String? = null,
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<CommunityPostDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (!groupId.isNullOrBlank()) put("group_id", groupId)
    }
    return executeJson(
        method = "GET",
        path = "/community/posts",
        queryParams = query,
        deserializer = PaginatedApiResponse.serializer(CommunityPostDto.serializer()),
    )
}

suspend fun SguApiClient.createCommunityPost(
    request: CreateCommunityPostRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CommunityPostDto> = executeJson(
    method = "POST",
    path = "/community/posts",
    jsonBody = json.encodeToString(CreateCommunityPostRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CommunityPostDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteSocialPost(postId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/community/posts/$postId")

suspend fun SguApiClient.togglePostLike(postId: String): ApiResult<LikeToggleResponse> = executeJson(
    method = "POST",
    path = "/community/posts/$postId/like",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(LikeToggleResponse.serializer()),
).map { it.data }

suspend fun SguApiClient.togglePostSave(postId: String): ApiResult<SavePostResponse> = executeJson(
    method = "POST",
    path = "/community/posts/$postId/save",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(SavePostResponse.serializer()),
).map { it.data }

suspend fun SguApiClient.getSavedPosts(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<CommunityPostDto>> = executeJson(
    method = "GET",
    path = "/community/saved",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CommunityPostDto.serializer()),
)

suspend fun SguApiClient.getPostComments(
    postId: String,
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SocialCommentDto>> = executeJson(
    method = "GET",
    path = "/community/posts/$postId/comments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SocialCommentDto.serializer()),
)

suspend fun SguApiClient.addPostComment(postId: String, body: String): ApiResult<SocialCommentDto> = executeJson(
    method = "POST",
    path = "/community/posts/$postId/comments",
    jsonBody = json.encodeToString(CreatePostCommentRequest.serializer(), CreatePostCommentRequest(body)),
    deserializer = ApiResponse.serializer(SocialCommentDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getCommunityGroups(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SocialGroupDto>> = executeJson(
    method = "GET",
    path = "/community/groups",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SocialGroupDto.serializer()),
)

suspend fun SguApiClient.getCommunityClubs(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SocialGroupDto>> = executeJson(
    method = "GET",
    path = "/community/clubs",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SocialGroupDto.serializer()),
)

suspend fun SguApiClient.createCommunityGroup(request: CreateSocialGroupRequest): ApiResult<SocialGroupDto> = executeJson(
    method = "POST",
    path = "/community/groups",
    jsonBody = json.encodeToString(CreateSocialGroupRequest.serializer(), request),
    deserializer = ApiResponse.serializer(SocialGroupDto.serializer()),
).map { it.data }

suspend fun SguApiClient.joinCommunityGroup(groupId: String): ApiResult<GroupMembershipResponse> = executeJson(
    method = "POST",
    path = "/community/groups/$groupId/join",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(GroupMembershipResponse.serializer()),
).map { it.data }

suspend fun SguApiClient.leaveCommunityGroup(groupId: String): ApiResult<GroupMembershipResponse> = executeJson(
    method = "POST",
    path = "/community/groups/$groupId/leave",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(GroupMembershipResponse.serializer()),
).map { it.data }

// -----------------------------------------------------------------------
// Real-Time Chat, Blocking & Moderation (`/conversations`, `/messages`, `/me/blocks`, `/content-reports`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getConversations(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ConversationDto>> = executeJson(
    method = "GET",
    path = "/conversations",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ConversationDto.serializer()),
)

suspend fun SguApiClient.createConversation(
    request: CreateConversationRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ConversationDto> {
    val body = buildJsonObject {
        put("type", request.type.ifBlank { "direct" })
        request.recipient_id?.takeIf { it.isNotBlank() }?.let { put("recipient_id", it) }
        request.title?.takeIf { it.isNotBlank() }?.let { put("title", it) }
        request.department_id?.takeIf { it.isNotBlank() }?.let { put("department_id", it) }
        request.member_ids?.takeIf { it.isNotEmpty() }?.let { ids ->
            putJsonArray("member_ids") { ids.forEach { add(it) } }
        }
    }.toString()
    return executeJson(
        method = "POST",
        path = "/conversations",
        jsonBody = body,
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(ConversationDto.serializer()),
    ).map { it.data }
}

suspend fun SguApiClient.markConversationRead(
    conversationId: String,
    lastMessageId: String? = null,
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/conversations/$conversationId/read",
    jsonBody = json.encodeToString(MarkReadRequest.serializer(), MarkReadRequest(lastMessageId)),
)

suspend fun SguApiClient.getConversationMessages(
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

suspend fun SguApiClient.sendConversationMessage(
    conversationId: String,
    request: SendMessageRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ChatMessageDto> {
    val resolvedType = if (!request.media_ids.isNullOrEmpty() && request.body.isNullOrBlank()) {
        "media"
    } else {
        request.message_type.ifBlank { "text" }
    }
    val body = buildJsonObject {
        request.body?.let { put("body", it) }
        request.client_message_id?.takeIf { it.isNotBlank() }?.let { put("client_message_id", it) }
        put("message_type", resolvedType)
        request.media_ids?.takeIf { it.isNotEmpty() }?.let { ids ->
            putJsonArray("media_ids") { ids.forEach { add(it) } }
        }
        request.reply_to_message_id?.takeIf { it.isNotBlank() }?.let { put("reply_to_message_id", it) }
    }.toString()
    return executeJson(
        method = "POST",
        path = "/conversations/$conversationId/messages",
        jsonBody = body,
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(ChatMessageDto.serializer()),
    ).map { it.data }
}

suspend fun SguApiClient.editMessage(messageId: String, body: String): ApiResult<ChatMessageDto> = executeJson(
    method = "PATCH",
    path = "/messages/$messageId",
    jsonBody = json.encodeToString(EditMessageRequest.serializer(), EditMessageRequest(body)),
    deserializer = ApiResponse.serializer(ChatMessageDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteMessage(messageId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/messages/$messageId",
)

suspend fun SguApiClient.addMessageReaction(messageId: String, emoji: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/messages/$messageId/reactions",
    jsonBody = json.encodeToString(AddReactionRequest.serializer(), AddReactionRequest(emoji)),
)

suspend fun SguApiClient.removeMessageReaction(messageId: String, reactionCode: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/messages/$messageId/reactions/$reactionCode",
)

suspend fun SguApiClient.getBlockedUsers(): ApiResult<List<UserBlockDto>> = executeJson(
    method = "GET",
    path = "/me/blocks",
    deserializer = ApiResponse.serializer(ListSerializer(UserBlockDto.serializer())),
).map { it.data }

suspend fun SguApiClient.blockUser(userId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/users/$userId/block",
    jsonBody = "{}",
)

suspend fun SguApiClient.unblockUser(userId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/users/$userId/block",
)

suspend fun SguApiClient.reportContent(request: StoreContentReportRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/content-reports",
    jsonBody = json.encodeToString(StoreContentReportRequest.serializer(), request),
)

// -----------------------------------------------------------------------
// Finance (`/finance/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getFinanceAssessments(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<FinanceAssessmentDto>> = executeJson(
    method = "GET",
    path = "/finance/assessments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(FinanceAssessmentDto.serializer()),
)

suspend fun SguApiClient.getFinanceTransactions(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<PaymentTransactionDto>> = executeJson(
    method = "GET",
    path = "/finance/transactions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(PaymentTransactionDto.serializer()),
)

suspend fun SguApiClient.createPaymentIntent(
    request: CreatePaymentIntentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<PaymentIntentDto> = executeJson(
    method = "POST",
    path = "/finance/payment-intents",
    jsonBody = json.encodeToString(CreatePaymentIntentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(PaymentIntentDto.serializer()),
).map { it.data }

suspend fun SguApiClient.requestRefund(request: RefundRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/finance/refunds",
    jsonBody = json.encodeToString(RefundRequest.serializer(), request),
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

