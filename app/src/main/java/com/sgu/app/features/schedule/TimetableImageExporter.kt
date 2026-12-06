package com.sgu.app.features.schedule

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.sgu.app.core.model.ExamItem
import com.sgu.app.core.model.TimetableEntry
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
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

internal data class GroupedExamDaySchedule(
    val dateKey: String,
    val dayOrder: Int,
    val dayShortEn: String,
    val dayShortAr: String,
    val dateShortEn: String,
    val dateShortAr: String,
    val entries: List<ExamItem>,
)

private val EXAM_DATE_PATTERNS = listOf("yyyy-MM-dd", "dd/MM/yyyy", "MM/dd/yyyy", "dd-MM-yyyy")
private val MONTH_NAMES_EN = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val MONTH_NAMES_AR = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

private fun parseExamDateOrNull(rawDate: String): Date? {
    val trimmed = rawDate.trim()
    if (trimmed.isBlank()) return null
    for (pattern in EXAM_DATE_PATTERNS) {
        val parsed = runCatching {
            SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }.parse(trimmed)
        }.getOrNull()
        if (parsed != null) return parsed
    }
    return null
}

private fun calendarDayToScheduleOrder(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
    Calendar.SATURDAY -> 0
    Calendar.SUNDAY -> 1
    Calendar.MONDAY -> 2
    Calendar.TUESDAY -> 3
    Calendar.WEDNESDAY -> 4
    Calendar.THURSDAY -> 5
    Calendar.FRIDAY -> 6
    else -> 0
}

private fun dayLabelsForOrder(order: Int): Pair<String, String> = when (order % 7) {
    0 -> "sat" to "السبت"
    1 -> "sun" to "الأحد"
    2 -> "mon" to "الاثنين"
    3 -> "tue" to "الثلاثاء"
    4 -> "wed" to "الأربعاء"
    5 -> "thu" to "الخميس"
    else -> "fri" to "الجمعة"
}

internal fun formatExamTimeRange(startTime: String, durationMinutes: Int): String {
    val cleanStart = startTime.trim()
    if (cleanStart.isBlank()) return ""
    if (durationMinutes <= 0) return cleanStart

    val timeMatch = Regex("""^(\d{1,2}):(\d{2})(?:\s*([AaPp][Mm]))?$""").matchEntire(cleanStart)
        ?: return cleanStart
    var hour = timeMatch.groupValues[1].toIntOrNull() ?: return cleanStart
    val minute = timeMatch.groupValues[2].toIntOrNull() ?: return cleanStart
    val amPm = timeMatch.groupValues[3].lowercase(Locale.US)
    if (amPm == "pm" && hour in 1..11) hour += 12
    if (amPm == "am" && hour == 12) hour = 0
    if (hour !in 0..23 || minute !in 0..59) return cleanStart

    val startTotalMin = hour * 60 + minute
    val endTotalMin = (startTotalMin + durationMinutes) % (24 * 60)
    val startFmt = String.format(Locale.US, "%02d:%02d", hour, minute)
    val endFmt = String.format(Locale.US, "%02d:%02d", endTotalMin / 60, endTotalMin % 60)
    return "$startFmt - $endFmt"
}

