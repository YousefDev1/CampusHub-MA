package com.sgu.app.core.network

import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// -----------------------------------------------------------------------
// Authentication & Account Lifecycle (`/auth/*`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.login(
    email: String,
    password: String,
    deviceName: String? = null,
): ApiResult<LoginResponseData> {
    val req = LoginRequest.fromIdentifier(email, password, deviceName)
    val body = buildJsonObject {
        req.user_code?.let { put("user_code", it) }
        req.email?.let { put("email", it) }
        put("password", req.password)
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
): ApiResult<LoginResponseData> {
    val result = executeJson(
        method = "POST",
        path = "/auth/2fa/login",
        jsonBody = json.encodeToString(
            TwoFactorLoginRequest.serializer(),
            TwoFactorLoginRequest(challenge_token = challengeToken, code = code.trim())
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

suspend fun SguApiClient.getSessions(): ApiResult<List<AuthSessionDto>> = executeJson(
    method = "GET",
    path = "/auth/sessions",
    deserializer = ApiResponse.serializer(ListSerializer(AuthSessionDto.serializer())),
).map { it.data }

suspend fun SguApiClient.revokeSession(sessionId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/auth/sessions/$sessionId",
)

suspend fun SguApiClient.getTwoFactorStatus(): ApiResult<TwoFactorStatusDto> = executeJson(
    method = "GET",
    path = "/auth/2fa",
    deserializer = ApiResponse.serializer(TwoFactorStatusDto.serializer()),
).map { it.data }

suspend fun SguApiClient.setupTwoFactor(): ApiResult<TwoFactorSetupDto> = executeJson(
    method = "POST",
    path = "/auth/2fa/setup",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(TwoFactorSetupDto.serializer()),
).map { it.data }

suspend fun SguApiClient.verifyTwoFactor(code: String): ApiResult<TwoFactorResponseDto> = executeJson(
    method = "POST",
    path = "/auth/2fa/verify",
    jsonBody = json.encodeToString(TwoFactorVerifyRequest.serializer(), TwoFactorVerifyRequest(code)),
    deserializer = ApiResponse.serializer(TwoFactorResponseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.disableTwoFactor(password: String): ApiResult<TwoFactorResponseDto> = executeJson(
    method = "POST",
    path = "/auth/2fa/disable",
    jsonBody = json.encodeToString(TwoFactorDisableRequest.serializer(), TwoFactorDisableRequest(password)),
    deserializer = ApiResponse.serializer(TwoFactorResponseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updatePrivacySettings(privacySettings: JsonObject): ApiResult<Unit> = executeUnit(
    method = "PUT",
    path = "/auth/privacy",
    jsonBody = json.encodeToString(UpdatePrivacyRequest.serializer(), UpdatePrivacyRequest(privacySettings)),
)

suspend fun SguApiClient.requestDataExport(): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/export-data",
    jsonBody = "{}",
)

suspend fun SguApiClient.requestAccountDeactivation(password: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/deactivate",
    jsonBody = json.encodeToString(DeactivateAccountRequest.serializer(), DeactivateAccountRequest(password)),
)

suspend fun SguApiClient.me(): ApiResult<AuthMeDto> = executeJson(
    method = "GET",
    path = "/auth/me",
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }

/**
 * Calls [path] and clears stored tokens and client session caches only if no newer token
 * generation replaced them while the network request was in flight.
 */
private suspend fun SguApiClient.performLogout(path: String): ApiResult<Unit> {
    val expectedTokenGen = synchronized(refreshLock) { tokenStorage.currentGeneration() }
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

suspend fun SguApiClient.logout(): ApiResult<Unit> = performLogout("/auth/logout")

suspend fun SguApiClient.logoutAll(): ApiResult<Unit> = performLogout("/auth/logout-all")

// -----------------------------------------------------------------------
// Devices (`/devices`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getDevices(): ApiResult<List<DeviceDto>> = executeJson(
    method = "GET",
    path = "/devices",
    deserializer = ApiResponse.serializer(ListSerializer(DeviceDto.serializer())),
).map { it.data }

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

suspend fun SguApiClient.updateUser(userId: String, request: UpdateUserRequest): ApiResult<DirectoryUserDto> = executeJson(
    method = "PATCH",
    path = "/users/$userId",
    jsonBody = json.encodeToString(UpdateUserRequest.serializer(), request),
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteUser(userId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/users/$userId")

suspend fun SguApiClient.assignUserRole(
    userId: String,
    request: AssignUserRoleRequest,
): ApiResult<DirectoryUserDto> = executeJson(
    method = "POST",
    path = "/users/$userId/roles",
    jsonBody = json.encodeToString(AssignUserRoleRequest.serializer(), request),
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateRolePermissions(
    roleSlugOrId: String,
    permissionIds: List<String>,
): ApiResult<RoleMatrixDto> = executeJson(
    method = "PUT",
    path = "/roles/$roleSlugOrId/permissions",
    jsonBody = json.encodeToString(
        UpdateRolePermissionsRequest.serializer(),
        UpdateRolePermissionsRequest(permission_ids = permissionIds)
    ),
    deserializer = ApiResponse.serializer(RoleMatrixDto.serializer()),
).map { it.data }
