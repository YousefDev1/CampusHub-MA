package com.sgu.app.core.network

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
data class EventRegistrationDto(
    val id: FlexibleId? = null,
    val event_id: FlexibleId? = null,
    val status: String? = null,
    val position: Int? = null,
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
data class UserBlockDto(
    val id: FlexibleId? = null,
    val user_id: FlexibleId? = null,
    val name: String = "",
    val email: String? = null,
    val blocked_at: String? = null,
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

