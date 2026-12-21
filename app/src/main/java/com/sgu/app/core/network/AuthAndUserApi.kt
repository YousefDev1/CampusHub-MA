package com.sgu.app.core.network

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// -----------------------------------------------------------------------
// Authentication & Account Lifecycle (`/auth/*`)
// -----------------------------------------------------------------------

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
        !result.data.two_factor_required &&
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

suspend fun SguApiClient.completeTwoFactorLogin(
    challengeToken: String,
    code: String,
    deviceId: String? = null,
    deviceName: String? = null,
): ApiResult<LoginResponseData> {
    val result = executeJson(
        method = "POST",
        path = "/auth/2fa/login",
        jsonBody = json.encodeToString(
            TwoFactorLoginRequest.serializer(),
            TwoFactorLoginRequest(
                challenge_token = challengeToken,
                code = code.trim(),
                device_id = deviceId?.takeIf { it.isNotBlank() },
                device_name = deviceName?.takeIf { it.isNotBlank() },
            )
        ),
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

suspend fun SguApiClient.forgotPassword(email: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/forgot-password",
    jsonBody = json.encodeToString(ForgotPasswordRequest.serializer(), ForgotPasswordRequest(email)),
    requiresAuth = false,
)

suspend fun SguApiClient.verifyOtp(email: String, otp: String): ApiResult<VerifyOtpResponseData> = executeJson(
    method = "POST",
    path = "/auth/verify-otp",
    jsonBody = json.encodeToString(VerifyOtpRequest.serializer(), VerifyOtpRequest(email, otp)),
    requiresAuth = false,
    deserializer = ApiResponse.serializer(VerifyOtpResponseData.serializer()),
).map { it.data }

suspend fun SguApiClient.resetPassword(resetToken: String, password: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/reset-password",
    jsonBody = json.encodeToString(ResetPasswordRequest.serializer(), ResetPasswordRequest(resetToken, password)),
    requiresAuth = false,
)

suspend fun SguApiClient.updateProfile(request: UpdateProfileRequest): ApiResult<AuthMeDto> = executeJson(
    method = "PATCH",
    path = "/auth/me",
    jsonBody = json.encodeToString(UpdateProfileRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }

suspend fun SguApiClient.changePassword(request: ChangePasswordRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/change-password",
    jsonBody = json.encodeToString(ChangePasswordRequest.serializer(), request),
)










suspend fun SguApiClient.me(): ApiResult<AuthMeDto> = executeJson(
    method = "GET",
    path = "/auth/me",
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getAcademicProfile(): ApiResult<AcademicProfileDto> = executeJson(
    method = "GET",
    path = "/me/academic-profile",
    deserializer = ApiResponse.serializer(AcademicProfileDto.serializer()),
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
            lastDeltaEtag = null
            lastDeltaResponse = null
        }
    }
    return result
}

suspend fun SguApiClient.logout(devicePublicId: String? = null): ApiResult<Unit> =
    performLogout("/auth/logout", devicePublicId = devicePublicId)

suspend fun SguApiClient.logoutAll(devicePublicId: String? = null): ApiResult<Unit> =
    performLogout("/auth/logout-all", devicePublicId = devicePublicId)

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
    path = "/users",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(DirectoryUserDto.serializer()),
)

suspend fun SguApiClient.createUser(
    request: CreateUserRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DirectoryUserDto> = executeJson(
    method = "POST",
    path = "/users",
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
    path = "/users/$userId",
    jsonBody = json.encodeToString(UpdateUserRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteUser(userId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/users/$userId",
)

suspend fun SguApiClient.assignUserRole(
    userId: String,
    request: AssignRoleRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/users/$userId/roles",
    jsonBody = json.encodeToString(AssignRoleRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
)
