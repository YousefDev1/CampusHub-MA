package com.sgu.app.core.network

import kotlinx.serialization.json.JsonObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Typed network result wrapper for all [SguApiClient] calls.
 */
sealed interface ApiResult<out T> {
    data class Success<T>(
        val data: T,
        val statusCode: Int = 200,
        val requestId: String? = null,
    ) : ApiResult<T>

    data class HttpError(
        val statusCode: Int,
        val code: String,
        val message: String,
        val details: JsonObject? = null,
        val requestId: String? = null,
        val retryAfterSeconds: Int? = null,
    ) : ApiResult<Nothing>

    data class NetworkError(
        val exception: Throwable,
        val message: String = sanitizeNetworkException(exception),
    ) : ApiResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.data

    fun <R> map(transform: (T) -> R): ApiResult<R> = when (this) {
        is Success -> Success(transform(data), statusCode, requestId)
        is HttpError -> this
        is NetworkError -> this
    }

    companion object {
        private val HOST_OR_URL_REGEX = Regex(
            "(https?://\\S+|ro2ya-tech\\.com|Unable to resolve host[^\\n]*|failed to connect to[^\\n]*)",
            RegexOption.IGNORE_CASE
        )

        /**
         * Maps low-level JVM/OkHttp exceptions to clean, user-friendly messages without
         * exposing internal hostnames, IPs, URLs, or socket stack details.
         */
        fun sanitizeNetworkException(exception: Throwable): String = when (exception) {
            is UnknownHostException, is ConnectException ->
                "Unable to connect to SGU servers. Please check your internet connection."
            is SocketTimeoutException ->
                "Connection timed out. Please try again."
            is SSLException ->
                "Secure connection could not be established. Please check your network and try again."
            else -> {
                val raw = exception.message.orEmpty()
                if (raw.contains("No internet connection", ignoreCase = true)) {
                    "No internet connection. Please check your Wi-Fi or mobile data."
                } else {
                    "Network error. Please check your internet connection and try again."
                }
            }
        }

        /**
         * Strips any accidental hostname or URL leakage from error strings shown in the UI.
         */
        private val INTERNAL_EXCEPTION_REGEX = Regex(
            """(kotlinx\.serialization|java\.(lang|io|net|security)\.|okhttp3\.|Exception:|JSON input:|Unexpected JSON token)""",
            RegexOption.IGNORE_CASE,
        )

        fun sanitizeUserMessage(raw: String, fallback: String): String {
            val cleaned = raw.trim()
            if (cleaned.isBlank() ||
                HOST_OR_URL_REGEX.containsMatchIn(cleaned) ||
                INTERNAL_EXCEPTION_REGEX.containsMatchIn(cleaned)
            ) {
                return fallback
            }
            return cleaned
        }
    }
}
