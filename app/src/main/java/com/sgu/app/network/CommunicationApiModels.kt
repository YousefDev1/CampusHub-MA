package com.sgu.app.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// ---------------------------------------------------------------------------
// Notifications, Announcements & Events
// ---------------------------------------------------------------------------

@Serializable
data class NotificationDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val type: String? = null,
    val title: String = "",
    val body: String = "",
    val read_at: String? = null,
    val is_read: Boolean? = null,
    val created_at: String? = null,
    val data: JsonElement? = null,
    val data_json: JsonElement? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class UnreadCountDto(val unread_count: Int = 0)

@Serializable
data class NotificationPreferenceRowDto(
    val id: FlexibleId? = null,
    val channel: String? = null,
    val category: String? = null,
    val is_enabled: Boolean = true,
    val push_enabled: Boolean? = null,
    val email_enabled: Boolean? = null,
    val sms_enabled: Boolean? = null,
    val quiet_hours_start: String? = null,
    val quiet_hours_end: String? = null,
)

@Serializable
data class NotificationPreferencesRequest(
    val channel: String = "push",
    val category: String = "general",
    val is_enabled: Boolean? = null,
    val push_enabled: Boolean? = null,
    val email_enabled: Boolean? = null,
    val sms_enabled: Boolean? = null,
    val quiet_hours_start: String? = null,
    val quiet_hours_end: String? = null,
)

@Serializable
data class AnnouncementDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val author_id: FlexibleId? = null,
    val title: String = "",
    val title_ar: String? = null,
    val body: String = "",
    val body_ar: String? = null,
    val scope: String? = null,
    val course_offering_id: FlexibleId? = null,
    val course_code: String? = null,
    val priority: String? = null,
    val status: String? = null,
    val is_pinned: Boolean = false,
    val is_read: Boolean? = null,
    val published_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class CreateAnnouncementRequest(
    val title: String,
    val body: String,
    val priority: String = "normal",
    val title_ar: String? = null,
    val body_ar: String? = null,
    val scope: String? = null,
    val course_offering_id: String? = null,
)

@Serializable
data class UpdateAnnouncementRequest(
    val title: String? = null,
    val body: String? = null,
    val priority: String? = null,
    val is_pinned: Boolean? = null,
    val title_ar: String? = null,
    val body_ar: String? = null,
    val scope: String? = null,
    val course_offering_id: String? = null,
)

@Serializable
data class TogglePinResponseDto(
    val is_pinned: Boolean = false,
    val message: String? = null,
)

@Serializable
data class EventDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val title: String = "",
    val description: String? = null,
    val location: String? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
    val capacity: Int? = null,
    val registered_count: Int = 0,
    val is_registered: Boolean = false,
    val my_registration_id: String? = null,
    val is_checked_in: Boolean = false,
    val created_at: String? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class CreateEventRequest(
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val starts_at: String,
    val ends_at: String,
    val capacity: Int? = null,
)

@Serializable
data class EventRegistrationDto(
    val id: FlexibleId? = null,
    val event_id: FlexibleId? = null,
    val status: String? = null,
    val position: Int? = null,
)

@Serializable
data class EventCheckInRequest(
    val registration_id: String? = null,
    val qr_code: String? = null,
    val user_id: String? = null,
    val student_id: String? = null,
)

@Serializable
data class EventAttendeeDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val event_id: FlexibleId? = null,
    val user_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val name: String? = null,
    val name_ar: String? = null,
    val email: String? = null,
    val user_code: String? = null,
    val student_number: String? = null,
    val status: String? = null,
    val is_checked_in: Boolean = false,
    val checked_in_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class EventFeedbackRequest(val rating: Int, val comment: String? = null)


// ---------------------------------------------------------------------------
// Library, Community & Conversations
// ---------------------------------------------------------------------------

@Serializable
data class LibraryBookDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val isbn: String? = null,
    val title: String = "",
    val author: String? = null,
    val authors: List<JsonElement> = emptyList(),
    val category: String? = null,
    val total_copies: Int = 0,
    val available_copies: Int = 0,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateLibraryLoanRequest(
    val book_id: String,
    val due_at: String? = null,
)

@Serializable
data class ReturnBookRequest(
    val loan_id: String,
)

@Serializable
data class ReserveBookRequest(
    val book_id: String,
)

