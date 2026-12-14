package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure mapping functions translating live Campus Hub API (`api/v1`) DTOs into SGU domain models.
 */
object SguBackendMapper {

    // -----------------------------------------------------------------------
    // Role & Status Mappers (13 Backend System Roles)
    // -----------------------------------------------------------------------

    fun mapRoleSlug(slug: String?): UserRole {
        return when (slug?.trim()?.lowercase()) {
            "student" -> UserRole.STUDENT
            "instructor", "teaching_assistant", "ta", "lecturer", "faculty",
            "professor", "assistant_professor", "associate_professor", "doctor" -> UserRole.TEACHING_ASSISTANT
            "admin", "super_admin", "administrator", "system_admin",
            "university_admin", "campus_admin", "faculty_admin",
            "dean", "faculty_dean", "dean_of_faculty" -> UserRole.ADMIN
            "academic_affairs", "staff_academic_affairs", "registrar",
            "academic_advisor", "advisor" -> UserRole.STAFF_ACADEMIC_AFFAIRS
            "student_affairs", "student_affairs_staff", "staff_student_affairs" -> UserRole.STAFF_STUDENT_AFFAIRS
            "dept_head", "department_head", "staff_dept_head", "head", "head_of_department" -> UserRole.STAFF_DEPT_HEAD
            "support_agent", "support", "staff_support", "helpdesk",
            "it_support", "technical_support", "it_staff" -> UserRole.STAFF_SUPPORT
            "finance_officer", "finance", "finance_staff" -> UserRole.STAFF_FINANCE
            "staff", "general_staff" -> UserRole.STAFF_GENERAL
            else -> UserRole.STAFF_GENERAL
        }
    }

    fun mapGradeStatus(status: String?): GradeStatus {
        return when (status?.trim()?.lowercase()) {
            "draft" -> GradeStatus.DRAFT
            "submitted", "pending_approval" -> GradeStatus.SUBMITTED
            "approved" -> GradeStatus.APPROVED
            "published", "final" -> GradeStatus.PUBLISHED
            else -> GradeStatus.DRAFT
        }
    }

    fun mapAssignmentStatus(status: String?): AssignmentStatus {
        return when (status?.trim()?.lowercase()) {
            "submitted", "completed", "turned_in" -> AssignmentStatus.SUBMITTED
            "graded", "evaluated" -> AssignmentStatus.GRADED
            "late", "overdue" -> AssignmentStatus.LATE
            else -> AssignmentStatus.PENDING
        }
    }

    fun mapAttendanceStatus(status: String?): AttendanceStatus {
        return when (status?.trim()?.lowercase()) {
            "present", "attended" -> AttendanceStatus.PRESENT
            "absent", "missed" -> AttendanceStatus.ABSENT
            "excused" -> AttendanceStatus.EXCUSED
            "late", "tardy" -> AttendanceStatus.LATE
            else -> AttendanceStatus.ABSENT
        }
    }

    // -----------------------------------------------------------------------
    // User & Auth
    // -----------------------------------------------------------------------

    // Delta Sync Merge Helper
    // -----------------------------------------------------------------------

    fun mergeDeltaEntities(
        current: SguDataSnapshot,
        delta: DeltaSyncEntitiesDto,
        coursesById: Map<String, CourseDto> = emptyMap(),
        offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
        currentUser: User? = null,
        roomsById: Map<String, RoomDto> = emptyMap(),
        termsById: Map<String, TermDto> = emptyMap(),
        usersById: Map<String, User> = emptyMap(),
        sectionToOfferingId: Map<String, String> = emptyMap(),
    ): SguDataSnapshot {
        val mergedEnrollments = upsertById(
            current.enrollmentRecords,
            delta.enrollments.map {
                mapEnrollment(it, coursesById, offeringsById, currentUser, termsById, usersById)
            },
        ) { it.id }

        val mergedTimetable = upsertById(
            current.timetable,
            delta.timetable_events.map {
                mapTimetableEntry(it, coursesById, offeringsById, roomsById, sectionToOfferingId)
            },
        ) { it.id }

        val mergedAssignments = upsertById(
            current.assignments,
            delta.assignments.map { mapAssignment(it, coursesById, offeringsById) },
        ) { it.id }

        val mergedAnnouncements = upsertById(
            current.announcements,
            delta.announcements.map { mapAnnouncement(it, usersById) },
            prependNew = true,
        ) { it.id }

        val mergedNotifications = upsertById(
            current.notifications,
            delta.notifications.map { mapNotification(it) },
            prependNew = true,
        ) { it.id }

        return current.copy(
            enrollmentRecords = mergedEnrollments,
            timetable = mergedTimetable,
            assignments = mergedAssignments,
            announcements = mergedAnnouncements,
            notifications = mergedNotifications,
        )
    }

