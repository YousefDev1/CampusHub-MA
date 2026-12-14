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
        twoFactorEnabled = dto.two_factor_enabled,
        avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
        preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
        timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
        institutionNumericId = institutionNumericId,
        studentNumericId = resolvedStudentNumId,
    )
}

fun SguBackendMapper.mapUser(dto: AuthLoginUserDto, role: UserRole = UserRole.STUDENT): User {
    val nameAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: dto.name
    val bio = dto.bio.orEmpty()
    return User(
        id = dto.effectiveId,
        nameEn = dto.name,
        nameAr = nameAr,
        email = dto.email,
        role = role,
        universityId = dto.user_code?.takeIf { it.isNotBlank() } ?: dto.public_id ?: dto.effectiveId,
        facultyEn = "",
        facultyAr = "",
        departmentEn = role.displayNameEn,
        departmentAr = role.displayNameAr,
        avatarInitials = initialsFromName(dto.name),
        phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
        bioEn = bio,
        bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
        totalRequiredCredits = 0,
        isActive = dto.status.equals("active", ignoreCase = true),
        twoFactorEnabled = dto.two_factor_enabled,
        avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
        preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
        timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
        institutionNumericId = dto.institution_id.orEmpty(),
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
        twoFactorEnabled = dto.two_factor_enabled,
        avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
        preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
        timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
    )
}

internal fun SguBackendMapper.selectPrimaryRole(roles: List<AuthRoleDto>): AuthRoleDto? {
    if (roles.isEmpty()) return null
    val priority = listOf(
        "super_admin", "university_admin", "campus_admin", "faculty_admin", "dean", "admin",
        "academic_affairs", "registrar", "department_head", "dept_head",
        "student_affairs_staff", "student_affairs", "finance_officer",
        "support_agent", "academic_advisor", "advisor", "instructor", "teaching_assistant",
        "staff", "student"
    )
    return roles.minByOrNull { role ->
        val idx = priority.indexOf(role.slug.trim().lowercase())
        if (idx >= 0) idx else Int.MAX_VALUE
    } ?: roles.first()
}

// -----------------------------------------------------------------------
// Courses, Offerings, Materials & Enrollments
// -----------------------------------------------------------------------


internal fun SguBackendMapper.formatPlatformName(raw: String?): String = when (raw?.trim()?.lowercase()) {
    null, "" -> ""
    "android" -> "Android"
    "ios" -> "iOS"
    "web" -> "Web"
    "macos" -> "macOS"
    "windows" -> "Windows"
    else -> raw.trim().replaceFirstChar { it.uppercaseChar() }
}

fun SguBackendMapper.mapDeviceToSession(dto: DeviceDto, currentDeviceUuid: String? = null): ActiveSession {
    val id = dto.public_id?.takeIf { it.isNotBlank() }
        ?: dto.id?.takeIf { it.isNotBlank() }
        ?: dto.device_uuid.orEmpty()
    val platform = formatPlatformName(dto.platform)
    val name = dto.device_name?.takeIf { it.isNotBlank() }
        ?: platform.takeIf { it.isNotBlank() }
        ?: "Android Device"
    val ts = formatTimestamp(dto.last_seen_at ?: dto.last_used_at ?: dto.last_active_at ?: dto.created_at)
    return ActiveSession(
        id = id,
        deviceNameEn = name,
        deviceNameAr = name,
        osVersion = platform,
        locationEn = "",
        locationAr = "",
        ipAddress = "",
        lastActiveEn = ts,
        lastActiveAr = ts,
        isCurrent = !currentDeviceUuid.isNullOrBlank() && dto.device_uuid == currentDeviceUuid,
        devicePublicId = dto.public_id?.takeIf { it.isNotBlank() } ?: dto.device_uuid?.takeIf { it.isNotBlank() } ?: id,
        isPushDeviceOnly = true,
    )
}

fun SguBackendMapper.mapAuthSession(dto: AuthSessionDto, currentDeviceUuid: String? = null): ActiveSession {
    val nameEn = dto.device_name?.takeIf { it.isNotBlank() }
        ?: dto.device_id?.takeIf { it.isNotBlank() }
        ?: "Mobile Session"
    val nameAr = dto.device_name?.takeIf { it.isNotBlank() }
        ?: dto.device_id?.takeIf { it.isNotBlank() }
        ?: "جلسة موبايل"
    val ts = formatTimestamp(dto.last_active_at)
    val resolvedDeviceUuid = dto.device_uuid?.takeIf { it.isNotBlank() } ?: dto.device_id?.takeIf { it.isNotBlank() }
    return ActiveSession(
        id = dto.session_id,
        deviceNameEn = nameEn,
        deviceNameAr = nameAr,
        osVersion = formatPlatformName(dto.os_version),
        locationEn = dto.location.orEmpty(),
        locationAr = dto.location.orEmpty(),
        ipAddress = dto.ip_address.orEmpty(),
        lastActiveEn = ts,
        lastActiveAr = ts,
        isCurrent = dto.is_current == true || (!currentDeviceUuid.isNullOrBlank() && resolvedDeviceUuid == currentDeviceUuid),
        devicePublicId = dto.device_public_id?.takeIf { it.isNotBlank() } ?: resolvedDeviceUuid,
        isPushDeviceOnly = false,
    )
}

