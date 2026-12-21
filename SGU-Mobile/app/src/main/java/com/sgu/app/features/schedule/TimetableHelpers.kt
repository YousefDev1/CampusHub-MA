package com.sgu.app.features.schedule

import com.sgu.app.core.model.TimetableEntry
import java.util.Locale

internal data class GroupedDaySchedule(
    val dayOrder: Int,
    val shortLabelEn: String,
    val shortLabelAr: String,
    val fullLabelEn: String,
    val fullLabelAr: String,
    val entries: List<TimetableEntry>,
)

internal fun resolveTimetableDayOrder(entry: TimetableEntry): Int {
    val en = entry.dayOfWeekEn.trim().lowercase(Locale.US)
    when {
        en.startsWith("sat") -> return 0
        en.startsWith("sun") -> return 1
        en.startsWith("mon") -> return 2
        en.startsWith("tue") -> return 3
        en.startsWith("wed") -> return 4
        en.startsWith("thu") -> return 5
        en.startsWith("fri") -> return 6
    }
    return entry.dayIndex.takeIf { it in 0..6 } ?: 0
}

internal fun groupTimetableByDay(entries: List<TimetableEntry>): List<GroupedDaySchedule> {
    data class DayMeta(val order: Int, val shortEn: String, val shortAr: String, val fullEn: String, val fullAr: String)
    val dayTable = listOf(
        DayMeta(0, "Sat", "Sat", "Saturday", "Saturday"),
        DayMeta(1, "Sun", "Sun", "Sunday", "Sunday"),
        DayMeta(2, "Mon", "Mon", "Monday", "Monday"),
        DayMeta(3, "Tue", "Tue", "Tuesday", "Tuesday"),
        DayMeta(4, "Wed", "Wed", "Wednesday", "Wednesday"),
        DayMeta(5, "Thu", "Thu", "Thursday", "Thursday"),
        DayMeta(6, "Fri", "Fri", "Friday", "Friday"),
    )

    val grouped = entries
        .sortedWith(compareBy<TimetableEntry>({ resolveTimetableDayOrder(it) }, { it.startTime }))
        .groupBy { resolveTimetableDayOrder(it) }

    return dayTable.mapNotNull { meta ->
        val dayEntries = grouped[meta.order].orEmpty()
        if (dayEntries.isEmpty()) null else GroupedDaySchedule(
            dayOrder = meta.order,
            shortLabelEn = meta.shortEn,
            shortLabelAr = meta.shortAr,
            fullLabelEn = meta.fullEn,
            fullLabelAr = meta.fullAr,
            entries = dayEntries,
        )
    }
}
