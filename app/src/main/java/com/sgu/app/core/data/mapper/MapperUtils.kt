package com.sgu.app.core.data.mapper

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs

/**
 * Shared, reusable formatting, timestamp parsing, and ID lookup helpers
 * used across all Campus Hub domain mappers.
 */
object MapperUtils {

    private val ISO_DATETIME_WITH_OPT_TZ_REGEX = Regex(
        """^(\d{4}-\d{2}-\d{2})[T ](\d{2}:\d{2}(?::\d{2})?)(?:\.\d+)?(Z|z|[+-]\d{2}:?\d{2}|[+-]\d{2})?$"""
    )
    private val TIME_ONLY_REGEX = Regex("""^(\d{1,2}):(\d{2})(?::\d{2})?(?:\.\d+)?(?:Z|z|[+-]\d{2}:?\d{2}|[+-]\d{2})?$""")
    private val DATE_ONLY_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

    /**
     * Builds a lookup map keyed strictly by explicit `primaryId` and optional `alternateId`
     * (e.g. `id` and `public_id`). Never synthesizes positional `(index + 1)` keys.
     */
    fun <T> buildIndexedMap(
        items: List<T>,
        primaryId: (T) -> String,
        alternateId: (T) -> String? = { null },
    ): Map<String, T> = buildMap {
        items.forEach { item ->
            val pId = primaryId(item)
            if (pId.isNotBlank()) put(pId, item)
            val alt = alternateId(item)
            if (!alt.isNullOrBlank()) put(alt, item)
        }
    }

    fun <T> upsertById(
        existing: List<T>,
        incoming: List<T>,
        prependNew: Boolean = false,
        idSelector: (T) -> String,
    ): List<T> {
        if (incoming.isEmpty()) return existing
        val incomingById = incoming.associateBy(idSelector)
        val existingIds = existing.mapTo(HashSet()) { idSelector(it) }
        val updatedExisting = existing.map { item -> incomingById[idSelector(item)] ?: item }
        val brandNew = incoming.filter { idSelector(it) !in existingIds }
        return if (prependNew) brandNew + updatedExisting else updatedExisting + brandNew
    }

    fun formatTimestamp(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        val parsed = parseDateWithTzInfo(trimmed)
        if (parsed != null) {
            val (date, _) = parsed
            return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.format(date)
        }
        val cleaned = trimmed
            .replace("T", " ")
            .substringBefore(".")
            .removeSuffix("Z")
            .removeSuffix("z")
            .trim()
        return if (cleaned.length >= 16) cleaned.substring(0, 16) else cleaned
    }

