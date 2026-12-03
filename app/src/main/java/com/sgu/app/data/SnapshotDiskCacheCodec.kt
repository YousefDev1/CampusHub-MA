package com.sgu.app.data

import android.util.Log
import com.sgu.app.model.AdminRequest
import com.sgu.app.model.AnalyticsSummary
import com.sgu.app.model.Announcement
import com.sgu.app.model.AnnouncementScope
import com.sgu.app.model.Assignment
import com.sgu.app.model.AssignmentStatus
import com.sgu.app.model.AttendanceRecord
import com.sgu.app.model.AttendanceStatus
import com.sgu.app.model.CampusEvent
import com.sgu.app.model.ChatConversation
import com.sgu.app.model.ChatMessage
import com.sgu.app.model.ComplaintItem
import com.sgu.app.model.Course
import com.sgu.app.model.DepartmentItem
import com.sgu.app.model.EnrollmentRecord
import com.sgu.app.model.ExamItem
import com.sgu.app.model.FacultyItem
import com.sgu.app.model.FaqItem
import com.sgu.app.model.GradeItem
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.LibraryBook
import com.sgu.app.model.LibraryLoanHistoryItem
import com.sgu.app.model.NotificationItem
import com.sgu.app.model.PaymentTransactionItem
import com.sgu.app.model.RequestStatus
import com.sgu.app.model.RoomBuildingInfo
import com.sgu.app.model.SocialPost
import com.sgu.app.model.StudentGradeRow
import com.sgu.app.model.StudentGroup
import com.sgu.app.model.SupportMessage
import com.sgu.app.model.SupportTicket
import com.sgu.app.model.TicketPriority
import com.sgu.app.model.TicketStatus
import com.sgu.app.model.TimelineStep
import com.sgu.app.model.TimetableEntry
import com.sgu.app.model.TranscriptEntry
import com.sgu.app.model.UniversityClub
import com.sgu.app.model.UniversityService
import com.sgu.app.model.UserRole
import com.sgu.app.data.mapper.toDomain
import com.sgu.app.network.FinanceAssessmentDto
import com.sgu.app.network.ProgramDto
import com.sgu.app.network.TermDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Full-fidelity disk-cache codec for [CampusDataSnapshot] so cold-start launches
 * render cached academic, communication, library, finance, and service data
 * immediately (0ms) without silently losing fields or collections.
 */
object SnapshotDiskCacheCodec {
    private const val TAG = "SGU_CACHE"
    private val codec = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class CachedSnapshotPayload(
        val currentTermLabel: String = "",
        val institutionId: String = "",
        val institutionName: String = "",
        val institutionNumericId: String = "",
        val studentNumericId: String = "",
        val timetable: List<CachedTimetable> = emptyList(),
        val courses: List<CachedCourse> = emptyList(),
        val enrollmentRecords: List<CachedEnrollmentRecord> = emptyList(),
        val assignments: List<CachedAssignment> = emptyList(),
        val transcriptEntries: List<CachedTranscriptEntry> = emptyList(),
        val studentGradeRows: List<CachedStudentGradeRow> = emptyList(),
        val conversations: List<CachedConversation> = emptyList(),
        val chatMessages: List<CachedChatMessage> = emptyList(),
        val notifications: List<CachedNotification> = emptyList(),
        val announcements: List<CachedAnnouncement> = emptyList(),
        val faculties: List<CachedFaculty> = emptyList(),
        val departments: List<CachedDepartment> = emptyList(),
        val grades: List<CachedGrade> = emptyList(),
        val exams: List<CachedExam> = emptyList(),
        val attendanceRecords: List<CachedAttendance> = emptyList(),
        val campusEvents: List<CachedEvent> = emptyList(),
        val libraryBooks: List<CachedLibraryBook> = emptyList(),
        val libraryLoanHistory: List<CachedLoanHistory> = emptyList(),
        val universityServices: List<CachedUniversityService> = emptyList(),
        val adminRequests: List<CachedAdminRequest> = emptyList(),
        val supportTickets: List<CachedSupportTicket> = emptyList(),
        val complaints: List<CachedComplaint> = emptyList(),
        val faqs: List<CachedFaq> = emptyList(),
        val socialPosts: List<CachedSocialPost> = emptyList(),
        val savedPostIds: Set<String> = emptySet(),
        val studentGroups: List<CachedStudentGroup> = emptyList(),
        val universityClubs: List<CachedUniversityClub> = emptyList(),
        val roomsAndBuildings: List<CachedRoom> = emptyList(),
        val financeAssessments: List<FinanceAssessmentDto> = emptyList(),
        val paymentTransactions: List<CachedPaymentTransaction> = emptyList(),
        val programs: List<ProgramDto> = emptyList(),
        val terms: List<TermDto> = emptyList(),
        val analytics: CachedAnalytics? = null,
    )

    @Serializable
    private data class CachedTimetable(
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
    )