@Serializable
data class LibraryLoanDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val book_id: FlexibleId? = null,
    val book_copy_id: FlexibleId? = null,
    val book_title: String? = null,
    val book: LibraryBookDto? = null,
    val status: String? = null,
    val due_at: String? = null,
    val borrowed_at: String? = null,
    val returned_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class LibraryReservationDto(
    val id: FlexibleId? = null,
    val reservation_id: String? = null,
    val book_id: FlexibleId? = null,
    val book_title: String? = null,
    val status: String? = null,
    val expires_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String? get() = reservation_id ?: id
}

@Serializable
data class SocialAuthorDto(
    val id: FlexibleId? = null,
    val name: String? = null,
    val name_ar: String? = null,
    val avatar_media_id: String? = null,
    val role: String? = null,
)

@Serializable
data class CommunityPostDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val group_id: FlexibleId? = null,
    val social_group_id: FlexibleId? = null,
    val author_id: FlexibleId? = null,
    val content: String? = null,
    val body: String? = null,
    val status: String? = null,
    val visibility: String? = null,
    val likes_count: Int = 0,
    val comments_count: Int = 0,
    val is_liked: Boolean = false,
    val is_saved: Boolean = false,
    val author: SocialAuthorDto? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateCommunityPostRequest(
    val content: String,
    val group_id: String? = null,
    val visibility: String = "public",
    val media_ids: List<String>? = null,
)

@Serializable
data class SocialCommentDto(
    val id: FlexibleId,
    val post_id: FlexibleId? = null,
    val author_id: FlexibleId? = null,
    val author: SocialAuthorDto? = null,
    val body: String = "",
    val created_at: String? = null,
)

@Serializable
data class CreatePostCommentRequest(val body: String)

@Serializable
data class SocialGroupDto(
    val id: FlexibleId,
    val name: String = "",
    val slug: String? = null,
    val is_private: Boolean = false,
    val created_at: String? = null,
)

@Serializable
data class CreateSocialGroupRequest(
    val name: String,
    val is_private: Boolean = false,
)

@Serializable
data class LikeToggleResponse(
    val liked: Boolean = false,
    val likes_count: Int = 0,
)

@Serializable
data class SavePostResponse(
    val saved: Boolean = false,
    val message: String? = null,
)

@Serializable
data class GroupMembershipResponse(
    val group_id: FlexibleId? = null,
    val joined: Boolean = false,
    val message: String? = null,
)

@Serializable
data class MessageAttachmentDto(
    val id: FlexibleId? = null,
    val media_id: String? = null,
    val media_public_id: String? = null,
    val original_name: String? = null,
    val mime_type: String? = null,
    val size_bytes: Long? = null,
    val url: String? = null,
    val download_url: String? = null,
) {
    val effectiveMediaId: String get() = media_id ?: media_public_id ?: id.orEmpty()
}

@Serializable
data class MessageReactionDto(
    val emoji: String = "",
    val count: Int = 1,
    val reacted_by_me: Boolean = false,
    val user_id: FlexibleId? = null,
)

@Serializable
data class MessageSenderDto(
    val id: FlexibleId? = null,
    val name: String? = null,
    val email: String? = null,
)

@Serializable
data class MessageReplyPreviewDto(
    val id: FlexibleId? = null,
    val sender_name: String? = null,
    val body: String? = null,
)

@Serializable
data class ChatMessageDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val conversation_id: FlexibleId? = null,
    val sender_id: FlexibleId? = null,
    val sender: MessageSenderDto? = null,
    val body: String? = null,
    val content: String? = null,
    val message_type: String? = null,
    val reply_to_message_id: FlexibleId? = null,
    val reply_to: MessageReplyPreviewDto? = null,
    val attachments: List<MessageAttachmentDto> = emptyList(),
    val reactions: List<MessageReactionDto> = emptyList(),
    val is_deleted: Boolean = false,
    val read_at: String? = null,
    val is_read: Boolean? = null,
    val sent_at: String? = null,
    val edited_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class SendMessageRequest(
    val body: String? = null,
    val client_message_id: String? = null,
    val message_type: String = "text",
    val media_ids: List<String>? = null,
    val reply_to_message_id: String? = null,
)

@Serializable
data class EditMessageRequest(val body: String)

@Serializable
data class AddReactionRequest(val emoji: String)

