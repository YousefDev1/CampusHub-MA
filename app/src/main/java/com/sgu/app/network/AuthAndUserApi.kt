package com.sgu.app.network

import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// -----------------------------------------------------------------------
// Authentication & Account Lifecycle (`/auth/*`)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.login(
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

suspend fun CampusApiClient.completeTwoFactorLogin(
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

suspend fun CampusApiClient.getAcademicProfile(): ApiResult<AcademicProfileDto> = executeJson(
    method = "GET",
    path = "/me/academic-profile",
    deserializer = ApiResponse.serializer(AcademicProfileDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.refresh(): ApiResult<RefreshResponseData> = withContext(ioDispatcher) {
    synchronized(refreshLock) {
        val currentRefresh = tokenStorage.getRefreshToken()
        if (currentRefresh.isNullOrBlank()) {
            tokenStorage.clear()
            onSessionExpired()
            return@synchronized ApiResult.HttpError(
                statusCode = 401,
                code = "UNAUTHENTICATED",
                message = "No refresh token available.",
            )
        }
        performRefreshLocked(currentRefresh)
    }
}

suspend fun CampusApiClient.register(request: RegisterRequest): ApiResult<LoginResponseData> {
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

suspend fun CampusApiClient.forgotPassword(email: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/forgot-password",
    jsonBody = json.encodeToString(ForgotPasswordRequest.serializer(), ForgotPasswordRequest(email)),
    requiresAuth = false,
)

suspend fun CampusApiClient.verifyOtp(email: String, otp: String): ApiResult<VerifyOtpResponseData> = executeJson(
    method = "POST",
    path = "/auth/verify-otp",
    jsonBody = json.encodeToString(VerifyOtpRequest.serializer(), VerifyOtpRequest(email, otp)),
    requiresAuth = false,
    deserializer = ApiResponse.serializer(VerifyOtpResponseData.serializer()),
).map { it.data }

suspend fun CampusApiClient.resetPassword(resetToken: String, password: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/reset-password",
    jsonBody = json.encodeToString(ResetPasswordRequest.serializer(), ResetPasswordRequest(resetToken, password)),
    requiresAuth = false,
)

suspend fun CampusApiClient.updateProfile(request: UpdateProfileRequest): ApiResult<AuthMeDto> = executeJson(
    method = "PATCH",
    path = "/auth/me",
    jsonBody = json.encodeToString(UpdateProfileRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.changePassword(request: ChangePasswordRequest): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/change-password",
    jsonBody = json.encodeToString(ChangePasswordRequest.serializer(), request),
)

suspend fun CampusApiClient.getSessions(): ApiResult<List<AuthSessionDto>> = executeJson(
    method = "GET",
    path = "/auth/sessions",
    deserializer = ApiResponse.serializer(ListSerializer(AuthSessionDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.revokeSession(sessionId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/auth/sessions/$sessionId",
)

suspend fun CampusApiClient.getTwoFactorStatus(): ApiResult<TwoFactorStatusDto> = executeJson(
    method = "GET",
    path = "/auth/2fa",
    deserializer = ApiResponse.serializer(TwoFactorStatusDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.setupTwoFactor(): ApiResult<TwoFactorSetupDto> = executeJson(
    method = "POST",
    path = "/auth/2fa/setup",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(TwoFactorSetupDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.verifyTwoFactor(code: String): ApiResult<TwoFactorResponseDto> = executeJson(
    method = "POST",
    path = "/auth/2fa/verify",
    jsonBody = json.encodeToString(TwoFactorVerifyRequest.serializer(), TwoFactorVerifyRequest(code)),
    deserializer = ApiResponse.serializer(TwoFactorResponseDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.disableTwoFactor(password: String): ApiResult<TwoFactorResponseDto> = executeJson(
    method = "POST",
    path = "/auth/2fa/disable",
    jsonBody = json.encodeToString(TwoFactorDisableRequest.serializer(), TwoFactorDisableRequest(password)),
    deserializer = ApiResponse.serializer(TwoFactorResponseDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.updatePrivacySettings(privacySettings: JsonObject): ApiResult<Unit> = executeUnit(
    method = "PUT",
    path = "/auth/privacy",
    jsonBody = json.encodeToString(UpdatePrivacyRequest.serializer(), UpdatePrivacyRequest(privacySettings)),
)

suspend fun CampusApiClient.requestDataExport(): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/export-data",
    jsonBody = "{}",
)

suspend fun CampusApiClient.requestAccountDeactivation(password: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/auth/deactivate",
    jsonBody = json.encodeToString(DeactivateAccountRequest.serializer(), DeactivateAccountRequest(password)),
)

suspend fun CampusApiClient.me(): ApiResult<AuthMeDto> = executeJson(
    method = "GET",
    path = "/auth/me",
    deserializer = ApiResponse.serializer(AuthMeDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.logout(): ApiResult<Unit> {
    val result = executeUnit(
        method = "POST",
        path = "/auth/logout",
        jsonBody = "{}",
    )
    synchronized(refreshLock) {
        tokenStorage.clear()
        sessionGeneration++
        lastDeltaEtag = null
        lastDeltaResponse = null
    }
    return result
}

suspend fun CampusApiClient.logoutAll(): ApiResult<Unit> {
    val result = executeUnit(
        method = "POST",
        path = "/auth/logout-all",
        jsonBody = "{}",
    )
    synchronized(refreshLock) {
        tokenStorage.clear()
        sessionGeneration++
        lastDeltaEtag = null
        lastDeltaResponse = null
    }
    return result
}

// -----------------------------------------------------------------------
// Devices (`/devices`)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.getDevices(): ApiResult<List<DeviceDto>> = executeJson(
    method = "GET",
    path = "/devices",
    deserializer = ApiResponse.serializer(ListSerializer(DeviceDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.registerDevice(
    request: RegisterDeviceRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DeviceDto> {
    val body = json.encodeToString(RegisterDeviceRequest.serializer(), request)
    val primary = executeJson(
        method = "POST",
        path = "/devices/register",
        jsonBody = body,
        idempotencyKey = idempotencyKey,
        deserializer = ApiResponse.serializer(DeviceDto.serializer()),
    ).map { it.data }
    if (primary is ApiResult.HttpError && (primary.statusCode == 404 || primary.statusCode == 405)) {
        return executeJson(
            method = "POST",
            path = "/devices",
            jsonBody = body,
            idempotencyKey = idempotencyKey,
            deserializer = ApiResponse.serializer(DeviceDto.serializer()),
        ).map { it.data }
    }
    return primary
}

suspend fun CampusApiClient.deleteDevice(devicePublicId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/devices/$devicePublicId",
)


// -----------------------------------------------------------------------
// Users, RBAC, ServicesSupport, Organization, Search & Platform
// -----------------------------------------------------------------------

suspend fun CampusApiClient.getUsers(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<DirectoryUserDto>> = executeJson(
    method = "GET",
    path = "/users",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(DirectoryUserDto.serializer()),
)

suspend fun CampusApiClient.createUser(
    request: CreateUserRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<DirectoryUserDto> = executeJson(
    method = "POST",
    path = "/users",
    jsonBody = json.encodeToString(CreateUserRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.updateUser(userId: String, request: UpdateUserRequest): ApiResult<DirectoryUserDto> = executeJson(
    method = "PATCH",
    path = "/users/$userId",
    jsonBody = json.encodeToString(UpdateUserRequest.serializer(), request),
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteUser(userId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/users/$userId")

suspend fun CampusApiClient.assignUserRole(
    userId: String,
    request: AssignUserRoleRequest,
): ApiResult<DirectoryUserDto> = executeJson(
    method = "POST",
    path = "/users/$userId/roles",
    jsonBody = json.encodeToString(AssignUserRoleRequest.serializer(), request),
    deserializer = ApiResponse.serializer(DirectoryUserDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getRolesMatrix(): ApiResult<List<RoleMatrixDto>> = executeJson(
    method = "GET",
    path = "/roles/matrix",
    deserializer = ApiResponse.serializer(ListSerializer(RoleMatrixDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.updateRolePermissions(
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
