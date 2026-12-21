package com.sgu.app.core.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sgu.app.core.model.TimetableEntry

/**
 * Room entity backing the offline weekly timetable cache.
 *
 * One row per scheduled slot (a course session on a given day and time range).
 * The encrypted JSON snapshot remains the full-fidelity cache; this table is the
 * dedicated [Room] cache that keeps the weekly timetable available offline.
 */
@Entity(tableName = "timetable_slots")
data class TimetableSlotEntity(
    @PrimaryKey val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val dayOfWeekEn: String,
    val dayOfWeekAr: String,
    val startTime: String,
    val endTime: String,
    val room: String,
    val buildingEn: String,
    val buildingAr: String,
    val typeEn: String,
    val typeAr: String,
    val instructorEn: String,
    val instructorAr: String,
    val dayIndex: Int,
    val colorTag: String,
    val offeringId: String,
)

fun TimetableEntry.toEntity(): TimetableSlotEntity = TimetableSlotEntity(
    id = id,
    courseId = courseId,
    courseCode = courseCode,
    courseNameEn = courseNameEn,
    courseNameAr = courseNameAr,
    dayOfWeekEn = dayOfWeekEn,
    dayOfWeekAr = dayOfWeekAr,
    startTime = startTime,
    endTime = endTime,
    room = room,
    buildingEn = buildingEn,
    buildingAr = buildingAr,
    typeEn = typeEn,
    typeAr = typeAr,
    instructorEn = instructorEn,
    instructorAr = instructorAr,
    dayIndex = dayIndex,
    colorTag = colorTag,
    offeringId = offeringId,
)

fun TimetableSlotEntity.toDomain(): TimetableEntry = TimetableEntry(
    id = id,
    courseId = courseId,
    courseCode = courseCode,
    courseNameEn = courseNameEn,
    courseNameAr = courseNameAr,
    dayOfWeekEn = dayOfWeekEn,
    dayOfWeekAr = dayOfWeekAr,
    startTime = startTime,
    endTime = endTime,
    room = room,
    buildingEn = buildingEn,
    buildingAr = buildingAr,
    typeEn = typeEn,
    typeAr = typeAr,
    instructorEn = instructorEn,
    instructorAr = instructorAr,
    dayIndex = dayIndex,
    colorTag = colorTag,
    offeringId = offeringId,
)
