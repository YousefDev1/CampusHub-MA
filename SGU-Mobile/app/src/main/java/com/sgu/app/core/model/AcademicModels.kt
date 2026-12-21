package com.sgu.app.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class GradeStatus(
    val labelEn: String,
    val labelAr: String
) {
    DRAFT("Draft", "Draft"),
    SUBMITTED("Submitted", "Submitted"),
    APPROVED("Approved", "Approved"),
    PUBLISHED("Published", "Published")
}

@Immutable
@Serializable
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
    val departmentId: String = "",
    val facultyId: String = "",
    val facultyCode: String = "",
    val facultyNameEn: String = "",
    val facultyNameAr: String = "",
    val isArchived: Boolean = false
)

@Serializable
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

@Serializable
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
    val enrolledAt: String,
    val hasGrades: Boolean = false
)

@Immutable
@Serializable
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
    val courseworkScore: Double = 0.0,
    val finalScore: Double = 0.0,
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

@Serializable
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

@Immutable
@Serializable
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
@Serializable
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
    val facultyId: String = "",
    val facultyNameEn: String = "",
    val roomId: String = "",
    val instructorId: String = "",
    val sectionId: String = "",
)

@Serializable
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
