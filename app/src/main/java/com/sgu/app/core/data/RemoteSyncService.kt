package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.json.JsonObject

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
        return hydrateAfterLogin()
    }

    private suspend fun hydrateAfterLogin(): ApiResult<SyncHydrationResult> =
        hydrateSession(
            clearTokensOnMeFailure = true,
            noSessionMessage = "Session could not be established. Please sign in again.",
        )

    fun hasSavedSession(): Boolean =
        !tokenStorage.getAccessToken().isNullOrBlank() || !tokenStorage.getRefreshToken().isNullOrBlank()

    fun clearSessionTokens() {
        tokenStorage.clear()
        apiClient.clearResponseCache()
    }

    suspend fun restoreSession(): ApiResult<SyncHydrationResult>? {
        val access = tokenStorage.getAccessToken()
        val refresh = tokenStorage.getRefreshToken()
        if (access.isNullOrBlank() && refresh.isNullOrBlank()) {
            return null
        }
        return hydrateSession(
            clearTokensOnMeFailure = false,
            noSessionMessage = "Your session expired. Please sign in again.",
        )
    }

    private suspend fun hydrateSession(
        clearTokensOnMeFailure: Boolean,
        noSessionMessage: String,
    ): ApiResult<SyncHydrationResult> {
        val meResult = apiClient.me()
        val meDto = when (meResult) {
            is ApiResult.Success -> meResult.data
            is ApiResult.HttpError -> {
                if (clearTokensOnMeFailure) tokenStorage.clear()
                return meResult
            }
            is ApiResult.NetworkError -> {
                if (clearTokensOnMeFailure) tokenStorage.clear()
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
        )
        if (tokenStorage.getAccessToken().isNullOrBlank()) {
            return ApiResult.HttpError(
                statusCode = 401,
                code = "UNAUTHENTICATED",
                message = noSessionMessage,
            )
        }
        return ApiResult.Success(
            hydration,
            statusCode = meResult.statusCode,
            requestId = meResult.requestId,
        )
    }

    fun isNetworkAvailable(): Boolean = apiClient.checkNetworkAvailable()

    fun clearCache() {
        cachedLookups = ReferenceLookups()
        apiClient.clearResponseCache()
    }

    suspend fun tryRefreshAccessTokenForRealtime(): String? =
        apiClient.tryRefreshAccessTokenForRealtime()

    suspend fun <T> withCacheBypass(block: suspend () -> T): T =
        apiClient.withCacheBypass(block)

    suspend fun logout(devicePublicId: String? = null): ApiResult<Unit> {
        cachedLookups = ReferenceLookups()
        apiClient.clearResponseCache()
        return apiClient.logout(devicePublicId = devicePublicId)
    }

    // -----------------------------------------------------------------------
    // Auth & Profile Endpoints
    // -----------------------------------------------------------------------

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
    ): ApiResult<LoginResponseData> = apiClient.register(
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