    // -----------------------------------------------------------------------
    // Internal Formatting & Lookup Helpers
    // -----------------------------------------------------------------------

    fun <T> upsertById(
        existing: List<T>,
        incoming: List<T>,
        prependNew: Boolean = false,
        idSelector: (T) -> String,
    ): List<T> {
        if (incoming.isEmpty()) return existing
        val incomingById = incoming.associateBy(idSelector)
        val existingIds = existing.mapTo(HashSet()) { idSelector(it) }
        val updatedExisting = existing.map { item -> incomingById[idSelector(item)] ?: item }
        val brandNew = incoming.filter { idSelector(it) !in existingIds }
        return if (prependNew) brandNew + updatedExisting else updatedExisting + brandNew
    }

    fun formatTimestamp(raw: String?): String = MapperUtils.formatTimestamp(raw)

    fun extractDate(raw: String?): String = MapperUtils.extractDate(raw)

    fun extractTime(raw: String?): String = MapperUtils.extractTime(raw)

    internal data class ResolvedStudentIdentity(
        val studentId: String,
        val nameEn: String,
        val nameAr: String,
    )

    internal fun resolveStudentIdentity(
        rawStudentId: String?,
        currentUser: User?,
        usersById: Map<String, User>,
    ): ResolvedStudentIdentity {
        val cleanId = rawStudentId?.takeIf { it.isNotBlank() }
        val matchedUser = cleanId?.let { usersById[it] }
        val matchesCurrentUser = currentUser != null && (
            (cleanId != null && (
                cleanId == currentUser.id ||
                    cleanId == currentUser.studentNumericId ||
                    cleanId == currentUser.universityId
                )) ||
                (cleanId == null && currentUser.role == UserRole.STUDENT)
            )
        val studentId = cleanId
            ?: if (currentUser?.role == UserRole.STUDENT) currentUser.universityId else ""
        val nameEn = matchedUser?.nameEn
            ?: if (matchesCurrentUser) currentUser.nameEn else cleanId?.let { "Student #$it" }.orEmpty()
        val nameAr = matchedUser?.nameAr
            ?: if (matchesCurrentUser) currentUser.nameAr else cleanId?.let { "طالب #$it" }.orEmpty()
        return ResolvedStudentIdentity(studentId = studentId, nameEn = nameEn, nameAr = nameAr)
    }

    private val HASHTAG_REGEX = Regex("""#([A-Za-z0-9_\u0600-\u06FF]+)""")

    internal fun extractHashtags(content: String): List<String> {
        if (content.isBlank()) return emptyList()
        return HASHTAG_REGEX.findAll(content)
            .map { it.groupValues[1] }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    internal fun inferCommunityCategory(tags: List<String>): Pair<String, String> {
        if (tags.isEmpty()) return "" to ""
        val lower = tags.map { it.lowercase() }
        return when {
            lower.any { it.contains("research") || it.contains("ai") || it.contains("paper") } ->
                "Research" to "الأبحاث"
            lower.any { it.contains("study") || it.contains("exam") || it.contains("officehours") } ->
                "Study tips" to "نصائح الدراسة"
            lower.any { it.contains("project") || it.contains("cs") || it.contains("android") || it.contains("kotlin") } ->
                "Projects" to "المشاريع"
            lower.any { it.contains("campus") || it.contains("event") } ->
                "Campus life" to "الحياة الجامعية"
            else -> "" to ""
        }
    }

    internal fun extractJsonLabel(element: JsonElement?, vararg keys: String): String? {
        if (element == null) return null
        return when (element) {
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonObject -> keys.firstNotNullOfOrNull { key ->
                (element[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            }
            else -> null
        }
    }

    internal fun initialsFromName(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> ""
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    internal fun formatStatusLabel(raw: String): String {
        return raw.trim()
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
    }

    internal fun mapEnrollmentStatusAr(status: String): String {
        return when (status.trim().lowercase()) {
            "enrolled", "active" -> "مسجل"
            "waitlisted" -> "قائمة انتظار"
            "dropped", "withdrawn" -> "منسحب"
            "completed", "passed" -> "مكتمل"
            "pending" -> "قيد الانتظار"
            else -> status
        }
    }

    internal fun dayOfWeekLabels(dayIndex: Int): Pair<String, String> = when (dayIndex) {
        0 -> "Saturday" to "السبت"
        1 -> "Sunday" to "الأحد"
        2 -> "Monday" to "الاثنين"
        3 -> "Tuesday" to "الثلاثاء"
        4 -> "Wednesday" to "الأربعاء"
        5 -> "Thursday" to "الخميس"
        6 -> "Friday" to "الجمعة"
        else -> "Saturday" to "السبت"
    }

    internal fun fallbackId(prefix: String, part1: String?, part2: String?): String {
        val hash = abs("${part1.orEmpty()}|${part2.orEmpty()}".hashCode())
        return "$prefix-$hash"
    }
}
