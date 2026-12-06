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


suspend fun SguRemoteSyncService.getSupportTicketDetail(
    ticketId: String,
    usersById: Map<String, User> = emptyMap(),
    currentUser: User? = null,
): ApiResult<SupportTicket> = apiClient.getSupportTicketDetail(ticketId).map {
    SguBackendMapper.mapSupportTicketDetail(it, usersById, currentUser)
}

suspend fun SguRemoteSyncService.createSupportTicket(
    category: String,
    subject: String,
    description: String,
    priority: String? = null,
    currentUser: User? = null,
): ApiResult<SupportTicket> {
    return apiClient.createSupportTicket(
        CreateSupportTicketRequest(
            category = category,
            subject = subject,
            description = description,
            priority = priority,
        )
    ).map { dto -> SguBackendMapper.mapSupportTicket(dto, currentUser) }
}

suspend fun SguRemoteSyncService.replySupportTicket(ticketId: String, body: String): ApiResult<SupportTicketMessageDto> =
    apiClient.replySupportTicket(ticketId, body)

suspend fun SguRemoteSyncService.createComplaint(
    category: String,
    subject: String,
    description: String,
    isAnonymous: Boolean = false,
): ApiResult<ComplaintItem> {
    return apiClient.createComplaint(
        CreateComplaintRequest(
            category = category,
            subject = subject,
            description = description,
            is_anonymous = isAnonymous,
        )
    ).map { dto -> SguBackendMapper.mapComplaint(dto) }
}

suspend fun SguRemoteSyncService.createServiceRequest(
    serviceCatalogueId: String,
    notes: String? = null,
    currentUser: User? = null,
    payload: JsonObject? = null,
): ApiResult<AdminRequest> {
    return apiClient.createServiceRequest(
        CreateServiceRequestBody(
            service_catalogue_id = serviceCatalogueId,
            payload = payload,
            notes = notes,
        )
    ).map { dto -> SguBackendMapper.mapServiceRequest(dto, currentUser) }
}

suspend fun SguRemoteSyncService.updateServiceRequest(
    requestId: String,
    notes: String?,
    currentUser: User? = null,
    payload: JsonObject? = null,
): ApiResult<AdminRequest> {
    return apiClient.updateServiceRequest(
        requestId,
        UpdateServiceRequestBody(payload = payload, notes = notes),
    ).map { dto -> SguBackendMapper.mapServiceRequest(dto, currentUser) }
}

suspend fun SguRemoteSyncService.uploadServiceRequestDocument(requestId: String, mediaFileId: String): ApiResult<Unit> =
    apiClient.uploadServiceRequestDocument(requestId, mediaFileId)

suspend fun SguRemoteSyncService.createUser(
    name: String,
    nameAr: String?,
    email: String,
    password: String,
    roleSlug: String?,
    institutionId: Int?,
    phone: String? = null,
): ApiResult<User> {
    return apiClient.createUser(
        CreateUserRequest(
            name = name,
            name_ar = nameAr,
            email = email,
            password = password,
            phone = phone,
            institution_id = institutionId,
            role_slug = roleSlug,
        )
    ).map { SguBackendMapper.mapDirectoryUser(it) }
}

suspend fun SguRemoteSyncService.assignUserRole(userId: String, roleSlug: String, institutionId: Int? = null): ApiResult<User> =
    apiClient.assignUserRole(userId, AssignUserRoleRequest(roleSlug, institutionId))
        .map { SguBackendMapper.mapDirectoryUser(it) }

suspend fun SguRemoteSyncService.toggleUserActive(userId: String, active: Boolean): ApiResult<User> =
    apiClient.updateUser(userId, UpdateUserRequest(status = if (active) "active" else "inactive"))
        .map { SguBackendMapper.mapDirectoryUser(it) }

suspend fun SguRemoteSyncService.deleteUser(userId: String): ApiResult<Unit> = apiClient.deleteUser(userId)

suspend fun SguRemoteSyncService.createFaculty(institutionId: String, name: String, code: String): ApiResult<FacultyItem> =
    apiClient.createFaculty(CreateFacultyRequest(institution_id = institutionId, name = name, code = code))
        .map { SguBackendMapper.mapFaculty(it) }

suspend fun SguRemoteSyncService.deleteFaculty(facultyId: String): ApiResult<Unit> = apiClient.deleteFaculty(facultyId)

suspend fun SguRemoteSyncService.createDepartment(
    institutionId: String,
    facultyId: String,
    name: String,
    code: String,
): ApiResult<DepartmentItem> = apiClient.createDepartment(
    CreateDepartmentRequest(institution_id = institutionId, faculty_id = facultyId, name = name, code = code)
).map { SguBackendMapper.mapDepartment(it) }

