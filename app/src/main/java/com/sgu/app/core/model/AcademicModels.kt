package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

enum class GradeStatus(
    val labelEn: String,
    val labelAr: String
) {
    DRAFT("Draft", "مسودة"),
    SUBMITTED("Submitted", "مُرسل"),
    APPROVED("Approved", "مُعتمد"),
    PUBLISHED("Published", "منشور")
}

enum class AssignmentStatus(
    val labelEn: String,
    val labelAr: String
) {
    PENDING("Pending", "قيد الانتظار"),
    SUBMITTED("Submitted", "تم التسليم"),
    GRADED("Graded", "تم التقييم"),
    LATE("Late", "متأخر")
}

enum class AttendanceStatus(
    val labelEn: String,
    val labelAr: String
) {
    PRESENT("Present", "حاضر"),
    ABSENT("Absent", "غائب"),
    EXCUSED("Excused", "بعذر"),
    LATE("Late", "متأخر")
}

enum class ExcuseStatus(
    val labelEn: String,
    val labelAr: String
) {
    PENDING("Pending", "قيد الانتظار"),
    APPROVED("Approved", "مقبول"),
    REJECTED("Rejected", "مرفوض")
}

@Immutable
data class AttendanceExcuse(
    val id: String,
    val attendanceRecordId: String,
    val studentId: String,
    val studentNameEn: String,
    val studentNameAr: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val sessionDate: String,
    val reason: String,
    val status: ExcuseStatus,
    val attachmentMediaId: String? = null,
    val reviewNote: String? = null,
    val submittedAt: String = "",
    val reviewedAt: String? = null,
)

@Immutable
data class Course(
    val id: String,
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val credits: Int,
    val instructorEn: String,
    val instructorAr: String,
    val departmentEn: String,
    val departmentAr: String,
    val semesterEn: String,
    val semesterAr: String,
    val enrolledCount: Int,
    val capacity: Int,
    val progress: Float,
    val descriptionEn: String = "",
    val descriptionAr: String = "",
    val scheduleSummaryEn: String = "",
    val scheduleSummaryAr: String = "",
    val room: String = "",
    val syllabusOverviewEn: String = "",
    val syllabusOverviewAr: String = "",
    val isEnrolled: Boolean = false,
    val offeringId: String = "",
    val prerequisiteCodes: List<String> = emptyList(),
    val numericId: String = "",
    val institutionNumericId: String = "",
    val departmentNumericId: String = ""
)

data class CourseMaterial(
    val id: String,
    val courseId: String,
    val titleEn: String,
    val titleAr: String,
    val typeEn: String,
    val typeAr: String,
    val fileSize: String,
    val uploadedAt: String,
    val uploadedByEn: String,
    val uploadedByAr: String,
    val weekNumber: Int,
    val isDownloaded: Boolean = false,
    val downloadUrl: String = "",
    val mediaFileId: String = "",
    val courseOfferingId: String = ""
)

data class CourseStudent(
    val id: String,
    val universityId: String,
    val nameEn: String,
    val nameAr: String,
    val email: String,
    val avatarInitials: String,
    val attendanceRate: Int,
    val currentScore: Double,
    val attendanceStatus: AttendanceStatus = AttendanceStatus.PRESENT,
    val courseId: String = ""
)

data class EnrollmentRecord(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val studentId: String,
    val studentNameEn: String,
    val studentNameAr: String,
    val semesterEn: String,
    val semesterAr: String,
    val credits: Int,
    val statusEn: String,
    val statusAr: String,
    val enrolledAt: String
)

data class Assignment(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val titleEn: String,
    val titleAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val dueDate: String,
    val status: AssignmentStatus,
    val maxScore: Int,
    val submittedScore: Int? = null,
    val submissionNote: String? = null,
    val attachmentName: String? = null,
    val feedbackEn: String? = null,
    val feedbackAr: String? = null,
    val submittedAt: String? = null
)

@Immutable
data class GradeItem(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val assessmentNameEn: String,
    val assessmentNameAr: String,
    val score: Double,
    val maxScore: Double,
    val weightPercentage: Int,
    val letterGrade: String,
    val status: GradeStatus,
    val semesterEn: String,
    val semesterAr: String,
    val updatedAt: String,
    val studentId: String = "",
    val studentNameEn: String = "",
    val studentNameAr: String = "",
    val feedbackEn: String? = null,
    val feedbackAr: String? = null,
    val approvedByEn: String? = null,
    val approvedByAr: String? = null
)

data class TranscriptEntry(
    val id: String,
    val semesterEn: String,
    val semesterAr: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val credits: Int,
    val letterGrade: String,
    val gradePoints: Double,
    val semesterGpa: Double
)

data class InstructorFeedback(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val assessmentTitleEn: String,
    val assessmentTitleAr: String,
    val instructorEn: String,
    val instructorAr: String,
    val commentEn: String,
    val commentAr: String,
    val scoreLabel: String,
    val timestamp: String
)

@Immutable
data class StudentGradeRow(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val studentId: String,
    val studentNameEn: String,
    val studentNameAr: String,
    val assessmentNameEn: String,
    val assessmentNameAr: String,
    val midtermScore: Double,
    val courseworkScore: Double,
    val finalScore: Double,
    val totalScore: Double,
    val maxScore: Double = 100.0,
    val letterGrade: String,
    val status: GradeStatus,
    val lastModifiedByEn: String,
    val lastModifiedByAr: String,
    val updatedAt: String
)

@Immutable
data class TimetableEntry(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val dayOfWeekEn: String,
    val dayOfWeekAr: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val buildingEn: String,
    val buildingAr: String,
    val typeEn: String,
    val typeAr: String,
    val instructorEn: String,
    val instructorAr: String,
    val dayIndex: Int = 0,
    val colorTag: String = "navy",
    val offeringId: String = "",
)

data class RoomBuildingInfo(
    val id: String,
    val roomCode: String,
    val buildingEn: String,
    val buildingAr: String,
    val floorEn: String,
    val floorAr: String,
    val capacity: Int,
    val typeEn: String,
    val typeAr: String,
    val facilitiesEn: List<String>,
    val facilitiesAr: List<String>,
    val directionsEn: String,
    val directionsAr: String
)

data class ExamItem(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val examTypeEn: String,
    val examTypeAr: String,
    val date: String,
    val time: String,
    val durationMinutes: Int,
    val hall: String,
    val seatNumber: String,
    val buildingEn: String = "",
    val buildingAr: String = "",
    val instructionsEn: String = "",
    val instructionsAr: String = "",
    val reminderEnabled: Boolean = false
)

data class ExamNotification(
    val id: String,
    val examId: String,
    val courseCode: String,
    val titleEn: String,
    val titleAr: String,
    val messageEn: String,
    val messageAr: String,
    val timestamp: String,
    val isUrgent: Boolean = false,
    val isRead: Boolean = false
)

data class AttendanceRecord(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val date: String,
    val status: AttendanceStatus,
    val attendedSessions: Int,
    val totalSessions: Int,
    val studentId: String = "",
    val studentNameEn: String = "",
    val studentNameAr: String = "",
    val sessionTitleEn: String = "",
    val sessionTitleAr: String = "",
    val classSessionId: String = ""
)
