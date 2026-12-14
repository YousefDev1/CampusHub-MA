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
class SguApiClient(
    internal val tokenStorage: TokenStorage,
    private val baseUrl: String = BackendConfig.BASE_URL,
    internal val json: Json = sguApiJson,
    internal val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    internal val onSessionExpired: () -> Unit = {},
    okHttpClient: OkHttpClient? = null,
    cacheDir: File? = null,
    private val getCacheTtlMs: Long = BackendConfig.GET_MEMORY_CACHE_TTL_MS,
    private val isNetworkAvailable: () -> Boolean = { true },
    private val maxTransientGetRetries: Int = if (cacheDir != null) BackendConfig.MAX_TRANSIENT_GET_RETRIES else 0,
) {
    private data class CachedGetEntry(
        val bodyText: String,
        val statusCode: Int,
        val requestId: String?,
        val expiresAtMs: Long,
    )

    private class RefCountedGetLock(
        val mutex: Mutex = Mutex(),
        var waiters: Int = 0,
    )

    private val cacheLock = Any()
    private val getResponseCache = LinkedHashMap<String, CachedGetEntry>(32, 0.75f, true)
    private val inFlightGetLocks = ConcurrentHashMap<String, RefCountedGetLock>()

    internal fun checkNetworkAvailable(): Boolean = isNetworkAvailable()

    internal fun inFlightGetLockCount(): Int = inFlightGetLocks.size

    fun clearResponseCache() {
        synchronized(cacheLock) {
            getResponseCache.clear()
        }
        lastDeltaEtag = null
        lastDeltaResponse = null
    }

    private fun getCachedEntry(key: String): CachedGetEntry? = synchronized(cacheLock) {
        val now = System.currentTimeMillis()
        val entry = getResponseCache[key] ?: return@synchronized null
        if (entry.expiresAtMs <= now) {
            getResponseCache.remove(key)
            return@synchronized null
        }
        entry
    }

    private fun putCachedEntry(key: String, entry: CachedGetEntry) {
        synchronized(cacheLock) {
            val now = System.currentTimeMillis()
            val iterator = getResponseCache.entries.iterator()
            while (iterator.hasNext()) {
                if (iterator.next().value.expiresAtMs <= now) {
                    iterator.remove()
                }
            }
            getResponseCache[key] = entry
            while (getResponseCache.size > BackendConfig.GET_MEMORY_CACHE_MAX_ENTRIES) {
                val eldest = getResponseCache.entries.iterator()
                if (eldest.hasNext()) {
                    eldest.next()
                    eldest.remove()
                } else {
                    break
                }
            }
        }
    }

    private val cacheBypassCounter = java.util.concurrent.atomic.AtomicInteger(0)

    suspend fun <T> withCacheBypass(block: suspend () -> T): T {
        cacheBypassCounter.incrementAndGet()
        return try {
            block()
        } finally {
            cacheBypassCounter.decrementAndGet()
        }
    }

    suspend fun tryRefreshAccessTokenForRealtime(): String? = withContext(ioDispatcher) {
        val refreshed = synchronized(refreshLock) {
            val refreshToken = tokenStorage.getRefreshToken() ?: return@synchronized null
            when (val res = performRefreshLocked(refreshToken)) {
                is ApiResult.Success -> res.data.access_token
                else -> null
            }
        }
        refreshed
    }

    private fun invalidateCacheForMutation(mutationPath: String) {
        val cleanPath = mutationPath.trim().lowercase()
        if (cleanPath.startsWith("/auth/")) {
            synchronized(cacheLock) { getResponseCache.clear() }
            return
        }
        val firstSegment = cleanPath.trimStart('/').substringBefore('/')
        val relatedSegments = buildSet {
            if (firstSegment.isNotBlank()) add("/$firstSegment")
            when {
                cleanPath.startsWith("/enrollments") || cleanPath.startsWith("/courses") || cleanPath.startsWith("/offerings") -> {
                    add("/enrollments"); add("/courses"); add("/offerings"); add("/course-sections")
                    add("/class-sessions"); add("/exam-sessions"); add("/me/academic-profile"); add("/me/dashboard")
                }
                cleanPath.startsWith("/assignments") -> {
                    add("/assignments"); add("/me/dashboard")
                }
                cleanPath.startsWith("/attendance") -> {
                    add("/attendance"); add("/attendance/excuses"); add("/me/dashboard")
                }
                cleanPath.startsWith("/grades") -> {
                    add("/grades"); add("/me/academic-profile"); add("/me/dashboard"); add("/instructor/dashboard")
                }
                cleanPath.startsWith("/announcements") -> {
                    add("/announcements"); add("/me/dashboard"); add("/admin/dashboard")
                }
                cleanPath.startsWith("/events") -> {
                    add("/events"); add("/me/events")
                }
                cleanPath.startsWith("/library") -> {
                    add("/library"); add("/me/dashboard")
                }
                cleanPath.startsWith("/finance") -> {
                    add("/finance"); add("/me/dashboard")
                }
                cleanPath.startsWith("/community") -> add("/community")
                cleanPath.startsWith("/me/blocks") || cleanPath.contains("/block") -> {
                    add("/me/blocks"); add("/community"); add("/conversations")
                }
                cleanPath.startsWith("/conversations") || cleanPath.startsWith("/messages") -> {
                    add("/conversations"); add("/me/dashboard")
                }
                cleanPath.startsWith("/notifications") -> add("/notifications")
                cleanPath.startsWith("/service-requests") || cleanPath.startsWith("/requests") -> {
                    add("/service-requests"); add("/requests"); add("/staff/dashboard"); add("/analytics")
                }
                cleanPath.startsWith("/complaints") -> {
                    add("/complaints"); add("/staff/dashboard"); add("/analytics")
                }
                cleanPath.startsWith("/support-tickets") -> {
                    add("/support-tickets"); add("/staff/dashboard"); add("/analytics")
                }
                cleanPath.startsWith("/users") || cleanPath.startsWith("/faculties") -> {
                    add("/users"); add("/faculties"); add("/admin/dashboard"); add("/analytics")
                }
                cleanPath.startsWith("/me/personal-details") -> {
                    add("/me/personal-details"); add("/auth/me")
                }
                cleanPath.startsWith("/system-settings") || cleanPath.startsWith("/platform/settings") -> {
                    add("/system-settings"); add("/platform/settings")
                }
            }
        }
        synchronized(cacheLock) {
            val iter = getResponseCache.entries.iterator()
            while (iter.hasNext()) {
                val urlKey = iter.next().key.lowercase()
                if (relatedSegments.any { seg -> urlKey.contains(seg) }) {
                    iter.remove()
                }
            }
        }
    }
    private val normalizedBaseUrl = baseUrl.trimEnd('/')
    internal val refreshLock = Any()

    @Volatile
    internal var sessionGeneration: Long = 0L

    @Volatile
    internal var lastDeltaEtag: String? = null

    @Volatile
    internal var lastDeltaResponse: DeltaSyncResponseData? = null

    internal val client: OkHttpClient = okHttpClient ?: SharedHttpClient.baseClient.newBuilder()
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
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    fun newIdempotencyKey(): String = UUID.randomUUID().toString()

    suspend fun uploadBinaryToPresignedUrl(
        uploadUrl: String,
        bytes: ByteArray,
        contentType: String,
    ): ApiResult<Unit> = withContext(ioDispatcher) {
        if (!isNetworkAvailable()) {
            return@withContext ApiResult.NetworkError(IOException("No internet connection."))
        }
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

            var requestGeneration = sessionGeneration
            var activeToken: String? = null
            if (isSameApiHost) {
                val (token, gen) = synchronized(refreshLock) {
                    tokenStorage.getAccessToken() to sessionGeneration
                }
                requestGeneration = gen
                activeToken = if (token.isNullOrBlank()) {
                    var refreshedGen = gen
                    val refreshRes = synchronized(refreshLock) {
                        val latest = tokenStorage.getAccessToken()
                        if (!latest.isNullOrBlank()) {
                            refreshedGen = sessionGeneration
                            ApiResult.Success(RefreshResponseData(access_token = latest, refresh_token = tokenStorage.getRefreshToken().orEmpty()))
                        } else {
                            val latestRefresh = tokenStorage.getRefreshToken()
                            if (latestRefresh.isNullOrBlank()) null
                            else {
                                refreshedGen = sessionGeneration
                                performRefreshLocked(latestRefresh)
                            }
                        }
                    }
                    requestGeneration = refreshedGen
                    when (refreshRes) {
                        is ApiResult.Success -> refreshRes.data.access_token
                        is ApiResult.HttpError -> {
                            if (isTerminalRefreshStatus(refreshRes.statusCode)) {
                                expireSessionLocked(expectedToken = null, expectedGeneration = refreshedGen)
                            }
                            return@withContext refreshRes
                        }
                        is ApiResult.NetworkError -> return@withContext refreshRes
                        null -> null
                    }
                } else {
                    token
                }
            }

            fun buildUploadRequest(bearerToken: String?): Request {
                val reqBuilder = Request.Builder()
                    .url(resolvedUrl)
                    .put(bytes.toRequestBody(contentType.toMediaType()))
                    .header("Content-Type", contentType)
                if (isSameApiHost) {
                    reqBuilder.header("Accept", "application/json")
                    bearerToken?.takeIf { it.isNotBlank() }?.let { t ->
                        reqBuilder.header("Authorization", "Bearer $t")
                    }
                }
                return reqBuilder.build()
            }

            r2UploadClient.newCall(buildUploadRequest(activeToken)).execute().use { response ->
                if (response.code == 401 && isSameApiHost) {
                    val parsedUrl = resolvedUrl.toHttpUrlOrNull()
                    if (parsedUrl != null) {
                        var refreshNetErr: ApiResult.NetworkError? = null
                        var terminalExpired = false
                        var activeGen = requestGeneration
                        val rotatedToken = synchronized(refreshLock) {
                            val latestToken = tokenStorage.getAccessToken()
                            if (!latestToken.isNullOrBlank() && (latestToken != activeToken || sessionGeneration != requestGeneration)) {
                                activeGen = sessionGeneration
                                return@synchronized latestToken
                            }
                            val rt = tokenStorage.getRefreshToken()
                            if (rt.isNullOrBlank()) {
                                tokenStorage.clear()
                                sessionGeneration++
                                lastDeltaEtag = null
                                lastDeltaResponse = null
                                terminalExpired = true
                                return@synchronized null
                            }
                            when (val rr = performRefreshLocked(rt)) {
                                is ApiResult.Success -> {
                                    activeGen = sessionGeneration
                                    rr.data.access_token
                                }
                                is ApiResult.HttpError -> {
                                    if (isTerminalRefreshStatus(rr.statusCode)) {
                                        tokenStorage.clear()
                                        sessionGeneration++
                                        lastDeltaEtag = null
                                        lastDeltaResponse = null
                                        terminalExpired = true
                                    }
                                    null
                                }
                                is ApiResult.NetworkError -> {
                                    refreshNetErr = rr
                                    null
                                }
                            }
                        }
                        if (terminalExpired) onSessionExpired()
                        refreshNetErr?.let { return@withContext it }
                        if (!rotatedToken.isNullOrBlank()) {
                            r2UploadClient.newCall(buildUploadRequest(rotatedToken)).execute().use { retryResp ->
                                if (retryResp.code == 401) {
                                    expireSessionLocked(expectedToken = rotatedToken, expectedGeneration = activeGen)
                                }
                                return@withContext if (retryResp.isSuccessful) {
                                    ApiResult.Success(Unit, statusCode = retryResp.code)
                                } else {
                                    ApiResult.HttpError(
                                        statusCode = retryResp.code,
                                        code = "R2_UPLOAD_FAILED",
                                        message = retryResp.body?.string().orEmpty().ifBlank { "Presigned upload failed (${retryResp.code})." },
                                    )
                                }
                            }
                        }
                    }
                }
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
        if (!isNetworkAvailable()) {
            return@withContext ApiResult.NetworkError(IOException("No internet connection."))
        }
        if (lastDeltaResponse == null) {
            lastDeltaEtag = null
        }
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
                    try {
                        val parsed = json.decodeFromString(
                            ApiResponse.serializer(DeltaSyncResponseData.serializer()),
                            bodyText,
                        )
                        response.header("ETag")?.let { lastDeltaEtag = it }
                        parsed.data.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
                        lastDeltaResponse = parsed.data
                        ApiResult.Success(parsed.data, statusCode = statusCode, requestId = requestId)
                    } catch (se: kotlinx.serialization.SerializationException) {
                        ApiResult.HttpError(
                            statusCode = statusCode,
                            code = "DESERIALIZATION_ERROR",
                            message = se.message ?: "Failed to parse delta sync response.",
                            requestId = requestId,
                        )
                    }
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
            if (bodyText.trimStart().startsWith("<")) {
                ApiResult.NetworkError(IOException("Connection intercepted by captive portal or proxy.", e))
            } else {
                ApiResult.HttpError(
                    statusCode = statusCode,
                    code = "DESERIALIZATION_ERROR",
                    message = "Unexpected response from server. Please try again.",
                    requestId = requestId,
                )
            }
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
        val isCacheableGet = upperMethod == "GET" && getCacheTtlMs > 0L && !path.startsWith("/auth/") && !path.startsWith("/sync/") && !path.startsWith("/conversations") && !path.startsWith("/messages") && !path.startsWith("/health")
        if (upperMethod != "GET") {
            invalidateCacheForMutation(path)
        }
        val bypassCache = cacheBypassCounter.get() > 0
        val cacheKey = if (isCacheableGet) "$sessionGeneration|${url}" else null
        if (cacheKey != null && !bypassCache) {
            val cached = getCachedEntry(cacheKey)
            if (cached != null) {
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
                dedupLock.mutex.withLock {
                    if (!bypassCache) {
                        val cachedAfterWait = getCachedEntry(cacheKey)
                        if (cachedAfterWait != null) {
                            return@withContext onSuccess(cachedAfterWait.bodyText, cachedAfterWait.statusCode, cachedAfterWait.requestId)
                        }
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

    private suspend fun <T> executeRawNetwork(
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

        val isRetryableGet = method.equals("GET", ignoreCase = true) && maxTransientGetRetries > 0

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
            return executeWithTransientRetry(
                isRetryableGet = isRetryableGet,
                buildCallRequest = { buildRequest(url, method, jsonBody, freshToken, idempotencyKey) },
            ) { retryResponse ->
                if (retryResponse.code == 401) {
                    expireSessionLocked(expectedToken = freshToken, expectedGeneration = activeGeneration)
                }
                parseResponse(retryResponse) { bodyText, statusCode, requestId ->
                    if (cacheKey != null && statusCode in 200..299) {
                        putCachedEntry(
                            cacheKey,
                            CachedGetEntry(
                                bodyText = bodyText,
                                statusCode = statusCode,
                                requestId = requestId,
                                expiresAtMs = System.currentTimeMillis() + getCacheTtlMs,
                            ),
                        )
                    }
                    onSuccess(bodyText, statusCode, requestId)
                }
            }
        }

        return executeWithTransientRetry(
            isRetryableGet = isRetryableGet,
            buildCallRequest = { buildRequest(url, method, jsonBody, initialToken, idempotencyKey) },
        ) { response ->
            if (response.code == 401 && requiresAuth) {
                handleUnauthorizedAndRetry(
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
            } else {
                parseResponse(response) { bodyText, statusCode, requestId ->
                    if (cacheKey != null && statusCode in 200..299) {
                        putCachedEntry(
                            cacheKey,
                            CachedGetEntry(
                                bodyText = bodyText,
                                statusCode = statusCode,
                                requestId = requestId,
                                expiresAtMs = System.currentTimeMillis() + getCacheTtlMs,
                            ),
                        )
                    }
                    onSuccess(bodyText, statusCode, requestId)
                }
            }
        }
    }

    private suspend fun <T> executeWithTransientRetry(
        isRetryableGet: Boolean,
        buildCallRequest: () -> Request,
        handleResponse: (Response) -> ApiResult<T>,
    ): ApiResult<T> {
        val maxAttempts = if (isRetryableGet) maxTransientGetRetries else 0
        var attempt = 0
        while (true) {
            try {
                client.newCall(buildCallRequest()).execute().use { response ->
                    val shouldRetryHttp = isRetryableGet &&
                        attempt < maxAttempts &&
                        response.code in TRANSIENT_RETRY_STATUS_CODES &&
                        isNetworkAvailable()
                    if (!shouldRetryHttp) {
                        return handleResponse(response)
                    }
                }
            } catch (e: SocketTimeoutException) {
                if (!isRetryableGet || attempt >= maxAttempts || !isNetworkAvailable()) {
                    return ApiResult.NetworkError(e)
                }
            } catch (e: IOException) {
                return ApiResult.NetworkError(e)
            } catch (e: Exception) {
                return ApiResult.NetworkError(e)
            }
            attempt++
            delay(250L * attempt)
        }
    }

    internal fun buildUrl(path: String, queryParams: Map<String, String>): okhttp3.HttpUrl? {
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val parsed = "$normalizedBaseUrl$cleanPath".toHttpUrlOrNull() ?: return null
        if (queryParams.isEmpty()) return parsed
        return parsed.newBuilder().apply {
            queryParams.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
    }

    internal fun buildRequest(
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
            "GET" -> {
                builder.get()
                val encodedPath = url.encodedPath
                if (encodedPath.contains("/auth/") ||
                    encodedPath.contains("/sync/") ||
                    encodedPath.contains("/conversations") ||
                    encodedPath.contains("/messages")
                ) {
                    builder.cacheControl(CacheControl.FORCE_NETWORK)
                }
            }
            "DELETE" -> if (jsonBody != null) builder.delete(jsonBody.toRequestBody(mediaType)) else builder.delete()
            "POST" -> builder.post((jsonBody ?: "{}").toRequestBody(mediaType))
            "PUT" -> builder.put((jsonBody ?: "{}").toRequestBody(mediaType))
            "PATCH" -> builder.patch((jsonBody ?: "{}").toRequestBody(mediaType))
            else -> builder.method(method, jsonBody?.toRequestBody(mediaType))
        }
        return builder.build()
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        val TRANSIENT_RETRY_STATUS_CODES = setOf(502, 503, 504)
    }
}