fun SguBackendMapper.mergeActiveSessions(
    devices: List<DeviceDto>,
    authSessions: List<AuthSessionDto>,
    currentDeviceUuid: String? = null,
): List<ActiveSession> {
    val activeDevices = devices.filter { it.is_active }
    val devicesByKey = mutableMapOf<String, DeviceDto>()
    activeDevices.forEach { d ->
        d.id?.trim()?.takeIf { it.isNotBlank() }?.let { devicesByKey[it] = d }
        d.public_id?.trim()?.takeIf { it.isNotBlank() }?.let { devicesByKey[it] = d }
        d.device_uuid?.trim()?.takeIf { it.isNotBlank() }?.let { devicesByKey[it] = d }
    }
    val matchedDevices = mutableSetOf<DeviceDto>()
    val result = mutableListOf<ActiveSession>()

    authSessions.forEach { auth ->
        val mappedAuth = mapAuthSession(auth, currentDeviceUuid)
        val matchedDevice = auth.device_id?.trim()?.let { devicesByKey[it] }
            ?: auth.device_uuid?.trim()?.let { devicesByKey[it] }
            ?: auth.device_public_id?.trim()?.let { devicesByKey[it] }
        if (matchedDevice != null) {
            matchedDevices.add(matchedDevice)
            val devMapped = mapDeviceToSession(matchedDevice, currentDeviceUuid)
            val merged = mappedAuth.copy(
                deviceNameEn = devMapped.deviceNameEn.ifBlank { mappedAuth.deviceNameEn },
                deviceNameAr = devMapped.deviceNameAr.ifBlank { mappedAuth.deviceNameAr },
                osVersion = mappedAuth.osVersion.ifBlank { devMapped.osVersion },
                lastActiveEn = mappedAuth.lastActiveEn.ifBlank { devMapped.lastActiveEn },
                lastActiveAr = mappedAuth.lastActiveAr.ifBlank { devMapped.lastActiveAr },
                isCurrent = mappedAuth.isCurrent || devMapped.isCurrent,
                devicePublicId = devMapped.devicePublicId ?: mappedAuth.devicePublicId,
                isPushDeviceOnly = false,
            )
            if (merged.id.isNotBlank()) result.add(merged)
        } else if (mappedAuth.id.isNotBlank()) {
            result.add(mappedAuth)
        }
    }

    activeDevices.filterNot { it in matchedDevices }.forEach { device ->
        val mapped = mapDeviceToSession(device, currentDeviceUuid)
        if (mapped.id.isNotBlank()) {
            result.add(mapped)
        }
    }

    return result
        .distinctBy { it.id }
        .sortedWith(compareByDescending<ActiveSession> { it.isCurrent })
}


fun SguBackendMapper.mapPrivacySettings(json: JsonObject?): PrivacySettings {
    if (json == null || json.isEmpty()) return PrivacySettings()
fun SguBackendMapper.boolOf(key: String, default: Boolean): Boolean =
        (json[key] as? JsonPrimitive)?.booleanOrNull ?: default
    return PrivacySettings(
        showProfileToStudents = boolOf("show_profile_to_students", true),
        showEmail = boolOf("show_email", true),
        showPhone = boolOf("show_phone", false),
        allowDirectMessages = boolOf("allow_direct_messages", true),
        showOnlineStatus = boolOf("show_online_status", true),
        shareAcademicBadges = boolOf("share_academic_badges", true),
    )
}

fun SguBackendMapper.mapNotificationPreferences(rows: List<NotificationPreferenceRowDto>): NotificationPreferences {
    if (rows.isEmpty()) return NotificationPreferences()
fun SguBackendMapper.enabledFor(category: String, default: Boolean): Boolean {
        val row = rows.firstOrNull {
            it.channel.equals("push", ignoreCase = true) && it.category.equals(category, ignoreCase = true)
        } ?: rows.firstOrNull { it.category.equals(category, ignoreCase = true) }
            ?: return default
        return row.push_enabled ?: row.is_enabled
    }
    val emailRow = rows.firstOrNull {
        it.channel.equals("email", ignoreCase = true) || it.channel.equals("all", ignoreCase = true)
    }
    val quietRow = rows.firstOrNull { !it.quiet_hours_start.isNullOrBlank() && !it.quiet_hours_end.isNullOrBlank() }
    return NotificationPreferences(
        academicUpdates = enabledFor("academic", true),
        gradePublished = enabledFor("grades", enabledFor("academic", true)),
        attendanceAlerts = enabledFor("attendance", true),
        announcements = enabledFor("announcements", true),
        chatMessages = enabledFor("messages", enabledFor("chat", true)),
        universityEvents = enabledFor("events", true),
        serviceRequests = enabledFor("services", true),
        socialActivity = enabledFor("social", enabledFor("community", false)),
        emailDigest = emailRow?.email_enabled ?: emailRow?.is_enabled ?: true,
        quietHoursEnabled = quietRow != null,
        quietHoursStart = quietRow?.quiet_hours_start,
        quietHoursEnd = quietRow?.quiet_hours_end,
    )
}

