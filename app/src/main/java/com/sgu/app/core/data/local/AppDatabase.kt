package com.sgu.app.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local Room database for SGU offline caches.
 *
 * Currently hosts [TimetableSlotEntity] so the weekly timetable view remains
 * available offline.
 */
@Database(
    entities = [TimetableSlotEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class SguDatabase : RoomDatabase() {
    abstract fun timetableSlotDao(): TimetableSlotDao
}
