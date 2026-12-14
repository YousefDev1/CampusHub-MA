package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class PaginatedNotificationsPage(
    val items: List<NotificationItem>,
    val currentPage: Int,
    val lastPage: Int,
) {
    val hasMore: Boolean get() = currentPage < lastPage
}

data class SyncHydrationResult(
    val user: User,
    val snapshot: SguDataSnapshot,
    val syncWarnings: List<String> = emptyList(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
)

/**
 * Coordinates live authentication, initial parallel snapshot hydration, ETag delta sync,
 * and write-through mutations against [SguApiClient] and [TokenStorage].
 *
 * Strictly live backend responses only; zero static or dummy data.
 */
class SguRemoteSyncService(
    internal val apiClient: SguApiClient,
    internal val tokenStorage: TokenStorage,
) {

    internal data class ReferenceLookups(
        val courses: List<CourseDto> = emptyList(),
        val offerings: List<CourseOfferingDto> = emptyList(),
        val enrollments: List<EnrollmentDto> = emptyList(),
        val departments: List<DepartmentDto> = emptyList(),
        val terms: List<TermDto> = emptyList(),
        val rooms: List<RoomDto> = emptyList(),
        val serviceCatalogue: List<ServiceCatalogueDto> = emptyList(),
        val users: List<User> = emptyList(),
    )

    @Volatile
    internal var cachedLookups = ReferenceLookups()

    suspend fun login(
        email: String,
        password: String,
        deviceId: String,
        deviceName: String,
    ): ApiResult<SyncHydrationResult> {
        val loginResult = apiClient.login(
            email = email,
            password = password,
            deviceName = deviceName,
            deviceId = deviceId,
        )
        if (loginResult !is ApiResult.Success) {
            return when (loginResult) {
                is ApiResult.HttpError -> loginResult
                is ApiResult.NetworkError -> loginResult
                is ApiResult.Success -> error("Unreachable")
            }
        }
        val payload = loginResult.data
        if (payload.two_factor_required ||
            (payload.access_token.isNullOrBlank() && !payload.effectiveChallengeToken.isNullOrBlank())
        ) {
            return ApiResult.HttpError(
                statusCode = 202,
                code = "TWO_FACTOR_REQUIRED",
                message = payload.effectiveChallengeToken.orEmpty(),
            )
        }
        return hydrateAfterLogin(deviceId = deviceId, deviceName = deviceName)
    }

    suspend fun completeTwoFactorLogin(
        challengeToken: String,
        code: String,
        deviceId: String,
        deviceName: String,
    ): ApiResult<SyncHydrationResult> {
        val res = apiClient.completeTwoFactorLogin(
            challengeToken = challengeToken,
            code = code,
            deviceId = deviceId,
            deviceName = deviceName,
        )
        if (res !is ApiResult.Success) {
            return when (res) {
                is ApiResult.HttpError -> res
                is ApiResult.NetworkError -> res
                is ApiResult.Success -> error("Unreachable")
            }
        }
        return hydrateAfterLogin(deviceId = deviceId, deviceName = deviceName)
    }

    private suspend fun hydrateAfterLogin(
        deviceId: String,
        deviceName: String,
    ): ApiResult<SyncHydrationResult> {
        val meResult = apiClient.me()
        val meDto = when (meResult) {
            is ApiResult.Success -> meResult.data
            is ApiResult.HttpError -> {
                tokenStorage.clear()
                return meResult
            }
            is ApiResult.NetworkError -> {
                tokenStorage.clear()
                return meResult
            }
        }

        val accountStatus = meDto.status?.trim()?.lowercase()
        if (!accountStatus.isNullOrBlank() && accountStatus != "active") {
            tokenStorage.clear()
            val statusMsg = when (accountStatus) {
                "suspended" -> "This account is suspended. Please contact university administration."
                "inactive", "disabled" -> "This account is inactive. Please contact university administration."
                "pending" -> "This account is pending approval."
                else -> "This account is not active ($accountStatus)."
            }
            return ApiResult.HttpError(
                statusCode = 403,
                code = "ACCOUNT_${accountStatus.uppercase()}",
                message = statusMsg,
            )
        }

        val baseUser = SguBackendMapper.mapUser(meDto)
        val hydration = fetchInitialSnapshot(
            user = baseUser,
            institutionId = meDto.institution?.id.orEmpty(),
            institutionName = meDto.institution?.name.orEmpty(),
            currentDeviceUuid = deviceId,
            currentDeviceName = deviceName,
            privacySettingsJson = meDto.privacy_settings as? JsonObject,
        )
        if (tokenStorage.getAccessToken().isNullOrBlank()) {
            return ApiResult.HttpError(
                statusCode = 401,
                code = "UNAUTHENTICATED",
                message = "Session could not be established. Please sign in again.",
            )
        }
        return ApiResult.Success(
            hydration,
            statusCode = meResult.statusCode,
            requestId = meResult.requestId,
        )
    }

    fun currentAccessToken(): String? = tokenStorage.getAccessToken()

    fun hasSavedSession(): Boolean =
        !tokenStorage.getAccessToken().isNullOrBlank() || !tokenStorage.getRefreshToken().isNullOrBlank()

    fun clearSessionTokens() {
        tokenStorage.clear()
        apiClient.clearResponseCache()
    }

    suspend fun restoreSession(currentDeviceUuid: String? = null): ApiResult<SyncHydrationResult>? {
        val access = tokenStorage.getAccessToken()
        val refresh = tokenStorage.getRefreshToken()
        if (access.isNullOrBlank() && refresh.isNullOrBlank()) {
            return null
        }

        val meResult = apiClient.me()
        val meDto = when (meResult) {
            is ApiResult.Success -> meResult.data
            is ApiResult.HttpError -> return meResult
            is ApiResult.NetworkError -> return meResult
        }

        val accountStatus = meDto.status?.trim()?.lowercase()
        if (!accountStatus.isNullOrBlank() && accountStatus != "active") {
            tokenStorage.clear()
            val statusMsg = when (accountStatus) {
                "suspended" -> "This account is suspended. Please contact university administration."
                "inactive", "disabled" -> "This account is inactive. Please contact university administration."
                "pending" -> "This account is pending approval."
                else -> "This account is not active ($accountStatus)."
            }
            return ApiResult.HttpError(
                statusCode = 403,
                code = "ACCOUNT_${accountStatus.uppercase()}",
                message = statusMsg,
            )
        }

        val baseUser = SguBackendMapper.mapUser(meDto)
        val hydration = fetchInitialSnapshot(
            user = baseUser,
            institutionId = meDto.institution?.id.orEmpty(),
            institutionName = meDto.institution?.name.orEmpty(),
            currentDeviceUuid = currentDeviceUuid,
            currentDeviceName = null,
            privacySettingsJson = meDto.privacy_settings as? JsonObject,
        )
        if (tokenStorage.getAccessToken().isNullOrBlank()) {
            return ApiResult.HttpError(
                statusCode = 401,
                code = "UNAUTHENTICATED",
                message = "Your session expired. Please sign in again.",
            )
        }
        return ApiResult.Success(
            hydration,
            statusCode = meResult.statusCode,
            requestId = meResult.requestId,
        )
    }

    fun isNetworkAvailable(): Boolean = apiClient.checkNetworkAvailable()

    suspend fun syncDelta(currentSnapshot: SguDataSnapshot): ApiResult<SguDataSnapshot> {
        val deltaResult = apiClient.syncDelta(tokenStorage.getLastSyncTimestamp())
        if (deltaResult !is ApiResult.Success) {
            return deltaResult.map { currentSnapshot }
        }
        if (deltaResult.statusCode == 304) {
            return ApiResult.Success(currentSnapshot, statusCode = 304, requestId = deltaResult.requestId)
        }
        val deltaData = deltaResult.data
        deltaData.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }

        var lookups = cachedLookups
        if (lookups.courses.isEmpty() && currentSnapshot.courses.isNotEmpty()) {
            val fallbackCourses = currentSnapshot.courses.map { c ->
                CourseDto(
                    id = c.numericId.ifBlank { c.id },
                    public_id = c.id,
                    code = c.code,
                    title = c.nameEn.ifBlank { c.nameAr },
                    credits = c.credits.toDouble(),
                )
            }
            val fallbackOfferings = currentSnapshot.courses.mapNotNull { c ->
                val offId = c.offeringId.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                CourseOfferingDto(
                    id = offId,
                    public_id = offId,
                    course_id = c.id,
                    capacity = c.capacity,
                    enrolled_count = c.enrolledCount,
                )
            }
            lookups = lookups.copy(courses = fallbackCourses, offerings = fallbackOfferings)
            cachedLookups = lookups
        } else if (lookups.courses.isEmpty() && lookups.offerings.isEmpty()) {
            val (fetchedCourses, fetchedOfferings) = coroutineScope {
                val cDeferred = async { (apiClient.getCourses(perPage = 100) as? ApiResult.Success)?.data?.data.orEmpty() }
                val oDeferred = async { (apiClient.getOfferings(perPage = 100) as? ApiResult.Success)?.data?.data.orEmpty() }
                cDeferred.await() to oDeferred.await()
            }
            if (fetchedCourses.isNotEmpty() || fetchedOfferings.isNotEmpty()) {
                lookups = lookups.copy(courses = fetchedCourses, offerings = fetchedOfferings)
                cachedLookups = lookups
            }
        }

        val coursesById = MapperUtils.buildIndexedMap(lookups.courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(lookups.offerings, { it.id }, { it.effectiveId })
        val roomsById = MapperUtils.buildIndexedMap(lookups.rooms, { it.id })
        val termsById = MapperUtils.buildIndexedMap(lookups.terms, { it.id })
        val usersById = MapperUtils.buildIndexedMap(
            lookups.users,
            { it.id },
            { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
        )
        val sectionToOfferingId = buildMap {
            lookups.enrollments.forEach { enr ->
                val sec = enr.course_section_id
                val off = enr.course_offering_id
                if (!sec.isNullOrBlank() && !off.isNullOrBlank()) put(sec, off)
            }
        }
        val merged = SguBackendMapper.mergeDeltaEntities(
            current = currentSnapshot,
            delta = deltaData.entities,
            coursesById = coursesById,
            offeringsById = offeringsById,
            roomsById = roomsById,
            termsById = termsById,
            usersById = usersById,
            sectionToOfferingId = sectionToOfferingId,
        )
        return ApiResult.Success(
            applyDeltaDeletions(merged, deltaData.deletions as? JsonObject),
            statusCode = deltaResult.statusCode,
            requestId = deltaResult.requestId,
        )
    }

    fun clearCache() {
        cachedLookups = ReferenceLookups()
        apiClient.clearResponseCache()
    }

    suspend fun tryRefreshAccessTokenForRealtime(): String? =
        apiClient.tryRefreshAccessTokenForRealtime()

    suspend fun <T> withCacheBypass(block: suspend () -> T): T =
        apiClient.withCacheBypass(block)

    suspend fun logout(allDevices: Boolean = false, devicePublicId: String? = null): ApiResult<Unit> {
        cachedLookups = ReferenceLookups()
        apiClient.clearResponseCache()
        return if (allDevices) {
            apiClient.logoutAll(devicePublicId = devicePublicId)
        } else {
            apiClient.logout(devicePublicId = devicePublicId)
        }
    }

    // -----------------------------------------------------------------------
    // Auth, Account & Security Endpoints
    // -----------------------------------------------------------------------

    suspend fun register(
        name: String,
        nameAr: String?,
        email: String,
        password: String,
        phone: String?,
        institutionId: Int?,
        facultyId: String? = null,
        departmentId: String? = null,
        universityId: String? = null,
    ): ApiResult<LoginResponseData> {
        return apiClient.register(
            RegisterRequest(
                name = name,
                name_ar = nameAr,
                email = email,
                password = password,
                phone = phone,
                institution_id = institutionId,
                faculty_id = facultyId,
                department_id = departmentId,
                university_id = universityId,
            )
        )
    }

    suspend fun forgotPassword(email: String): ApiResult<Unit> = apiClient.forgotPassword(email)

    suspend fun verifyOtp(email: String, otp: String): ApiResult<VerifyOtpResponseData> =
        apiClient.verifyOtp(email, otp)

    suspend fun resetPassword(resetToken: String, password: String): ApiResult<Unit> =
        apiClient.resetPassword(resetToken, password)

    suspend fun updateProfile(
        name: String?,
        nameAr: String?,
        phone: String?,
        bio: String?,
        bioAr: String? = null,
        preferredLocale: String? = null,
        timezone: String? = null,
        avatarMediaId: String? = null,
    ): ApiResult<User> {
        return apiClient.updateProfile(
            UpdateProfileRequest(
                name = name,
                name_ar = nameAr,
                phone = phone,
                bio = bio,
                bio_ar = bioAr,
                preferred_locale = preferredLocale,
                timezone = timezone,
                avatar_media_id = avatarMediaId,
            )
        ).map { SguBackendMapper.mapUser(it) }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> =
        apiClient.changePassword(ChangePasswordRequest(currentPassword, newPassword))

    suspend fun getTwoFactorStatus(): ApiResult<TwoFactorStatusDto> = apiClient.getTwoFactorStatus()

    suspend fun setupTwoFactor(): ApiResult<TwoFactorSetupDto> = apiClient.setupTwoFactor()

    suspend fun verifyTwoFactor(code: String): ApiResult<TwoFactorResponseDto> =
        apiClient.verifyTwoFactor(code)

    suspend fun disableTwoFactor(password: String): ApiResult<TwoFactorResponseDto> =
        apiClient.disableTwoFactor(password)

    suspend fun updatePrivacySettings(privacySettings: JsonObject): ApiResult<Unit> =
        apiClient.updatePrivacySettings(privacySettings)

    suspend fun requestDataExport(): ApiResult<Unit> = apiClient.requestDataExport()

    suspend fun requestAccountDeactivation(password: String): ApiResult<Unit> =
        apiClient.requestAccountDeactivation(password)

    suspend fun revokeSession(sessionId: String): ApiResult<Unit> = apiClient.revokeSession(sessionId)

    suspend fun revokeDevice(deviceId: String): ApiResult<Unit> = apiClient.deleteDevice(deviceId)

    // -----------------------------------------------------------------------
    // Write-through Domain Mutations
    // -----------------------------------------------------------------------


    // -----------------------------------------------------------------------
    // Initial Parallel Snapshot Hydration (Modularized into 3 SRP Bundles)
    // -----------------------------------------------------------------------

    internal suspend fun <T> fetchAllPages(
        gate: Semaphore,
        maxPages: Int = 5,
        fetcher: suspend (page: Int) -> ApiResult<PaginatedApiResponse<T>>,
    ): ApiResult<PaginatedApiResponse<T>> {
        val first = gate.withPermit { fetcher(1) }
        if (first !is ApiResult.Success) return first
        val lastPage = first.data.effectivePagination().last_page.coerceIn(1, maxPages)
        if (lastPage <= 1) return first
        val allItems = first.data.data.toMutableList()
        for (page in 2..lastPage) {
            val next = gate.withPermit { fetcher(page) }
            if (next is ApiResult.Success) {
                allItems += next.data.data
            } else {
                break
            }
        }
        return ApiResult.Success(first.data.copy(data = allItems), first.statusCode, first.requestId)
    }

    internal fun <T> extractWarning(label: String, res: ApiResult<T>, warnings: MutableList<String>): T? = when (res) {
        is ApiResult.Success -> res.data
        is ApiResult.HttpError -> {
            if (res.statusCode != 403 && res.statusCode != 404) {
                warnings += "$label: ${res.message}"
            }
            null
        }
        is ApiResult.NetworkError -> {
            warnings += "$label: ${res.message}"
            null
        }
    }

}
