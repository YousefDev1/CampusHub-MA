package com.sgu.app.core.data

import androidx.compose.runtime.Immutable

import com.sgu.app.core.domain.academic.AcademicGradingRules
import com.sgu.app.core.model.*
import kotlinx.serialization.Serializable
import kotlinx.coroutines.flow.*

/**
 * Immutable data snapshot backing [SguRepository] and [com.sgu.app.state.SguAppState].
 * Defaults strictly to empty collections so zero static/fake data ever appears in production.
 */
@Immutable
@Serializable
data class SguDataSnapshot(
    val users: List<User> = emptyList(),
    val courses: List<Course> = emptyList(),
    val archivedCourses: List<Course> = emptyList(),
    val courseMaterials: List<CourseMaterial> = emptyList(),
    val enrollmentRecords: List<EnrollmentRecord> = emptyList(),
    val grades: List<GradeItem> = emptyList(),
    val transcriptEntries: List<TranscriptEntry> = emptyList(),
    val studentGradeRows: List<StudentGradeRow> = emptyList(),
    val timetable: List<TimetableEntry> = emptyList(),
    val roomsAndBuildings: List<RoomBuildingInfo> = emptyList(),
    val announcements: List<Announcement> = emptyList(),
    val events: List<SguEvent> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val faculties: List<FacultyItem> = emptyList(),
    val departments: List<DepartmentItem> = emptyList(),
    val analyticsSummary: AnalyticsSummary? = null,
    val programs: List<AcademicProgram> = emptyList(),
    val terms: List<AcademicTerm> = emptyList(),
    val currentTermLabel: String = "",
    val institutionId: String = "",
    val institutionName: String = "",
    val institutionNumericId: String = "",
    val studentNumericId: String = "",
)

/** Offline cache contract for the weekly timetable. */
interface TimetableCache {
    suspend fun loadTimetable(): List<TimetableEntry>
    suspend fun replaceTimetable(entries: List<TimetableEntry>)
}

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
    }
}