    fun extractDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        if (DATE_ONLY_REGEX.matches(trimmed)) return trimmed
        val parsed = parseDateWithTzInfo(trimmed)
        if (parsed != null) {
            val (date, _) = parsed
            return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.format(date)
        }
        val normalized = trimmed.replace("T", " ")
        return normalized.substringBefore(" ").take(10)
    }

    /**
     * Extracts `HH:mm` in the device's local timezone from full ISO-8601 timestamps
     * (`"2026-12-01T10:00:00Z"`, `"2026-12-01T10:00:00+02:00"`), OR preserves
     * time-only strings (`"09:00:00"`, `"09:00"`) returned by `/class-sessions`.
     */
    fun extractTime(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        TIME_ONLY_REGEX.matchEntire(trimmed)?.let { m ->
            val hour = m.groupValues[1].padStart(2, '0')
            val minute = m.groupValues[2]
            return "$hour:$minute"
        }
        if (DATE_ONLY_REGEX.matches(trimmed)) return ""
        val parsed = parseDateWithTzInfo(trimmed)
        if (parsed != null) {
            val (date, _) = parsed
            return SimpleDateFormat("HH:mm", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.format(date)
        }
        val normalized = trimmed.replace("T", " ")
        val timePart = if (' ' in normalized) normalized.substringAfter(" ") else normalized
        val cleanTime = timePart.substringBefore(".").removeSuffix("Z").removeSuffix("z").trim()
        return if (':' in cleanTime && cleanTime.length >= 5) cleanTime.substring(0, 5) else ""
    }

    /**
     * Computes duration in minutes between two ISO-8601 or `YYYY-MM-DD HH:mm:ss` timestamps.
     */
    fun computeDurationMinutes(startsAt: String?, endsAt: String?): Int {
        if (startsAt.isNullOrBlank() || endsAt.isNullOrBlank()) return 0
        val startMs = parseEpochMillisOrNull(startsAt) ?: return 0
        val endMs = parseEpochMillisOrNull(endsAt) ?: return 0
        return ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(0)
    }

    private fun parseEpochMillisOrNull(raw: String): Long? {
        val parsed = parseDateWithTzInfo(raw.trim(), naiveTimeZone = TimeZone.getTimeZone("UTC"))
        return parsed?.first?.time
    }

    /**
     * Parses an ISO-8601 / SQL datetime string into a [Date] and a flag indicating whether an
     * explicit timezone offset (`Z`, `+HH:mm`, etc.) was present.
     * Naive datetimes without an explicit offset use [naiveTimeZone] (default: [TimeZone.getDefault]).
     */
    private fun parseDateWithTzInfo(
        raw: String,
        naiveTimeZone: TimeZone = TimeZone.getDefault(),
    ): Pair<Date, Boolean>? {
        val match = ISO_DATETIME_WITH_OPT_TZ_REGEX.matchEntire(raw) ?: return null
        val datePart = match.groupValues[1]
        val timePart = match.groupValues[2]
        val rawTz = match.groupValues[3]
        val hasSeconds = timePart.length == 8
        val base = "${datePart}T$timePart"
        val hasExplicitTz = rawTz.isNotBlank()
        val parsedDate = if (hasExplicitTz) {
            val normalizedTz = normalizeOffsetToRfc822(rawTz)
            val pattern = if (hasSeconds) "yyyy-MM-dd'T'HH:mm:ssZ" else "yyyy-MM-dd'T'HH:mmZ"
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                }.parse("$base$normalizedTz")
            }.getOrNull()
        } else {
            val pattern = if (hasSeconds) "yyyy-MM-dd'T'HH:mm:ss" else "yyyy-MM-dd'T'HH:mm"
            runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = naiveTimeZone
                    isLenient = false
                }.parse(base)
            }.getOrNull()
        }
        return parsedDate?.let { it to hasExplicitTz }
    }

    private fun normalizeOffsetToRfc822(tz: String): String {
        val trimmed = tz.trim()
        if (trimmed.equals("Z", ignoreCase = true)) return "+0000"
        val noColon = trimmed.replace(":", "")
        return when {
            noColon.length == 3 && (noColon[0] == '+' || noColon[0] == '-') -> "${noColon}00"
            else -> noColon
        }
    }

    fun extractJsonLabel(element: JsonElement?, vararg keys: String): String? {
        if (element == null) return null
        return when (element) {
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonObject -> keys.firstNotNullOfOrNull { key ->
                (element[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            }
            else -> null
        }
    }

    fun formatPayloadSummary(payload: JsonObject?): String {
        if (payload == null || payload.isEmpty()) return ""
        val parts = mutableListOf<String>()
        (payload["purpose"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            parts += it
        }
        (payload["copies"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            parts += "Copies: $it"
        }
        (payload["delivery_method"] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }?.let {
            parts += formatStatusLabel(it)
        }
        if (parts.isEmpty()) {
            payload.entries.take(3).forEach { (k, v) ->
                if (k != "seed_ref") {
                    val valueStr = (v as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                    if (valueStr != null) parts += "${formatStatusLabel(k)}: $valueStr"
                }
            }
        }
        return parts.joinToString(" · ")
    }

    fun initialsFromName(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> ""
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    fun formatStatusLabel(raw: String): String {
        return raw.trim()
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
    }

    fun mapEnrollmentStatusAr(status: String): String {
        return when (status.trim().lowercase()) {
            "enrolled", "active" -> "مسجل"
            "waitlisted" -> "قائمة انتظار"
            "dropped", "withdrawn" -> "منسحب"
            "completed", "passed" -> "مكتمل"
            "pending" -> "قيد الانتظار"
            else -> status
        }
    }

    fun dayOfWeekLabels(dayIndex: Int): Pair<String, String> = when (dayIndex) {
        0 -> "Saturday" to "السبت"
        1 -> "Sunday" to "الأحد"
        2 -> "Monday" to "الاثنين"
        3 -> "Tuesday" to "الثلاثاء"
        4 -> "Wednesday" to "الأربعاء"
        5 -> "Thursday" to "الخميس"
        6 -> "Friday" to "الجمعة"
        else -> "Saturday" to "السبت"
    }

    fun fallbackId(prefix: String, part1: String?, part2: String?): String {
        val hash = abs("${part1.orEmpty()}|${part2.orEmpty()}".hashCode())
        return "$prefix-$hash"
    }
}
