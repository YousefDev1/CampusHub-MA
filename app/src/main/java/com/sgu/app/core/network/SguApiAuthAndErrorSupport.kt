package com.sgu.app.core.network

import com.sgu.app.BuildConfig

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.ConcurrentHashMap
import java.util.UUID
import java.util.concurrent.TimeUnit


internal fun SguApiClient.isTerminalRefreshStatus(statusCode: Int): Boolean =
    statusCode == 401 || statusCode == 403 || statusCode == 422

internal fun SguApiClient.expireSessionLocked(expectedToken: String?, expectedGeneration: Long) {
    val shouldNotify = synchronized(refreshLock) {
        val currentToken = tokenStorage.getAccessToken()
        val generationMatches = sessionGeneration == expectedGeneration
        val tokenMatches = expectedToken == null || currentToken == expectedToken || currentToken.isNullOrBlank()
        if (generationMatches && tokenMatches) {
            tokenStorage.clear()
            sessionGeneration++
            lastDeltaEtag = null
            lastDeltaResponse = null
            true
        } else {
            false
        }
    }
    if (shouldNotify) {
        onSessionExpired()
    }
}

internal fun <T> SguApiClient.handleUnauthorizedAndRetry(
    url: okhttp3.HttpUrl,
    method: String,
    jsonBody: String?,
    failedAccessToken: String?,
    requestGeneration: Long,
    idempotencyKey: String?,
    originalResponse: Response,
    extraHeaders: Map<String, String> = emptyMap(),
    allowNotModified: Boolean = false,
    onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
): ApiResult<T> {
    var refreshNetworkError: ApiResult.NetworkError? = null
    var terminalSessionExpired = false
    var activeGeneration = requestGeneration
    val refreshedToken: String? = synchronized(refreshLock) {
        val latestToken = tokenStorage.getAccessToken()
        // Another login or concurrent request already rotated the token; reuse it without replaying refresh_token.
        if (!latestToken.isNullOrBlank() && (latestToken != failedAccessToken || sessionGeneration != requestGeneration)) {
            activeGeneration = sessionGeneration
            return@synchronized latestToken
        }

        val refreshToken = tokenStorage.getRefreshToken()
        if (refreshToken.isNullOrBlank()) {
            tokenStorage.clear()
            sessionGeneration++
            lastDeltaEtag = null
            lastDeltaResponse = null
            terminalSessionExpired = true
            return@synchronized null
        }

        when (val refreshResult = performRefreshLocked(refreshToken)) {
            is ApiResult.Success -> {
                activeGeneration = sessionGeneration
                refreshResult.data.access_token
            }
            is ApiResult.HttpError -> {
                if (isTerminalRefreshStatus(refreshResult.statusCode)) {
                    tokenStorage.clear()
                    sessionGeneration++
                    lastDeltaEtag = null
                    lastDeltaResponse = null
                    terminalSessionExpired = true
                }
                null
            }
            is ApiResult.NetworkError -> {
                refreshNetworkError = refreshResult
                null
            }
        }
    }

    if (terminalSessionExpired) {
        onSessionExpired()
    }
    refreshNetworkError?.let { return it }
    if (refreshedToken.isNullOrBlank()) {
        return parseResponse(originalResponse, onSuccess)
    }

    val retryRequest = buildRequest(url, method, jsonBody, refreshedToken, idempotencyKey, extraHeaders)
    return try {
        client.newCall(retryRequest).execute().use { retryResponse ->
            if (retryResponse.code == 401) {
                expireSessionLocked(expectedToken = refreshedToken, expectedGeneration = activeGeneration)
            }
            if (retryResponse.code == 304 && allowNotModified) {
                return onSuccess(
                    "",
                    304,
                    retryResponse.header("x-request-id") ?: retryResponse.header("X-Request-Id"),
                )
            }
            retryResponse.header("ETag")?.takeIf { url.encodedPath.endsWith("/sync/delta") }?.let {
                lastDeltaEtag = it
            }
            parseResponse(retryResponse, onSuccess)
        }
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    } catch (e: Exception) {
        ApiResult.NetworkError(e)
    }
}

