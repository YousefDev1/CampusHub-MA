package com.sgu.app.core.data

import android.util.Log
import com.sgu.app.core.model.AdminRequest
import com.sgu.app.core.model.AnalyticsSummary
import com.sgu.app.core.model.Announcement
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.model.Assignment
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.core.model.AttendanceRecord
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.SguEvent
import com.sgu.app.core.model.ChatConversation
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.ComplaintItem
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.DepartmentItem
import com.sgu.app.core.model.EnrollmentRecord
import com.sgu.app.core.model.ExamItem
import com.sgu.app.core.model.FacultyItem
import com.sgu.app.core.model.FaqItem
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.LibraryBook
import com.sgu.app.core.model.LibraryLoanHistoryItem
import com.sgu.app.core.model.NotificationItem
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.RoomBuildingInfo
import com.sgu.app.core.model.SocialPost
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.SupportMessage
import com.sgu.app.core.model.SupportTicket
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.TimelineStep
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.model.TranscriptEntry
import com.sgu.app.core.model.UniversityService
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.network.ProgramDto
import com.sgu.app.core.network.TermDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

import kotlinx.serialization.SerialName

@Serializable
internal data class CachedSnapshotPayload(
    val currentTermLabel: String = "",
    val institutionId: String = "",
    val institutionName: String = "",
    val institutionNumericId: String = "",
    val studentNumericId: String = "",
    val timetable: List<CachedTimetable> = emptyList(),
    val courses: List<CachedCourse> = emptyList(),
    val courseMaterials: List<CachedCourseMaterial> = emptyList(),
    val enrollmentRecords: List<CachedEnrollmentRecord> = emptyList(),
    val assignments: List<CachedAssignment> = emptyList(),
    val transcriptEntries: List<CachedTranscriptEntry> = emptyList(),
    val studentGradeRows: List<CachedStudentGradeRow> = emptyList(),
    val conversations: List<CachedConversation> = emptyList(),
    val chatMessages: List<CachedChatMessage> = emptyList(),
    val blockedUsers: List<CachedBlockedUser> = emptyList(),
    val notifications: List<CachedNotification> = emptyList(),
    val announcements: List<CachedAnnouncement> = emptyList(),
    val faculties: List<CachedFaculty> = emptyList(),
    val departments: List<CachedDepartment> = emptyList(),
    val departmentContacts: List<CachedDepartmentContact> = emptyList(),
    val grades: List<CachedGrade> = emptyList(),
    val exams: List<CachedExam> = emptyList(),
    val attendanceRecords: List<CachedAttendance> = emptyList(),
    val attendanceExcuses: List<CachedAttendanceExcuse> = emptyList(),
    val financeAssessments: List<CachedFinanceAssessment> = emptyList(),
    val paymentTransactions: List<CachedPaymentTransaction> = emptyList(),
    val platformPolicy: CachedPlatformPolicy? = null,
    @SerialName("campusEvents")
    val events: List<CachedEvent> = emptyList(),
    val libraryBooks: List<CachedLibraryBook> = emptyList(),
    val libraryLoanHistory: List<CachedLoanHistory> = emptyList(),
    val universityServices: List<CachedUniversityService> = emptyList(),
    val adminRequests: List<CachedAdminRequest> = emptyList(),
    val supportTickets: List<CachedSupportTicket> = emptyList(),
    val complaints: List<CachedComplaint> = emptyList(),
    val faqs: List<CachedFaq> = emptyList(),
    val socialPosts: List<CachedSocialPost> = emptyList(),
    val savedPostIds: Set<String> = emptySet(),
    val roomsAndBuildings: List<CachedRoom> = emptyList(),
    val programs: List<ProgramDto> = emptyList(),
    val terms: List<TermDto> = emptyList(),
    val analytics: CachedAnalytics? = null,
)

@Serializable
internal data class CachedTimetable(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val dayIndex: Int,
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
    val colorTag: String = "navy",
    val offeringId: String = "",
)