    @Serializable
    private data class CachedCourse(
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
    private data class CachedEnrollmentRecord(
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
    private data class CachedAssignment(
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
    private data class CachedTranscriptEntry(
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
    private data class CachedStudentGradeRow(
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
    private data class CachedConversation(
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
    private data class CachedChatMessage(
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
        val reactions: List<String> = emptyList(),
        val isDeleted: Boolean = false,
    )

    @Serializable
    private data class CachedNotification(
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
    private data class CachedAnnouncement(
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
    private data class CachedFaculty(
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
    private data class CachedDepartment(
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
    private data class CachedGrade(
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
    private data class CachedExam(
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
    private data class CachedAttendance(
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
    private data class CachedEvent(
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
    private data class CachedLibraryBook(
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
    private data class CachedLoanHistory(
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
    private data class CachedUniversityService(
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
    private data class CachedTimelineStep(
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
    private data class CachedAdminRequest(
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
    private data class CachedSupportMessage(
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
    private data class CachedSupportTicket(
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
    private data class CachedComplaint(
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
    private data class CachedFaq(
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
    private data class CachedSocialPost(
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
    private data class CachedStudentGroup(
        val id: String,
        val nameEn: String,
        val nameAr: String,
        val descriptionEn: String,
        val descriptionAr: String,
        val courseCode: String? = null,
        val membersCount: Int,
        val isJoined: Boolean,
        val categoryEn: String,
        val categoryAr: String,
        val slug: String = "",
    )

    @Serializable
    private data class CachedUniversityClub(
        val id: String,
        val nameEn: String,
        val nameAr: String,
        val descriptionEn: String,
        val descriptionAr: String,
        val presidentEn: String,
        val presidentAr: String,
        val membersCount: Int,
        val isMember: Boolean,
        val categoryEn: String,
        val categoryAr: String,
        val meetingScheduleEn: String,
        val meetingScheduleAr: String,
        val locationEn: String = "",
        val locationAr: String = "",
    )

    @Serializable
    private data class CachedRoom(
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
    private data class CachedPaymentTransaction(
        val id: String,
        val assessmentId: String = "",
        val amount: Double = 0.0,
        val currency: String = "EGP",
        val status: String = "",
        val provider: String = "",
        val createdAt: String = "",
    )

    @Serializable
    private data class CachedAnalytics(
        val totalUsers: Int = 0,
        val totalCourses: Int = 0,
        val totalEnrollments: Int = 0,
        val announcementsPublished: Int = 0,
        val openSupportTickets: Int = 0,
        val eventsTotal: Int = 0,
        val systemTimestamp: String = "",
    )

    fun encode(snapshot: CampusDataSnapshot): String? = runCatching {
        val payload = CachedSnapshotPayload(
            currentTermLabel = snapshot.currentTermLabel,
            institutionId = snapshot.institutionId,
            institutionName = snapshot.institutionName,
            institutionNumericId = snapshot.institutionNumericId,
            studentNumericId = snapshot.studentNumericId,
            timetable = snapshot.timetable.map {
                CachedTimetable(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    dayIndex = it.dayIndex, dayOfWeekEn = it.dayOfWeekEn, dayOfWeekAr = it.dayOfWeekAr,
                    startTime = it.startTime, endTime = it.endTime, room = it.room,
                    buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                    typeEn = it.typeEn, typeAr = it.typeAr,
                    instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                    colorTag = it.colorTag
                )
            },
            courses = snapshot.courses.map {
                CachedCourse(
                    id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                    credits = it.credits, instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                    departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    scheduleSummaryEn = it.scheduleSummaryEn, scheduleSummaryAr = it.scheduleSummaryAr,
                    enrolledCount = it.enrolledCount, capacity = it.capacity, progress = it.progress,
                    room = it.room, isEnrolled = it.isEnrolled,
                    offeringId = it.offeringId, descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    numericId = it.numericId, institutionNumericId = it.institutionNumericId
                )
            },
            enrollmentRecords = snapshot.enrollmentRecords.map {
                CachedEnrollmentRecord(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    credits = it.credits, statusEn = it.statusEn, statusAr = it.statusAr,
                    enrolledAt = it.enrolledAt
                )
            },
            assignments = snapshot.assignments.map {
                CachedAssignment(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    titleEn = it.titleEn, titleAr = it.titleAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    dueDate = it.dueDate, status = it.status.name, maxScore = it.maxScore,
                    submittedScore = it.submittedScore, submissionNote = it.submissionNote,
                    attachmentName = it.attachmentName, feedbackEn = it.feedbackEn,
                    feedbackAr = it.feedbackAr, submittedAt = it.submittedAt
                )
            },
            transcriptEntries = snapshot.transcriptEntries.map {
                CachedTranscriptEntry(
                    id = it.id, semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    courseCode = it.courseCode, courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    credits = it.credits, letterGrade = it.letterGrade,
                    gradePoints = it.gradePoints, semesterGpa = it.semesterGpa
                )
            },
            studentGradeRows = snapshot.studentGradeRows.map {
                CachedStudentGradeRow(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                    midtermScore = it.midtermScore, courseworkScore = it.courseworkScore,
                    finalScore = it.finalScore, totalScore = it.totalScore, maxScore = it.maxScore,
                    letterGrade = it.letterGrade, status = it.status.name,
                    lastModifiedByEn = it.lastModifiedByEn, lastModifiedByAr = it.lastModifiedByAr,
                    updatedAt = it.updatedAt
                )
            },
            conversations = snapshot.conversations.map {
                CachedConversation(
                    id = it.id, participantNameEn = it.participantNameEn,
                    participantNameAr = it.participantNameAr, participantRole = it.participantRole.name,
                    lastMessageEn = it.lastMessageEn, lastMessageAr = it.lastMessageAr,
                    timestamp = it.timestamp, unreadCount = it.unreadCount,
                    avatarInitials = it.avatarInitials, isGroup = it.isGroup,
                    participantId = it.participantId, isOnline = it.isOnline, courseCode = it.courseCode
                )
            },
            chatMessages = snapshot.chatMessages.takeLast(500).map {
                CachedChatMessage(
                    id = it.id, conversationId = it.conversationId,
                    senderId = it.senderId, senderNameEn = it.senderNameEn,
                    senderNameAr = it.senderNameAr, textEn = it.textEn,
                    textAr = it.textAr, timestamp = it.timestamp,
                    isFromMe = it.isFromMe, isRead = it.isRead,
                    replyToMessageId = it.replyToMessageId,
                    reactions = it.reactions, isDeleted = it.isDeleted
                )
            },
            notifications = snapshot.notifications.map {
                CachedNotification(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    bodyEn = it.bodyEn, bodyAr = it.bodyAr, timestamp = it.timestamp,
                    category = it.category, isRead = it.isRead, actionRoute = it.actionRoute,
                    categoryAr = it.categoryAr, priority = it.priority
                )
            },
            announcements = snapshot.announcements.map {
                CachedAnnouncement(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    bodyEn = it.bodyEn, bodyAr = it.bodyAr, scope = it.scope.name,
                    authorEn = it.authorEn, authorAr = it.authorAr,
                    authorRole = it.authorRole.name, timestamp = it.timestamp,
                    isPinned = it.isPinned, courseCode = it.courseCode, isRead = it.isRead
                )
            },
            faculties = snapshot.faculties.map {
                CachedFaculty(
                    id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                    deanEn = it.deanEn, deanAr = it.deanAr, departmentsCount = it.departmentsCount,
                    studentsCount = it.studentsCount, activeCoursesCount = it.activeCoursesCount
                )
            },
            departments = snapshot.departments.map {
                CachedDepartment(
                    id = it.id, facultyId = it.facultyId, code = it.code,
                    nameEn = it.nameEn, nameAr = it.nameAr, headNameEn = it.headNameEn, headNameAr = it.headNameAr,
                    facultyNameEn = it.facultyNameEn, facultyNameAr = it.facultyNameAr,
                    studentsCount = it.studentsCount, coursesCount = it.coursesCount
                )
            },
            grades = snapshot.grades.map {
                CachedGrade(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                    score = it.score, maxScore = it.maxScore, weightPercentage = it.weightPercentage,
                    letterGrade = it.letterGrade, status = it.status.name,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr, updatedAt = it.updatedAt,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    feedbackEn = it.feedbackEn, feedbackAr = it.feedbackAr
                )
            },
            exams = snapshot.exams.map {
                CachedExam(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    examTypeEn = it.examTypeEn, examTypeAr = it.examTypeAr,
                    date = it.date, time = it.time, durationMinutes = it.durationMinutes,
                    hall = it.hall, seatNumber = it.seatNumber,
                    buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                    instructionsEn = it.instructionsEn, instructionsAr = it.instructionsAr,
                    reminderEnabled = it.reminderEnabled
                )
            },
            attendanceRecords = snapshot.attendanceRecords.map {
                CachedAttendance(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    date = it.date, status = it.status.name,
                    attendedSessions = it.attendedSessions, totalSessions = it.totalSessions,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    sessionTitleEn = it.sessionTitleEn, sessionTitleAr = it.sessionTitleAr,
                    classSessionId = it.classSessionId
                )
            },
            campusEvents = snapshot.campusEvents.map {
                CachedEvent(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    date = it.date, time = it.time, locationEn = it.locationEn, locationAr = it.locationAr,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    organizerEn = it.organizerEn, organizerAr = it.organizerAr,
                    attendeesCount = it.attendeesCount, isRegistered = it.isRegistered,
                    capacity = it.capacity, isCheckedIn = it.isCheckedIn, ticketCode = it.ticketCode
                )
            },
            libraryBooks = snapshot.libraryBooks.map {
                CachedLibraryBook(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    authorEn = it.authorEn, authorAr = it.authorAr, isbn = it.isbn,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    isAvailable = it.isAvailable, dueDate = it.dueDate,
                    borrowedByMe = it.borrowedByMe, shelfLocation = it.shelfLocation,
                    copiesAvailable = it.copiesAvailable, totalCopies = it.totalCopies,
                    isReserved = it.isReserved, activeLoanId = it.activeLoanId, reservationId = it.reservationId
                )
            },
            libraryLoanHistory = snapshot.libraryLoanHistory.map {
                CachedLoanHistory(
                    id = it.id, bookCopyId = it.bookCopyId, titleEn = it.titleEn, titleAr = it.titleAr,
                    authorEn = it.authorEn, authorAr = it.authorAr,
                    borrowedDate = it.borrowedDate, returnedDate = it.returnedDate,
                    dueDate = it.dueDate, statusEn = it.statusEn, statusAr = it.statusAr
                )
            },
            universityServices = snapshot.universityServices.map {
                CachedUniversityService(
                    id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    estimatedDaysEn = it.estimatedDaysEn, estimatedDaysAr = it.estimatedDaysAr,
                    feeEn = it.feeEn, feeAr = it.feeAr,
                    requiresDocumentsEn = it.requiresDocumentsEn, requiresDocumentsAr = it.requiresDocumentsAr,
                    officeEn = it.officeEn, officeAr = it.officeAr, iconKey = it.iconKey
                )
            },
            adminRequests = snapshot.adminRequests.map { req ->
                CachedAdminRequest(
                    id = req.id, titleEn = req.titleEn, titleAr = req.titleAr,
                    typeEn = req.typeEn, typeAr = req.typeAr,
                    requesterNameEn = req.requesterNameEn, requesterNameAr = req.requesterNameAr,
                    requesterId = req.requesterId, status = req.status.name,
                    createdAt = req.createdAt, updatedAt = req.updatedAt,
                    descriptionEn = req.descriptionEn, descriptionAr = req.descriptionAr,
                    timeline = req.timeline.map { step ->
                        CachedTimelineStep(
                            id = step.id, titleEn = step.titleEn, titleAr = step.titleAr,
                            actorEn = step.actorEn, actorAr = step.actorAr,
                            timestamp = step.timestamp, isCompleted = step.isCompleted,
                            isCurrent = step.isCurrent, noteEn = step.noteEn, noteAr = step.noteAr
                        )
                    },
                    attachments = req.attachments, staffNoteEn = req.staffNoteEn, staffNoteAr = req.staffNoteAr
                )
            },
            supportTickets = snapshot.supportTickets.map { tkt ->
                CachedSupportTicket(
                    id = tkt.id, subjectEn = tkt.subjectEn, subjectAr = tkt.subjectAr,
                    categoryEn = tkt.categoryEn, categoryAr = tkt.categoryAr,
                    descriptionEn = tkt.descriptionEn, descriptionAr = tkt.descriptionAr,
                    status = tkt.status.name, priority = tkt.priority.name,
                    createdAt = tkt.createdAt, updatedAt = tkt.updatedAt,
                    assignedToEn = tkt.assignedToEn, assignedToAr = tkt.assignedToAr,
                    requesterNameEn = tkt.requesterNameEn, requesterNameAr = tkt.requesterNameAr,
                    messages = tkt.messages.map { m ->
                        CachedSupportMessage(
                            id = m.id, ticketId = m.ticketId,
                            senderNameEn = m.senderNameEn, senderNameAr = m.senderNameAr,
                            isStaff = m.isStaff, bodyEn = m.bodyEn, bodyAr = m.bodyAr,
                            timestamp = m.timestamp
                        )
                    },
                    rating = tkt.rating, ratingFeedbackEn = tkt.ratingFeedbackEn, ratingFeedbackAr = tkt.ratingFeedbackAr
                )
            },
            complaints = snapshot.complaints.map { c ->
                CachedComplaint(
                    id = c.id, subjectEn = c.subjectEn, subjectAr = c.subjectAr,
                    categoryEn = c.categoryEn, categoryAr = c.categoryAr,
                    descriptionEn = c.descriptionEn, descriptionAr = c.descriptionAr,
                    isAnonymous = c.isAnonymous, status = c.status.name,
                    submittedAt = c.submittedAt, updatedAt = c.updatedAt,
                    targetDepartmentEn = c.targetDepartmentEn, targetDepartmentAr = c.targetDepartmentAr,
                    resolutionNoteEn = c.resolutionNoteEn, resolutionNoteAr = c.resolutionNoteAr
                )
            },
            faqs = snapshot.faqs.map { f ->
                CachedFaq(
                    id = f.id, questionEn = f.questionEn, questionAr = f.questionAr,
                    answerEn = f.answerEn, answerAr = f.answerAr,
                    categoryEn = f.categoryEn, categoryAr = f.categoryAr,
                    helpfulCount = f.helpfulCount, isMarkedHelpful = f.isMarkedHelpful
                )
            },
            socialPosts = snapshot.socialPosts.map {
                CachedSocialPost(
                    id = it.id, authorNameEn = it.authorNameEn, authorNameAr = it.authorNameAr,
                    authorRole = it.authorRole.name, authorAvatarInitials = it.authorAvatarInitials,
                    contentEn = it.contentEn, contentAr = it.contentAr, timestamp = it.timestamp,
                    likesCount = it.likesCount, commentsCount = it.commentsCount, isLiked = it.isLiked,
                    authorId = it.authorId, categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    isSaved = it.isSaved
                )
            },
            savedPostIds = snapshot.savedPostIds,
            studentGroups = snapshot.studentGroups.map {
                CachedStudentGroup(
                    id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    courseCode = it.courseCode, membersCount = it.membersCount,
                    isJoined = it.isJoined, categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    slug = it.slug
                )
            },
            universityClubs = snapshot.universityClubs.map {
                CachedUniversityClub(
                    id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    presidentEn = it.presidentEn, presidentAr = it.presidentAr,
                    membersCount = it.membersCount, isMember = it.isMember,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    meetingScheduleEn = it.meetingScheduleEn, meetingScheduleAr = it.meetingScheduleAr,
                    locationEn = it.locationEn, locationAr = it.locationAr
                )
            },
            roomsAndBuildings = snapshot.roomsAndBuildings.map {
                CachedRoom(
                    id = it.id, roomCode = it.roomCode, buildingEn = it.buildingEn,
                    buildingAr = it.buildingAr, floorEn = it.floorEn, floorAr = it.floorAr,
                    capacity = it.capacity, typeEn = it.typeEn, typeAr = it.typeAr,
                    facilitiesEn = it.facilitiesEn, facilitiesAr = it.facilitiesAr,
                    directionsEn = it.directionsEn, directionsAr = it.directionsAr
                )
            },
            financeAssessments = snapshot.financeAssessments.map {
                FinanceAssessmentDto(
                    id = it.id,
                    student_id = it.studentId,
                    term_id = it.termId,
                    title = it.title,
                    total_amount = it.totalAmount,
                    paid_amount = it.paidAmount,
                    currency = it.currency,
                    status = it.status,
                    due_at = it.dueAt,
                    created_at = it.createdAt,
                )
            },
            paymentTransactions = snapshot.paymentTransactions.map {
                CachedPaymentTransaction(
                    id = it.id, assessmentId = it.assessmentId, amount = it.amount,
                    currency = it.currency, status = it.status, provider = it.provider, createdAt = it.createdAt
                )
            },
            programs = snapshot.programs.map {
                ProgramDto(
                    id = it.id,
                    institution_id = it.institutionId,
                    department_id = it.departmentId,
                    name = it.name,
                    code = it.code,
                    degree_type = it.degreeType,
                    total_credits = it.totalCredits,
                    is_active = it.isActive,
                )
            },
            terms = snapshot.terms.map {
                TermDto(
                    id = it.id,
                    institution_id = it.institutionId,
                    name = it.name,
                    code = it.code,
                    starts_on = it.startsOn,
                    ends_on = it.endsOn,
                    is_current = it.isCurrent,
                )
            },
            analytics = snapshot.analyticsSummary?.let {
                CachedAnalytics(
                    totalUsers = it.totalUsers, totalCourses = it.totalCourses,
                    totalEnrollments = it.totalEnrollments,
                    announcementsPublished = it.announcementsPublished,
                    openSupportTickets = it.openSupportTickets,
                    eventsTotal = it.eventsTotal, systemTimestamp = it.systemTimestamp
                )
            }
        )
        codec.encodeToString(CachedSnapshotPayload.serializer(), payload)
    }.onFailure { err ->
        runCatching { Log.w(TAG, "Failed to encode snapshot disk cache", err) }
    }.getOrNull()

    fun decode(raw: String?): CampusDataSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val p = codec.decodeFromString(CachedSnapshotPayload.serializer(), raw)
            CampusDataSnapshot(
                currentTermLabel = p.currentTermLabel,
                institutionId = p.institutionId,
                institutionName = p.institutionName,
                institutionNumericId = p.institutionNumericId,
                studentNumericId = p.studentNumericId,
                timetable = p.timetable.map {
                    TimetableEntry(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        dayIndex = it.dayIndex, dayOfWeekEn = it.dayOfWeekEn, dayOfWeekAr = it.dayOfWeekAr,
                        startTime = it.startTime, endTime = it.endTime, room = it.room,
                        buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                        typeEn = it.typeEn, typeAr = it.typeAr,
                        instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                        colorTag = it.colorTag
                    )
                },
                courses = p.courses.map {
                    Course(
                        id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                        credits = it.credits, instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                        departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                        enrolledCount = it.enrolledCount, capacity = it.capacity, progress = it.progress,
                        scheduleSummaryEn = it.scheduleSummaryEn, scheduleSummaryAr = it.scheduleSummaryAr,
                        room = it.room, descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        isEnrolled = it.isEnrolled, offeringId = it.offeringId,
                        numericId = it.numericId, institutionNumericId = it.institutionNumericId
                    )
                },
                enrollmentRecords = p.enrollmentRecords.map {
                    EnrollmentRecord(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                        credits = it.credits, statusEn = it.statusEn, statusAr = it.statusAr,
                        enrolledAt = it.enrolledAt
                    )
                },
                assignments = p.assignments.map {
                    Assignment(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        titleEn = it.titleEn, titleAr = it.titleAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        dueDate = it.dueDate,
                        status = runCatching { AssignmentStatus.valueOf(it.status) }.getOrDefault(AssignmentStatus.PENDING),
                        maxScore = it.maxScore, submittedScore = it.submittedScore,
                        submissionNote = it.submissionNote, attachmentName = it.attachmentName,
                        feedbackEn = it.feedbackEn, feedbackAr = it.feedbackAr, submittedAt = it.submittedAt
                    )
                },
                transcriptEntries = p.transcriptEntries.map {
                    TranscriptEntry(
                        id = it.id, semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                        courseCode = it.courseCode, courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        credits = it.credits, letterGrade = it.letterGrade,
                        gradePoints = it.gradePoints, semesterGpa = it.semesterGpa
                    )
                },
                studentGradeRows = p.studentGradeRows.map {
                    StudentGradeRow(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                        midtermScore = it.midtermScore, courseworkScore = it.courseworkScore,
                        finalScore = it.finalScore, totalScore = it.totalScore, maxScore = it.maxScore,
                        letterGrade = it.letterGrade,
                        status = runCatching { GradeStatus.valueOf(it.status) }.getOrDefault(GradeStatus.DRAFT),
                        lastModifiedByEn = it.lastModifiedByEn, lastModifiedByAr = it.lastModifiedByAr,
                        updatedAt = it.updatedAt
                    )
                },
                conversations = p.conversations.map {
                    ChatConversation(
                        id = it.id, participantNameEn = it.participantNameEn,
                        participantNameAr = it.participantNameAr,
                        participantRole = runCatching { UserRole.valueOf(it.participantRole) }.getOrDefault(UserRole.STUDENT),
                        lastMessageEn = it.lastMessageEn, lastMessageAr = it.lastMessageAr,
                        timestamp = it.timestamp, unreadCount = it.unreadCount.coerceAtLeast(0),
                        isOnline = it.isOnline, avatarInitials = it.avatarInitials,
                        isGroup = it.isGroup, participantId = it.participantId, courseCode = it.courseCode
                    )
                },
                chatMessages = p.chatMessages.map {
                    ChatMessage(
                        id = it.id, conversationId = it.conversationId,
                        senderId = it.senderId, senderNameEn = it.senderNameEn,
                        senderNameAr = it.senderNameAr, textEn = it.textEn,
                        textAr = it.textAr, timestamp = it.timestamp,
                        isFromMe = it.isFromMe, isRead = it.isRead,
                        replyToMessageId = it.replyToMessageId,
                        reactions = it.reactions, isDeleted = it.isDeleted
                    )
                },
                notifications = p.notifications.map {
                    NotificationItem(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        bodyEn = it.bodyEn, bodyAr = it.bodyAr, timestamp = it.timestamp,
                        category = it.category, isRead = it.isRead, actionRoute = it.actionRoute,
                        categoryAr = it.categoryAr.ifBlank { it.category }, priority = it.priority
                    )
                },
                announcements = p.announcements.map {
                    Announcement(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        bodyEn = it.bodyEn, bodyAr = it.bodyAr,
                        scope = runCatching { AnnouncementScope.valueOf(it.scope) }.getOrDefault(AnnouncementScope.UNIVERSITY),
                        authorEn = it.authorEn, authorAr = it.authorAr,
                        authorRole = runCatching { UserRole.valueOf(it.authorRole) }.getOrDefault(UserRole.ADMIN),
                        timestamp = it.timestamp, isPinned = it.isPinned,
                        courseCode = it.courseCode, isRead = it.isRead
                    )
                },
                faculties = p.faculties.map {
                    FacultyItem(
                        id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                        deanEn = it.deanEn, deanAr = it.deanAr, departmentsCount = it.departmentsCount,
                        studentsCount = it.studentsCount, activeCoursesCount = it.activeCoursesCount
                    )
                },
                departments = p.departments.map {
                    DepartmentItem(
                        id = it.id, facultyId = it.facultyId, code = it.code,
                        nameEn = it.nameEn, nameAr = it.nameAr, headNameEn = it.headNameEn, headNameAr = it.headNameAr,
                        facultyNameEn = it.facultyNameEn, facultyNameAr = it.facultyNameAr,
                        studentsCount = it.studentsCount, coursesCount = it.coursesCount
                    )
                },
                grades = p.grades.map {
                    GradeItem(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                        score = it.score, maxScore = it.maxScore, weightPercentage = it.weightPercentage,
                        letterGrade = it.letterGrade,
                        status = runCatching { GradeStatus.valueOf(it.status) }.getOrDefault(GradeStatus.PUBLISHED),
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr, updatedAt = it.updatedAt,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        feedbackEn = it.feedbackEn, feedbackAr = it.feedbackAr
                    )
                },
                exams = p.exams.map {
                    ExamItem(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        examTypeEn = it.examTypeEn, examTypeAr = it.examTypeAr,
                        date = it.date, time = it.time, durationMinutes = it.durationMinutes,
                        hall = it.hall, seatNumber = it.seatNumber,
                        buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                        instructionsEn = it.instructionsEn, instructionsAr = it.instructionsAr,
                        reminderEnabled = it.reminderEnabled
                    )
                },
                attendanceRecords = p.attendanceRecords.map {
                    AttendanceRecord(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        date = it.date,
                        status = runCatching { AttendanceStatus.valueOf(it.status) }.getOrDefault(AttendanceStatus.PRESENT),
                        attendedSessions = it.attendedSessions, totalSessions = it.totalSessions,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        sessionTitleEn = it.sessionTitleEn, sessionTitleAr = it.sessionTitleAr,
                        classSessionId = it.classSessionId
                    )
                },
                campusEvents = p.campusEvents.map {
                    CampusEvent(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        date = it.date, time = it.time, locationEn = it.locationEn, locationAr = it.locationAr,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        organizerEn = it.organizerEn, organizerAr = it.organizerAr,
                        attendeesCount = it.attendeesCount, isRegistered = it.isRegistered,
                        capacity = it.capacity, isCheckedIn = it.isCheckedIn, ticketCode = it.ticketCode
                    )
                },
                libraryBooks = p.libraryBooks.map {
                    LibraryBook(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        authorEn = it.authorEn, authorAr = it.authorAr, isbn = it.isbn,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        isAvailable = it.isAvailable, dueDate = it.dueDate,
                        borrowedByMe = it.borrowedByMe, shelfLocation = it.shelfLocation,
                        copiesAvailable = it.copiesAvailable, totalCopies = it.totalCopies,
                        isReserved = it.isReserved, activeLoanId = it.activeLoanId, reservationId = it.reservationId
                    )
                },
                libraryLoanHistory = p.libraryLoanHistory.map {
                    LibraryLoanHistoryItem(
                        id = it.id, bookCopyId = it.bookCopyId, titleEn = it.titleEn, titleAr = it.titleAr,
                        authorEn = it.authorEn, authorAr = it.authorAr,
                        borrowedDate = it.borrowedDate, returnedDate = it.returnedDate,
                        dueDate = it.dueDate, statusEn = it.statusEn, statusAr = it.statusAr
                    )
                },
                universityServices = p.universityServices.map {
                    UniversityService(
                        id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        estimatedDaysEn = it.estimatedDaysEn, estimatedDaysAr = it.estimatedDaysAr,
                        feeEn = it.feeEn, feeAr = it.feeAr,
                        requiresDocumentsEn = it.requiresDocumentsEn, requiresDocumentsAr = it.requiresDocumentsAr,
                        officeEn = it.officeEn, officeAr = it.officeAr, iconKey = it.iconKey
                    )
                },
                adminRequests = p.adminRequests.map { req ->
                    AdminRequest(
                        id = req.id, titleEn = req.titleEn, titleAr = req.titleAr,
                        typeEn = req.typeEn, typeAr = req.typeAr,
                        requesterNameEn = req.requesterNameEn, requesterNameAr = req.requesterNameAr,
                        requesterId = req.requesterId,
                        status = runCatching { RequestStatus.valueOf(req.status) }.getOrDefault(RequestStatus.PENDING),
                        createdAt = req.createdAt, updatedAt = req.updatedAt,
                        descriptionEn = req.descriptionEn, descriptionAr = req.descriptionAr,
                        timeline = req.timeline.map { step ->
                            TimelineStep(
                                id = step.id, titleEn = step.titleEn, titleAr = step.titleAr,
                                actorEn = step.actorEn, actorAr = step.actorAr,
                                timestamp = step.timestamp, isCompleted = step.isCompleted,
                                isCurrent = step.isCurrent, noteEn = step.noteEn, noteAr = step.noteAr
                            )
                        },
                        attachments = req.attachments, staffNoteEn = req.staffNoteEn, staffNoteAr = req.staffNoteAr
                    )
                },
                supportTickets = p.supportTickets.map { tkt ->
                    SupportTicket(
                        id = tkt.id, subjectEn = tkt.subjectEn, subjectAr = tkt.subjectAr,
                        categoryEn = tkt.categoryEn, categoryAr = tkt.categoryAr,
                        descriptionEn = tkt.descriptionEn, descriptionAr = tkt.descriptionAr,
                        status = runCatching { TicketStatus.valueOf(tkt.status) }.getOrDefault(TicketStatus.OPEN),
                        priority = runCatching { TicketPriority.valueOf(tkt.priority) }.getOrDefault(TicketPriority.MEDIUM),
                        createdAt = tkt.createdAt, updatedAt = tkt.updatedAt,
                        assignedToEn = tkt.assignedToEn, assignedToAr = tkt.assignedToAr,
                        requesterNameEn = tkt.requesterNameEn, requesterNameAr = tkt.requesterNameAr,
                        messages = tkt.messages.map { m ->
                            SupportMessage(
                                id = m.id, ticketId = m.ticketId,
                                senderNameEn = m.senderNameEn, senderNameAr = m.senderNameAr,
                                isStaff = m.isStaff, bodyEn = m.bodyEn, bodyAr = m.bodyAr,
                                timestamp = m.timestamp
                            )
                        },
                        rating = tkt.rating, ratingFeedbackEn = tkt.ratingFeedbackEn, ratingFeedbackAr = tkt.ratingFeedbackAr
                    )
                },
                complaints = p.complaints.map { c ->
                    ComplaintItem(
                        id = c.id, subjectEn = c.subjectEn, subjectAr = c.subjectAr,
                        categoryEn = c.categoryEn, categoryAr = c.categoryAr,
                        descriptionEn = c.descriptionEn, descriptionAr = c.descriptionAr,
                        isAnonymous = c.isAnonymous,
                        status = runCatching { RequestStatus.valueOf(c.status) }.getOrDefault(RequestStatus.PENDING),
                        submittedAt = c.submittedAt, updatedAt = c.updatedAt,
                        targetDepartmentEn = c.targetDepartmentEn, targetDepartmentAr = c.targetDepartmentAr,
                        resolutionNoteEn = c.resolutionNoteEn, resolutionNoteAr = c.resolutionNoteAr
                    )
                },
                faqs = p.faqs.map { f ->
                    FaqItem(
                        id = f.id, questionEn = f.questionEn, questionAr = f.questionAr,
                        answerEn = f.answerEn, answerAr = f.answerAr,
                        categoryEn = f.categoryEn, categoryAr = f.categoryAr,
                        helpfulCount = f.helpfulCount, isMarkedHelpful = f.isMarkedHelpful
                    )
                },
                socialPosts = p.socialPosts.map {
                    SocialPost(
                        id = it.id, authorNameEn = it.authorNameEn, authorNameAr = it.authorNameAr,
                        authorRole = runCatching { UserRole.valueOf(it.authorRole) }.getOrDefault(UserRole.STUDENT),
                        authorAvatarInitials = it.authorAvatarInitials,
                        contentEn = it.contentEn, contentAr = it.contentAr, timestamp = it.timestamp,
                        likesCount = it.likesCount, commentsCount = it.commentsCount, isLiked = it.isLiked,
                        authorId = it.authorId, categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        isSaved = it.isSaved
                    )
                },
                savedPostIds = p.savedPostIds,
                studentGroups = p.studentGroups.map {
                    StudentGroup(
                        id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        courseCode = it.courseCode, membersCount = it.membersCount,
                        isJoined = it.isJoined, categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        slug = it.slug
                    )
                },
                universityClubs = p.universityClubs.map {
                    UniversityClub(
                        id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        presidentEn = it.presidentEn, presidentAr = it.presidentAr,
                        membersCount = it.membersCount, isMember = it.isMember,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        meetingScheduleEn = it.meetingScheduleEn, meetingScheduleAr = it.meetingScheduleAr,
                        locationEn = it.locationEn, locationAr = it.locationAr
                    )
                },
                roomsAndBuildings = p.roomsAndBuildings.map {
                    RoomBuildingInfo(
                        id = it.id, roomCode = it.roomCode, buildingEn = it.buildingEn,
                        buildingAr = it.buildingAr, floorEn = it.floorEn, floorAr = it.floorAr,
                        capacity = it.capacity, typeEn = it.typeEn, typeAr = it.typeAr,
                        facilitiesEn = it.facilitiesEn, facilitiesAr = it.facilitiesAr,
                        directionsEn = it.directionsEn, directionsAr = it.directionsAr
                    )
                },
                financeAssessments = p.financeAssessments.map { it.toDomain() },
                paymentTransactions = p.paymentTransactions.map {
                    PaymentTransactionItem(
                        id = it.id, assessmentId = it.assessmentId, amount = it.amount,
                        currency = it.currency, status = it.status, provider = it.provider, createdAt = it.createdAt
                    )
                },
                programs = p.programs.map { it.toDomain() },
                terms = p.terms.map { it.toDomain() },
                analyticsSummary = p.analytics?.let {
                    AnalyticsSummary(
                        totalUsers = it.totalUsers, totalCourses = it.totalCourses,
                        totalEnrollments = it.totalEnrollments,
                        announcementsPublished = it.announcementsPublished,
                        openSupportTickets = it.openSupportTickets,
                        eventsTotal = it.eventsTotal, systemTimestamp = it.systemTimestamp
                    )
                }
            )
        }.onFailure { err ->
            runCatching { Log.w(TAG, "Failed to decode snapshot disk cache", err) }
        }.getOrNull()
    }
}
