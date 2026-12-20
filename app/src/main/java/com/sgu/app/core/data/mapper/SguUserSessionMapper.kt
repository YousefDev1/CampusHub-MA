package com.sgu.app.core.data

import com.sgu.app.core.model.*
import com.sgu.app.core.data.mapper.MapperUtils.initialsFromName
import com.sgu.app.core.network.*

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
    val resolvedUniversityId = (dto.university_id ?: ap?.university_id)?.takeIf { it.isNotBlank() }
        ?: dto.user_code?.takeIf { it.isNotBlank() }
        ?: dto.public_id
        ?: dto.effectiveId
    val resolvedStudentNumId = (dto.student_id ?: ap?.student_id)?.takeIf { it.isNotBlank() }
        ?: studentNumericId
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
    )
}

fun SguBackendMapper.mapDirectoryUser(dto: DirectoryUserDto, institutionName: String = ""): User {
    val primaryRole = selectPrimaryRole(dto.roles)
    val role = mapRoleSlug(primaryRole?.slug)
    val deptName = primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()
    val displayEn = dto.name.ifBlank { dto.email }
    val displayAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: displayEn
    val bio = dto.bio.orEmpty()

    return User(
        id = dto.effectiveId,
        nameEn = displayEn,
        nameAr = displayAr,
        email = dto.email,
        role = role,
        universityId = dto.public_id ?: dto.effectiveId,
        facultyEn = institutionName,
        facultyAr = institutionName,
        departmentEn = deptName.ifBlank { role.displayNameEn },
        departmentAr = deptName.ifBlank { role.displayNameAr },
        avatarInitials = initialsFromName(displayEn),
        phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
        bioEn = bio,
        bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
        totalRequiredCredits = 0,
        isActive = dto.status.equals("active", ignoreCase = true),
        avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
        preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
        timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
    )
}

internal fun SguBackendMapper.selectPrimaryRole(roles: List<AuthRoleDto>): AuthRoleDto? {
    if (roles.isEmpty()) return null
    val priority = listOf(
        "super_admin", "university_admin", "campus_admin", "faculty_admin", "dean", "admin",
        "instructor", "teaching_assistant", "student"
    )
    return roles.minByOrNull { role ->
        val idx = priority.indexOf(role.slug.trim().lowercase())
        if (idx >= 0) idx else Int.MAX_VALUE
    } ?: roles.first()
}
