package com.sgu.app.core.data

import com.sgu.app.core.model.TimetableEntry

/**
 * Offline cache contract for the weekly timetable.
 *
 * Implemented on top of [Room][com.sgu.app.core.data.local.SguDatabase] so the
 * timetable stays available without a network connection.
 */
interface TimetableCache {
    suspend fun loadTimetable(): List<TimetableEntry>
    suspend fun replaceTimetable(entries: List<TimetableEntry>)
}
