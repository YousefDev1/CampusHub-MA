package com.example.sgumobile.network

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Shared lenient [Json] instance configured for the live Campus Hub backend.
 */
val campusApiJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
}

/**
 * Decodes either a JSON string (ULID) or a JSON number (internal auto-increment ID) as a [String].
 * Necessary because live endpoints sometimes emit integer FKs alongside ULID `id` fields.
 */
object FlexibleIdSerializer : KSerializer<String> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleId", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: String) {
        encoder.encodeString(value)
    }

    override fun deserialize(decoder: Decoder): String {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeString()
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull) return ""
        return (element as? JsonPrimitive)?.contentOrNull ?: ""
    }
}

typealias FlexibleId = @Serializable(with = FlexibleIdSerializer::class) String

// ---------------------------------------------------------------------------
// Envelopes, Pagination & Errors
// ---------------------------------------------------------------------------

@Serializable
data class ApiResponse<T>(
    val data: T,
    val meta: ApiMeta? = null,
)

@Serializable
data class PaginatedApiResponse<T>(
    val data: List<T> = emptyList(),
    val links: ApiLinks? = null,
    val meta: ApiMeta? = null,
) {
    /**
     * Normalizes both custom `meta.pagination` and Laravel default `meta.{current_page, ...}`.
     */
    fun effectivePagination(): ApiPagination {
        meta?.pagination?.let { return it }
        return ApiPagination(
            current_page = meta?.current_page ?: 1,
            per_page = meta?.per_page ?: data.size.coerceAtLeast(1),
            total = meta?.total ?: data.size,
            last_page = meta?.last_page ?: 1,
        )
    }
}

@Serializable
data class ApiLinks(
    val first: String? = null,
    val last: String? = null,
    val prev: String? = null,
    val next: String? = null,
)

@Serializable
data class LaravelMetaLink(
    val url: String? = null,
    val label: String? = null,
    val active: Boolean = false,
)

@Serializable
data class ApiMeta(
    val request_id: String? = null,
    val timestamp: String? = null,
    val pagination: ApiPagination? = null,
    // Laravel default pagination meta fields
    val current_page: Int? = null,
    val from: Int? = null,
    val last_page: Int? = null,
    val links: List<LaravelMetaLink> = emptyList(),
    val path: String? = null,
    val per_page: Int? = null,
    val to: Int? = null,
    val total: Int? = null,
)

@Serializable
data class ApiPagination(
    val current_page: Int = 1,
    val per_page: Int = 20,
    val total: Int = 0,
    val last_page: Int = 1,
)

@Serializable
data class ApiErrorResponse(
    val error: ApiErrorDetail? = null,
    val message: String? = null,
)

@Serializable
data class ApiErrorDetail(
    val code: String = "UNKNOWN_ERROR",
    val message: String = "An unexpected error occurred.",
    val details: JsonObject? = null,
    val request_id: String? = null,
)

// ---------------------------------------------------------------------------
// Auth (`/auth/*`)
// ---------------------------------------------------------------------------

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    val device_id: String,
    val device_name: String,
)

@Serializable
data class RefreshRequest(
    val refresh_token: String,
)

@Serializable
data class LogoutRequest(
    val refresh_token: String,
)

@Serializable
data class AuthLoginUserDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val name: String,
    val email: String,
    val phone: String? = null,
    val status: String? = null,
    val institution_id: FlexibleId? = null,
    val last_login_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class LoginResponseData(
    val user: AuthLoginUserDto,
    val access_token: String,
    val refresh_token: String,
    val token_type: String = "Bearer",
    val expires_in: Int = 900,
)

@Serializable
data class RefreshResponseData(
    val access_token: String,
    val refresh_token: String,
    val token_type: String = "Bearer",
    val expires_in: Int = 900,
)

@Serializable
data class InstitutionDto(
    val id: FlexibleId,
    val name: String,
    val code: String? = null,
    val status: String? = null,
    val timezone: String? = null,
    val default_locale: String? = null,
    val settings: JsonObject? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
)

@Serializable
data class AuthRoleDto(
    val id: FlexibleId,
    val slug: String,
    val name: String,
    val scope_level: String? = null,
    val is_system: Boolean = false,
)

@Serializable
data class AuthMeDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val name: String,
    val email: String,
    val phone: String? = null,
    val status: String? = null,
    val institution: InstitutionDto? = null,
    val roles: List<AuthRoleDto> = emptyList(),
    val last_login_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

// ---------------------------------------------------------------------------
// Devices (`/devices`)
// ---------------------------------------------------------------------------

