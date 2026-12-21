package com.sgu.app.core.data

import com.sgu.app.core.model.*

/**
 * Pure mapping functions translating live Campus Hub API (`api/v1`) DTOs into SGU domain models.
 */
object SguBackendMapper {

    // -----------------------------------------------------------------------
    // Role & Status Mappers (Student, Instructor, Admin)
    // -----------------------------------------------------------------------

    fun mapRoleSlug(slug: String?): UserRole {
        return when (slug?.trim()?.lowercase()) {
            "student" -> UserRole.STUDENT
            "instructor" -> UserRole.TEACHING_ASSISTANT
            "admin" -> UserRole.ADMIN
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

    internal data class ResolvedStudentIdentity(
        val studentId: String,
        val nameEn: String,
        val nameAr: String,
    )

    internal fun resolveStudentIdentity(
        rawStudentId: String?,
        currentUser: User?,
        usersById: Map<String, User>,
        dtoStudentName: String? = null,
        dtoStudentNameAr: String? = null,
        dtoStudentNumber: String? = null,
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
        val safeNumber = com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel(dtoStudentNumber)
        val nameEn = com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel(dtoStudentName)
            .ifBlank { matchedUser?.nameEn.orEmpty() }
            .ifBlank { if (matchesCurrentUser) currentUser.nameEn else "" }
            .ifBlank { safeNumber }
            .ifBlank { "Student" }
        val nameAr = com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel(dtoStudentNameAr)
            .ifBlank { com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel(dtoStudentName) }
            .ifBlank { matchedUser?.nameAr.orEmpty() }
            .ifBlank { if (matchesCurrentUser) currentUser.nameAr else "" }
            .ifBlank { safeNumber }
            .ifBlank { "طالب" }
        return ResolvedStudentIdentity(studentId = studentId, nameEn = nameEn, nameAr = nameAr)
    }
}
