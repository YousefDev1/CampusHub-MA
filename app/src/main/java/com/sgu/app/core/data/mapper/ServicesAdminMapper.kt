package com.sgu.app.core.data

import com.sgu.app.core.model.*
import com.sgu.app.core.data.mapper.MapperUtils.formatStatusLabel
import com.sgu.app.core.data.mapper.MapperUtils.formatTimestamp
import com.sgu.app.core.network.*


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


fun SguBackendMapper.mapAnalytics(dto: AnalyticsDto): AnalyticsSummary {
    return AnalyticsSummary(
        totalUsers = dto.total_users,
        totalCourses = dto.total_courses,
        totalEnrollments = dto.total_enrollments,
        announcementsPublished = dto.announcements_published,
        eventsTotal = dto.events_total,
        systemTimestamp = formatTimestamp(dto.system_timestamp),
    )
}