@Serializable
data class DeviceDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val device_uuid: String? = null,
    val platform: String? = null,
    val device_name: String? = null,
    val push_token: String? = null,
    val last_active_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class RegisterDeviceRequest(
    val device_uuid: String,
    val platform: String = "android",
    val push_token: String,
)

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
    val created_at: String? = null,
    val data_json: JsonObject? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

@Serializable
data class NotificationPreferencesRequest(
    val channel: String,
    val category: String,
    val is_enabled: Boolean,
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
    val body: String = "",
    val priority: String? = null,
    val status: String? = null,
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
    val created_at: String? = null,
) {
    val effectiveId: String? get() = public_id ?: id
}

// ---------------------------------------------------------------------------
// Academic Core (`/courses`, `/offerings`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
// ---------------------------------------------------------------------------

@Serializable
data class CourseDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val department_id: FlexibleId? = null,
    val code: String = "",
    val title: String = "",
    val credits: Int = 0,
    val is_active: Boolean = true,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CourseOfferingDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val course_id: FlexibleId? = null,
    val term_id: FlexibleId? = null,
    val capacity: Int = 0,
    val enrolled_count: Int = 0,
    val status: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class EnrollmentDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val course_offering_id: FlexibleId? = null,
    val course_section_id: FlexibleId? = null,
    val status: String? = null,
    val enrolled_at: String? = null,
    val dropped_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateEnrollmentRequest(
    val institution_id: String,
    val student_id: String,
    val course_offering_id: String,
    val course_section_id: String? = null,
)

@Serializable
data class ClassSessionDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val course_offering_id: FlexibleId? = null,
    val course_section_id: FlexibleId? = null,
    val day_of_week: Int? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
    val room: JsonElement? = null,
    val instructor: JsonElement? = null,
    val title: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
)

@Serializable
data class ExamSessionDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val course_offering_id: FlexibleId? = null,
    val exam_type: String? = null,
    val title: String? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
    val room: JsonElement? = null,
    val seat_number: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
)

// ---------------------------------------------------------------------------
// Academic Operations (`/attendance`, `/grades`, `/assignments`)
// ---------------------------------------------------------------------------

@Serializable
data class AttendanceRecordDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val enrollment_id: FlexibleId? = null,
    val class_session_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val status: String? = null,
    val present_count: Int? = null,
    val absent_count: Int? = null,
    val absence_rate: Double? = null,
    val recorded_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class AttendanceExcuseRequest(
    val attendance_record_id: String? = null,
    val reason: String,
    val media_public_id: String? = null,
)

@Serializable
data class GradeDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val enrollment_id: FlexibleId? = null,
    val course_offering_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val grading_scheme_id: FlexibleId? = null,
    val numeric_score: Double? = null,
    val total_score: Double? = null,
    val letter_grade: String? = null,
    val grade_points: Double? = null,
    val gpa: Double? = null,
    val status: String? = null,
    val published_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class AssignmentDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val course_offering_id: FlexibleId? = null,
    val title: String = "",
    val description: String? = null,
    val due_at: String? = null,
    val max_score: Double? = null,
    val status: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
)

@Serializable
data class SubmitAssignmentRequest(
    val student_id: String,
    val media_public_id: String? = null,
    val notes: String? = null,
)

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
    val book_copy_id: String? = null,
)

@Serializable
data class LibraryLoanDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val book_copy_id: FlexibleId? = null,
    val status: String? = null,
    val due_at: String? = null,
    val borrowed_at: String? = null,
)

@Serializable
data class CommunityPostDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val group_id: FlexibleId? = null,
    val author_id: FlexibleId? = null,
    val content: String? = null,
    val visibility: String? = null,
    val likes_count: Int = 0,
    val comments_count: Int = 0,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateCommunityPostRequest(
    val content: String,
    val group_id: String? = null,
    val visibility: String = "public",
    val media_public_id: String? = null,
)

@Serializable
data class ChatMessageDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val conversation_id: FlexibleId? = null,
    val sender_id: FlexibleId? = null,
    val body: String = "",
    val content: String? = null,
    val read_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class SendMessageRequest(
    val body: String,
    val media_public_id: String? = null,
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
    val total_amount: Double? = null,
    val paid_amount: Double? = null,
    val total_amount_cents: Long? = null,
    val paid_amount_cents: Long? = null,
    val currency: String? = null,
    val status: String? = null,
    val due_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveTotalAmount: Double
        get() = total_amount ?: ((total_amount_cents ?: 0L) / 100.0)
    val effectivePaidAmount: Double
        get() = paid_amount ?: ((paid_amount_cents ?: 0L) / 100.0)
}

