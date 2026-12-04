package com.sgu.app.data

import androidx.compose.runtime.Immutable

import com.sgu.app.domain.academic.AcademicGradingRules
import com.sgu.app.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Immutable data snapshot backing [SguRepository] and [com.sgu.app.state.SguAppState].
 * Defaults strictly to empty collections so zero static/fake data ever appears in production.
 */
@Immutable
data class SguDataSnapshot(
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
    val events: List<SguEvent> = emptyList(),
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
    val financeAssessments: List<FinanceAssessment> = emptyList(),
    val paymentTransactions: List<PaymentTransactionItem> = emptyList(),
    val programs: List<AcademicProgram> = emptyList(),
    val terms: List<AcademicTerm> = emptyList(),
    val currentTermLabel: String = "",
    val institutionId: String = "",
    val institutionName: String = "",
    val institutionNumericId: String = "",
    val studentNumericId: String = "",
)

/**
 * Abstraction for in-memory snapshot state, enabling test fakes and decoupled ViewModels.
 */
interface SguSnapshotStore {
    val snapshotFlow: StateFlow<SguDataSnapshot>
    fun current(): SguDataSnapshot
    fun update(transform: (SguDataSnapshot) -> SguDataSnapshot): SguDataSnapshot
    fun clear()
}

/**
 * In-memory snapshot holder & academic domain helpers for SGU.
 */
class SguRepository(
    initialData: SguDataSnapshot = SguDataSnapshot()
) : SguSnapshotStore {
    private val lock = Any()

    @Volatile
    private var snapshot: SguDataSnapshot = initialData
    private val _snapshotFlow = MutableStateFlow(initialData)
    override val snapshotFlow: StateFlow<SguDataSnapshot> = _snapshotFlow.asStateFlow()

    override fun current(): SguDataSnapshot = snapshot

    override fun update(transform: (SguDataSnapshot) -> SguDataSnapshot): SguDataSnapshot =
        synchronized(lock) {
            val next = transform(snapshot)
            snapshot = next
            _snapshotFlow.value = next
            next
        }

    override fun clear(): Unit = synchronized(lock) {
        val empty = SguDataSnapshot()
        snapshot = empty
        _snapshotFlow.value = empty
    }

    companion object {
        fun scoreToLetterGrade(percent: Double): String =
            AcademicGradingRules.scoreToLetterGrade(percent)

        fun letterToGradePoints(letter: String): Double =
            AcademicGradingRules.letterToGradePoints(letter)

        fun calculateGpa(entries: List<Pair<Int, Double>>): Double =
            AcademicGradingRules.calculateGpa(entries)

        fun canTransitionGradeStatus(
            role: UserRole,
            from: GradeStatus,
            to: GradeStatus
        ): Boolean = AcademicGradingRules.canTransitionGradeStatus(role, from, to)
    }
}
