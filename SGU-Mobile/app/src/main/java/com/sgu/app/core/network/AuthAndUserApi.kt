package com.sgu.app.core.network

import kotlinx.serialization.json.*

// -----------------------------------------------------------------------
// Authentication & Account Lifecycle (`/auth/*`)
// -----------------------------------------------------------------------

/** Authenticates with email or university code and stores the returned JWT pair. */
suspend fun SguApiClient.login(
    email: String,
    password: String,
    deviceName: String? = null,
    deviceId: String? = null,
): ApiResult<LoginResponseData> {
    val req = LoginRequest.fromIdentifier(email, password, deviceName, deviceId)
    val body = buildJsonObject {
        req.user_code?.let { put("user_code", it) }
        req.email?.let { put("email", it) }
        put("password", req.password)
        req.device_id?.takeIf { it.isNotBlank() }?.let { put("device_id", it) }
        req.device_name?.takeIf { it.isNotBlank() }?.let { put("device_name", it) }
    }.toString()
    val result = executeJson(
        method = "POST",
        path = "/auth/login",
        jsonBody = body,
        requiresAuth = false,
        deserializer = ApiResponse.serializer(LoginResponseData.serializer()),
    ).map { it.data }

    if (result is ApiResult.Success &&
        !result.data.access_token.isNullOrBlank() &&
        !result.data.refresh_token.isNullOrBlank()
    ) {
        synchronized(refreshLock) {
            tokenStorage.saveTokens(result.data.access_token, result.data.refresh_token)
            sessionGeneration++
        }
    }
    return result
}

/** Registers a new student account and persists the returned JWT pair. */
suspend fun SguApiClient.register(request: RegisterRequest): ApiResult<LoginResponseData> {
    val result = executeJson(
        method = "POST",
        path = "/auth/register",
        jsonBody = json.encodeToString(RegisterRequest.serializer(), request),
        requiresAuth = false,
        deserializer = ApiResponse.serializer(LoginResponseData.serializer()),
    ).map { it.data }

    if (result is ApiResult.Success &&
        !result.data.access_token.isNullOrBlank() &&
        !result.data.refresh_token.isNullOrBlank()
    ) {
        synchronized(refreshLock) {
            tokenStorage.saveTokens(result.data.access_token, result.data.refresh_token)
            sessionGeneration++
        }
    }
    return result
}

/** Updates the current user's profile fields (name, phone, bio, avatar). */
suspend fun SguApiClient.updateProfile(request: UpdateProfileRequest): ApiResult<AuthMeDto> = executeJson(
    method = "PUT",
    path = "/users/me",
    jsonBody = json.encodeToString(UpdateProfileRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }

/** Fetches the currently authenticated user's full profile and role info. */
suspend fun SguApiClient.me(): ApiResult<AuthMeDto> = executeJson(
    method = "GET",
    path = "/users/me",
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }


/**
 * Calls [path] and clears stored tokens and client session caches only if no newer token
 * generation replaced them while the network request was in flight.
 */
private suspend fun SguApiClient.performLogout(
    path: String,
    devicePublicId: String? = null,
): ApiResult<Unit> {
    val expectedTokenGen = synchronized(refreshLock) { tokenStorage.currentGeneration() }
    if (!devicePublicId.isNullOrBlank()) {
        runCatching { deleteDevice(devicePublicId) }
    }
    val result = executeUnit(
        method = "POST",
        path = path,
        jsonBody = "{}",
    )
    synchronized(refreshLock) {
        if (tokenStorage.clearIfGeneration(expectedTokenGen)) {
            sessionGeneration++
        }
    }
    return result
}

suspend fun SguApiClient.logout(devicePublicId: String? = null): ApiResult<Unit> =
    performLogout("/auth/logout", devicePublicId = devicePublicId)

// -----------------------------------------------------------------------
// Devices (`/devices`)
// -----------------------------------------------------------------------


suspend fun SguApiClient.registerDevice(
    request: RegisterDeviceRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DeviceDto> {
    val body = buildJsonObject {
        put("device_uuid", request.device_uuid)
        put("platform", request.platform.ifBlank { "android" })
        put("push_token", request.push_token)
        request.device_name?.takeIf { it.isNotBlank() }?.let { put("device_name", it) }
    }.toString()
    return executeJson(
        method = "POST",
        path = "/devices",
        jsonBody = body,
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(DeviceDto.serializer()),
    ).map { it.data }
}

suspend fun SguApiClient.deleteDevice(devicePublicId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/devices/$devicePublicId",
)


// -----------------------------------------------------------------------
// Users, RBAC, ServicesSupport, Organization, Search & Platform
// -----------------------------------------------------------------------

suspend fun SguApiClient.getUsers(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<DirectoryUserDto>> = executeJson(
    method = "GET",
    path = "/admin/users",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(DirectoryUserDto.serializer()),
)

suspend fun SguApiClient.createUser(
    request: CreateUserRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DirectoryUserDto> = executeJson(
    method = "POST",
    path = "/admin/users",
    jsonBody = json.encodeToString(CreateUserRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateUser(
    userId: String,
    request: UpdateUserRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DirectoryUserDto> = executeJson(
    method = "PATCH",
    path = "/admin/users/$userId",
    jsonBody = json.encodeToString(UpdateUserRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteUser(userId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/admin/users/$userId",
)

suspend fun SguApiClient.assignUserRole(
    userId: String,
    request: AssignRoleRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/admin/users/$userId/roles",
    jsonBody = json.encodeToString(AssignRoleRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
)
