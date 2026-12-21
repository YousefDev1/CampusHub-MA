package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils.formatStatusLabel
import com.sgu.app.core.data.mapper.MapperUtils.formatTimestamp
import com.sgu.app.core.data.mapper.MapperUtils.initialsFromName
import com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*

/** Pure mapping functions translating live Campus Hub API (`api/v1`) DTOs into domain models. */
object SguBackendMapper {

    fun mapRoleSlug(slug: String?): UserRole = when (slug?.trim()?.lowercase()) {
        "student" -> UserRole.STUDENT
        "instructor" -> UserRole.TEACHING_ASSISTANT
        "admin" -> UserRole.ADMIN
        else -> UserRole.STUDENT
    }

    fun mapGradeStatus(status: String?): GradeStatus = when (status?.trim()?.lowercase()) {
        "draft" -> GradeStatus.DRAFT
        "submitted", "pending_approval" -> GradeStatus.SUBMITTED
        "approved" -> GradeStatus.APPROVED
        "published", "final" -> GradeStatus.PUBLISHED
        else -> GradeStatus.DRAFT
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
        val safeNumber = sanitizeDisplayLabel(dtoStudentNumber)
        val nameEn = sanitizeDisplayLabel(dtoStudentName)
            .ifBlank { matchedUser?.nameEn.orEmpty() }
            .ifBlank { if (matchesCurrentUser) currentUser.nameEn else "" }
            .ifBlank { safeNumber }
            .ifBlank { "Student" }
        val nameAr = sanitizeDisplayLabel(dtoStudentNameAr)
            .ifBlank { sanitizeDisplayLabel(dtoStudentName) }
            .ifBlank { matchedUser?.nameAr.orEmpty() }
            .ifBlank { if (matchesCurrentUser) currentUser.nameAr else "" }
            .ifBlank { safeNumber }
            .ifBlank { "Student" }
        return ResolvedStudentIdentity(studentId = studentId, nameEn = nameEn, nameAr = nameAr)
    }
}

fun SguBackendMapper.mapFaculty(dto: FacultyDto): FacultyItem = FacultyItem(
    id = dto.id,
    code = dto.code,
    nameEn = dto.name,
    nameAr = dto.name,
    deanEn = "",
    deanAr = "",
    departmentsCount = 0,
    studentsCount = 0,
    activeCoursesCount = 0,
)

fun SguBackendMapper.mapDepartment(
    dto: DepartmentDto,
    facultiesById: Map<String, FacultyDto> = emptyMap(),
): DepartmentItem {
    val facName = dto.faculty_id?.let { facultiesById[it]?.name }.orEmpty()
    return DepartmentItem(
        id = dto.id,
        facultyId = dto.faculty_id.orEmpty(),
        code = dto.code,
        nameEn = dto.name,
        nameAr = dto.name,
        headNameEn = dto.head_name.orEmpty(),
        headNameAr = dto.head_name.orEmpty(),
        facultyNameEn = facName,
        facultyNameAr = facName,
        studentsCount = 0,
        coursesCount = 0,
    )
}

fun SguBackendMapper.mapRoom(dto: RoomDto): RoomBuildingInfo {
    val building = dto.building?.takeIf { it.isNotBlank() }.orEmpty()
    val roomTypeLabel = dto.room_type?.let { formatStatusLabel(it) }.orEmpty()
    return RoomBuildingInfo(
        id = dto.id,
        roomCode = dto.code,
        buildingEn = building,
        buildingAr = building,
        floorEn = "",
        floorAr = "",
        capacity = dto.capacity,
        typeEn = roomTypeLabel,
        typeAr = roomTypeLabel,
        facilitiesEn = dto.room_type?.let { listOf(roomTypeLabel) } ?: emptyList(),
        facilitiesAr = emptyList(),
        directionsEn = building,
        directionsAr = building,
    )
}

fun SguBackendMapper.mapAnalytics(dto: AnalyticsDto): AnalyticsSummary = AnalyticsSummary(
    totalUsers = dto.total_users,
    totalCourses = dto.total_courses,
    totalEnrollments = dto.total_enrollments,
    announcementsPublished = dto.announcements_published,
    eventsTotal = dto.events_total,
    systemTimestamp = formatTimestamp(dto.system_timestamp),
)

