package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.abs
import kotlin.math.roundToInt


fun SguBackendMapper.mapFaculty(dto: FacultyDto): FacultyItem {
    return FacultyItem(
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
}

fun SguBackendMapper.mapDepartment(dto: DepartmentDto, facultiesById: Map<String, FacultyDto> = emptyMap()): DepartmentItem {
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


fun SguBackendMapper.mapRoleMatrix(matrix: List<RoleMatrixDto>): List<RolePermissionItem> {
    return matrix.map { roleDto ->
        val role = mapRoleSlug(roleDto.slug)
        val perms = roleDto.permissions.map { it.slug.lowercase() }
        val moduleNames = roleDto.permissions.mapNotNull { it.module }.distinct()
        val moduleLabel = if (moduleNames.isEmpty()) {
            roleDto.scope_level?.let { formatStatusLabel(it) } ?: "System"
        } else {
            moduleNames.joinToString(", ") { formatStatusLabel(it) }
        }
        RolePermissionItem(
            id = roleDto.id,
            role = role,
            moduleEn = "${roleDto.name} ($moduleLabel)",
            moduleAr = "${role.displayNameAr} ($moduleLabel)",
            canView = perms.isEmpty() || perms.any { it.contains("view") || it.contains("read") || it.contains("list") },
            canCreate = perms.any { it.contains("create") || it.contains("store") || it.contains("manage") },
            canEdit = perms.any { it.contains("edit") || it.contains("update") || it.contains("manage") },
            canApprove = perms.any { it.contains("approve") || it.contains("publish") || it.contains("manage") },
            canDelete = perms.any { it.contains("delete") || it.contains("destroy") || it.contains("manage") },
        )
    }
}

fun SguBackendMapper.mapAnalytics(dto: AnalyticsDto): AnalyticsSummary {
    return AnalyticsSummary(
        totalUsers = dto.total_users,
        totalCourses = dto.total_courses,
        totalEnrollments = dto.total_enrollments,
        announcementsPublished = dto.announcements_published,
        openSupportTickets = dto.open_support_tickets,
        eventsTotal = dto.events_total,
        systemTimestamp = formatTimestamp(dto.system_timestamp),
    )
}

fun SguBackendMapper.mapSystemSetting(dto: SystemSettingDto): SystemSettingItem {
    val rawValue = (dto.value ?: dto.value_json)?.toString().orEmpty()
    return SystemSettingItem(
        id = dto.id,
        key = dto.key,
        valueJson = rawValue,
        isPublic = dto.is_public,
        updatedAt = formatTimestamp(dto.updated_at),
    )
}

fun SguBackendMapper.mapDepartmentContact(dto: DepartmentDto): DepartmentContact {
    return DepartmentContact(
        id = dto.id,
        departmentEn = dto.name,
        departmentAr = dto.name,
        facultyEn = "",
        facultyAr = "",
        headNameEn = dto.head_name.orEmpty(),
        headNameAr = dto.head_name.orEmpty(),
        email = dto.email.orEmpty(),
        phone = dto.phone.orEmpty(),
        officeLocationEn = dto.office_location.orEmpty(),
        officeLocationAr = dto.office_location.orEmpty(),
        officeHoursEn = "",
        officeHoursAr = "",
    )
}

fun SguBackendMapper.parsePlatformPolicy(settings: List<SystemSettingDto>): PlatformPolicyConfig {
    if (settings.isEmpty()) return PlatformPolicyConfig()
    val byKey = settings.associateBy { it.key.trim().lowercase() }
    fun obj(key: String): JsonObject? = (byKey[key]?.value ?: byKey[key]?.value_json) as? JsonObject
    fun arr(key: String): JsonArray? = (byKey[key]?.value ?: byKey[key]?.value_json) as? JsonArray

    val maintenance = obj("maintenance_mode")
    val minVersion = obj("mobile_min_version")
    val library = obj("library_policy")
    val registration = obj("academic_registration_open")
    val chat = obj("chat_limits")
    val realtime = obj("pusher") ?: obj("realtime")
    val locales = arr("supported_locales")
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        ?.takeIf { it.isNotEmpty() }
        ?: listOf("en", "ar")

    return PlatformPolicyConfig(
        maintenanceEnabled = (maintenance?.get("enabled") as? JsonPrimitive)?.booleanOrNull ?: false,
        maintenanceBanner = (maintenance?.get("message") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        minAndroidVersion = (minVersion?.get("android") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        forceUpdate = (minVersion?.get("force_update") as? JsonPrimitive)?.booleanOrNull ?: false,
        libraryMaxActiveLoans = (library?.get("max_active_loans") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 5,
        libraryLoanDays = (library?.get("loan_days") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 14,
        libraryReservationDays = (library?.get("reservation_days") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 3,
        registrationOpen = (registration?.get("open") as? JsonPrimitive)?.booleanOrNull
            ?: ((byKey["academic_registration_open"]?.value ?: byKey["academic_registration_open"]?.value_json) as? JsonPrimitive)?.booleanOrNull
            ?: true,
        registrationTermCode = (registration?.get("term_code") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        chatEditWindowMinutes = (chat?.get("edit_window_minutes") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 15,
        chatMaxMediaAttachments = (chat?.get("max_media_attachments") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 10,
        supportedLocales = locales,
        pusherAppKey = (realtime?.get("key") as? JsonPrimitive)?.contentOrNull
            ?: (realtime?.get("app_key") as? JsonPrimitive)?.contentOrNull,
        pusherCluster = (realtime?.get("cluster") as? JsonPrimitive)?.contentOrNull,
    )
}

