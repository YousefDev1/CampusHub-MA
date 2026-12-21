package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope


suspend fun SguRemoteSyncService.registerDevice(
    deviceUuid: String,
    pushToken: String,
    platform: String = "android",
    deviceName: String? = null,
): ApiResult<DeviceDto> = apiClient.registerDevice(
    RegisterDeviceRequest(
        device_uuid = deviceUuid,
        platform = platform,
        push_token = pushToken,
        device_name = deviceName,
    )
)

suspend fun SguRemoteSyncService.getUsersPage(
    page: Int,
    perPage: Int = 50,
): ApiResult<Pair<List<User>, Boolean>> {
    return apiClient.getUsers(page = page, perPage = perPage).map { res ->
        val current = res.meta?.current_page ?: page
        val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
        res.data.map { SguBackendMapper.mapDirectoryUser(it) } to (current < last)
    }
}

suspend fun SguRemoteSyncService.createUser(
    name: String,
    email: String,
    password: String,
    nameAr: String? = null,
    phone: String? = null,
    roleSlug: String? = null,
    status: String? = null,
): ApiResult<User> = apiClient.createUser(
    CreateUserRequest(
        name = name,
        email = email,
        password = password,
        name_ar = nameAr,
        phone = phone,
        role_slug = roleSlug,
        status = status,
    )
).map { SguBackendMapper.mapDirectoryUser(it) }

suspend fun SguRemoteSyncService.updateUser(
    userId: String,
    name: String? = null,
    nameAr: String? = null,
    phone: String? = null,
    status: String? = null,
): ApiResult<User> = apiClient.updateUser(
    userId = userId,
    request = UpdateUserRequest(
        name = name,
        name_ar = nameAr,
        phone = phone,
        status = status,
    ),
).map { SguBackendMapper.mapDirectoryUser(it) }

suspend fun SguRemoteSyncService.deleteUser(userId: String): ApiResult<Unit> =
    apiClient.deleteUser(userId)

suspend fun SguRemoteSyncService.assignUserRole(userId: String, roleSlug: String): ApiResult<Unit> =
    apiClient.assignUserRole(userId, AssignRoleRequest(role_slug = roleSlug))


suspend fun SguRemoteSyncService.registerPushDevice(
    deviceUuid: String,
    deviceName: String,
    pushToken: String,
): ApiResult<DeviceDto> = apiClient.registerDevice(
    RegisterDeviceRequest(
        device_uuid = deviceUuid,
        device_name = deviceName,
        platform = "android",
        push_token = pushToken,
    )
)

// -----------------------------------------------------------------------
// Route-Scoped Single-Screen Refresh Helpers (Zero Global Blast)
// -----------------------------------------------------------------------

suspend fun SguRemoteSyncService.fetchAdminDashboardSummary(): ApiResult<Pair<AnalyticsSummary?, List<FacultyItem>?>> = coroutineScope {
    val anaD = async { apiClient.getAnalytics() }
    val facD = async { apiClient.getFaculties(perPage = 50) }
    val anaRes = anaD.await()
    val facRes = facD.await()
    when {
        anaRes is ApiResult.Success || facRes is ApiResult.Success -> {
            val analytics = (anaRes as? ApiResult.Success)?.data?.let { SguBackendMapper.mapAnalytics(it) }
            val faculties = (facRes as? ApiResult.Success)?.data?.data?.map { SguBackendMapper.mapFaculty(it) }
            ApiResult.Success(analytics to faculties)
        }
        anaRes is ApiResult.HttpError -> anaRes
        anaRes is ApiResult.NetworkError -> anaRes
        else -> ApiResult.NetworkError(IllegalStateException("Unable to load analytics"))
    }
}

data class AdminManageBundle(
    val users: List<User>,
    val faculties: List<FacultyItem>,
    val departments: List<DepartmentItem>,
    val courses: List<Course>,
    val announcements: List<Announcement>,
    val enrollments: List<EnrollmentRecord>,
    val usersHasMore: Boolean,
    val announcementsHasMore: Boolean,
    val enrollmentsHasMore: Boolean,
    val hasUsers: Boolean,
    val hasFaculties: Boolean,
    val hasDepartments: Boolean,
    val hasCourses: Boolean,
    val hasAnnouncements: Boolean,
    val hasEnrollments: Boolean,
)

