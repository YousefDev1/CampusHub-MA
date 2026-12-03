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

// ---------------------------------------------------------------------------
// Directory Users, RBAC, ServicesSupport, Search, Organization & Platform
// ---------------------------------------------------------------------------

@Serializable
data class DirectoryUserDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val name: String = "",
    val name_ar: String? = null,
    val email: String = "",
    val phone: String? = null,
    val avatar_media_id: String? = null,
    val bio: String? = null,
    val bio_ar: String? = null,
    val preferred_locale: String? = null,
    val timezone: String? = null,
    val status: String? = null,
    val two_factor_enabled: Boolean = false,
    val roles: List<AuthRoleDto> = emptyList(),
    val last_login_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateUserRequest(
    val name: String,
    val name_ar: String? = null,
    val email: String,
    val password: String,
    val phone: String? = null,
    val institution_id: Int? = null,
    val status: String = "active",
    val role_slug: String? = null,
    val preferred_locale: String = "en",
    val timezone: String = "Africa/Cairo",
)

@Serializable
data class UpdateUserRequest(
    val name: String? = null,
    val name_ar: String? = null,
    val phone: String? = null,
    val avatar_media_id: String? = null,
    val status: String? = null,
)

@Serializable
data class AssignUserRoleRequest(
    val role_slug: String,
    val institution_id: Int? = null,
    val campus_id: Int? = null,
)

@Serializable
data class PermissionDto(
    val id: FlexibleId,
    val slug: String = "",
    val name: String = "",
    val module: String? = null,
)

@Serializable
data class RoleMatrixDto(
    val id: FlexibleId,
    val slug: String = "",
    val name: String = "",
    val scope_level: String? = null,
    val is_system: Boolean = false,
    val permissions: List<PermissionDto> = emptyList(),
)

@Serializable
data class SupportTicketDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val category: String? = null,
    val subject: String = "",
    val description: String? = null,
    val status: String? = null,
    val priority: String? = null,
    val rating: Int? = null,
    val feedback: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class SupportTicketMessageDto(
    val id: FlexibleId,
    val ticket_id: FlexibleId? = null,
    val user_id: FlexibleId? = null,
    val body: String = "",
    val is_staff: Boolean = false,
    val created_at: String? = null,
)

@Serializable
data class SupportTicketDetailData(
    val ticket: SupportTicketDto,
    val messages: List<SupportTicketMessageDto> = emptyList(),
)

@Serializable
data class CreateSupportTicketRequest(
    val category: String,
    val subject: String,
    val description: String,
    val priority: String? = null,
)

@Serializable
data class ReplySupportTicketRequest(val body: String)

@Serializable
data class ComplaintDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val category: String? = null,
    val subject: String = "",
    val description: String? = null,
    val is_anonymous: Boolean = false,
    val status: String? = null,
    val resolution_note: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateComplaintRequest(
    val category: String,
    val subject: String,
    val description: String,
    val is_anonymous: Boolean = false,
)

@Serializable
data class ServiceCatalogueDto(
    val id: FlexibleId,
    val code: String = "",
    val name: String = "",
    val fee_amount: FlexibleDouble = 0.0,
    val is_active: Boolean = true,
    val created_at: String? = null,
)

@Serializable
data class ServiceRequestDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val service_catalogue_id: FlexibleId? = null,
    val service_name: String? = null,
    val title: String? = null,
    val status: String? = null,
    val notes: String? = null,
    val staff_note: String? = null,
    val documents: List<JsonElement> = emptyList(),
    val payload: JsonElement? = null,
    val submitted_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateServiceRequestBody(
    val service_catalogue_id: String,
    val title: String? = null,
    val payload: JsonObject? = null,
    val notes: String? = null,
    val media_ids: List<String>? = null,
)

@Serializable
data class UpdateServiceRequestBody(
    val payload: JsonObject? = null,
    val notes: String? = null,
)

@Serializable
data class UploadServiceDocumentBody(
    val media_file_id: String,
)

@Serializable
data class FaqDto(
    val id: FlexibleId,
    val category: String? = null,
    val question: String = "",
    val answer: String = "",
    val order: Int = 0,
    val helpful_count: Int = 0,
    val not_helpful_count: Int = 0,
)

