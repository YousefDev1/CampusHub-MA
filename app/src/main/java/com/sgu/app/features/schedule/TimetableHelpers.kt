package com.sgu.app.features.schedule

import com.sgu.app.core.model.TimetableEntry
import java.util.Locale

internal data class DayBandPalette(
    val backgroundArgb: Int,
    val dayLabelArgb: Int,
    val primaryTextArgb: Int,
    val secondaryTextArgb: Int,
    val dividerArgb: Int,
)

internal fun dayBandPaletteFor(dayKey: Int, isDark: Boolean): DayBandPalette {
    // Tasteful editorial palette inspired by color-coded horizontal pill schedules
    return when (dayKey % 7) {
        0 -> DayBandPalette( // Saturday — Deep Royal Navy
            backgroundArgb = 0xFF0D2B45.toInt(),
            dayLabelArgb = 0xFFFFFFFF.toInt(),
            primaryTextArgb = 0xFFFFFFFF.toInt(),
            secondaryTextArgb = 0xFFCBD5E1.toInt(),
            dividerArgb = 0x28FFFFFF,
        )
        1 -> DayBandPalette( // Sunday — Deep Burgundy
            backgroundArgb = 0xFF6B0F1A.toInt(),
            dayLabelArgb = 0xFFFFF5EB.toInt(),
            primaryTextArgb = 0xFFFFFFFF.toInt(),
            secondaryTextArgb = 0xFFFECDD3.toInt(),
            dividerArgb = 0x28FFFFFF,
        )
        2 -> DayBandPalette( // Monday — Rich Crimson
            backgroundArgb = 0xFFA41623.toInt(),
            dayLabelArgb = 0xFFFFF5EB.toInt(),
            primaryTextArgb = 0xFFFFFFFF.toInt(),
            secondaryTextArgb = 0xFFFEE2E2.toInt(),
            dividerArgb = 0x28FFFFFF,
        )
        3 -> if (isDark) { // Tuesday — Warm Amber Slate (Dark) / Warm Cream (Light)
            DayBandPalette(
                backgroundArgb = 0xFF33291E.toInt(),
                dayLabelArgb = 0xFFFDE68A.toInt(),
                primaryTextArgb = 0xFFFEF3C7.toInt(),
                secondaryTextArgb = 0xFFD6C7B2.toInt(),
                dividerArgb = 0x28FDE68A,
            )
        } else {
            DayBandPalette(
                backgroundArgb = 0xFFF7EAD7.toInt(),
                dayLabelArgb = 0xFF8C1D24.toInt(),
                primaryTextArgb = 0xFF7A1C24.toInt(),
                secondaryTextArgb = 0xFF6B4F3B.toInt(),
                dividerArgb = 0x227A1C24,
            )
        }
        4 -> DayBandPalette( // Wednesday — Deep Ocean Teal
            backgroundArgb = 0xFF123F56.toInt(),
            dayLabelArgb = 0xFFE0F2FE.toInt(),
            primaryTextArgb = 0xFFFFFFFF.toInt(),
            secondaryTextArgb = 0xFFBAE6FD.toInt(),
            dividerArgb = 0x28FFFFFF,
        )
        5 -> DayBandPalette( // Thursday — Steel Blue
            backgroundArgb = 0xFF5683A1.toInt(),
            dayLabelArgb = 0xFFFFFFFF.toInt(),
            primaryTextArgb = 0xFFFFFFFF.toInt(),
            secondaryTextArgb = 0xFFE2F0F8.toInt(),
            dividerArgb = 0x28FFFFFF,
        )
        else -> DayBandPalette( // Friday — Deep Forest Slate
            backgroundArgb = 0xFF1F4D3F.toInt(),
            dayLabelArgb = 0xFFD1FAE5.toInt(),
            primaryTextArgb = 0xFFFFFFFF.toInt(),
            secondaryTextArgb = 0xFFA7F3D0.toInt(),
            dividerArgb = 0x28FFFFFF,
        )
    }
}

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