suspend fun SguRemoteSyncService.fetchAdminManageData(): ApiResult<AdminManageBundle> = coroutineScope {
    val usersD = async { apiClient.getUsers(page = 1, perPage = 50) }
    val facD = async { apiClient.getFaculties(perPage = 50) }
    val depD = async { apiClient.getDepartments(perPage = 50) }
    val crsD = async { apiClient.getCourses(perPage = 100) }
    val offD = async { apiClient.getOfferings(perPage = 100) }
    val enrD = async { apiClient.getEnrollments(page = 1, perPage = 50) }
    val annD = async { apiClient.getAnnouncements(page = 1, perPage = 25) }

    val usersRes = usersD.await()
    val facRes = facD.await()
    val depRes = depD.await()
    val crsRes = crsD.await()
    val offRes = offD.await()
    val enrRes = enrD.await()
    val annRes = annD.await()

    val anySuccess = usersRes is ApiResult.Success ||
        facRes is ApiResult.Success ||
        depRes is ApiResult.Success ||
        crsRes is ApiResult.Success ||
        enrRes is ApiResult.Success ||
        annRes is ApiResult.Success
    if (!anySuccess) {
        return@coroutineScope when {
            usersRes is ApiResult.HttpError -> usersRes
            usersRes is ApiResult.NetworkError -> usersRes
            facRes is ApiResult.HttpError -> facRes
            facRes is ApiResult.NetworkError -> facRes
            annRes is ApiResult.HttpError -> annRes
            annRes is ApiResult.NetworkError -> annRes
            else -> ApiResult.NetworkError(IllegalStateException("Unable to load admin workspace data"))
        }
    }

    val rawUsers = (usersRes as? ApiResult.Success)?.data
    val rawFacs = (facRes as? ApiResult.Success)?.data?.data.orEmpty()
    val rawDeps = (depRes as? ApiResult.Success)?.data?.data.orEmpty()
    val rawCourses = (crsRes as? ApiResult.Success)?.data?.data.orEmpty()
    val rawOfferings = (offRes as? ApiResult.Success)?.data?.data ?: cachedLookups.offerings
    val rawEnrollments = (enrRes as? ApiResult.Success)?.data
    val rawAnns = (annRes as? ApiResult.Success)?.data

    val facultiesById = MapperUtils.buildIndexedMap(rawFacs, { it.id })
    val departmentsById = MapperUtils.buildIndexedMap(rawDeps, { it.id })
    val coursesById = MapperUtils.buildIndexedMap(rawCourses, { it.id }, { it.effectiveId })
    val offeringsById = MapperUtils.buildIndexedMap(rawOfferings, { it.id }, { it.effectiveId })
    val usersById = MapperUtils.buildIndexedMap(
        rawUsers?.data.orEmpty().map { SguBackendMapper.mapDirectoryUser(it) },
        { it.id },
        { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
    )

    cachedLookups = cachedLookups.copy(
        courses = rawCourses,
        offerings = rawOfferings,
    )

    val users = rawUsers?.data?.map { SguBackendMapper.mapDirectoryUser(it) }.orEmpty()
    val facs = rawFacs.map { SguBackendMapper.mapFaculty(it) }
    val deps = rawDeps.map { SguBackendMapper.mapDepartment(it, facultiesById) }
    val courses = rawCourses.map { SguBackendMapper.mapCourse(it, offerings = rawOfferings, departmentsById = departmentsById) }
    val anns = rawAnns?.data?.map { SguBackendMapper.mapAnnouncement(it) }.orEmpty()
    val enrollments = rawEnrollments?.data?.map { dto ->
        SguBackendMapper.mapEnrollment(
            dto = dto,
            coursesById = coursesById,
            offeringsById = offeringsById,
            usersById = usersById,
        )
    }.orEmpty()

    val usersCurrent = rawUsers?.meta?.current_page ?: 1
    val usersLast = rawUsers?.meta?.last_page ?: if ((rawUsers?.data?.size ?: 0) >= 50) 2 else 1
    val annsCurrent = rawAnns?.meta?.current_page ?: 1
    val annsLast = rawAnns?.meta?.last_page ?: if ((rawAnns?.data?.size ?: 0) >= 25) 2 else 1
    val enrCurrent = rawEnrollments?.meta?.current_page ?: 1
    val enrLast = rawEnrollments?.meta?.last_page ?: if ((rawEnrollments?.data?.size ?: 0) >= 50) 2 else 1

    ApiResult.Success(
        AdminManageBundle(
            users = users,
            faculties = facs,
            departments = deps,
            courses = courses,
            announcements = anns,
            enrollments = enrollments,
            usersHasMore = usersCurrent < usersLast,
            announcementsHasMore = annsCurrent < annsLast,
            enrollmentsHasMore = enrCurrent < enrLast,
            hasUsers = usersRes is ApiResult.Success,
            hasFaculties = facRes is ApiResult.Success,
            hasDepartments = depRes is ApiResult.Success,
            hasCourses = crsRes is ApiResult.Success,
            hasAnnouncements = annRes is ApiResult.Success,
            hasEnrollments = enrRes is ApiResult.Success,
        )
    )
}