@Serializable
data class FacultyDto(
    val id: FlexibleId,
    val institution_id: FlexibleId? = null,
    val campus_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
    val is_active: Boolean = true,
)

@Serializable
data class CreateFacultyRequest(
    val institution_id: String,
    val campus_id: String? = null,
    val name: String,
    val code: String,
    val is_active: Boolean = true,
)

@Serializable
data class DepartmentDto(
    val id: FlexibleId,
    val institution_id: FlexibleId? = null,
    val faculty_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
    val is_active: Boolean = true,
    val phone: String? = null,
    val email: String? = null,
    val office_location: String? = null,
    val head_name: String? = null,
)

@Serializable
data class CreateDepartmentRequest(
    val institution_id: String,
    val faculty_id: String,
    val name: String,
    val code: String,
    val is_active: Boolean = true,
)

@Serializable
data class CreateCourseRequest(
    val institution_id: String,
    val department_id: String,
    val code: String,
    val title: String,
    val credits: Double,
    val is_active: Boolean = true,
)

@Serializable
data class RoomDto(
    val id: FlexibleId,
    val building: String? = null,
    val code: String = "",
    val capacity: Int = 0,
    val room_type: String? = null,
    val is_active: Boolean = true,
)

@Serializable
data class ProgramDto(
    val id: FlexibleId,
    val institution_id: FlexibleId? = null,
    val department_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
    val degree_type: String? = null,
    val total_credits: FlexibleDouble? = null,
    val is_active: Boolean = true,
)

@Serializable
data class TermDto(
    val id: FlexibleId,
    val institution_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
    val starts_on: String? = null,
    val ends_on: String? = null,
    val is_current: Boolean = false,
)

@Serializable
data class AuditLogDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val actor_id: FlexibleId? = null,
    val action: String? = null,
    val actor_name: String? = null,
    val actor_role: String? = null,
    val subject_type: String? = null,
    val subject_id: String? = null,
    val metadata_json: JsonElement? = null,
    val target: String? = null,
    val ip_address: String? = null,
    val severity: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class CreateAuditLogRequest(
    val action: String,
    val subject_type: String? = null,
    val subject_id: String? = null,
    val metadata: JsonObject? = null,
)

@Serializable
data class SearchResultItemDto(
    val type: String = "",
    val id: FlexibleId = "",
    val title: String = "",
)

@Serializable
data class SearchResponseData(
    val query: String = "",
    val type: String = "all",
    val results: List<SearchResultItemDto> = emptyList(),
)

@Serializable
data class AnalyticsDto(
    val total_users: Int = 0,
    val total_courses: Int = 0,
    val total_enrollments: Int = 0,
    val announcements_published: Int = 0,
    val open_support_tickets: Int = 0,
    val events_total: Int = 0,
    val system_timestamp: String? = null,
)

@Serializable
data class RoleDashboardDto(
    val role: String? = null,
    val user_id: FlexibleId? = null,
    val institution_id: FlexibleId? = null,
    val enrollments_count: Int? = null,
    val pending_assignments: Int? = null,
    val unread_notifications: Int? = null,
    val users_count: Int? = null,
    val generated_at: String? = null,
)

@Serializable
data class SystemSettingDto(
    val id: FlexibleId,
    val key: String = "",
    val value: JsonElement? = null,
    val value_json: JsonElement? = null,
    val is_public: Boolean = false,
    val updated_at: String? = null,
)

@Serializable
data class UpdateSystemSettingRequest(
    val value: JsonElement,
    val description: String? = null,
    val is_public: Boolean? = null,
)

// ---------------------------------------------------------------------------
// Delta Synchronization (`/sync/delta`)
// ---------------------------------------------------------------------------

@Serializable
data class DeltaSyncEntitiesDto(
    val enrollments: List<EnrollmentDto> = emptyList(),
    val timetable_events: List<ClassSessionDto> = emptyList(),
    val assignments: List<AssignmentDto> = emptyList(),
    val announcements: List<AnnouncementDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList(),
)

