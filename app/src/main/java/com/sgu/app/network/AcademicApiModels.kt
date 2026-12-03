package com.sgu.app.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// ---------------------------------------------------------------------------
// Academic Core (`/courses`, `/offerings`, `/materials`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
// ---------------------------------------------------------------------------

@Serializable
data class CourseDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val institution_id: FlexibleId? = null,
    val department_id: FlexibleId? = null,
    val code: String = "",
    val title: String = "",
    val credits: FlexibleDouble = 0.0,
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
data class CourseMaterialDto(
    val id: FlexibleId,
    val course_offering_id: FlexibleId? = null,
    val media_file_id: FlexibleId? = null,
    val title: String = "",
    val is_published: Boolean = true,
    val download_url: String? = null,
    val file_name: String? = null,
    val mime_type: String? = null,
    val size_bytes: Long? = null,
    val download_endpoint: String? = null,
    val created_at: String? = null,
)

@Serializable
data class CreateCourseMaterialRequest(
    val title: String,
    val course_offering_id: String? = null,
    val media_file_id: String? = null,
    val is_published: Boolean = true,
)

@Serializable
data class MaterialDownloadResponseDto(
    val id: FlexibleId? = null,
    val title: String = "",
    val download_url: String = "",
)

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
    val institution_id: FlexibleId? = null,
    val course_offering_id: FlexibleId? = null,
    val course_section_id: FlexibleId? = null,
    val room_id: FlexibleId? = null,
    val instructor_employee_id: FlexibleId? = null,
    val day_of_week: Int? = null,
    val starts_at: String? = null,
    val ends_at: String? = null,
    val course_code: String? = null,
    val course_title: String? = null,
    val section_code: String? = null,
    val instructor_name: String? = null,
    val room_code: String? = null,
    val building: String? = null,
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
    val institution_id: FlexibleId? = null,
    val course_offering_id: FlexibleId? = null,
    val course_offering_public_id: String? = null,
    val course_code: String? = null,
    val course_title: String? = null,
    val room_id: FlexibleId? = null,
    val room_code: String? = null,
    val building: String? = null,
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
    val remarks: String? = null,
    val present_count: Int? = null,
    val absent_count: Int? = null,
    val absence_rate: Double? = null,
    val recorded_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class CreateAttendanceRequest(
    val class_session_id: String,
    val student_id: String,
    val status: String,
    val remarks: String? = null,
)

@Serializable
data class AttendanceSessionRecordInput(
    val student_id: String,
    val status: String,
    val remarks: String? = null,
)

@Serializable
data class SaveAttendanceSessionRequest(
    val class_session_id: String,
    val records: List<AttendanceSessionRecordInput>,
)

@Serializable
data class SaveAttendanceSessionResponse(
    val saved_count: Int = 0,
    val records: List<AttendanceRecordDto> = emptyList(),
)

@Serializable
data class AttendanceExcuseRequest(
    val attendance_record_id: String,
    val student_id: String? = null,
    val reason: String,
    val attachment_media_id: String? = null,
)

@Serializable
data class AttendanceExcuseDto(
    val id: FlexibleId,
    val attendance_record_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val reason: String = "",
    val attachment_media_id: FlexibleId? = null,
    val status: String? = null,
    val created_at: String? = null,
)

@Serializable
data class GradeDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val enrollment_id: FlexibleId? = null,
    val course_offering_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val grading_scheme_id: FlexibleId? = null,
    val numeric_score: FlexibleDouble? = null,
    val total_score: FlexibleDouble? = null,
    val letter_grade: String? = null,
    val grade_points: FlexibleDouble? = null,
    val gpa: FlexibleDouble? = null,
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
    val enrollment_id: String,
    val course_offering_id: String,
    val student_id: String,
    val grading_scheme_id: String? = null,
    val numeric_score: Double,
    val letter_grade: String? = null,
    val grade_points: Double? = null,
    val status: String = "draft",
    val reason: String? = null,
)

@Serializable
data class UpdateGradeRequest(
    val total_score: Double? = null,
    val numeric_score: Double? = null,
    val letter_grade: String? = null,
    val grade_points: Double? = null,
    val status: String? = null,
    val reason: String? = null,
)

@Serializable
data class BatchGradesRequest(
    val course_offering_id: String? = null,
    val grade_ids: List<String>? = null,
    val status: String = "published",
)

@Serializable
data class BatchGradesResponse(
    val updated_count: Int = 0,
    val status: String = "",
    val message: String? = null,
)

@Serializable
data class CreateGradeAmendmentRequest(
    val proposed_numeric_score: Double,
    val proposed_letter_grade: String? = null,
    val reason: String,
)

@Serializable
data class AssignmentDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val course_offering_id: FlexibleId? = null,
    val title: String = "",
    val description: String? = null,
    val due_at: String? = null,
    val max_score: FlexibleDouble? = null,
    val status: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
)

@Serializable
data class CreateAssignmentRequest(
    val course_offering_id: String,
    val title: String,
    val description: String? = null,
    val max_score: Double = 100.0,
    val weight: Double = 10.0,
    val due_at: String? = null,
    val is_published: Boolean = true,
)

@Serializable
data class SubmitAssignmentRequest(
    val student_id: String,
    val content: String? = null,
    val attachment_media_id: String? = null,
)

@Serializable
data class AssignmentSubmissionDto(
    val id: FlexibleId,
    val assignment_id: FlexibleId? = null,
    val student_id: FlexibleId? = null,
    val content: String? = null,
    val attachment_media_id: FlexibleId? = null,
    val score: FlexibleDouble? = null,
    val feedback: String? = null,
    val status: String? = null,
    val submitted_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class GradeSubmissionRequest(
    val score: Double,
    val feedback: String? = null,
)

@Serializable
data class CourseRosterAttendanceSummaryDto(
    val total_sessions: Int = 0,
    val present: Int = 0,
    val absent: Int = 0,
    val late: Int = 0,
    val excused: Int = 0,
    val attendance_rate: FlexibleDouble = 0.0,
)

@Serializable
data class CourseRosterEntryDto(
    val student_id: FlexibleId? = null,
    val university_id: String? = null,
    val student_number: String? = null,
    val name: String = "",
    val name_ar: String? = null,
    val email: String? = null,
    val avatar_media_id: String? = null,
    val enrollment_id: FlexibleId? = null,
    val section_code: String? = null,
    val status: String? = null,
    val attendance_summary: CourseRosterAttendanceSummaryDto? = null,
)

@Serializable
data class CourseSectionDto(
    val id: FlexibleId,
    val section_code: String = "",
    val capacity: Int = 0,
    val enrolled_count: Int = 0,
    val available_seats: Int = 0,
    val course_offering_id: FlexibleId? = null,
    val course_code: String? = null,
    val course_title: String? = null,
    val term_name: String? = null,
    val instructor_name: String? = null,
    val room: JsonElement? = null,
    val sessions: List<ClassSessionDto> = emptyList(),
)