@Serializable
data class MarkReadRequest(val last_message_id: String? = null)

@Serializable
data class AddConversationMemberRequest(val user_id: String)

@Serializable
data class ConversationMemberDto(
    val id: FlexibleId? = null,
    val user_id: FlexibleId? = null,
    val name: String? = null,
    val email: String? = null,
    val role: String? = null,
)

@Serializable
data class ConversationDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val type: String? = null,
    val title: String? = null,
    val subject: String? = null,
    val participant_id: FlexibleId? = null,
    val participant_name: String? = null,
    val participant_role: String? = null,
    val last_message: JsonElement? = null,
    val unread_count: Int = 0,
    val is_group: Boolean = false,
    val members: List<ConversationMemberDto> = emptyList(),
    val last_message_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateConversationRequest(
    val type: String = "direct",
    val recipient_id: String? = null,
    val title: String? = null,
    val member_ids: List<String>? = null,
    val department_id: String? = null,
)

@Serializable
data class UserBlockDto(
    val id: FlexibleId? = null,
    val user_id: FlexibleId? = null,
    val name: String = "",
    val email: String? = null,
    val blocked_at: String? = null,
)

@Serializable
data class StoreContentReportRequest(
    val target_type: String,
    val target_id: String,
    val reason: String,
    val details: String? = null,
)

// ---------------------------------------------------------------------------
// Finance (`/finance/*`)
// ---------------------------------------------------------------------------

@Serializable
data class FinanceAssessmentDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val student_id: FlexibleId? = null,
    val term_id: FlexibleId? = null,
    val title: String? = null,
    val total_amount: FlexibleDouble? = null,
    val paid_amount: FlexibleDouble? = null,
    val total_amount_cents: Long? = null,
    val paid_amount_cents: Long? = null,
    val currency: String? = null,
    val status: String? = null,
    val due_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id.orEmpty()
    val effectiveTotalAmount: Double
        get() = total_amount ?: ((total_amount_cents ?: 0L) / 100.0)
    val effectivePaidAmount: Double
        get() = paid_amount ?: ((paid_amount_cents ?: 0L) / 100.0)
}

@Serializable
data class PaymentTransactionDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val assessment_id: FlexibleId? = null,
    val student_fee_assessment_id: FlexibleId? = null,
    val amount: FlexibleDouble? = null,
    val amount_cents: Long? = null,
    val currency: String? = null,
    val status: String? = null,
    val provider: String? = null,
    val created_at: String? = null,
)

@Serializable
data class CreatePaymentIntentRequest(
    val assessment_id: String,
    val provider: String = "stripe",
    val amount: Double? = null,
    val currency: String? = null,
)

@Serializable
data class RefundRequest(
    val payment_transaction_id: String,
    val amount: Double? = null,
    val reason: String,
)

@Serializable
data class PaymentIntentDto(
    val id: FlexibleId? = null,
    val payment_intent_public_id: String? = null,
    val client_secret: String = "",
    val amount: FlexibleDouble = 0.0,
    val amount_cents: Long? = null,
    val currency: String = "EGP",
    val status: String = "",
)

// ---------------------------------------------------------------------------
// Media (`/media/*`)
// ---------------------------------------------------------------------------

@Serializable
data class MediaUploadInitRequest(
    val filename: String,
    val mime_type: String,
    val size_bytes: Long,
    val category: String,
    val owner_id: String? = null,
)

@Serializable
data class MediaUploadInitResponse(
    val id: FlexibleId? = null,
    val media_public_id: String? = null,
    val upload_url: String? = null,
    val expires_in_seconds: Int = 900,
    val original_name: String? = null,
    val mime_type: String? = null,
    val size_bytes: Long? = null,
    val scan_status: String? = null,
) {
    val effectiveMediaId: String get() = media_public_id ?: id.orEmpty()
}

@Serializable
data class MediaConfirmRequest(
    val media_id: String? = null,
    val media_public_id: String? = null,
)

@Serializable
data class MediaConfirmResponse(
    val id: FlexibleId? = null,
    val media_public_id: String? = null,
    val scan_status: String? = null,
    val status: String? = null,
    val url: String? = null,
) {
    val effectiveMediaId: String get() = media_public_id ?: id.orEmpty()
}

@Serializable
data class MediaDownloadUrlDto(
    val download_url: String = "",
    val expires_at: String? = null,
)

