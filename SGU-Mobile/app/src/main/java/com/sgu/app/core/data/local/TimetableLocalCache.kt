package com.sgu.app.core.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import com.sgu.app.core.data.TimetableCache
import com.sgu.app.core.model.TimetableEntry
import javax.inject.Inject
import javax.inject.Singleton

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

fun TimetableEntry.toEntity() = TimetableSlotEntity(
    id, courseId, courseCode, courseNameEn, courseNameAr,
    dayOfWeekEn, dayOfWeekAr, startTime, endTime, room,
    buildingEn, buildingAr, typeEn, typeAr, instructorEn,
    instructorAr, dayIndex, colorTag, offeringId,
)

fun TimetableSlotEntity.toDomain() = TimetableEntry(
    id, courseId, courseCode, courseNameEn, courseNameAr,
    dayOfWeekEn, dayOfWeekAr, startTime, endTime, room,
    buildingEn, buildingAr, typeEn, typeAr, instructorEn,
    instructorAr, dayIndex, colorTag, offeringId,
)

@Dao
interface TimetableSlotDao {
    @Query("SELECT * FROM timetable_slots ORDER BY dayIndex ASC, startTime ASC")
    suspend fun getAll(): List<TimetableSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(slots: List<TimetableSlotEntity>)

    @Query("DELETE FROM timetable_slots")
    suspend fun clear()
}

@Database(
    entities = [TimetableSlotEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SguDatabase : RoomDatabase() {
    abstract fun timetableSlotDao(): TimetableSlotDao
}

@Singleton
class RoomTimetableCache @Inject constructor(
    private val dao: TimetableSlotDao,
) : TimetableCache {
    override suspend fun loadTimetable(): List<TimetableEntry> =
        runCatching { dao.getAll().map { it.toDomain() } }.getOrDefault(emptyList())

    override suspend fun replaceTimetable(entries: List<TimetableEntry>) {
        runCatching {
            dao.clear()
            if (entries.isNotEmpty()) dao.upsertAll(entries.map { it.toEntity() })
        }
    }
}