fun SguBackendMapper.mapUser(
    dto: AuthMeDto,
    totalRequiredCredits: Int = 0,
    institutionNumericId: String = "",
    studentNumericId: String = "",
): User {
    val primaryRole = selectPrimaryRole(dto.roles)
    val role = mapRoleSlug(primaryRole?.slug)
    val ap = dto.academic_profile
    val institutionName = dto.institution?.name?.takeIf { it.isNotBlank() }.orEmpty()
    val facultyName = (dto.faculty_name ?: ap?.faculty_name)?.takeIf { it.isNotBlank() } ?: institutionName
    val deptName = (dto.department_name ?: ap?.department_name)?.takeIf { it.isNotBlank() }
        ?: primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()
    val nameAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: dto.name
    val bio = dto.bio.orEmpty()
    val resolvedUniversityId = sanitizeDisplayLabel(dto.university_id ?: ap?.university_id)
        .ifBlank { sanitizeDisplayLabel(dto.user_code) }
    val resolvedStudentNumId = (dto.student_id ?: ap?.student_id)?.takeIf { it.isNotBlank() } ?: studentNumericId
    val resolvedAcademicLevel = (dto.academic_level ?: ap?.academic_level)?.takeIf { it.isNotBlank() }
    val resolvedAdvisor = (dto.advisor_name ?: ap?.advisor_name)?.takeIf { it.isNotBlank() }
    val resolvedGpa = dto.gpa ?: ap?.gpa
    val resolvedCompletedCredits = dto.completed_credits ?: ap?.completed_credits ?: 0
    val resolvedRequiredCredits = (dto.total_required_credits ?: ap?.total_required_credits)
        ?.takeIf { it > 0 } ?: totalRequiredCredits

    return User(
        id = dto.effectiveId,
        nameEn = dto.name,
        nameAr = nameAr,
        email = dto.email,
        role = role,
        universityId = resolvedUniversityId,
        facultyEn = facultyName,
        facultyAr = facultyName,
        departmentEn = deptName.ifBlank { role.displayNameEn },
        departmentAr = deptName.ifBlank { role.displayNameAr },
        avatarInitials = initialsFromName(dto.name),
        academicLevelEn = resolvedAcademicLevel,
        academicLevelAr = resolvedAcademicLevel,
        gpa = resolvedGpa,
        phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
        bioEn = bio,
        bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
        advisorNameEn = resolvedAdvisor,
        advisorNameAr = resolvedAdvisor,
        completedCredits = resolvedCompletedCredits,
        totalRequiredCredits = resolvedRequiredCredits,
        isActive = dto.status.equals("active", ignoreCase = true),
        avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
        preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
        timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
        institutionNumericId = institutionNumericId,
        studentNumericId = resolvedStudentNumId,
        facultyId = dto.faculty_id.orEmpty(),
        departmentId = dto.department_id.orEmpty(),
        employeeNumericId = dto.employee_id.orEmpty(),
    )
}

fun SguBackendMapper.mapDirectoryUser(dto: DirectoryUserDto, institutionName: String = ""): User {
    val primaryRole = selectPrimaryRole(dto.roles)
    val role = mapRoleSlug(primaryRole?.slug)
    val deptName = primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()
    val displayEn = dto.name.ifBlank { dto.email }
    val displayAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: displayEn
    val bio = dto.bio.orEmpty()

    val resolvedFaculty = dto.faculty_name?.takeIf { it.isNotBlank() } ?: institutionName
    val resolvedDept = dto.department_name?.takeIf { it.isNotBlank() } ?: deptName

    return User(
        id = dto.effectiveId,
        nameEn = displayEn,
        nameAr = displayAr,
        email = dto.email,
        role = role,
        universityId = sanitizeDisplayLabel(dto.university_id).ifBlank { sanitizeDisplayLabel(dto.user_code) },
        facultyEn = resolvedFaculty,
        facultyAr = resolvedFaculty,
        departmentEn = resolvedDept.ifBlank { role.displayNameEn },
        departmentAr = resolvedDept.ifBlank { role.displayNameAr },
        avatarInitials = initialsFromName(displayEn),
        phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
        bioEn = bio,
        bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
        totalRequiredCredits = 0,
        isActive = dto.status.equals("active", ignoreCase = true),
        avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
        preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
        timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
        studentNumericId = dto.student_id.orEmpty(),
        facultyId = dto.faculty_id.orEmpty(),
        departmentId = dto.department_id.orEmpty(),
        employeeNumericId = dto.employee_id.orEmpty(),
    )
}

internal fun SguBackendMapper.selectPrimaryRole(roles: List<AuthRoleDto>): AuthRoleDto? {
    if (roles.isEmpty()) return null
    val priority = listOf("admin", "instructor", "student")
    return roles.minByOrNull { role ->
        val idx = priority.indexOf(role.slug.trim().lowercase())
        if (idx >= 0) idx else Int.MAX_VALUE
    } ?: roles.first()
}
