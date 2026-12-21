package com.sgu.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

// ---------------------------------------------------------------------------
// Academic Core (`/courses`, `/offerings`, `/materials`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
// ---------------------------------------------------------------------------

@Serializable
data class CourseDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val department_id: FlexibleId? = null,
    val department_name: String? = null,
    val faculty_id: FlexibleId? = null,
    val faculty_code: String? = null,
    val faculty_name: String? = null,
    val primary_offering_id: FlexibleId? = null,
    val code: String = "",
    val title: String = "",
    val credits: FlexibleDouble = 0.0,
    val is_active: Boolean = true,
    val is_archived: Boolean = false,
    val deleted_at: String? = null,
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
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateCourseRequest(
    val department_id: String? = null,
    val institution_id: String? = null,
    val code: String,
    val title: String,
    val credits: Double = 0.0,
    val is_active: Boolean = true,
)

@Serializable
data class UpdateCourseRequest(
    val department_id: String? = null,
    val code: String? = null,
    val title: String? = null,
    val credits: Double? = null,
    val is_active: Boolean? = null,
)

@Serializable
data class CourseMaterialDto(
    val id: FlexibleId,
    val course_offering_id: FlexibleId? = null,
    val media_file_id: FlexibleId? = null,
    val file_name: String? = null,
    val mime_type: String? = null,
    val size_bytes: Long? = null,
    val title: String = "",
    val is_published: Boolean = true,
    val download_url: String? = null,
    val external_url: String? = null,
    val created_at: String? = null,
)

@Serializable
data class MaterialDownloadResponseDto(
    val download_url: String = "",
)

@Serializable
data class CreateCourseMaterialRequest(
    val title: String,
    val course_offering_id: String,
    val media_file_id: String? = null,
    val external_url: String? = null,
    val is_published: Boolean = true,
)

@Serializable
data class EnrollmentDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val student_name: String? = null,
    val student_name_ar: String? = null,
    val student_number: String? = null,
    val course_offering_id: FlexibleId? = null,
    val course_id: FlexibleId? = null,
    val course_code: String? = null,
    val course_name: String? = null,
    val course_section_id: FlexibleId? = null,
    val status: String? = null,
    val has_grades: Boolean = false,
    val enrolled_at: String? = null,
    val created_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateEnrollmentRequest(
    val institution_id: String? = null,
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
    val course_id: FlexibleId? = null,
    val room_id: FlexibleId? = null,
    val department_id: FlexibleId? = null,
    val department_name: String? = null,
    val faculty_id: FlexibleId? = null,
    val faculty_code: String? = null,
    val faculty_name: String? = null,
    val day_of_week: Int? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
    val course_code: String? = null,
    val course_title: String? = null,
    val instructor_employee_id: FlexibleId? = null,
    val instructor_user_id: FlexibleId? = null,
    val instructor_name: String? = null,
    val room_code: String? = null,
    val building: String? = null,
    val room: JsonElement? = null,
    val instructor: JsonElement? = null,
    val title: String? = null,
)

@Serializable
data class CreateTimetableSlotRequest(
    val course_id: String,
    val room_id: String,
    val instructor_id: String? = null,
    val day_of_week: Int,
    val starts_at: String,
    val ends_at: String,
)

@Serializable
data class UpdateTimetableSlotRequest(
    val course_id: String? = null,
    val room_id: String? = null,
    val instructor_id: String? = null,
    val day_of_week: Int? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
)

// ---------------------------------------------------------------------------
// Academic Operations (`/attendance`, `/grades`, `/assignments`)
// ---------------------------------------------------------------------------

@Serializable
data class GradeDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val enrollment_id: FlexibleId? = null,
    val course_offering_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val course_code: String? = null,
    val course_name: String? = null,
    val student_name: String? = null,
    val student_name_ar: String? = null,
    val student_number: String? = null,
    val term_name: String? = null,
    val component_type: String? = null,
    val coursework_score: NullableFlexibleDouble = null,
    val final_score: NullableFlexibleDouble = null,
    val numeric_score: NullableFlexibleDouble = null,
    val total_score: NullableFlexibleDouble = null,
    val max_score: NullableFlexibleDouble = null,
    val weight: NullableFlexibleDouble = null,
    val weight_percentage: NullableFlexibleDouble = null,
    val letter_grade: String? = null,
    val grade_points: NullableFlexibleDouble = null,
    val status: String? = null,
    val reason: String? = null,
    val feedback: String? = null,
    val published_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class CreateGradeRequest(
    val enrollment_id: String? = null,
    val course_offering_id: String,
    val student_id: String,
    val coursework_score: Double? = null,
    val final_score: Double? = null,
    val numeric_score: Double? = null,
    val letter_grade: String? = null,
    val grade_points: Double? = null,
    val component_type: String? = null,
    val status: String = "draft",
)

@Serializable
data class UpdateGradeRequest(
    val coursework_score: Double? = null,
    val final_score: Double? = null,
    val numeric_score: Double? = null,
    val total_score: Double? = null,
    val letter_grade: String? = null,
    val grade_points: Double? = null,
    val status: String? = null,
)

@Serializable
data class CourseRosterEntryDto(
    val student_id: FlexibleId? = null,
    val university_id: String? = null,
    val student_number: String? = null,
    val name: String = "",
    val name_ar: String? = null,
    val email: String? = null,
    val enrollment_id: FlexibleId? = null,
    val section_code: String? = null,
    val status: String? = null,
) {
    val effectiveStudentId: String
        get() = student_id?.takeIf { it.isNotBlank() }
            ?: university_id?.takeIf { it.isNotBlank() }
            ?: student_number.orEmpty()
    val effectiveEnrollmentId: String get() = enrollment_id.orEmpty()
}

