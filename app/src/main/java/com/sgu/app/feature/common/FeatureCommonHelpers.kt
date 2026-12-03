package com.sgu.app.feature.common

import com.sgu.app.data.BackendMapper
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusPermission
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.network.ApiResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object CampusTimeFormatters {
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
            BackendMapper.formatTimestamp(raw)
        }
    }

    fun formatNowLocalTimestamp(): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date())
}

object CampusErrorFormatter {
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

object CampusPermissionHelper {
    fun checkPermission(
        role: UserRole,
        permission: CampusPermission,
        onDenied: (en: String, ar: String) -> Unit,
    ): Boolean {
        if (!CampusRbac.canPerform(role, permission)) {
            onDenied(
                "Permission denied for ${role.displayNameEn}.",
                "غير مصرح لدور ${role.displayNameAr}.",
            )
            return false
        }
        return true
    }
}
