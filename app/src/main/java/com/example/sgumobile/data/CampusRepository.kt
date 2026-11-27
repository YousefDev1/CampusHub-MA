package com.example.sgumobile.data

import com.example.sgumobile.model.*
import kotlin.math.roundToInt

/**
 * Immutable data snapshot backing [CampusRepository] and [com.example.sgumobile.state.CampusAppState].
 */
data class CampusDataSnapshot(
    val users: List<User> = SampleData.users,
    val activeSessions: List<ActiveSession> = SampleData.activeSessions,
    val courses: List<Course> = SampleData.courses,
    val courseMaterials: List<CourseMaterial> = SampleData.courseMaterials,
    val courseStudents: List<CourseStudent> = SampleData.courseStudents,
    val enrollmentRecords: List<EnrollmentRecord> = SampleData.enrollmentRecords,
    val assignments: List<Assignment> = SampleData.assignments,
    val grades: List<GradeItem> = SampleData.grades,
    val transcriptEntries: List<TranscriptEntry> = SampleData.transcriptEntries,
    val instructorFeedbacks: List<InstructorFeedback> = SampleData.instructorFeedbacks,
    val studentGradeRows: List<StudentGradeRow> = SampleData.studentGradeRows,
    val timetable: List<TimetableEntry> = SampleData.timetable,
    val roomsAndBuildings: List<RoomBuildingInfo> = SampleData.roomsAndBuildings,
    val exams: List<ExamItem> = SampleData.exams,
    val examNotifications: List<ExamNotification> = SampleData.examNotifications,
    val attendanceRecords: List<AttendanceRecord> = SampleData.attendanceRecords,
    val announcements: List<Announcement> = SampleData.announcements,
    val campusEvents: List<CampusEvent> = SampleData.campusEvents,
    val eventFeedbacks: List<EventFeedback> = SampleData.eventFeedbacks,
    val libraryBooks: List<LibraryBook> = SampleData.libraryBooks,
    val departmentContacts: List<DepartmentContact> = SampleData.departmentContacts,
    val universityServices: List<UniversityService> = SampleData.universityServices,
    val conversations: List<ChatConversation> = SampleData.conversations,
    val chatMessages: List<ChatMessage> = SampleData.chatMessages,
    val sharedMediaItems: List<SharedMediaItem> = SampleData.sharedMediaItems,
    val notifications: List<NotificationItem> = SampleData.notifications,
    val adminRequests: List<AdminRequest> = SampleData.adminRequests,
    val supportTickets: List<SupportTicket> = SampleData.supportTickets,
    val complaints: List<ComplaintItem> = SampleData.complaints,
    val faqs: List<FaqItem> = SampleData.faqs,
    val socialPosts: List<SocialPost> = SampleData.socialPosts,
    val studentGroups: List<StudentGroup> = SampleData.studentGroups,
    val universityClubs: List<UniversityClub> = SampleData.universityClubs,
    val faculties: List<FacultyItem> = SampleData.faculties,
    val departments: List<DepartmentItem> = SampleData.departments,
    val rolePermissions: List<RolePermissionItem> = SampleData.rolePermissions,
    val systemActivities: List<SystemActivityItem> = SampleData.systemActivities,
    val auditLogs: List<AuditLogEntry> = SampleData.auditLogs
)

/**
 * In-memory repository & academic domain helpers for SGU.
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

    fun demoUserForRole(role: UserRole): User =
        snapshot.users.firstOrNull { it.role == role } ?: SampleData.userForRole(role)

    fun authenticate(identifier: String, password: String): User? {
        val clean = identifier.trim().lowercase()
        if (clean.length < 2 || password.length < 4) return null

        // Direct match on university/staff ID, username prefix (before @), or full display name
        val directMatch = snapshot.users.firstOrNull { user ->
            val username = user.email.substringBefore("@").lowercase()
            user.universityId.lowercase() == clean ||
                username == clean ||
                user.email.lowercase() == clean ||
                user.nameEn.lowercase() == clean
        }
        if (directMatch != null) return directMatch

        // Non-student staff/admin username aliases
        val roleAlias = when (clean) {
            "admin", "adm", "administrator" -> UserRole.ADMIN
            "ta", "instructor", "salma", "lecturer" -> UserRole.TEACHING_ASSISTANT
            "student_affairs", "affairs", "sa", "nourhan" -> UserRole.STAFF_STUDENT_AFFAIRS
            "academic", "academic_affairs", "registrar", "aa", "tarek" -> UserRole.STAFF_ACADEMIC_AFFAIRS
            "dept_head", "head", "dh", "hisham" -> UserRole.STAFF_DEPT_HEAD
            "support", "helpdesk", "it", "sup", "omar" -> UserRole.STAFF_SUPPORT
            "student", "yousef" -> UserRole.STUDENT
            else -> null
        }
        if (roleAlias != null) {
            return snapshot.users.firstOrNull { it.role == roleAlias }
        }

        // Allow any numeric 6+ digit student ID in demo mode
        if (clean.length >= 6 && clean.all { it.isDigit() }) {
            return snapshot.users.firstOrNull { it.role == UserRole.STUDENT }
        }
        return null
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
