package com.sgu.app.core.common

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.network.ApiResult
import kotlinx.coroutines.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap

object SguTimeFormatters {
    private val ISO_FRACTION_REGEX = Regex("\\.\\d+")
    private val ISO_TZ_OFFSET_REGEX = Regex(".*[+-]\\d{2}:\\d{2}$")

    fun formatIsoToLocalTimestamp(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        val normalized = trimmed
            .replace(ISO_FRACTION_REGEX, "")
            .replace(' ', 'T')
            .let { s ->
                when {
                    s.endsWith("Z", ignoreCase = true) -> s.dropLast(1) + "+0000"
                    ISO_TZ_OFFSET_REGEX.matches(s) -> s.dropLast(3) + s.takeLast(2)
                    else -> s
                }
            }
        val parsed: Date? = run {
            for (p in listOf("yyyy-MM-dd'T'HH:mm:ssZ", "yyyy-MM-dd'T'HH:mmZ")) {
                runCatching { SimpleDateFormat(p, Locale.US).apply { isLenient = false }.parse(normalized) }
                    .getOrNull()?.let { return@run it }
            }
            for (p in listOf("yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm")) {
                runCatching {
                    SimpleDateFormat(p, Locale.US).apply {
                        timeZone = TimeZone.getTimeZone("UTC")
                        isLenient = false
                    }.parse(normalized)
                }.getOrNull()?.let { return@run it }
            }
            null
        }
        return if (parsed != null) {
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
                timeZone = TimeZone.getDefault()
            }.format(parsed)
        } else {
            MapperUtils.formatTimestamp(raw)
        }
    }

    fun formatNowLocalTimestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date())
}

object SguErrorFormatter {
    fun formatFailure(res: ApiResult<*>): Pair<String, String>? = when (res) {
        is ApiResult.HttpError ->
            ApiResult.sanitizeUserMessage(res.message, "Request failed (${res.statusCode}).") to
                ApiResult.sanitizeUserMessage(res.message, "تعذر تنفيذ الطلب (${res.statusCode}).")
        is ApiResult.NetworkError ->
            ApiResult.sanitizeUserMessage(res.message, "Unable to connect. Please check your internet connection.") to
                "تعذر الاتصال بالخادم. يرجى التحقق من اتصال الإنترنت والمحاولة مرة أخرى."
        is ApiResult.Success -> null
    }
}

class GuardedMutationExecutor {
    private val inFlightKeys = ConcurrentHashMap.newKeySet<String>()

    fun isInFlight(actionKey: String): Boolean = inFlightKeys.contains(actionKey)

    fun launch(
        scope: CoroutineScope,
        actionKey: String,
        isOffline: () -> Boolean,
        currentGeneration: () -> Long,
        onOffline: () -> Unit,
        onDuplicate: () -> Unit = {},
        block: suspend (opGeneration: Long) -> Unit,
    ): Boolean {
        if (isOffline()) {
            onOffline()
            return false
        }
        if (!inFlightKeys.add(actionKey)) {
            onDuplicate()
            return false
        }
        val opGeneration = currentGeneration()
        scope.launch {
            try {
                block(opGeneration)
            } finally {
                inFlightKeys.remove(actionKey)
            }
        }
        return true
    }
}