@Serializable
data class CreatePaymentIntentRequest(
    val assessment_id: String,
    val amount: Double,
    val currency: String = "EGP",
)

@Serializable
data class PaymentIntentDto(
    val id: FlexibleId? = null,
    val payment_intent_public_id: String? = null,
    val client_secret: String = "",
    val amount: Double = 0.0,
    val currency: String = "EGP",
    val status: String = "",
)

// ---------------------------------------------------------------------------
// Cloudflare R2 Media (`/media/*`)
// ---------------------------------------------------------------------------

@Serializable
data class MediaUploadInitRequest(
    val filename: String,
    val mime_type: String,
    val size_bytes: Long,
    val category: String,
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
    val media_id: String,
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

// ---------------------------------------------------------------------------
// Directory Users, ServicesSupport & Organization
// ---------------------------------------------------------------------------

@Serializable
data class DirectoryUserDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val status: String? = null,
    val roles: List<AuthRoleDto> = emptyList(),
    val last_login_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class SupportTicketDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val category: String? = null,
    val subject: String = "",
    val description: String? = null,
    val status: String? = null,
    val priority: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateSupportTicketRequest(
    val category: String,
    val subject: String,
    val description: String,
    val priority: String? = null,
)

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
data class ServiceRequestDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val service_catalogue_id: FlexibleId? = null,
    val title: String? = null,
    val status: String? = null,
    val notes: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateServiceRequestBody(
    val service_catalogue_id: String,
    val notes: String? = null,
)

@Serializable
data class FacultyDto(
    val id: FlexibleId,
    val name: String = "",
    val code: String = "",
    val is_active: Boolean = true,
)

@Serializable
data class DepartmentDto(
    val id: FlexibleId,
    val faculty_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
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
    val total_credits: Double? = null,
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
    val action: String? = null,
    val actor_name: String? = null,
    val actor_role: String? = null,
    val target: String? = null,
    val ip_address: String? = null,
    val severity: String? = null,
    val created_at: String? = null,
)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val university_id: String? = null,
    val faculty_id: String? = null,
    val department_id: String? = null,
)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class VerifyOtpRequest(val email: String, val otp: String)

@Serializable
data class ResetPasswordRequest(val email: String, val otp: String, val password: String)

@Serializable
data class UpdateProfileRequest(
    val name: String,
    val name_ar: String? = null,
    val phone: String? = null,
    val bio: String? = null,
    val bio_ar: String? = null,
    val avatar_media_id: String? = null,
)

@Serializable
data class ChangePasswordRequest(
    val current_password: String,
    val new_password: String,
)

@Serializable
data class CreateAnnouncementRequest(
    val title: String,
    val body: String,
    val priority: String = "normal",
    val scope: String = "university",
    val course_id: String? = null,
)

@Serializable
data class CreateAttendanceRequest(
    val class_session_id: String,
    val student_id: String,
    val status: String,
)

@Serializable
data class CreateGradeRequest(
    val enrollment_id: String,
    val course_offering_id: String,
    val student_id: String,
    val numeric_score: Double,
    val letter_grade: String? = null,
)

@Serializable
data class CreateUserRequest(
    val name: String,
    val email: String,
    val password: String,
    val role: String? = null,
    val institution_id: String? = null,
)

@Serializable
data class CreateFacultyRequest(
    val institution_id: String,
    val name: String,
    val code: String,
)

@Serializable
data class CreateDepartmentRequest(
    val institution_id: String,
    val faculty_id: String,
    val name: String,
    val code: String,
)

@Serializable
data class CreateCourseRequest(
    val institution_id: String,
    val department_id: String,
    val code: String,
    val title: String,
    val credits: Int,
)

@Serializable
data class ConversationDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val title: String? = null,
    val participant_id: FlexibleId? = null,
    val participant_name: String? = null,
    val participant_role: String? = null,
    val last_message: String? = null,
    val unread_count: Int = 0,
    val is_group: Boolean = false,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateConversationRequest(
    val participant_id: String,
    val initial_message: String? = null,
)

@Serializable
data class ReplySupportTicketRequest(val message: String)

@Serializable
data class UpdateStatusRequest(val status: String, val note: String? = null)

@Serializable
data class RateTicketRequest(val rating: Int, val feedback: String? = null)

@Serializable
data class CreatePostCommentRequest(val body: String)

@Serializable
data class EventFeedbackRequest(val rating: Int, val comment: String)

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
    // Documented fallback fields
    val sync_timestamp: String? = null,
    val changes: JsonObject? = null,
    val deletions: JsonObject? = null,
) {
    val effectiveSyncTimestamp: String?
        get() = server_time ?: sync_timestamp
}
