package com.sgu.app.data.mapper

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

/**
 * Shared, reusable formatting, timestamp parsing, and dual-key (ULID + 1-based integer FK)
 * resolution helpers used across all Campus Hub domain mappers.
 */
object MapperUtils {

    /**
     * Builds a lookup map keyed by exact `id`, `public_id` (if distinct), AND 1-based positional
     * integer string (`"1"`, `"2"`, ...) so backend endpoints emitting integer foreign keys
     * (e.g. `course_id: 1`, `room_id: 1`, `term_id: 5`) resolve accurately to resources whose
     * public JSON `"id"` is a 26-char ULID.
     */
    fun <T> buildIndexedMap(
        items: List<T>,
        primaryId: (T) -> String,
        alternateId: (T) -> String? = { null },
    ): Map<String, T> = buildMap {
        items.forEachIndexed { index, item ->
            val pId = primaryId(item)
            if (pId.isNotBlank()) put(pId, item)
            val alt = alternateId(item)
            if (!alt.isNullOrBlank()) put(alt, item)
            val numericKey = (index + 1).toString()
            if (!containsKey(numericKey)) {
                put(numericKey, item)
            }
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
        val cleaned = trimmed
            .replace("T", " ")
            .substringBefore(".")
            .removeSuffix("Z")
            .substringBefore("+")
            .trim()
        return if (cleaned.length >= 16) cleaned.substring(0, 16) else cleaned
    }

    fun extractDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val normalized = raw.trim().replace("T", " ")
        return normalized.substringBefore(" ").take(10)
    }

    /**
     * Extracts `HH:mm` from either full ISO-8601 timestamps (`"2026-12-01T10:00:00Z"`)
     * OR time-only strings (`"09:00:00"`, `"09:00"`) returned by `/class-sessions`.
     */
    fun extractTime(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val normalized = raw.trim().replace("T", " ")
        val timePart = if (' ' in normalized) {
            normalized.substringAfter(" ")
        } else {
            normalized
        }.substringBefore(".").removeSuffix("Z").substringBefore("+").trim()
        return if (timePart.length >= 5) timePart.substring(0, 5) else timePart
    }

    /**
     * Computes duration in minutes between two ISO-8601 or `YYYY-MM-DD HH:mm:ss` timestamps.
     */
    fun computeDurationMinutes(startsAt: String?, endsAt: String?): Int {
        if (startsAt.isNullOrBlank() || endsAt.isNullOrBlank()) return 0
        val startInstant = parseInstantOrNull(startsAt)
        val endInstant = parseInstantOrNull(endsAt)
        if (startInstant != null && endInstant != null) {
            return Duration.between(startInstant, endInstant).toMinutes().toInt().coerceAtLeast(0)
        }
        val startLdt = parseLocalDateTimeOrNull(startsAt)
        val endLdt = parseLocalDateTimeOrNull(endsAt)
        if (startLdt != null && endLdt != null) {
            return Duration.between(startLdt, endLdt).toMinutes().toInt().coerceAtLeast(0)
        }
        return 0
    }

    private fun parseInstantOrNull(raw: String): Instant? =
        runCatching { Instant.parse(raw.trim()) }.getOrNull()

    private fun parseLocalDateTimeOrNull(raw: String): LocalDateTime? {
        val cleaned = raw.trim().replace(" ", "T").substringBefore(".").removeSuffix("Z").substringBefore("+")
        return runCatching { LocalDateTime.parse(cleaned, DateTimeFormatter.ISO_LOCAL_DATE_TIME) }.getOrNull()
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