suspend fun SguRemoteSyncService.deleteDepartment(departmentId: String): ApiResult<Unit> =
    apiClient.deleteDepartment(departmentId)

suspend fun SguRemoteSyncService.createCourse(
    institutionId: String,
    departmentId: String,
    code: String,
    title: String,
    credits: Double,
): ApiResult<Course> = apiClient.createCourse(
    CreateCourseRequest(
        institution_id = institutionId,
        department_id = departmentId,
        code = code,
        title = title,
        credits = credits,
    )
).map { SguBackendMapper.mapCourse(it) }

suspend fun SguRemoteSyncService.deleteCourse(courseId: String): ApiResult<Unit> = apiClient.deleteCourse(courseId)

suspend fun SguRemoteSyncService.search(query: String, type: String = "all", limit: Int = 20): ApiResult<SearchResponseData> =
    apiClient.search(query, type, limit)

suspend fun SguRemoteSyncService.updateSystemSetting(key: String, value: JsonElement, isPublic: Boolean? = null): ApiResult<SystemSettingItem> =
    apiClient.updateSystemSetting(key, UpdateSystemSettingRequest(value = value, is_public = isPublic))
        .map { SguBackendMapper.mapSystemSetting(it) }

suspend fun SguRemoteSyncService.createAuditLog(
    action: String,
    subjectType: String? = null,
    subjectId: String? = null,
    metadata: JsonObject? = null,
): ApiResult<Unit> = apiClient.createAuditLog(CreateAuditLogRequest(action, subjectType, subjectId, metadata))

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


suspend fun SguRemoteSyncService.updateServiceRequestStatus(
    requestId: String,
    status: String,
    staffNote: String? = null,
): ApiResult<ServiceRequestDto> =
    apiClient.updateServiceRequestStatus(requestId, status, staffNote)

suspend fun SguRemoteSyncService.updateComplaintStatus(
    complaintId: String,
    status: String,
    resolutionNote: String? = null,
): ApiResult<ComplaintDto> =
    apiClient.updateComplaintStatus(complaintId, status, resolutionNote)

suspend fun SguRemoteSyncService.updateSupportTicketStatus(
    ticketId: String,
    status: String,
): ApiResult<SupportTicketDto> =
    apiClient.updateSupportTicketStatus(ticketId, status)

suspend fun SguRemoteSyncService.rateSupportTicket(
    ticketId: String,
    rating: Int,
    feedback: String? = null,
): ApiResult<SupportTicketDto> =
    apiClient.rateSupportTicket(ticketId, rating, feedback)

suspend fun SguRemoteSyncService.voteFaqHelpful(
    faqId: String,
    isHelpful: Boolean = true,
): ApiResult<FaqHelpfulResponseDto> =
    apiClient.voteFaqHelpful(faqId, isHelpful)


suspend fun SguRemoteSyncService.updateRolePermissions(
    roleSlugOrId: String,
    permissionIds: List<String>,
): ApiResult<RoleMatrixDto> =
    apiClient.updateRolePermissions(roleSlugOrId, permissionIds)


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

