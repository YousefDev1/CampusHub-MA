package com.sgu.app.core.data

import com.sgu.app.core.model.*
import com.sgu.app.core.data.mapper.MapperUtils.extractDate
import com.sgu.app.core.data.mapper.MapperUtils.extractTime
import com.sgu.app.core.data.mapper.MapperUtils.fallbackId
import com.sgu.app.core.data.mapper.MapperUtils.formatTimestamp
import com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel
import com.sgu.app.core.network.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull


fun SguBackendMapper.mapAnnouncement(dto: AnnouncementDto, usersById: Map<String, User> = emptyMap()): Announcement {
    val resolvedId = dto.effectiveId ?: fallbackId("ann", dto.title, dto.created_at)
    val authorUser = dto.author_id?.let { usersById[it] }
    val authorEn = sanitizeDisplayLabel(dto.author_name)
        .ifBlank { authorUser?.nameEn.orEmpty() }
        .ifBlank { "Campus Administration" }
    val authorAr = sanitizeDisplayLabel(dto.author_name_ar)
        .ifBlank { sanitizeDisplayLabel(dto.author_name) }
        .ifBlank { authorUser?.nameAr.orEmpty() }
        .ifBlank { "إدارة الجامعة" }
    val mappedScope = when (dto.scope?.trim()?.lowercase()) {
        "faculty" -> AnnouncementScope.FACULTY
        "department" -> AnnouncementScope.DEPARTMENT
        "course" -> AnnouncementScope.COURSE
        else -> AnnouncementScope.UNIVERSITY
    }

    return Announcement(
        id = resolvedId,
        titleEn = dto.title,
        titleAr = dto.title_ar?.takeIf { it.isNotBlank() } ?: dto.title,
        bodyEn = dto.body,
        bodyAr = dto.body_ar?.takeIf { it.isNotBlank() } ?: dto.body,
        scope = mappedScope,
        courseCode = sanitizeDisplayLabel(dto.course_code).takeIf { it.isNotBlank() },
        authorEn = authorEn,
        authorAr = authorAr,
        authorRole = authorUser?.role ?: UserRole.ADMIN,
        timestamp = formatTimestamp(dto.published_at ?: dto.created_at ?: dto.updated_at),
        isPinned = dto.is_pinned,
        isRead = dto.is_read ?: false,
    )
}

fun SguBackendMapper.mapEvent(dto: EventDto): SguEvent {
    val resolvedId = dto.effectiveId ?: fallbackId("evt", dto.title, dto.starts_at)
    val startDate = extractDate(dto.starts_at)
    val startTime = extractTime(dto.starts_at)
    val endTime = extractTime(dto.ends_at)
    val timeRange = when {
        startTime.isNotBlank() && endTime.isNotBlank() -> "$startTime - $endTime"
        startTime.isNotBlank() -> startTime
        else -> ""
    }
    val location = dto.location?.takeIf { it.isNotBlank() }.orEmpty()

    return SguEvent(
        id = resolvedId,
        titleEn = dto.title,
        titleAr = dto.title,
        descriptionEn = dto.description.orEmpty(),
        descriptionAr = dto.description.orEmpty(),
        date = startDate,
        time = timeRange,
        locationEn = location,
        locationAr = location,
        categoryEn = "",
        categoryAr = "",
        organizerEn = "",
        organizerAr = "",
        attendeesCount = dto.registered_count,
        isRegistered = dto.is_registered,
        capacity = dto.capacity ?: 0,
        isCheckedIn = dto.is_checked_in,
        ticketCode = "",
    )
}

fun SguBackendMapper.mapNotification(dto: NotificationDto): NotificationItem {
    val resolvedId = dto.effectiveId ?: fallbackId("notif", dto.title, dto.created_at)
    val category = dto.type?.takeIf { it.isNotBlank() }.orEmpty()
    val dataObj = (dto.data_json ?: dto.data) as? kotlinx.serialization.json.JsonObject
    fun dataField(vararg keys: String): String? = keys.firstNotNullOfOrNull { k ->
        (dataObj?.get(k) as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    }
    val actionRoute = when {
        dataField("announcement_id") != null -> "announcement:${dataField("announcement_id")}"
        dataField("event_id") != null -> "event:${dataField("event_id")}"
        dataField("course_id") != null -> "course:${dataField("course_id")}"
        category.isNotBlank() -> category.lowercase()
        else -> null
    }

    return NotificationItem(
        id = resolvedId,
        titleEn = dto.title,
        titleAr = dto.title,
        bodyEn = dto.body,
        bodyAr = dto.body,
        timestamp = formatTimestamp(dto.created_at),
        category = category,
        isRead = dto.is_read ?: !dto.read_at.isNullOrBlank(),
        actionRoute = actionRoute,
        categoryAr = category,
    )
}



// -----------------------------------------------------------------------
