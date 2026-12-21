package com.sgu.app.core.network

import kotlinx.serialization.*
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.*

// ---------------------------------------------------------------------------
// Directory Users, RBAC, ServicesSupport, Search, Organization & Platform
// ---------------------------------------------------------------------------

@Serializable
data class DirectoryUserDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val user_code: String? = null,
    val university_id: String? = null,
    val student_id: FlexibleId? = null,
    val student_numeric_id: FlexibleId? = null,
    val faculty_id: FlexibleId? = null,
    val faculty_name: String? = null,
    val department_id: FlexibleId? = null,
    val department_name: String? = null,
    val employee_id: FlexibleId? = null,
    val employee_number: String? = null,
    val employee_title: String? = null,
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
    val roles: List<AuthRoleDto> = emptyList(),
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateUserRequest(
    val name: String,
    val email: String,
    val password: String,
    val name_ar: String? = null,
    val phone: String? = null,
    val role_slug: String? = null,
    val status: String? = null,
)

@Serializable
data class UpdateUserRequest(
    val name: String? = null,
    val name_ar: String? = null,
    val phone: String? = null,
    val status: String? = null,
)

@Serializable
data class AssignRoleRequest(
    val role_slug: String,
)

@Serializable
data class FacultyDto(
    val id: FlexibleId,
    val institution_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
)

@Serializable
data class DepartmentDto(
    val id: FlexibleId,
    val institution_id: FlexibleId? = null,
    val faculty_id: FlexibleId? = null,
    val name: String = "",
    val code: String = "",
    val head_name: String? = null,
)

@Serializable
data class RoomDto(
    val id: FlexibleId,
    val building: String? = null,
    val code: String = "",
    val capacity: Int = 0,
    val room_type: String? = null,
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
data class AnalyticsDto(
    val total_users: Int = 0,
    val total_courses: Int = 0,
    val total_enrollments: Int = 0,
    val announcements_published: Int = 0,
    val events_total: Int = 0,
    val system_timestamp: String? = null,
)

@Serializable
data class RoleDashboardDto(
    val institution_id: FlexibleId? = null,
)

@Serializable
data class DeleteNotificationResponseDto(
    val deleted: Boolean = true,
)