@Serializable
internal data class CachedCourse(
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
    val scheduleSummaryEn: String,
    val scheduleSummaryAr: String,
    val enrolledCount: Int = 0,
    val capacity: Int = 0,
    val progress: Float = 0f,
    val room: String,
    val isEnrolled: Boolean,
    val offeringId: String = "",
    val descriptionEn: String = "",
    val descriptionAr: String = "",
    val numericId: String = "",
    val institutionNumericId: String = "",
)

@Serializable
internal data class CachedEnrollmentRecord(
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
)

@Serializable
internal data class CachedAssignment(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val titleEn: String,
    val titleAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val dueDate: String,
    val status: String,
    val maxScore: Int,
    val submittedScore: Int? = null,
    val submissionNote: String? = null,
    val attachmentName: String? = null,
    val feedbackEn: String? = null,
    val feedbackAr: String? = null,
    val submittedAt: String? = null,
)

@Serializable
internal data class CachedTranscriptEntry(
    val id: String,
    val semesterEn: String,
    val semesterAr: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val credits: Int,
    val letterGrade: String,
    val gradePoints: Double,
    val semesterGpa: Double,
)

@Serializable
internal data class CachedStudentGradeRow(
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
    val status: String,
    val lastModifiedByEn: String,
    val lastModifiedByAr: String,
    val updatedAt: String,
)

@Serializable
internal data class CachedConversation(
    val id: String,
    val participantNameEn: String,
    val participantNameAr: String,
    val participantRole: String,
    val lastMessageEn: String,
    val lastMessageAr: String,
    val timestamp: String,
    val unreadCount: Int,
    val avatarInitials: String,
    val isGroup: Boolean,
    val participantId: String,
    val isOnline: Boolean = false,
    val courseCode: String? = null,
)

@Serializable
internal data class CachedChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderNameEn: String,
    val senderNameAr: String,
    val textEn: String,
    val textAr: String,
    val timestamp: String,
    val isFromMe: Boolean,
    val isRead: Boolean = true,
    val replyToMessageId: String? = null,
    val replyPreviewEn: String? = null,
    val replyPreviewAr: String? = null,
    val attachmentName: String? = null,
    val attachmentType: String? = null,
    val reactions: List<String> = emptyList(),
    val isDeleted: Boolean = false,
)

@Serializable
internal data class CachedNotification(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val bodyEn: String,
    val bodyAr: String,
    val timestamp: String,
    val category: String,
    val isRead: Boolean,
    val actionRoute: String? = null,
    val categoryAr: String = "",
    val priority: String = "NORMAL",
)

@Serializable
internal data class CachedAnnouncement(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val bodyEn: String,
    val bodyAr: String,
    val scope: String,
    val authorEn: String,
    val authorAr: String,
    val authorRole: String,
    val timestamp: String,
    val isPinned: Boolean,
    val courseCode: String? = null,
    val isRead: Boolean = false,
)

@Serializable
internal data class CachedFaculty(
    val id: String,
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val deanEn: String = "",
    val deanAr: String = "",
    val departmentsCount: Int = 0,
    val studentsCount: Int = 0,
    val activeCoursesCount: Int = 0,
)

@Serializable
internal data class CachedDepartment(
    val id: String,
    val facultyId: String,
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val headNameEn: String,
    val headNameAr: String,
    val facultyNameEn: String,
    val facultyNameAr: String,
    val studentsCount: Int,
    val coursesCount: Int,
)

@Serializable
internal data class CachedGrade(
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
    val status: String,
    val semesterEn: String,
    val semesterAr: String,
    val updatedAt: String,
    val studentId: String = "",
    val studentNameEn: String = "",
    val studentNameAr: String = "",
    val feedbackEn: String? = null,
    val feedbackAr: String? = null,
)

@Serializable
internal data class CachedExam(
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
    val reminderEnabled: Boolean = false,
)

