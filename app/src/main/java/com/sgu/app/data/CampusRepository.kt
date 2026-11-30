package com.sgu.app.data

import androidx.compose.runtime.Immutable

import com.sgu.app.model.*
import com.sgu.app.network.FinanceAssessmentDto
import com.sgu.app.network.ProgramDto
import com.sgu.app.network.TermDto
import kotlin.math.roundToInt

/**
 * Immutable data snapshot backing [CampusRepository] and [com.sgu.app.state.CampusAppState].
 * Defaults strictly to empty collections so zero static/fake data ever appears in production.
 */
@Immutable
data class CampusDataSnapshot(
    val users: List<User> = emptyList(),
    val activeSessions: List<ActiveSession> = emptyList(),
    val courses: List<Course> = emptyList(),
    val courseMaterials: List<CourseMaterial> = emptyList(),
    val courseStudents: List<CourseStudent> = emptyList(),
    val enrollmentRecords: List<EnrollmentRecord> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val transcriptEntries: List<TranscriptEntry> = emptyList(),
    val instructorFeedbacks: List<InstructorFeedback> = emptyList(),
    val studentGradeRows: List<StudentGradeRow> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val roomsAndBuildings: List<RoomBuildingInfo> = emptyList(),
    val exams: List<ExamItem> = emptyList(),
    val examNotifications: List<ExamNotification> = emptyList(),
    val attendanceRecords: List<AttendanceRecord> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val campusEvents: List<CampusEvent> = emptyList(),
    val eventFeedbacks: List<EventFeedback> = emptyList(),
    val libraryBooks: List<LibraryBook> = emptyList(),
    val libraryLoanHistory: List<LibraryLoanHistoryItem> = emptyList(),
    val departmentContacts: List<DepartmentContact> = emptyList(),
    val universityServices: List<UniversityService> = emptyList(),
    val conversations: List<ChatConversation> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val blockedUsers: List<BlockedUserItem> = emptyList(),
    val sharedMediaItems: List<SharedMediaItem> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val adminRequests: List<AdminRequest> = emptyList(),
    val supportTickets: List<SupportTicket> = emptyList(),
    val complaints: List<ComplaintItem> = emptyList(),
    val faqs: List<FaqItem> = emptyList(),
    val socialPosts: List<SocialPost> = emptyList(),
    val savedPostIds: Set<String> = emptySet(),
    val studentGroups: List<StudentGroup> = emptyList(),
    val universityClubs: List<UniversityClub> = emptyList(),
    val faculties: List<FacultyItem> = emptyList(),
    val departments: List<DepartmentItem> = emptyList(),
    val rolePermissions: List<RolePermissionItem> = emptyList(),
    val systemActivities: List<SystemActivityItem> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList(),
    val analyticsSummary: AnalyticsSummary? = null,
    val systemSettings: List<SystemSettingItem> = emptyList(),
    val financeAssessments: List<FinanceAssessmentDto> = emptyList(),
    val paymentTransactions: List<PaymentTransactionItem> = emptyList(),
    val programs: List<ProgramDto> = emptyList(),
    val terms: List<TermDto> = emptyList(),
    val currentTermLabel: String = "",
    val institutionId: String = "",
    val institutionName: String = "",
    val institutionNumericId: String = "",
    val studentNumericId: String = "",
)

/**
 * In-memory snapshot holder & academic domain helpers for SGU.
 */
class CampusRepository(
    initialData: CampusDataSnapshot = CampusDataSnapshot()
) {
    private var snapshot: CampusDataSnapshot = initialData

    fun current(): CampusDataSnapshot = snapshot

    fun update(transform: (CampusDataSnapshot) -> CampusDataSnapshot): CampusDataSnapshot {
        snapshot = transform(snapshot)
        return snapshot
    }

    fun clear() {
        snapshot = CampusDataSnapshot()
    }

    companion object {
        /**
         * Converts a percentage score (0..100) into the SGU standard letter grade.
         */
        fun scoreToLetterGrade(percent: Double): String = when {
            percent >= 95.0 -> "A+"
            percent >= 90.0 -> "A"
            percent >= 85.0 -> "A-"
            percent >= 80.0 -> "B+"
            percent >= 75.0 -> "B"
            percent >= 70.0 -> "B-"
            percent >= 65.0 -> "C+"
            percent >= 60.0 -> "C"
            percent >= 55.0 -> "D+"
            percent >= 50.0 -> "D"
            else -> "F"
        }

        fun letterToGradePoints(letter: String): Double = when (letter.uppercase()) {
            "A+", "A" -> 4.0
            "A-" -> 3.7
            "B+" -> 3.3
            "B" -> 3.0
            "B-" -> 2.7
            "C+" -> 2.3
            "C" -> 2.0
            "D+" -> 1.7
            "D" -> 1.0
            else -> 0.0
        }

        /**
         * Computes weighted GPA from course credit/grade pairs, rounded to 2 decimal places.
         */
        fun calculateGpa(entries: List<Pair<Int, Double>>): Double {
            val totalCredits = entries.sumOf { it.first }
            if (totalCredits <= 0) return 0.0
            val weighted = entries.sumOf { it.first * it.second }
            return ((weighted / totalCredits) * 100.0).roundToInt() / 100.0
        }

        /**
         * Enforces SGU grade governance lifecycle:
         * - Draft -> Submitted: TA, Dept Head, Academic Affairs, Admin
         * - Submitted -> Approved / Draft (return): Dept Head, Academic Affairs, Admin
         * - Approved -> Published: Academic Affairs, Admin
         */
        fun canTransitionGradeStatus(
            role: UserRole,
            from: GradeStatus,
            to: GradeStatus
        ): Boolean = when {
            from == GradeStatus.DRAFT && to == GradeStatus.SUBMITTED ->
                role.canManageGrades
            from == GradeStatus.SUBMITTED && to == GradeStatus.APPROVED ->
                role.canApproveGrades
            from == GradeStatus.SUBMITTED && to == GradeStatus.DRAFT ->
                role.canApproveGrades
            from == GradeStatus.APPROVED && to == GradeStatus.PUBLISHED ->
                role.canPublishGrades
            else -> false
        }
    }
}