@Serializable
data class DeltaSyncResponseData(
    val since: String? = null,
    val server_time: String? = null,
    val entities: DeltaSyncEntitiesDto = DeltaSyncEntitiesDto(),
    val sync_timestamp: String? = null,
    val changes: JsonElement? = null,
    val deletions: JsonElement? = null,
) {
    val effectiveSyncTimestamp: String?
        get() = server_time ?: sync_timestamp
}

@Serializable
data class UpdateServiceRequestStatusBody(
    val status: String,
    val staff_note: String? = null,
)

@Serializable
data class UpdateComplaintStatusBody(
    val status: String,
    val resolution_note: String? = null,
)

@Serializable
data class UpdateTicketStatusBody(
    val status: String,
)

@Serializable
data class RateSupportTicketBody(
    val rating: Int,
    val feedback: String? = null,
)

@Serializable
data class FaqHelpfulBody(
    val is_helpful: Boolean = true,
)

@Serializable
data class FaqHelpfulResponseDto(
    val helpful_count: Int = 0,
    val not_helpful_count: Int = 0,
)

@Serializable
data class UpdateRolePermissionsRequest(
    val permission_ids: List<String>,
)

@Serializable
data class DeleteNotificationResponseDto(
    val deleted: Boolean = true,
    val id: String? = null,
)


// ---------------------------------------------------------------------------
// Student Personal Dossier, Staff Document Archive & Observability (2026-11-29)
// ---------------------------------------------------------------------------

@Serializable
data class StudentPersonalDetailsDto(
    val id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val national_id: String? = null,
    val passport_number: String? = null,
    val date_of_birth: String? = null,
    val gender: String? = null,
    val nationality: String? = null,
    val governorate: String? = null,
    val city: String? = null,
    val address: String? = null,
    val housing_type: String? = null,
    val emergency_contact_name: String? = null,
    val emergency_contact_relation: String? = null,
    val emergency_contact_phone: String? = null,
    val blood_type: String? = null,
    val medical_notes: String? = null,
    val accessibility_needs: String? = null,
    val previous_school: String? = null,
    val graduation_year: Int? = null,
    val high_school_score: FlexibleDouble? = null,
    val scholarship_type: String? = null,
    val military_status: String? = null,
    val military_education_status: String? = null,
    val military_education_batch: String? = null,
    val military_education_grade: String? = null,
    val military_education_certificate_number: String? = null,
    val military_education_completed_at: String? = null,
)

@Serializable
data class UpsertStudentPersonalDetailsRequest(
    val national_id: String? = null,
    val passport_number: String? = null,
    val date_of_birth: String? = null,
    val gender: String? = null,
    val nationality: String? = null,
    val governorate: String? = null,
    val city: String? = null,
    val address: String? = null,
    val housing_type: String? = null,
    val emergency_contact_name: String? = null,
    val emergency_contact_relation: String? = null,
    val emergency_contact_phone: String? = null,
    val blood_type: String? = null,
    val medical_notes: String? = null,
    val accessibility_needs: String? = null,
    val previous_school: String? = null,
    val graduation_year: Int? = null,
    val high_school_score: Double? = null,
    val scholarship_type: String? = null,
    val military_status: String? = null,
    val military_education_status: String? = null,
    val military_education_batch: String? = null,
    val military_education_grade: String? = null,
    val military_education_certificate_number: String? = null,
    val military_education_completed_at: String? = null,
)

@Serializable
data class StudentDocumentDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val student_id: FlexibleId? = null,
    val document_type: String = "",
    val title: String = "",
    val mime_type: String? = null,
    val file_size: Long? = null,
    val status: String = "pending",
    val verified_at: String? = null,
    val expires_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class UpdateStudentDocumentStatusRequest(
    val status: String,
    val notes: String? = null,
)

@Serializable
data class OutboxDeadLetterDto(
    val id: FlexibleId? = null,
    val event_type: String = "",
    val aggregate_type: String? = null,
    val aggregate_id: FlexibleId? = null,
    val attempts: Int = 0,
    val last_error: String? = null,
    val created_at: String? = null,
)

@Serializable
data class SecurityIncidentDto(
    val id: FlexibleId? = null,
    val type: String = "",
    val severity: String = "medium",
    val summary: String? = null,
    val ip_address: String? = null,
    val status: String = "open",
    val created_at: String? = null,
)