suspend fun SguRemoteSyncService.fetchAdminDashboardSummary(): ApiResult<Pair<AnalyticsSummary?, List<FacultyItem>>> = coroutineScope {
    val anaD = async { apiClient.getAnalytics() }
    val facD = async { apiClient.getFaculties(perPage = 50) }
    val anaRes = anaD.await()
    val facRes = facD.await()
    when {
        anaRes is ApiResult.Success -> {
            val faculties = (facRes as? ApiResult.Success)?.data?.data?.map { SguBackendMapper.mapFaculty(it) }.orEmpty()
            ApiResult.Success(SguBackendMapper.mapAnalytics(anaRes.data) to faculties)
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
    val usersHasMore: Boolean,
    val announcementsHasMore: Boolean,
    val hasUsers: Boolean,
    val hasFaculties: Boolean,
    val hasDepartments: Boolean,
    val hasCourses: Boolean,
    val hasAnnouncements: Boolean,
)

suspend fun SguRemoteSyncService.fetchAdminManageData(): ApiResult<AdminManageBundle> = coroutineScope {
    val usersD = async { apiClient.getUsers(page = 1, perPage = 50) }
    val facD = async { apiClient.getFaculties(perPage = 50) }
    val depD = async { apiClient.getDepartments(perPage = 50) }
    val crsD = async { apiClient.getCourses(perPage = 50) }
    val annD = async { apiClient.getAnnouncements(page = 1, perPage = 25) }

    val usersRes = usersD.await()
    val facRes = facD.await()
    val depRes = depD.await()
    val crsRes = crsD.await()
    val annRes = annD.await()

    val anySuccess = usersRes is ApiResult.Success ||
        facRes is ApiResult.Success ||
        depRes is ApiResult.Success ||
        crsRes is ApiResult.Success ||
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
    val rawAnns = (annRes as? ApiResult.Success)?.data

    val facultiesById = MapperUtils.buildIndexedMap(rawFacs, { it.id })
    val departmentsById = MapperUtils.buildIndexedMap(rawDeps, { it.id })

    val users = rawUsers?.data?.map { SguBackendMapper.mapDirectoryUser(it) }.orEmpty()
    val facs = rawFacs.map { SguBackendMapper.mapFaculty(it) }
    val deps = rawDeps.map { SguBackendMapper.mapDepartment(it, facultiesById) }
    val courses = rawCourses.map { SguBackendMapper.mapCourse(it, departmentsById = departmentsById) }
    val anns = rawAnns?.data?.map { SguBackendMapper.mapAnnouncement(it) }.orEmpty()

    val usersCurrent = rawUsers?.meta?.current_page ?: 1
    val usersLast = rawUsers?.meta?.last_page ?: if ((rawUsers?.data?.size ?: 0) >= 50) 2 else 1
    val annsCurrent = rawAnns?.meta?.current_page ?: 1
    val annsLast = rawAnns?.meta?.last_page ?: if ((rawAnns?.data?.size ?: 0) >= 25) 2 else 1

    ApiResult.Success(
        AdminManageBundle(
            users = users,
            faculties = facs,
            departments = deps,
            courses = courses,
            announcements = anns,
            usersHasMore = usersCurrent < usersLast,
            announcementsHasMore = annsCurrent < annsLast,
            hasUsers = usersRes is ApiResult.Success,
            hasFaculties = facRes is ApiResult.Success,
            hasDepartments = depRes is ApiResult.Success,
            hasCourses = crsRes is ApiResult.Success,
            hasAnnouncements = annRes is ApiResult.Success,
        )
    )
}


suspend fun SguRemoteSyncService.fetchServicesOnly(currentUser: User): ApiResult<Pair<List<UniversityService>, List<AdminRequest>>> = coroutineScope {
    val catD = async { apiClient.getServiceCatalogue() }
    val reqD = async { apiClient.getServiceRequests(page = 1, perPage = 50) }
    val catalogueDtos = (catD.await() as? ApiResult.Success)?.data ?: cachedLookups.serviceCatalogue
    cachedLookups = cachedLookups.copy(serviceCatalogue = catalogueDtos)
    val catalogueById = MapperUtils.buildIndexedMap(catalogueDtos, { it.id })
    val usersById = MapperUtils.buildIndexedMap(cachedLookups.users, { it.id })
    val services = catalogueDtos.map { SguBackendMapper.mapServiceCatalogue(it) }
    reqD.await().map { reqPage ->
        services to reqPage.data.map { SguBackendMapper.mapServiceRequest(it, currentUser, catalogueById, usersById) }
    }
}

suspend fun SguRemoteSyncService.fetchSupportOnly(currentUser: User): ApiResult<Pair<List<SupportTicket>, List<ComplaintItem>>> = coroutineScope {
    val tktD = async { apiClient.getSupportTickets(page = 1, perPage = 50) }
    val cmpD = async { apiClient.getComplaints(page = 1, perPage = 50) }
    val complaints = (cmpD.await() as? ApiResult.Success)?.data?.data?.map { SguBackendMapper.mapComplaint(it) }.orEmpty()
    tktD.await().map { tktPage ->
        tktPage.data.map { SguBackendMapper.mapSupportTicket(it, currentUser) } to complaints
    }
}

suspend fun SguRemoteSyncService.fetchSessionsOnly(currentDeviceUuid: String?): ApiResult<List<ActiveSession>> = coroutineScope {
    val devD = async { apiClient.getDevices() }
    val sesD = async { apiClient.getSessions() }
    val devRes = devD.await()
    val sesRes = sesD.await()
    if (devRes !is ApiResult.Success && sesRes !is ApiResult.Success) {
        return@coroutineScope when (devRes) {
            is ApiResult.HttpError -> devRes
            is ApiResult.NetworkError -> devRes
            is ApiResult.Success -> when (sesRes) {
                is ApiResult.HttpError -> sesRes
                is ApiResult.NetworkError -> sesRes
                is ApiResult.Success -> ApiResult.Success(emptyList())
            }
        }
    }
    val devices = (devRes as? ApiResult.Success)?.data.orEmpty()
    val sessions = (sesRes as? ApiResult.Success)?.data.orEmpty()
    ApiResult.Success(
        SguBackendMapper.mergeActiveSessions(
            devices = devices,
            authSessions = sessions,
            currentDeviceUuid = currentDeviceUuid,
        )
    )
}