@Serializable
internal data class CachedAttendance(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val date: String,
    val status: String,
    val attendedSessions: Int,
    val totalSessions: Int,
    val studentId: String = "",
    val studentNameEn: String = "",
    val studentNameAr: String = "",
    val sessionTitleEn: String = "",
    val sessionTitleAr: String = "",
    val classSessionId: String = "",
)

@Serializable
internal data class CachedEvent(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val date: String,
    val time: String,
    val locationEn: String,
    val locationAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val organizerEn: String,
    val organizerAr: String,
    val attendeesCount: Int,
    val isRegistered: Boolean,
    val capacity: Int = 0,
    val isCheckedIn: Boolean = false,
    val ticketCode: String = "",
)

@Serializable
internal data class CachedLibraryBook(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val authorEn: String,
    val authorAr: String,
    val isbn: String,
    val categoryEn: String,
    val categoryAr: String,
    val isAvailable: Boolean,
    val dueDate: String? = null,
    val borrowedByMe: Boolean = false,
    val shelfLocation: String,
    val copiesAvailable: Int = 0,
    val totalCopies: Int = 0,
    val isReserved: Boolean = false,
    val activeLoanId: String? = null,
    val reservationId: String? = null,
)

@Serializable
internal data class CachedLoanHistory(
    val id: String,
    val bookCopyId: String = "",
    val titleEn: String,
    val titleAr: String,
    val authorEn: String = "",
    val authorAr: String = "",
    val borrowedDate: String,
    val returnedDate: String,
    val dueDate: String = "",
    val statusEn: String,
    val statusAr: String,
)

@Serializable
internal data class CachedUniversityService(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val estimatedDaysEn: String,
    val estimatedDaysAr: String,
    val feeEn: String,
    val feeAr: String,
    val requiresDocumentsEn: List<String> = emptyList(),
    val requiresDocumentsAr: List<String> = emptyList(),
    val officeEn: String,
    val officeAr: String,
    val iconKey: String = "document",
)

@Serializable
internal data class CachedTimelineStep(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val actorEn: String,
    val actorAr: String,
    val timestamp: String,
    val isCompleted: Boolean,
    val isCurrent: Boolean = false,
    val noteEn: String? = null,
    val noteAr: String? = null,
)

@Serializable
internal data class CachedAdminRequest(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val typeEn: String,
    val typeAr: String,
    val requesterNameEn: String,
    val requesterNameAr: String,
    val requesterId: String,
    val status: String,
    val createdAt: String,
    val updatedAt: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val timeline: List<CachedTimelineStep> = emptyList(),
    val attachments: List<String> = emptyList(),
    val staffNoteEn: String? = null,
    val staffNoteAr: String? = null,
)

@Serializable
internal data class CachedSupportMessage(
    val id: String,
    val ticketId: String,
    val senderNameEn: String,
    val senderNameAr: String,
    val isStaff: Boolean,
    val bodyEn: String,
    val bodyAr: String,
    val timestamp: String,
)

@Serializable
internal data class CachedSupportTicket(
    val id: String,
    val subjectEn: String,
    val subjectAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val status: String,
    val priority: String,
    val createdAt: String,
    val updatedAt: String,
    val assignedToEn: String,
    val assignedToAr: String,
    val requesterNameEn: String,
    val requesterNameAr: String,
    val messages: List<CachedSupportMessage> = emptyList(),
    val rating: Int? = null,
    val ratingFeedbackEn: String? = null,
    val ratingFeedbackAr: String? = null,
)

@Serializable
internal data class CachedComplaint(
    val id: String,
    val subjectEn: String,
    val subjectAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val isAnonymous: Boolean,
    val status: String,
    val submittedAt: String,
    val updatedAt: String,
    val targetDepartmentEn: String,
    val targetDepartmentAr: String,
    val resolutionNoteEn: String? = null,
    val resolutionNoteAr: String? = null,
)

@Serializable
internal data class CachedFaq(
    val id: String,
    val questionEn: String,
    val questionAr: String,
    val answerEn: String,
    val answerAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val helpfulCount: Int = 0,
    val isMarkedHelpful: Boolean = false,
)

