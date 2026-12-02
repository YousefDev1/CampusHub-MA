package com.sgu.app.network

import com.sgu.app.BuildConfig

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Cache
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
import java.util.concurrent.ConcurrentHashMap
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Thread-safe OkHttp + kotlinx.serialization client for the Campus Hub REST API (`api/v1`).
 *
 * Implements:
 * - `Accept: application/json`, `X-Request-Id`, `Authorization: Bearer <token>`,
 *   and `Idempotency-Key` on transactional POST requests.
 * - Synchronized single-flight 401 refresh-token rotation lock so concurrent 401 responses
 *   never replay the same refresh token and trigger family revocation.
 * - Direct binary PUT uploads to Cloudflare R2 presigned URLs or Laravel `/media/{id}/upload` fallback.
 * - ETag (`If-None-Match` / `304 Not Modified`) caching on `/sync/delta`.
 */
class CampusApiClient(
    internal val tokenStorage: TokenStorage,
    private val baseUrl: String = BackendConfig.BASE_URL,
    internal val json: Json = campusApiJson,
    internal val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    internal val onSessionExpired: () -> Unit = {},
    okHttpClient: OkHttpClient? = null,
    cacheDir: File? = null,
    private val getCacheTtlMs: Long = BackendConfig.GET_MEMORY_CACHE_TTL_MS,
    private val isNetworkAvailable: () -> Boolean = { true },
) {
    private data class CachedGetEntry(
        val bodyText: String,
        val statusCode: Int,
        val requestId: String?,
        val expiresAtMs: Long,
    )

    private class RefCountedGetLock(var waiters: Int = 0)

    private val getResponseCache = ConcurrentHashMap<String, CachedGetEntry>()
    private val inFlightGetLocks = ConcurrentHashMap<String, RefCountedGetLock>()

    internal fun inFlightGetLockCount(): Int = inFlightGetLocks.size

    fun clearResponseCache() {
        getResponseCache.clear()
        lastDeltaEtag = null
        lastDeltaResponse = null
    }
    private val normalizedBaseUrl = baseUrl.trimEnd('/')
    internal val refreshLock = Any()

    @Volatile
    internal var sessionGeneration: Long = 0L

    @Volatile
    internal var lastDeltaEtag: String? = null

    @Volatile
    internal var lastDeltaResponse: DeltaSyncResponseData? = null

    private val client: OkHttpClient = okHttpClient ?: SharedHttpClient.baseClient.newBuilder()
        .apply {
            if (cacheDir != null) {
                cache(Cache(File(cacheDir, "sgu_http_cache"), BackendConfig.HTTP_DISK_CACHE_BYTES))
            }
        }
        .callTimeout(BackendConfig.CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                redactHeader("Authorization")
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            }
        )
        .build()

    // Dedicated client for external R2 presigned uploads (no API base headers / auth leakage).
    private val r2UploadClient: OkHttpClient = client.newBuilder()
        .apply { interceptors().clear() }
        .build()

    fun newIdempotencyKey(): String = UUID.randomUUID().toString()

    suspend fun uploadBinaryToPresignedUrl(
        uploadUrl: String,
        bytes: ByteArray,
        contentType: String,
    ): ApiResult<Unit> = withContext(ioDispatcher) {
        try {
            val baseParsed = normalizedBaseUrl.toHttpUrlOrNull()
            val resolvedUrl = if (uploadUrl.startsWith("/")) {
                if (baseParsed != null) {
                    "${baseParsed.scheme}://${baseParsed.host}${if (baseParsed.port != 80 && baseParsed.port != 443) ":${baseParsed.port}" else ""}$uploadUrl"
                } else {
                    uploadUrl
                }
            } else {
                uploadUrl
            }
            val targetParsed = resolvedUrl.toHttpUrlOrNull()
            val isSameApiHost = baseParsed != null && targetParsed != null &&
                baseParsed.host.equals(targetParsed.host, ignoreCase = true) &&
                resolvedUrl.contains("/media/")

            val reqBuilder = Request.Builder()
                .url(resolvedUrl)
                .put(bytes.toRequestBody(contentType.toMediaType()))
                .header("Content-Type", contentType)

            if (isSameApiHost) {
                reqBuilder.header("Accept", "application/json")
                tokenStorage.getAccessToken()?.takeIf { it.isNotBlank() }?.let { token ->
                    reqBuilder.header("Authorization", "Bearer $token")
                }
            }

            r2UploadClient.newCall(reqBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    ApiResult.Success(Unit, statusCode = response.code)
                } else {
                    ApiResult.HttpError(
                        statusCode = response.code,
                        code = "R2_UPLOAD_FAILED",
                        message = response.body?.string().orEmpty().ifBlank { "Presigned upload failed (${response.code})." },
                    )
                }
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }


    // -----------------------------------------------------------------------
    // Delta Sync (`/sync/delta` with ETag / 304 support)
    // -----------------------------------------------------------------------

    suspend fun syncDelta(
        since: String? = tokenStorage.getLastSyncTimestamp(),
    ): ApiResult<DeltaSyncResponseData> = withContext(ioDispatcher) {
        val query = if (!since.isNullOrBlank()) mapOf("since" to since) else emptyMap()
        val extraHeaders = lastDeltaEtag?.let { mapOf("If-None-Match" to it) } ?: emptyMap()
        val url = buildUrl("/sync/delta", query)
            ?: return@withContext ApiResult.NetworkError(IllegalArgumentException("Invalid URL: $normalizedBaseUrl/sync/delta"))

        val (token, requestGeneration) = synchronized(refreshLock) {
            tokenStorage.getAccessToken() to sessionGeneration
        }
        var activeGeneration = requestGeneration
        val activeToken = if (token.isNullOrBlank()) {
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
                expireSessionLocked(expectedToken = null, expectedGeneration = requestGeneration)
                return@withContext ApiResult.HttpError(
                    statusCode = 401,
                    code = "UNAUTHENTICATED",
                    message = "Authentication required.",
                )
            }
            when (refreshRes) {
                is ApiResult.Success -> refreshRes.data.access_token
                is ApiResult.HttpError -> {
                    if (isTerminalRefreshStatus(refreshRes.statusCode)) {
                        expireSessionLocked(expectedToken = null, expectedGeneration = activeGeneration)
                    }
                    return@withContext refreshRes
                }
                is ApiResult.NetworkError -> return@withContext refreshRes
            }
        } else {
            token
        }

        val request = buildRequest(url, "GET", null, activeToken, idempotencyKey = null, extraHeaders = extraHeaders)
        try {
            client.newCall(request).execute().use { response ->
                if (response.code == 401) {
                    return@withContext handleUnauthorizedAndRetry(
                        url = url,
                        method = "GET",
                        jsonBody = null,
                        failedAccessToken = activeToken,
                        requestGeneration = activeGeneration,
                        idempotencyKey = null,
                        extraHeaders = extraHeaders,
                        allowNotModified = true,
                        originalResponse = response,
                    ) { bodyText, code, reqId ->
                        if (code == 304) {
                            val cached = lastDeltaResponse ?: DeltaSyncResponseData(since = since)
                            ApiResult.Success(cached, statusCode = 304, requestId = reqId)
                        } else {
                            val parsed = json.decodeFromString(
                                ApiResponse.serializer(DeltaSyncResponseData.serializer()),
                                bodyText,
                            )
                            parsed.data.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
                            lastDeltaResponse = parsed.data
                            ApiResult.Success(parsed.data, statusCode = code, requestId = reqId)
                        }
                    }
                }

                if (response.code == 304) {
                    val cached = lastDeltaResponse ?: DeltaSyncResponseData(since = since)
                    return@withContext ApiResult.Success(
                        cached,
                        statusCode = 304,
                        requestId = response.header("X-Request-Id"),
                    )
                }

                parseResponse(response) { bodyText, statusCode, requestId ->
                    val parsed = json.decodeFromString(
                        ApiResponse.serializer(DeltaSyncResponseData.serializer()),
                        bodyText,
                    )
                    response.header("ETag")?.let { lastDeltaEtag = it }
                    parsed.data.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
                    lastDeltaResponse = parsed.data
                    ApiResult.Success(parsed.data, statusCode = statusCode, requestId = requestId)
                }
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    // -----------------------------------------------------------------------
    // Internal HTTP Execution & Synchronized 401 Token Refresh
    // -----------------------------------------------------------------------

    internal suspend fun <T> executeJson(
        method: String,
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        jsonBody: String? = null,
        requiresAuth: Boolean = true,
        idempotencyKey: String? = null,
        deserializer: KSerializer<T>,
    ): ApiResult<T> = executeRaw(
        method = method,
        path = path,
        queryParams = queryParams,
        jsonBody = jsonBody,
        requiresAuth = requiresAuth,
        idempotencyKey = idempotencyKey,
    ) { bodyText, statusCode, requestId ->
        try {
            val parsed = json.decodeFromString(deserializer, bodyText)
            ApiResult.Success(parsed, statusCode = statusCode, requestId = requestId)
        } catch (e: Exception) {
            ApiResult.HttpError(
                statusCode = statusCode,
                code = "DESERIALIZATION_ERROR",
                message = "Unexpected response from server. Please try again.",
                requestId = requestId,
            )
        }
    }

    internal suspend fun executeUnit(
        method: String,
        path: String,
        queryParams: Map<String, String> = emptyMap(),
        jsonBody: String? = null,
        requiresAuth: Boolean = true,
        idempotencyKey: String? = null,
    ): ApiResult<Unit> = executeRaw(
        method = method,
        path = path,
        queryParams = queryParams,
        jsonBody = jsonBody,
        requiresAuth = requiresAuth,
        idempotencyKey = idempotencyKey,
    ) { _, statusCode, requestId ->
        ApiResult.Success(Unit, statusCode = statusCode, requestId = requestId)
    }

    private suspend fun <T> executeRaw(
        method: String,
        path: String,
        queryParams: Map<String, String>,
        jsonBody: String?,
        requiresAuth: Boolean,
        idempotencyKey: String?,
        allowNotModified: Boolean = false,
        onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
    ): ApiResult<T> = withContext(ioDispatcher) {
        val url = buildUrl(path, queryParams)
            ?: return@withContext ApiResult.NetworkError(IllegalArgumentException("Invalid URL: $normalizedBaseUrl$path"))

        val upperMethod = method.uppercase()
        val isCacheableGet = upperMethod == "GET" && getCacheTtlMs > 0L && !path.startsWith("/auth/") && !path.startsWith("/sync/") && !path.startsWith("/conversations") && !path.startsWith("/messages")
        if (upperMethod != "GET") {
            // Any mutating write invalidates cached GET snapshots so UI always reflects fresh server state.
            getResponseCache.clear()
        }
        val cacheKey = if (isCacheableGet) "$sessionGeneration|${url}" else null
        if (cacheKey != null) {
            val now = System.currentTimeMillis()
            val cached = getResponseCache[cacheKey]
            if (cached != null && cached.expiresAtMs > now) {
                return@withContext onSuccess(cached.bodyText, cached.statusCode, cached.requestId)
            }
        }
        val dedupLock = if (cacheKey != null) {
            inFlightGetLocks.compute(cacheKey) { _, existing ->
                (existing ?: RefCountedGetLock()).apply { waiters++ }
            }
        } else {
            null
        }
        if (cacheKey != null && dedupLock != null) {
            try {
                synchronized(dedupLock) {
                    val now = System.currentTimeMillis()
                    val cachedAfterWait = getResponseCache[cacheKey]
                    if (cachedAfterWait != null && cachedAfterWait.expiresAtMs > now) {
                        return@withContext onSuccess(cachedAfterWait.bodyText, cachedAfterWait.statusCode, cachedAfterWait.requestId)
                    }
                    return@withContext executeRawNetwork(
                        url = url,
                        method = method,
                        jsonBody = jsonBody,
                        requiresAuth = requiresAuth,
                        idempotencyKey = idempotencyKey,
                        cacheKey = cacheKey,
                        allowNotModified = allowNotModified,
                        onSuccess = onSuccess,
                    )
                }
            } finally {
                inFlightGetLocks.computeIfPresent(cacheKey) { _, existing ->
                    existing.waiters--
                    if (existing.waiters <= 0) null else existing
                }
            }
        }
        executeRawNetwork(
            url = url,
            method = method,
            jsonBody = jsonBody,
            requiresAuth = requiresAuth,
            idempotencyKey = idempotencyKey,
            cacheKey = null,
            allowNotModified = allowNotModified,
            onSuccess = onSuccess,
        )
    }

    private fun <T> executeRawNetwork(
        url: okhttp3.HttpUrl,
        method: String,
        jsonBody: String?,
        requiresAuth: Boolean,
        idempotencyKey: String?,
        cacheKey: String?,
        allowNotModified: Boolean = false,
        onSuccess: (bodyText: String, statusCode: Int, requestId: String?) -> ApiResult<T>,
    ): ApiResult<T> {
        if (!isNetworkAvailable()) {
            return ApiResult.NetworkError(IOException("No internet connection."))
        }

        val (initialToken, requestGeneration) = if (requiresAuth) {
            synchronized(refreshLock) { tokenStorage.getAccessToken() to sessionGeneration }
        } else {
            null to sessionGeneration
        }
        if (requiresAuth && initialToken.isNullOrBlank()) {
            var activeGeneration = requestGeneration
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
                expireSessionLocked(expectedToken = null, expectedGeneration = requestGeneration)
                return ApiResult.HttpError(
                    statusCode = 401,
                    code = "UNAUTHENTICATED",
                    message = "Authentication required.",
                )
            }
            val freshToken = when (refreshRes) {
                is ApiResult.Success -> refreshRes.data.access_token
                is ApiResult.HttpError -> {
                    if (isTerminalRefreshStatus(refreshRes.statusCode)) {
                        expireSessionLocked(expectedToken = null, expectedGeneration = activeGeneration)
                    }
                    return refreshRes
                }
                is ApiResult.NetworkError -> return refreshRes
            }
            val retryReq = buildRequest(url, method, jsonBody, freshToken, idempotencyKey)
            return try {
                client.newCall(retryReq).execute().use { retryResponse ->
                    if (retryResponse.code == 401) {
                        expireSessionLocked(expectedToken = freshToken, expectedGeneration = activeGeneration)
                    }
                    parseResponse(retryResponse) { bodyText, statusCode, requestId ->
                        if (cacheKey != null && statusCode in 200..299) {
                            if (getResponseCache.size >= BackendConfig.GET_MEMORY_CACHE_MAX_ENTRIES) {
                                getResponseCache.clear()
                            }
                            getResponseCache[cacheKey] = CachedGetEntry(
                                bodyText = bodyText,
                                statusCode = statusCode,
                                requestId = requestId,
                                expiresAtMs = System.currentTimeMillis() + getCacheTtlMs,
                            )
                        }
                        onSuccess(bodyText, statusCode, requestId)
                    }
                }
            } catch (e: IOException) {
                ApiResult.NetworkError(e)
            } catch (e: Exception) {
                ApiResult.NetworkError(e)
            }
        }
        val request = buildRequest(url, method, jsonBody, initialToken, idempotencyKey)

        return try {
            client.newCall(request).execute().use { response ->
                if (response.code == 401 && requiresAuth) {
                    return handleUnauthorizedAndRetry(
                        url = url,
                        method = method,
                        jsonBody = jsonBody,
                        failedAccessToken = initialToken,
                        requestGeneration = requestGeneration,
                        idempotencyKey = idempotencyKey,
                        allowNotModified = allowNotModified,
                        originalResponse = response,
                        onSuccess = onSuccess,
                    )
                }
                parseResponse(response) { bodyText, statusCode, requestId ->
                    if (cacheKey != null && statusCode in 200..299) {
                        if (getResponseCache.size >= BackendConfig.GET_MEMORY_CACHE_MAX_ENTRIES) {
                            getResponseCache.clear()
                        }
                        getResponseCache[cacheKey] = CachedGetEntry(
                            bodyText = bodyText,
                            statusCode = statusCode,
                            requestId = requestId,
                            expiresAtMs = System.currentTimeMillis() + getCacheTtlMs,
                        )
                    }
                    onSuccess(bodyText, statusCode, requestId)
                }
            }
        } catch (e: IOException) {
            ApiResult.NetworkError(e)
        } catch (e: Exception) {
            ApiResult.NetworkError(e)
        }
    }

    private fun isTerminalRefreshStatus(statusCode: Int): Boolean =
        statusCode == 401 || statusCode == 403 || statusCode == 422 || statusCode == 500

    private fun expireSessionLocked(expectedToken: String?, expectedGeneration: Long) {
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

    private fun <T> handleUnauthorizedAndRetry(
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
    internal fun performRefreshLocked(refreshToken: String): ApiResult<RefreshResponseData> {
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

    private fun buildUrl(path: String, queryParams: Map<String, String>): okhttp3.HttpUrl? {
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val parsed = "$normalizedBaseUrl$cleanPath".toHttpUrlOrNull() ?: return null
        if (queryParams.isEmpty()) return parsed
        return parsed.newBuilder().apply {
            queryParams.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
    }

    private fun buildRequest(
        url: okhttp3.HttpUrl,
        method: String,
        jsonBody: String?,
        accessToken: String?,
        idempotencyKey: String?,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Request {
        val requestId = UUID.randomUUID().toString()
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Request-Id", requestId)

        if (!accessToken.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $accessToken")
        }
        if (!idempotencyKey.isNullOrBlank()) {
            builder.header("Idempotency-Key", idempotencyKey)
        }
        extraHeaders.forEach { (k, v) -> builder.header(k, v) }

        val mediaType = JSON_MEDIA_TYPE
        when (method.uppercase()) {
            "GET" -> builder.get()
            "DELETE" -> if (jsonBody != null) builder.delete(jsonBody.toRequestBody(mediaType)) else builder.delete()
            "POST" -> builder.post((jsonBody ?: "{}").toRequestBody(mediaType))
            "PUT" -> builder.put((jsonBody ?: "{}").toRequestBody(mediaType))
            "PATCH" -> builder.patch((jsonBody ?: "{}").toRequestBody(mediaType))
            else -> builder.method(method, jsonBody?.toRequestBody(mediaType))
        }
        return builder.build()
    }

    private fun <T> parseResponse(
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
        return ApiResult.HttpError(
            statusCode = response.code,
            code = errorDetail?.code ?: defaultErrorCodeForStatus(response.code),
            message = resolvedMessage,
            details = validationDetails,
            requestId = errorDetail?.request_id ?: requestId,
        )
    }

    private fun extractFirstValidationMessage(details: JsonObject): String? {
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

    private fun defaultErrorCodeForStatus(statusCode: Int): String = when (statusCode) {
        401 -> "UNAUTHENTICATED"
        403 -> "PERMISSION_DENIED"
        404 -> "NOT_FOUND"
        409 -> "IDEMPOTENCY_CONFLICT"
        422 -> "VALIDATION_ERROR"
        in 500..599 -> "INTERNAL_SERVER_ERROR"
        else -> "HTTP_$statusCode"
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
