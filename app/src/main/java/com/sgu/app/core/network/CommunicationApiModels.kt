package com.sgu.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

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
data class AnnouncementDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val author_id: FlexibleId? = null,
    val author_name: String? = null,
    val author_name_ar: String? = null,
    val title: String = "",
    val title_ar: String? = null,
    val body: String = "",
    val body_ar: String? = null,
    val scope: String? = null,
    val course_offering_id: FlexibleId? = null,
    val course_code: String? = null,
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
    val priority: String? = null,
    val title_ar: String? = null,
    val body_ar: String? = null,
    val scope: String? = null,
    val course_offering_id: String? = null,
    val faculty_id: String? = null,
    val department_id: String? = null,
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
)

@Serializable
data class CreateEventRequest(
    val title: String,
    val description: String? = null,
    val location: String? = null,
    val starts_at: String,
    val ends_at: String? = null,
    val capacity: Int? = null,
)

@Serializable
data class UpdateEventRequest(
    val title: String? = null,
    val description: String? = null,
    val location: String? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
    val capacity: Int? = null,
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
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class EventRegistrationDto(
    val id: FlexibleId? = null,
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
) {
    val effectiveMediaId: String get() = media_public_id ?: id.orEmpty()
}

@Serializable
data class MediaDownloadUrlDto(
    val download_url: String = "",
)