internal fun groupExamsByDate(exams: List<ExamItem>): List<GroupedExamDaySchedule> {
    if (exams.isEmpty()) return emptyList()

    val grouped = exams.groupBy { it.date.trim() }
    val sortedKeys = grouped.keys.sortedWith(
        compareBy<String>(
            { parseExamDateOrNull(it)?.time ?: Long.MAX_VALUE },
            { it }
        )
    )

    return sortedKeys.mapIndexed { index, dateKey ->
        val dayExams = grouped[dateKey].orEmpty().sortedBy { it.time.trim() }
        val parsed = parseExamDateOrNull(dateKey)
        if (parsed != null) {
            val cal = Calendar.getInstance().apply { time = parsed }
            val order = calendarDayToScheduleOrder(cal.get(Calendar.DAY_OF_WEEK))
            val (shortEn, shortAr) = dayLabelsForOrder(order)
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
            val dateEn = "$dayOfMonth ${MONTH_NAMES_EN[monthIdx]}"
            val dateAr = "$dayOfMonth ${MONTH_NAMES_AR[monthIdx]}"
            GroupedExamDaySchedule(
                dateKey = dateKey,
                dayOrder = order,
                dayShortEn = shortEn,
                dayShortAr = shortAr,
                dateShortEn = dateEn,
                dateShortAr = dateAr,
                entries = dayExams
            )
        } else {
            val order = index % 7
            val fallbackLabel = dateKey.ifBlank { "—" }
            GroupedExamDaySchedule(
                dateKey = dateKey,
                dayOrder = order,
                dayShortEn = fallbackLabel,
                dayShortAr = fallbackLabel,
                dateShortEn = "",
                dateShortAr = "",
                entries = dayExams
            )
        }
    }
}

internal object TimetableImageExporter {

