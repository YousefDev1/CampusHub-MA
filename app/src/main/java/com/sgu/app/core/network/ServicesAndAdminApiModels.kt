package com.sgu.app.core.network

import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject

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
    val assigned_to: FlexibleId? = null,
    val assigned_to_name: String? = null,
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
    val id: FlexibleId = "",
    val key: String = "",
    val value: JsonElement? = null,
    val value_json: JsonElement? = null,
    val is_public: Boolean = false,
    val updated_at: String? = null,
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

object PhpDeltaSyncEntitiesSerializer : KSerializer<DeltaSyncEntitiesDto> {
    private val delegate = DeltaSyncEntitiesDto.serializer()
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: DeltaSyncEntitiesDto) {
        encoder.encodeSerializableValue(delegate, value)
    }

    override fun deserialize(decoder: Decoder): DeltaSyncEntitiesDto {
        val jsonDecoder = decoder as? JsonDecoder ?: return decoder.decodeSerializableValue(delegate)
        val element = jsonDecoder.decodeJsonElement()
        if (element is JsonNull || element is JsonArray) return DeltaSyncEntitiesDto()
        return jsonDecoder.json.decodeFromJsonElement(delegate, element)
    }
}

@Serializable
data class DeltaSyncResponseData(
    val since: String? = null,
    val server_time: String? = null,
    @Serializable(with = PhpDeltaSyncEntitiesSerializer::class)
    val entities: DeltaSyncEntitiesDto = DeltaSyncEntitiesDto(),
    val sync_timestamp: String? = null,
    val changes: JsonElement? = null,
    val deletions: JsonElement? = null,
) {
    val effectiveSyncTimestamp: String?
        get() = server_time ?: sync_timestamp
}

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