/**
 * Must be called while holding [refreshLock].
 */
internal fun SguApiClient.performRefreshLocked(refreshToken: String): ApiResult<RefreshResponseData> {
    val url = buildUrl("/auth/refresh", emptyMap())
        ?: return ApiResult.NetworkError(IllegalArgumentException("Invalid refresh URL"))
    val body = json.encodeToString(RefreshRequest.serializer(), RefreshRequest(refreshToken))
    val request = buildRequest(url, "POST", body, accessToken = null, idempotencyKey = null)

    return try {
        client.newCall(request).execute().use { response ->
            val result = parseResponse(response) { bodyText, statusCode, requestId ->
                val parsed = json.decodeFromString(
                    ApiResponse.serializer(RefreshResponseData.serializer()),
                    bodyText,
                )
                ApiResult.Success(parsed.data, statusCode = statusCode, requestId = requestId)
            }
            if (result is ApiResult.Success) {
                tokenStorage.saveTokens(result.data.access_token, result.data.refresh_token)
            }
            result
        }
    } catch (e: IOException) {
        ApiResult.NetworkError(e)
    } catch (e: Exception) {
        ApiResult.NetworkError(e)
    }
}


internal fun <T> SguApiClient.parseResponse(
    response: Response,
    onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
): ApiResult<T> {
    val requestId = response.header("x-request-id") ?: response.header("X-Request-Id")
    val bodyText = response.body?.string().orEmpty()

    if (response.isSuccessful) {
        return onSuccess(bodyText, response.code, requestId)
    }

    val parsedError = try {
        if (bodyText.isNotBlank()) {
            json.decodeFromString(ApiErrorResponse.serializer(), bodyText)
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    val errorDetail = parsedError?.error
    val validationDetails = errorDetail?.details ?: parsedError?.errors
    val baseMessage = errorDetail?.message
        ?: parsedError?.message
        ?: bodyText.ifBlank { "HTTP ${response.code}" }
    val resolvedMessage = if (response.code == 422 && validationDetails != null) {
        if (baseMessage.equals("The given data was invalid.", ignoreCase = true) || baseMessage.isBlank()) {
            extractFirstValidationMessage(validationDetails) ?: baseMessage
        } else {
            baseMessage
        }
    } else {
        baseMessage
    }
    val retryAfterSeconds = parseRetryAfterSeconds(response.header("Retry-After"))
    return ApiResult.HttpError(
        statusCode = response.code,
        code = errorDetail?.code ?: defaultErrorCodeForStatus(response.code),
        message = resolvedMessage,
        details = validationDetails,
        requestId = errorDetail?.request_id ?: requestId,
        retryAfterSeconds = retryAfterSeconds,
    )
}

internal fun parseRetryAfterSeconds(raw: String?): Int? {
    val clean = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    clean.toIntOrNull()?.let { return it.coerceAtLeast(0) }
    return runCatching {
        val sdf = java.text.SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", java.util.Locale.US)
        val targetMs = sdf.parse(clean)?.time ?: return null
        ((targetMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
    }.getOrNull()
}

internal fun SguApiClient.extractFirstValidationMessage(details: JsonObject): String? {
    for ((_, value) in details) {
        when (value) {
            is JsonArray -> {
                val first = value.firstOrNull()?.let { (it as? JsonPrimitive)?.contentOrNull }
                if (!first.isNullOrBlank()) return first
            }
            is JsonPrimitive -> {
                val text = value.contentOrNull
                if (!text.isNullOrBlank()) return text
            }
            else -> Unit
        }
    }
    return null
}

internal fun SguApiClient.defaultErrorCodeForStatus(statusCode: Int): String = when (statusCode) {
    401 -> "UNAUTHENTICATED"
    403 -> "PERMISSION_DENIED"
    404 -> "NOT_FOUND"
    409 -> "IDEMPOTENCY_CONFLICT"
    422 -> "VALIDATION_ERROR"
    429 -> "TOO_MANY_REQUESTS"
    in 500..599 -> "INTERNAL_SERVER_ERROR"
    else -> "HTTP_$statusCode"
}

