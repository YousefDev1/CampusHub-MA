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

suspend fun CampusApiClient.getNotifications(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<NotificationDto>> = executeJson(
    method = "GET",
    path = "/notifications",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(NotificationDto.serializer()),
)

suspend fun CampusApiClient.getUnreadNotificationCount(): ApiResult<UnreadCountDto> = executeJson(
    method = "GET",
    path = "/notifications/unread-count",
    deserializer = ApiResponse.serializer(UnreadCountDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.markNotificationRead(notificationPublicId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/notifications/$notificationPublicId/read",
    jsonBody = "{}",
)

suspend fun CampusApiClient.markAllNotificationsRead(): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/notifications/read-all",
    jsonBody = "{}",
)

suspend fun CampusApiClient.getNotificationPreferences(): ApiResult<List<NotificationPreferenceRowDto>> = executeJson(
    method = "GET",
    path = "/notifications/preferences",
    deserializer = ApiResponse.serializer(ListSerializer(NotificationPreferenceRowDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.updateNotificationPreferences(
    request: NotificationPreferencesRequest,
): ApiResult<Unit> = executeUnit(
    method = "PUT",
    path = "/notifications/preferences",
    jsonBody = json.encodeToString(NotificationPreferencesRequest.serializer(), request),
)

suspend fun CampusApiClient.getAnnouncements(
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

suspend fun CampusApiClient.createAnnouncement(
    request: CreateAnnouncementRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<AnnouncementDto> = executeJson(
    method = "POST",
    path = "/announcements",
    jsonBody = json.encodeToString(CreateAnnouncementRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.publishAnnouncement(id: String): ApiResult<AnnouncementDto> = executeJson(
    method = "POST",
    path = "/announcements/$id/publish",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.editAnnouncement(id: String, request: UpdateAnnouncementRequest): ApiResult<AnnouncementDto> = executeJson(
    method = "PUT",
    path = "/announcements/$id",
    jsonBody = json.encodeToString(UpdateAnnouncementRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AnnouncementDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteAnnouncement(id: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/announcements/$id",
)

suspend fun CampusApiClient.markAnnouncementRead(id: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/announcements/$id/read",
    jsonBody = "{}",
)

suspend fun CampusApiClient.togglePinAnnouncement(id: String): ApiResult<TogglePinResponseDto> = executeJson(
    method = "POST",
    path = "/announcements/$id/pin",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(TogglePinResponseDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getEvents(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<EventDto>> = executeJson(
    method = "GET",
    path = "/events",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(EventDto.serializer()),
)

suspend fun CampusApiClient.createEvent(request: CreateEventRequest): ApiResult<EventDto> = executeJson(
    method = "POST",
    path = "/events",
    jsonBody = json.encodeToString(CreateEventRequest.serializer(), request),
    deserializer = ApiResponse.serializer(EventDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.registerForEvent(
    eventPublicId: String,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<EventRegistrationDto> = executeJson(
    method = "POST",
    path = "/events/$eventPublicId/register",
    jsonBody = "{}",
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(EventRegistrationDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.unregisterEvent(eventId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/events/$eventId/register")

suspend fun CampusApiClient.checkInEvent(
    eventId: String,
    request: EventCheckInRequest = EventCheckInRequest(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/events/$eventId/check-in",
    jsonBody = json.encodeToString(EventCheckInRequest.serializer(), request),
)

suspend fun CampusApiClient.submitEventFeedback(eventId: String, request: EventFeedbackRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/events/$eventId/feedback",
    jsonBody = json.encodeToString(EventFeedbackRequest.serializer(), request),
)

suspend fun CampusApiClient.getEventAttendees(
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

suspend fun CampusApiClient.getLibraryBooks(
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

suspend fun CampusApiClient.createLibraryLoan(
    request: CreateLibraryLoanRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<LibraryLoanDto> = executeJson(
    method = "POST",
    path = "/library/loans",
    jsonBody = json.encodeToString(CreateLibraryLoanRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(LibraryLoanDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.returnBook(loanId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/library/loans/$loanId/return",
    jsonBody = "{}",
)

suspend fun CampusApiClient.getLibraryReservations(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<LibraryReservationDto>> = executeJson(
    method = "GET",
    path = "/library/reservations",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(LibraryReservationDto.serializer()),
)

suspend fun CampusApiClient.reserveBook(bookId: String): ApiResult<LibraryReservationDto> = executeJson(
    method = "POST",
    path = "/library/reservations",
    jsonBody = json.encodeToString(ReserveBookRequest.serializer(), ReserveBookRequest(bookId)),
    deserializer = ApiResponse.serializer(LibraryReservationDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.cancelReservation(reservationId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/library/reservations/$reservationId",
)

suspend fun CampusApiClient.getLibraryHistory(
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

suspend fun CampusApiClient.getCommunityPosts(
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

suspend fun CampusApiClient.createCommunityPost(
    request: CreateCommunityPostRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CommunityPostDto> = executeJson(
    method = "POST",
    path = "/community/posts",
    jsonBody = json.encodeToString(CreateCommunityPostRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CommunityPostDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteSocialPost(postId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/community/posts/$postId")

suspend fun CampusApiClient.togglePostLike(postId: String): ApiResult<LikeToggleResponse> = executeJson(
    method = "POST",
    path = "/community/posts/$postId/like",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(LikeToggleResponse.serializer()),
).map { it.data }

suspend fun CampusApiClient.togglePostSave(postId: String): ApiResult<SavePostResponse> = executeJson(
    method = "POST",
    path = "/community/posts/$postId/save",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(SavePostResponse.serializer()),
).map { it.data }

suspend fun CampusApiClient.getSavedPosts(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<CommunityPostDto>> = executeJson(
    method = "GET",
    path = "/community/saved",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CommunityPostDto.serializer()),
)

suspend fun CampusApiClient.getPostComments(
    postId: String,
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SocialCommentDto>> = executeJson(
    method = "GET",
    path = "/community/posts/$postId/comments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SocialCommentDto.serializer()),
)

suspend fun CampusApiClient.addPostComment(postId: String, body: String): ApiResult<SocialCommentDto> = executeJson(
    method = "POST",
    path = "/community/posts/$postId/comments",
    jsonBody = json.encodeToString(CreatePostCommentRequest.serializer(), CreatePostCommentRequest(body)),
    deserializer = ApiResponse.serializer(SocialCommentDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getCommunityGroups(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SocialGroupDto>> = executeJson(
    method = "GET",
    path = "/community/groups",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SocialGroupDto.serializer()),
)

suspend fun CampusApiClient.getCommunityClubs(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SocialGroupDto>> = executeJson(
    method = "GET",
    path = "/community/clubs",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SocialGroupDto.serializer()),
)

suspend fun CampusApiClient.createCommunityGroup(request: CreateSocialGroupRequest): ApiResult<SocialGroupDto> = executeJson(
    method = "POST",
    path = "/community/groups",
    jsonBody = json.encodeToString(CreateSocialGroupRequest.serializer(), request),
    deserializer = ApiResponse.serializer(SocialGroupDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.joinCommunityGroup(groupId: String): ApiResult<GroupMembershipResponse> = executeJson(
    method = "POST",
    path = "/community/groups/$groupId/join",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(GroupMembershipResponse.serializer()),
).map { it.data }

suspend fun CampusApiClient.leaveCommunityGroup(groupId: String): ApiResult<GroupMembershipResponse> = executeJson(
    method = "POST",
    path = "/community/groups/$groupId/leave",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(GroupMembershipResponse.serializer()),
).map { it.data }

// -----------------------------------------------------------------------
// Real-Time Chat, Blocking & Moderation (`/conversations`, `/messages`, `/me/blocks`, `/content-reports`)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.getConversations(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ConversationDto>> = executeJson(
    method = "GET",
    path = "/conversations",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ConversationDto.serializer()),
)

suspend fun CampusApiClient.createConversation(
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

suspend fun CampusApiClient.markConversationRead(
    conversationId: String,
    lastMessageId: String? = null,
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/conversations/$conversationId/read",
    jsonBody = json.encodeToString(MarkReadRequest.serializer(), MarkReadRequest(lastMessageId)),
)

suspend fun CampusApiClient.addConversationMember(conversationId: String, userId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/conversations/$conversationId/members",
    jsonBody = json.encodeToString(AddConversationMemberRequest.serializer(), AddConversationMemberRequest(userId)),
)

suspend fun CampusApiClient.removeConversationMember(conversationId: String, userId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/conversations/$conversationId/members/$userId",
)

suspend fun CampusApiClient.getConversationMessages(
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

suspend fun CampusApiClient.sendConversationMessage(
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

suspend fun CampusApiClient.editMessage(messageId: String, body: String): ApiResult<ChatMessageDto> = executeJson(
    method = "PATCH",
    path = "/messages/$messageId",
    jsonBody = json.encodeToString(EditMessageRequest.serializer(), EditMessageRequest(body)),
    deserializer = ApiResponse.serializer(ChatMessageDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteMessage(messageId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/messages/$messageId",
)

suspend fun CampusApiClient.addMessageReaction(messageId: String, emoji: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/messages/$messageId/reactions",
    jsonBody = json.encodeToString(AddReactionRequest.serializer(), AddReactionRequest(emoji)),
)

suspend fun CampusApiClient.removeMessageReaction(messageId: String, reactionCode: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/messages/$messageId/reactions/$reactionCode",
)

suspend fun CampusApiClient.getBlockedUsers(): ApiResult<List<UserBlockDto>> = executeJson(
    method = "GET",
    path = "/me/blocks",
    deserializer = ApiResponse.serializer(ListSerializer(UserBlockDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.blockUser(userId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/users/$userId/block",
    jsonBody = "{}",
)

suspend fun CampusApiClient.unblockUser(userId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/users/$userId/block",
)

suspend fun CampusApiClient.reportContent(request: StoreContentReportRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/content-reports",
    jsonBody = json.encodeToString(StoreContentReportRequest.serializer(), request),
)

// -----------------------------------------------------------------------
// Finance (`/finance/*`)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.getFinanceAssessments(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<FinanceAssessmentDto>> = executeJson(
    method = "GET",
    path = "/finance/assessments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(FinanceAssessmentDto.serializer()),
)

suspend fun CampusApiClient.getFinanceTransactions(
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<PaymentTransactionDto>> = executeJson(
    method = "GET",
    path = "/finance/transactions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(PaymentTransactionDto.serializer()),
)

suspend fun CampusApiClient.createPaymentIntent(
    request: CreatePaymentIntentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<PaymentIntentDto> = executeJson(
    method = "POST",
    path = "/finance/payment-intents",
    jsonBody = json.encodeToString(CreatePaymentIntentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(PaymentIntentDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.requestRefund(request: RefundRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/finance/refunds",
    jsonBody = json.encodeToString(RefundRequest.serializer(), request),
)

// -----------------------------------------------------------------------
// Media & Cloudflare R2 / Local Fallback Binary Upload (`/media/*`)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.mediaUploadInit(
    request: MediaUploadInitRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<MediaUploadInitResponse> = executeJson(
    method = "POST",
    path = "/media/upload-init",
    jsonBody = json.encodeToString(MediaUploadInitRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(MediaUploadInitResponse.serializer()),
).map { it.data }


suspend fun CampusApiClient.mediaConfirm(
    request: MediaConfirmRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<MediaConfirmResponse> = executeJson(
    method = "POST",
    path = "/media/confirm",
    jsonBody = json.encodeToString(MediaConfirmRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(MediaConfirmResponse.serializer()),
).map { it.data }

suspend fun CampusApiClient.getMediaDownloadUrl(mediaId: String): ApiResult<MediaDownloadUrlDto> = executeJson(
    method = "GET",
    path = "/media/$mediaId/download",
    deserializer = ApiResponse.serializer(MediaDownloadUrlDto.serializer()),
).map { it.data }


suspend fun CampusApiClient.getSupportTickets(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<SupportTicketDto>> = executeJson(
    method = "GET",
    path = "/support-tickets",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(SupportTicketDto.serializer()),
)

suspend fun CampusApiClient.getSupportTicketDetail(ticketId: String): ApiResult<SupportTicketDetailData> = executeJson(
    method = "GET",
    path = "/support-tickets/$ticketId",
    deserializer = ApiResponse.serializer(SupportTicketDetailData.serializer()),
).map { it.data }

suspend fun CampusApiClient.createSupportTicket(
    request: CreateSupportTicketRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<SupportTicketDto> = executeJson(
    method = "POST",
    path = "/support-tickets",
    jsonBody = json.encodeToString(CreateSupportTicketRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(SupportTicketDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.replySupportTicket(ticketId: String, body: String): ApiResult<SupportTicketMessageDto> = executeJson(
    method = "POST",
    path = "/support-tickets/$ticketId/reply",
    jsonBody = json.encodeToString(ReplySupportTicketRequest.serializer(), ReplySupportTicketRequest(body)),
    deserializer = ApiResponse.serializer(SupportTicketMessageDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getComplaints(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ComplaintDto>> = executeJson(
    method = "GET",
    path = "/complaints",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ComplaintDto.serializer()),
)

suspend fun CampusApiClient.createComplaint(
    request: CreateComplaintRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ComplaintDto> = executeJson(
    method = "POST",
    path = "/complaints",
    jsonBody = json.encodeToString(CreateComplaintRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(ComplaintDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getServiceCatalogue(): ApiResult<List<ServiceCatalogueDto>> = executeJson(
    method = "GET",
    path = "/service-catalogue",
    deserializer = ApiResponse.serializer(ListSerializer(ServiceCatalogueDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.getServiceRequests(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ServiceRequestDto>> = executeJson(
    method = "GET",
    path = "/service-requests",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ServiceRequestDto.serializer()),
)

suspend fun CampusApiClient.createServiceRequest(
    request: CreateServiceRequestBody,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ServiceRequestDto> = executeJson(
    method = "POST",
    path = "/service-requests",
    jsonBody = json.encodeToString(CreateServiceRequestBody.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(ServiceRequestDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.updateServiceRequest(
    requestId: String,
    request: UpdateServiceRequestBody,
): ApiResult<ServiceRequestDto> = executeJson(
    method = "PATCH",
    path = "/service-requests/$requestId",
    jsonBody = json.encodeToString(UpdateServiceRequestBody.serializer(), request),
    deserializer = ApiResponse.serializer(ServiceRequestDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.uploadServiceRequestDocument(
    requestId: String,
    mediaFileId: String,
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/service-requests/$requestId/documents",
    jsonBody = json.encodeToString(UploadServiceDocumentBody.serializer(), UploadServiceDocumentBody(mediaFileId)),
)

suspend fun CampusApiClient.getFaqs(category: String? = null): ApiResult<List<FaqDto>> {
    val query = if (!category.isNullOrBlank()) mapOf("category" to category) else emptyMap()
    return executeJson(
        method = "GET",
        path = "/faqs",
        queryParams = query,
        deserializer = ApiResponse.serializer(ListSerializer(FaqDto.serializer())),
    ).map { it.data }
}

suspend fun CampusApiClient.getFaculties(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<FacultyDto>> = executeJson(
    method = "GET",
    path = "/faculties",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(FacultyDto.serializer()),
)

suspend fun CampusApiClient.createFaculty(
    request: CreateFacultyRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<FacultyDto> = executeJson(
    method = "POST",
    path = "/faculties",
    jsonBody = json.encodeToString(CreateFacultyRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(FacultyDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteFaculty(facultyId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/faculties/$facultyId")

suspend fun CampusApiClient.getDepartments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<DepartmentDto>> = executeJson(
    method = "GET",
    path = "/departments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(DepartmentDto.serializer()),
)

suspend fun CampusApiClient.createDepartment(
    request: CreateDepartmentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DepartmentDto> = executeJson(
    method = "POST",
    path = "/departments",
    jsonBody = json.encodeToString(CreateDepartmentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(DepartmentDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteDepartment(departmentId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/departments/$departmentId")

suspend fun CampusApiClient.getRooms(
    page: Int = 1,
    perPage: Int = 100,
): ApiResult<PaginatedApiResponse<RoomDto>> = executeJson(
    method = "GET",
    path = "/rooms",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(RoomDto.serializer()),
)

suspend fun CampusApiClient.getPrograms(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ProgramDto>> = executeJson(
    method = "GET",
    path = "/programs",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ProgramDto.serializer()),
)

suspend fun CampusApiClient.getTerms(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<TermDto>> = executeJson(
    method = "GET",
    path = "/terms",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(TermDto.serializer()),
)

suspend fun CampusApiClient.getAuditLogs(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AuditLogDto>> = executeJson(
    method = "GET",
    path = "/audit-logs",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AuditLogDto.serializer()),
)

suspend fun CampusApiClient.createAuditLog(request: CreateAuditLogRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/audit-logs",
    jsonBody = json.encodeToString(CreateAuditLogRequest.serializer(), request),
)

suspend fun CampusApiClient.search(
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

suspend fun CampusApiClient.getAnalytics(): ApiResult<AnalyticsDto> = executeJson(
    method = "GET",
    path = "/analytics",
    deserializer = ApiResponse.serializer(AnalyticsDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getDashboard(path: String = "/me/dashboard"): ApiResult<RoleDashboardDto> = executeJson(
    method = "GET",
    path = path,
    deserializer = ApiResponse.serializer(RoleDashboardDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getSystemSettings(): ApiResult<List<SystemSettingDto>> = executeJson(
    method = "GET",
    path = "/system-settings",
    deserializer = ApiResponse.serializer(ListSerializer(SystemSettingDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.updateSystemSetting(
    key: String,
    request: UpdateSystemSettingRequest,
): ApiResult<SystemSettingDto> = executeJson(
    method = "PUT",
    path = "/system-settings/$key",
    jsonBody = json.encodeToString(UpdateSystemSettingRequest.serializer(), request),
    deserializer = ApiResponse.serializer(SystemSettingDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.checkHealth(): ApiResult<Unit> = executeUnit(
    method = "GET",
    path = "/health",
    requiresAuth = false,
)

suspend fun CampusApiClient.getPublicPlatformSettings(): ApiResult<List<SystemSettingDto>> = executeJson(
    method = "GET",
    path = "/platform/settings",
    requiresAuth = false,
    deserializer = ApiResponse.serializer(ListSerializer(SystemSettingDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.deleteMedia(mediaId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/media/$mediaId",
)

suspend fun CampusApiClient.getGroupPosts(
    groupId: String,
    page: Int = 1,
    perPage: Int = 20,
): ApiResult<PaginatedApiResponse<CommunityPostDto>> = executeJson(
    method = "GET",
    path = "/community/groups/$groupId/posts",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CommunityPostDto.serializer()),
)

// -----------------------------------------------------------------------
// Newly Added Backend Workflow Endpoints (Beta 20)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.deleteNotification(notificationId: String): ApiResult<DeleteNotificationResponseDto> =
    executeJson(
        method = "DELETE",
        path = "/notifications/$notificationId",
        deserializer = ApiResponse.serializer(DeleteNotificationResponseDto.serializer()),
    ).map { it.data }

suspend fun CampusApiClient.updateServiceRequestStatus(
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

suspend fun CampusApiClient.updateComplaintStatus(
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

suspend fun CampusApiClient.updateSupportTicketStatus(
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

suspend fun CampusApiClient.rateSupportTicket(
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

suspend fun CampusApiClient.voteFaqHelpful(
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

suspend fun CampusApiClient.createGroupPost(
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

suspend fun CampusApiClient.getMyEvents(): ApiResult<List<EventDto>> = executeJson(
    method = "GET",
    path = "/me/events",
    deserializer = ApiResponse.serializer(ListSerializer(EventDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.getDepartmentContacts(): ApiResult<List<DepartmentDto>> = executeJson(
    method = "GET",
    path = "/departments/contacts",
    deserializer = ApiResponse.serializer(ListSerializer(DepartmentDto.serializer())),
).map { it.data }


// -----------------------------------------------------------------------
// Student Personal Dossier, Staff Documents, Role Dashboards & Admin Ops
// -----------------------------------------------------------------------

suspend fun CampusApiClient.getPersonalDetails(): ApiResult<StudentPersonalDetailsDto?> = executeJson(
    method = "GET",
    path = "/me/personal-details",
    deserializer = ApiResponse.serializer(StudentPersonalDetailsDto.serializer().nullable),
).map { it.data }

suspend fun CampusApiClient.upsertPersonalDetails(
    request: UpsertStudentPersonalDetailsRequest,
): ApiResult<StudentPersonalDetailsDto?> = executeJson(
    method = "PUT",
    path = "/me/personal-details",
    jsonBody = json.encodeToString(UpsertStudentPersonalDetailsRequest.serializer(), request),
    deserializer = ApiResponse.serializer(StudentPersonalDetailsDto.serializer().nullable),
).map { it.data }

suspend fun CampusApiClient.getStudentDocuments(studentId: String): ApiResult<List<StudentDocumentDto>> = executeJson(
    method = "GET",
    path = "/students/$studentId/documents",
    deserializer = ApiResponse.serializer(kotlinx.serialization.builtins.ListSerializer(StudentDocumentDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.updateStudentDocumentStatus(
    studentId: String,
    documentId: String,
    request: UpdateStudentDocumentStatusRequest,
): ApiResult<StudentDocumentDto> = executeJson(
    method = "PATCH",
    path = "/students/$studentId/documents/$documentId/status",
    jsonBody = json.encodeToString(UpdateStudentDocumentStatusRequest.serializer(), request),
    deserializer = ApiResponse.serializer(StudentDocumentDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteStudentDocument(studentId: String, documentId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/students/$studentId/documents/$documentId",
)

suspend fun CampusApiClient.getMediaDownloadUrlPost(mediaId: String): ApiResult<MediaDownloadUrlDto> = executeJson(
    method = "POST",
    path = "/media/$mediaId/download-url",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(MediaDownloadUrlDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getInstructorDashboard(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/instructor/dashboard",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun CampusApiClient.getStaffDashboard(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/staff/dashboard",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun CampusApiClient.getAdminDashboard(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/admin/dashboard",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun CampusApiClient.getSystemMetrics(): ApiResult<JsonObject> = executeJson(
    method = "GET",
    path = "/metrics",
    deserializer = ApiResponse.serializer(JsonObject.serializer()),
).map { it.data }

suspend fun CampusApiClient.getDeadLetterOutboxEvents(): ApiResult<List<OutboxDeadLetterDto>> = executeJson(
    method = "GET",
    path = "/outbox-events/dead-letter",
    deserializer = ApiResponse.serializer(kotlinx.serialization.builtins.ListSerializer(OutboxDeadLetterDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.replayOutboxEvent(eventId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/outbox-events/$eventId/replay",
    jsonBody = "{}",
)

suspend fun CampusApiClient.getSecurityIncidents(): ApiResult<List<SecurityIncidentDto>> = executeJson(
    method = "GET",
    path = "/security/incidents",
    deserializer = ApiResponse.serializer(kotlinx.serialization.builtins.ListSerializer(SecurityIncidentDto.serializer())),
).map { it.data }
