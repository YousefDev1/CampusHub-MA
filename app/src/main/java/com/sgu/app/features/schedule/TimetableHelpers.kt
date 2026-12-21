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

internal fun normalizeArabicDayName(raw: String): String {
    return raw.trim()
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')
}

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
    val ar = normalizeArabicDayName(entry.dayOfWeekAr)
    when {
        ar.contains("السبت") || ar == "سبت" -> return 0
        ar.contains("الاحد") || ar == "احد" -> return 1
        ar.contains("الاثنين") || ar == "اثنين" -> return 2
        ar.contains("الثلاثاء") || ar == "ثلاثاء" -> return 3
        ar.contains("الاربعاء") || ar == "اربعاء" -> return 4
        ar.contains("الخميس") || ar == "خميس" -> return 5
        ar.contains("الجمعه") || ar == "جمعه" -> return 6
    }
    return entry.dayIndex.takeIf { it in 0..6 } ?: 0
}

internal fun groupTimetableByDay(entries: List<TimetableEntry>): List<GroupedDaySchedule> {
    data class DayMeta(val order: Int, val shortEn: String, val shortAr: String, val fullEn: String, val fullAr: String)
    val dayTable = listOf(
        DayMeta(0, "sat", "السبت", "Saturday", "السبت"),
        DayMeta(1, "sun", "الأحد", "Sunday", "الأحد"),
        DayMeta(2, "mon", "الاثنين", "Monday", "الاثنين"),
        DayMeta(3, "tue", "الثلاثاء", "Tuesday", "الثلاثاء"),
        DayMeta(4, "wed", "الأربعاء", "Wednesday", "الأربعاء"),
        DayMeta(5, "thu", "الخميس", "Thursday", "الخميس"),
        DayMeta(6, "fri", "الجمعة", "Friday", "الجمعة"),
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
