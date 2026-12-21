package com.sgu.app.core.data.local

import com.sgu.app.core.data.TimetableCache
import com.sgu.app.core.model.TimetableEntry
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [Room] backed [TimetableCache] implementation.
 */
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