@Serializable
internal data class CachedSocialPost(
    val id: String,
    val authorNameEn: String,
    val authorNameAr: String,
    val authorRole: String,
    val authorAvatarInitials: String,
    val contentEn: String,
    val contentAr: String,
    val timestamp: String,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean,
    val authorId: String = "",
    val categoryEn: String = "",
    val categoryAr: String = "",
    val isSaved: Boolean = false,
)

@Serializable
internal data class CachedRoom(
    val id: String,
    val roomCode: String,
    val buildingEn: String,
    val buildingAr: String,
    val floorEn: String,
    val floorAr: String,
    val capacity: Int,
    val typeEn: String,
    val typeAr: String,
    val facilitiesEn: List<String> = emptyList(),
    val facilitiesAr: List<String> = emptyList(),
    val directionsEn: String = "",
    val directionsAr: String = "",
)

@Serializable
internal data class CachedAnalytics(
    val totalUsers: Int = 0,
    val totalCourses: Int = 0,
    val totalEnrollments: Int = 0,
    val announcementsPublished: Int = 0,
    val openSupportTickets: Int = 0,
    val eventsTotal: Int = 0,
    val systemTimestamp: String = "",
)

@Serializable
internal data class CachedCourseMaterial(
    val id: String,
    val courseId: String,
    val titleEn: String,
    val titleAr: String,
    val typeEn: String,
    val typeAr: String,
    val fileSize: String = "",
    val uploadedAt: String = "",
    val uploadedByEn: String = "",
    val uploadedByAr: String = "",
    val weekNumber: Int = 1,
    val isDownloaded: Boolean = false,
    val downloadUrl: String = "",
    val mediaFileId: String = "",
    val courseOfferingId: String = "",
)

@Serializable
internal data class CachedBlockedUser(
    val userId: String,
    val name: String,
    val email: String = "",
    val blockedAt: String = "",
)

@Serializable
internal data class CachedDepartmentContact(
    val id: String,
    val departmentEn: String,
    val departmentAr: String,
    val headNameEn: String = "",
    val headNameAr: String = "",
    val email: String = "",
    val phone: String = "",
    val officeLocationEn: String = "",
    val officeLocationAr: String = "",
    val officeHoursEn: String = "",
    val officeHoursAr: String = "",
)

@Serializable
internal data class CachedAttendanceExcuse(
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
    val status: String,
    val attachmentMediaId: String? = null,
    val reviewNote: String? = null,
    val submittedAt: String = "",
    val reviewedAt: String? = null,
)

@Serializable
internal data class CachedFinanceAssessment(
    val id: String,
    val studentId: String? = null,
    val termId: String? = null,
    val feeTypeCode: String? = null,
    val title: String = "",
    val totalAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val currency: String = "EGP",
    val status: String = "",
    val dueAt: String? = null,
    val createdAt: String? = null,
)

@Serializable
internal data class CachedPaymentTransaction(
    val id: String,
    val assessmentId: String = "",
    val paymentIntentId: String? = null,
    val providerTransactionId: String? = null,
    val amount: Double = 0.0,
    val currency: String = "EGP",
    val type: String = "charge",
    val status: String = "",
    val provider: String = "",
    val createdAt: String = "",
)

@Serializable
internal data class CachedPlatformPolicy(
    val maintenanceEnabled: Boolean = false,
    val maintenanceBanner: String = "",
    val minAndroidVersion: String = "",
    val forceUpdate: Boolean = false,
    val libraryMaxActiveLoans: Int = 5,
    val libraryLoanDays: Int = 14,
    val libraryReservationDays: Int = 3,
    val registrationOpen: Boolean = true,
    val registrationTermCode: String = "",
    val chatEditWindowMinutes: Int = 15,
    val chatMaxMediaAttachments: Int = 10,
    val supportedLocales: List<String> = listOf("en", "ar"),
    val pusherAppKey: String? = null,
    val pusherCluster: String? = null,
)

