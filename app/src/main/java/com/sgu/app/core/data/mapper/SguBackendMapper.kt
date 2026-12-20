package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils.upsertById
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*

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
            else -> UserRole.STUDENT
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
            announcements = mergedAnnouncements,
            notifications = mergedNotifications,
        )
    }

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
}
