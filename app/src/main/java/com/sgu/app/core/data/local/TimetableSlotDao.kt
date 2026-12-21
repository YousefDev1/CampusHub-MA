package com.sgu.app.core.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * Data access object for the offline weekly timetable cache ([TimetableSlotEntity]).
 */
@Dao
interface TimetableSlotDao {

    @Query("SELECT * FROM timetable_slots ORDER BY dayIndex ASC, startTime ASC")
    suspend fun getAll(): List<TimetableSlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(slots: List<TimetableSlotEntity>)

    @Query("DELETE FROM timetable_slots")
    suspend fun clear()
}
