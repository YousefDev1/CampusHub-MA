package com.sgu.app.core.network


import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Response
import java.io.IOException


internal fun SguApiClient.isTerminalRefreshStatus(statusCode: Int): Boolean =
    statusCode == 401 || statusCode == 403 || statusCode == 422

internal sealed interface AccessTokenResolution {
    data class Ready(val token: String?, val generation: Long) : AccessTokenResolution
    data class Failed(val result: ApiResult<Nothing>) : AccessTokenResolution
}

internal data class UnauthorizedRenewal(
    val token: String?,
    val generation: Long,
    val networkError: ApiResult.NetworkError? = null,
)

/** Must be called while holding [refreshLock]. */
internal fun SguApiClient.resetSessionLocked() {
    tokenStorage.clear()
    sessionGeneration++
    lastDeltaEtag = null
    lastDeltaResponse = null
}

internal fun SguApiClient.expireSessionLocked(expectedToken: String?, expectedGeneration: Long) {
    val shouldNotify = synchronized(refreshLock) {
        val currentToken = tokenStorage.getAccessToken()
        val generationMatches = sessionGeneration == expectedGeneration
        val tokenMatches = expectedToken == null || currentToken == expectedToken || currentToken.isNullOrBlank()
        if (generationMatches && tokenMatches) {
            resetSessionLocked()
            true
        } else {
            false
        }
    }
    if (shouldNotify) {
        onSessionExpired()
    }
}

/**
 * Resolves the bearer token for a new request, refreshing it under [refreshLock]
 * when the access token is blank.
 */
internal fun SguApiClient.resolveRequestAuth(requiresAuth: Boolean): AccessTokenResolution {
    if (!requiresAuth) return AccessTokenResolution.Ready(null, sessionGeneration)
    val (token, generation) = synchronized(refreshLock) {
        tokenStorage.getAccessToken() to sessionGeneration
    }
    if (!token.isNullOrBlank()) return AccessTokenResolution.Ready(token, generation)

    var activeGeneration = generation
    val refreshRes = synchronized(refreshLock) {
        val latest = tokenStorage.getAccessToken()
        if (!latest.isNullOrBlank()) {
            activeGeneration = sessionGeneration
            ApiResult.Success(RefreshResponseData(access_token = latest, refresh_token = tokenStorage.getRefreshToken().orEmpty()))
        } else {
            val latestRefresh = tokenStorage.getRefreshToken()
            if (latestRefresh.isNullOrBlank()) {
                null
            } else {
                activeGeneration = sessionGeneration
                performRefreshLocked(latestRefresh)
            }
        }
    }
    if (refreshRes == null) {
        expireSessionLocked(expectedToken = null, expectedGeneration = generation)
        return AccessTokenResolution.Failed(
            ApiResult.HttpError(
                statusCode = 401,
                code = "UNAUTHENTICATED",
                message = "Authentication required.",
            )
        )
    }
    return when (refreshRes) {
        is ApiResult.Success -> AccessTokenResolution.Ready(refreshRes.data.access_token, activeGeneration)
        is ApiResult.HttpError -> {
            if (isTerminalRefreshStatus(refreshRes.statusCode)) {
                expireSessionLocked(expectedToken = null, expectedGeneration = activeGeneration)
            }
            AccessTokenResolution.Failed(refreshRes)
        }
        is ApiResult.NetworkError -> AccessTokenResolution.Failed(refreshRes)
    }
}

/**
 * Handles a 401 response by rotating the token under [refreshLock] exactly once,
 * reusing an already-rotated token from a concurrent request when available.
 */
internal fun SguApiClient.renewAfterUnauthorized(
    failedAccessToken: String?,
    requestGeneration: Long,
): UnauthorizedRenewal {
    var activeGeneration = requestGeneration
    var terminalSessionExpired = false
    var refreshNetworkError: ApiResult.NetworkError? = null
    val refreshedToken: String? = synchronized(refreshLock) {
        val latestToken = tokenStorage.getAccessToken()
        // Another login or concurrent request already rotated the token; reuse it without replaying refresh_token.
        if (!latestToken.isNullOrBlank() && (latestToken != failedAccessToken || sessionGeneration != requestGeneration)) {
            activeGeneration = sessionGeneration
            return@synchronized latestToken
        }

        val refreshToken = tokenStorage.getRefreshToken()
        if (refreshToken.isNullOrBlank()) {
            resetSessionLocked()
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
                    resetSessionLocked()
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
    return UnauthorizedRenewal(refreshedToken, activeGeneration, refreshNetworkError)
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
    val renewal = renewAfterUnauthorized(failedAccessToken, requestGeneration)
    renewal.networkError?.let { return it }
    if (renewal.token.isNullOrBlank()) {
        return parseResponse(originalResponse, onSuccess)
    }

    val retryRequest = buildRequest(url, method, jsonBody, renewal.token, idempotencyKey, extraHeaders)
    return try {
        client.newCall(retryRequest).execute().use { retryResponse ->
            if (retryResponse.code == 401) {
                expireSessionLocked(expectedToken = renewal.token, expectedGeneration = renewal.generation)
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