    fun exportToGallery(
        context: Context,
        groupedDays: List<GroupedDaySchedule>,
        studentName: String,
        termLabel: String,
        isArabic: Boolean,
        isDark: Boolean,
    ): Result<Uri> {
        return runCatching {
            val bitmap = renderTimetableBitmap(
                groupedDays = groupedDays,
                studentName = studentName,
                termLabel = termLabel,
                isArabic = isArabic,
                isDark = isDark,
            )
            try {
                saveBitmapToGallery(context, bitmap)
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun exportExamsToGallery(
        context: Context,
        groupedDays: List<GroupedExamDaySchedule>,
        studentName: String,
        termLabel: String,
        isArabic: Boolean,
        isDark: Boolean,
    ): Result<Uri> {
        return runCatching {
            val bitmap = renderExamsBitmap(
                groupedDays = groupedDays,
                studentName = studentName,
                termLabel = termLabel,
                isArabic = isArabic,
                isDark = isDark,
            )
            try {
                saveBitmapToGallery(context, bitmap, filePrefix = "SGU_Exams")
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun exportForShare(
        context: Context,
        groupedDays: List<GroupedDaySchedule>,
        studentName: String,
        termLabel: String,
        isArabic: Boolean,
        isDark: Boolean,
    ): Result<Uri> {
        return runCatching {
            val bitmap = renderTimetableBitmap(
                groupedDays = groupedDays,
                studentName = studentName,
                termLabel = termLabel,
                isArabic = isArabic,
                isDark = isDark,
            )
            try {
                saveBitmapToShareCache(context, bitmap)
            } finally {
                bitmap.recycle()
            }
        }
    }

    fun shareExportedImage(context: Context, uri: Uri, isArabic: Boolean) {
        val shareUri = if (uri.scheme == "file") {
            val path = uri.path ?: error("Invalid file URI for sharing.")
            FileProvider.getUriForFile(context, fileProviderAuthority(context), File(path))
        } else {
            uri
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            clipData = ClipData.newRawUri("", shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooserTitle = if (isArabic) "مشاركة الجدول الدراسي" else "Share Weekly Timetable"
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    private fun renderTimetableBitmap(
        groupedDays: List<GroupedDaySchedule>,
        studentName: String,
        termLabel: String,
        isArabic: Boolean,
        isDark: Boolean,
    ): Bitmap {
        val width = 1440
        val padX = 56f
        val headerHeight = 190f
        val rowHeight = 66f
        val bandPadY = 28f
        val bandGap = 24f
        val footerHeight = 76f

        val totalBandsHeight = groupedDays.sumOf { day ->
            (day.entries.size * rowHeight + bandPadY * 2f).toDouble()
        }.toFloat() + (groupedDays.size - 1).coerceAtLeast(0) * bandGap

        val height = (headerHeight + totalBandsHeight + footerHeight + 48f).toInt().coerceAtLeast(640)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Clean background
        canvas.drawColor(if (isDark) 0xFF0A0F1C.toInt() else 0xFFF5F7FA.toInt())

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFFF8FAFC.toInt() else 0xFF0F275E.toInt()
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF94A3B8.toInt() else 0xFF475569.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        val titleText = if (isArabic) "الجدول الدراسي الأسبوعي — SGU" else "SGU · Weekly Timetable"
        val metaParts = listOf(studentName, termLabel).filter { it.isNotBlank() }
        val metaText = metaParts.joinToString(" · ")
        val headerX = if (isArabic) width - padX else padX
        canvas.drawText(titleText, headerX, 94f, titlePaint)
        if (metaText.isNotBlank()) {
            canvas.drawText(metaText, headerX, 142f, subPaint)
        }

        var cursorY = headerHeight
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f }
        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val coursePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val roomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val dayColWidth = 220f
        groupedDays.forEach { day ->
            val palette = dayBandPaletteFor(day.dayOrder, isDark)
            val bandH = day.entries.size * rowHeight + bandPadY * 2f
            val rect = RectF(padX, cursorY, width - padX, cursorY + bandH)
            bandPaint.color = palette.backgroundArgb
            canvas.drawRect(rect, bandPaint)

            // Day label centered vertically in start column
            dayPaint.color = palette.dayLabelArgb
            val dayCenterX = if (isArabic) rect.right - dayColWidth / 2f else rect.left + dayColWidth / 2f
            val dayTextY = rect.centerY() - (dayPaint.descent() + dayPaint.ascent()) / 2f
            canvas.drawText(if (isArabic) day.shortLabelAr else day.shortLabelEn, dayCenterX, dayTextY, dayPaint)

            // Rows inside band
            timePaint.color = palette.secondaryTextArgb
            coursePaint.color = palette.primaryTextArgb
            roomPaint.color = palette.primaryTextArgb
            dividerPaint.color = palette.dividerArgb

            val contentStart = if (isArabic) rect.left + 44f else rect.left + dayColWidth + 16f
            val contentEnd = if (isArabic) rect.right - dayColWidth - 16f else rect.right - 44f
            val contentWidth = contentEnd - contentStart

            day.entries.forEachIndexed { idx, entry ->
                val rowCenterY = cursorY + bandPadY + idx * rowHeight + rowHeight / 2f
                val baseline = rowCenterY - (coursePaint.descent() + coursePaint.ascent()) / 2f
                if (idx > 0) {
                    val divY = cursorY + bandPadY + idx * rowHeight
                    canvas.drawLine(contentStart, divY, contentEnd, divY, dividerPaint)
                }

                val timeStr = "${entry.startTime} – ${entry.endTime}"
                val typeStr = if (isArabic) entry.typeAr else entry.typeEn
                val courseStr = buildString {
                    append(entry.courseCode.ifBlank { if (isArabic) entry.courseNameAr else entry.courseNameEn })
                    if (typeStr.isNotBlank()) append(" · $typeStr")
                }
                val roomStr = entry.room.ifBlank { if (isArabic) entry.buildingAr else entry.buildingEn }

                if (isArabic) {
                    timePaint.textAlign = Paint.Align.RIGHT
                    coursePaint.textAlign = Paint.Align.CENTER
                    roomPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(timeStr, contentEnd, baseline, timePaint)
                    canvas.drawText(courseStr, contentStart + contentWidth * 0.48f, baseline, coursePaint)
                    canvas.drawText(roomStr, contentStart, baseline, roomPaint)
                } else {
                    timePaint.textAlign = Paint.Align.LEFT
                    coursePaint.textAlign = Paint.Align.LEFT
                    roomPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(timeStr, contentStart, baseline, timePaint)
                    canvas.drawText(courseStr, contentStart + contentWidth * 0.34f, baseline, coursePaint)
                    canvas.drawText(roomStr, contentEnd, baseline, roomPaint)
                }
            }

            cursorY += bandH + bandGap
        }

        // Subtle footer
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF64748B.toInt() else 0xFF94A3B8.toInt()
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        val footerLabel = if (isArabic) "جامعة الصالحية الجديدة · SGU" else "El Saleheya El Gadida University · SGU"
        canvas.drawText(footerLabel, width / 2f, height - 30f, footerPaint)

        return bitmap
    }

    private fun renderExamsBitmap(
        groupedDays: List<GroupedExamDaySchedule>,
        studentName: String,
        termLabel: String,
        isArabic: Boolean,
        isDark: Boolean,
    ): Bitmap {
        val width = 1440
        val padX = 56f
        val headerHeight = 190f
        val rowHeight = 72f
        val bandPadY = 28f
        val bandGap = 24f
        val footerHeight = 76f

        val totalBandsHeight = groupedDays.sumOf { day ->
            (day.entries.size * rowHeight + bandPadY * 2f).toDouble()
        }.toFloat() + (groupedDays.size - 1).coerceAtLeast(0) * bandGap

        val height = (headerHeight + totalBandsHeight + footerHeight + 48f).toInt().coerceAtLeast(640)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        canvas.drawColor(if (isDark) 0xFF0A0F1C.toInt() else 0xFFF5F7FA.toInt())

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFFF8FAFC.toInt() else 0xFF0F275E.toInt()
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF94A3B8.toInt() else 0xFF475569.toInt()
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = if (isArabic) Paint.Align.RIGHT else Paint.Align.LEFT
        }

        val titleText = if (isArabic) "جدول الامتحانات — SGU" else "SGU · Exams Schedule"
        val metaParts = listOf(studentName, termLabel).filter { it.isNotBlank() }
        val metaText = metaParts.joinToString(" · ")
        val headerX = if (isArabic) width - padX else padX
        canvas.drawText(titleText, headerX, 94f, titlePaint)
        if (metaText.isNotBlank()) {
            canvas.drawText(metaText, headerX, 142f, subPaint)
        }

        var cursorY = headerHeight
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.5f }
        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 38f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val dateSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val coursePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val hallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 27f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val dayColWidth = 230f
        groupedDays.forEach { day ->
            val palette = dayBandPaletteFor(day.dayOrder, isDark)
            val bandH = day.entries.size * rowHeight + bandPadY * 2f
            val rect = RectF(padX, cursorY, width - padX, cursorY + bandH)
            bandPaint.color = palette.backgroundArgb
            canvas.drawRect(rect, bandPaint)

            dayPaint.color = palette.dayLabelArgb
            dateSubPaint.color = palette.secondaryTextArgb
            val dayCenterX = if (isArabic) rect.right - dayColWidth / 2f else rect.left + dayColWidth / 2f
            val dayLabel = if (isArabic) day.dayShortAr else day.dayShortEn
            val dateLabel = if (isArabic) day.dateShortAr else day.dateShortEn
            if (dateLabel.isNotBlank()) {
                canvas.drawText(dayLabel, dayCenterX, rect.centerY() - 6f, dayPaint)
                canvas.drawText(dateLabel, dayCenterX, rect.centerY() + 28f, dateSubPaint)
            } else {
                val dayTextY = rect.centerY() - (dayPaint.descent() + dayPaint.ascent()) / 2f
                canvas.drawText(dayLabel, dayCenterX, dayTextY, dayPaint)
            }

            timePaint.color = palette.secondaryTextArgb
            coursePaint.color = palette.primaryTextArgb
            hallPaint.color = palette.primaryTextArgb
            dividerPaint.color = palette.dividerArgb

            val contentStart = if (isArabic) rect.left + 44f else rect.left + dayColWidth + 16f
            val contentEnd = if (isArabic) rect.right - dayColWidth - 16f else rect.right - 44f
            val contentWidth = contentEnd - contentStart

            day.entries.forEachIndexed { idx, exam ->
                val rowCenterY = cursorY + bandPadY + idx * rowHeight + rowHeight / 2f
                val baseline = rowCenterY - (coursePaint.descent() + coursePaint.ascent()) / 2f
                if (idx > 0) {
                    val divY = cursorY + bandPadY + idx * rowHeight
                    canvas.drawLine(contentStart, divY, contentEnd, divY, dividerPaint)
                }

                val timeStr = formatExamTimeRange(exam.time, exam.durationMinutes)
                val typeStr = (if (isArabic) exam.examTypeAr else exam.examTypeEn).trim()
                val courseStr = buildString {
                    append(exam.courseCode.ifBlank { if (isArabic) exam.courseNameAr else exam.courseNameEn })
                    if (typeStr.isNotBlank()) append(" · $typeStr")
                }
                val hallSeatStr = listOfNotNull(
                    exam.hall.trim().takeIf { it.isNotBlank() },
                    exam.seatNumber.trim().takeIf { it.isNotBlank() }?.let {
                        if (isArabic) "مقعد $it" else "Seat $it"
                    }
                ).joinToString(" · ")

                if (isArabic) {
                    timePaint.textAlign = Paint.Align.RIGHT
                    coursePaint.textAlign = Paint.Align.CENTER
                    hallPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(timeStr, contentEnd, baseline, timePaint)
                    canvas.drawText(courseStr, contentStart + contentWidth * 0.48f, baseline, coursePaint)
                    canvas.drawText(hallSeatStr, contentStart, baseline, hallPaint)
                } else {
                    timePaint.textAlign = Paint.Align.LEFT
                    coursePaint.textAlign = Paint.Align.LEFT
                    hallPaint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(timeStr, contentStart, baseline, timePaint)
                    canvas.drawText(courseStr, contentStart + contentWidth * 0.34f, baseline, coursePaint)
                    canvas.drawText(hallSeatStr, contentEnd, baseline, hallPaint)
                }
            }

            cursorY += bandH + bandGap
        }

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xFF64748B.toInt() else 0xFF94A3B8.toInt()
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        val footerLabel = if (isArabic) "جامعة الصالحية الجديدة · SGU" else "El Saleheya El Gadida University · SGU"
        canvas.drawText(footerLabel, width / 2f, height - 30f, footerPaint)

        return bitmap
    }

    private fun fileProviderAuthority(context: Context): String = "${context.packageName}.fileprovider"

    private fun saveBitmapToShareCache(context: Context, bitmap: Bitmap): Uri {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filename = "SGU_Timetable_$stamp.png"
        val shareDir = File(context.cacheDir, "shared_timetables").apply {
            if (!exists()) mkdirs()
        }
        val file = File(shareDir, filename)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
    }

    private fun saveBitmapToGallery(
        context: Context,
        bitmap: Bitmap,
        filePrefix: String = "SGU_Timetable"
    ): Uri {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val filename = "${filePrefix}_$stamp.png"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SGU")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Failed to create MediaStore entry for timetable image.")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Failed to open output stream for timetable image.")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return uri
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val hasWritePermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
            ) == PackageManager.PERMISSION_GRANTED

            if (hasWritePermission) {
                @Suppress("DEPRECATION")
                val publicDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "SGU",
                )
                if (publicDir.exists() || publicDir.mkdirs()) {
                    val file = File(publicDir, filename)
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    MediaScannerConnection.scanFile(
                        context,
                        arrayOf(file.absolutePath),
                        arrayOf("image/png"),
                        null,
                    )
                    return FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
                }
            }

            // Fallback when WRITE_EXTERNAL_STORAGE is absent/denied on Android < Q:
            // save to app-specific Pictures or share cache and expose via FileProvider.
            val fallbackDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                ?.let { File(it, "SGU") }
                ?: File(context.cacheDir, "shared_timetables")
            if (!fallbackDir.exists()) fallbackDir.mkdirs()
            val fallbackFile = File(fallbackDir, filename)
            FileOutputStream(fallbackFile).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            return FileProvider.getUriForFile(context, fileProviderAuthority(context), fallbackFile)
        }
    }
}
