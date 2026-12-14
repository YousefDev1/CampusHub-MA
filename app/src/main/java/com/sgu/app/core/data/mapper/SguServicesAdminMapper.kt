package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.abs
import kotlin.math.roundToInt


fun SguBackendMapper.mapAuditLog(dto: AuditLogDto): AuditLogEntry {
    val targetLabel = dto.target?.takeIf { it.isNotBlank() }
        ?: listOfNotNull(dto.subject_type, dto.subject_id)
            .filter { it.isNotBlank() }
            .joinToString(":")
    return AuditLogEntry(
        id = dto.effectiveId ?: fallbackId("aud", dto.action, dto.created_at),
        actionEn = dto.action.orEmpty(),
        actionAr = dto.action.orEmpty(),
        actorNameEn = dto.actor_name ?: dto.actor_id?.let { "User #$it" }.orEmpty(),
        actorNameAr = dto.actor_name ?: dto.actor_id?.let { "مستخدم #$it" }.orEmpty(),
        actorRole = mapRoleSlug(dto.actor_role),
        targetEn = targetLabel,
        targetAr = targetLabel,
        timestamp = formatTimestamp(dto.created_at),
        ipAddress = dto.ip_address.orEmpty(),
        severity = dto.severity.orEmpty(),
    )
}

fun SguBackendMapper.mapServiceCatalogue(dto: ServiceCatalogueDto): UniversityService {
    val feeLabelEn = if (dto.fee_amount <= 0.0) "Free" else "${dto.fee_amount.roundToInt()} EGP"
    val feeLabelAr = if (dto.fee_amount <= 0.0) "مجاني" else "${dto.fee_amount.roundToInt()} ج.م"
    return UniversityService(
        id = dto.id,
        nameEn = dto.name,
        nameAr = dto.name,
        categoryEn = dto.code,
        categoryAr = dto.code,
        descriptionEn = "",
        descriptionAr = "",
        estimatedDaysEn = "",
        estimatedDaysAr = "",
        feeEn = feeLabelEn,
        feeAr = feeLabelAr,
        requiresDocumentsEn = emptyList(),
        requiresDocumentsAr = emptyList(),
        officeEn = "",
        officeAr = "",
    )
}

fun SguBackendMapper.mapFaq(dto: FaqDto): FaqItem {
    val cat = dto.category?.takeIf { it.isNotBlank() } ?: "General"
    return FaqItem(
        id = dto.id,
        questionEn = dto.question,
        questionAr = dto.question,
        answerEn = dto.answer,
        answerAr = dto.answer,
        categoryEn = formatStatusLabel(cat),
        categoryAr = formatStatusLabel(cat),
        helpfulCount = dto.helpful_count.coerceAtLeast(0),
    )
}

fun SguBackendMapper.mapSupportTicket(
    dto: SupportTicketDto,
    currentUser: User? = null,
    usersById: Map<String, User> = emptyMap(),
): SupportTicket {
    val cat = dto.category?.takeIf { it.isNotBlank() }.orEmpty()
    val desc = dto.description.orEmpty()
    val status = when (dto.status?.trim()?.lowercase()) {
        "in_progress", "assigned" -> TicketStatus.IN_PROGRESS
        "resolved" -> TicketStatus.RESOLVED
        "closed" -> TicketStatus.CLOSED
        else -> TicketStatus.OPEN
    }
    val priority = when (dto.priority?.trim()?.lowercase()) {
        "low" -> TicketPriority.LOW
        "high" -> TicketPriority.HIGH
        "urgent", "critical" -> TicketPriority.URGENT
        else -> TicketPriority.MEDIUM
    }
    val ts = formatTimestamp(dto.created_at)
    val isStudentViewer = currentUser?.role == UserRole.STUDENT
    val assigneeUser = dto.assigned_to?.let { usersById[it] }
    val assignedEn = dto.assigned_to_name?.takeIf { it.isNotBlank() }
        ?: assigneeUser?.nameEn
        ?: dto.assigned_to?.takeIf { it.isNotBlank() }?.let { "Staff #$it" }.orEmpty()
    val assignedAr = assigneeUser?.nameAr?.takeIf { it.isNotBlank() } ?: assignedEn
    return SupportTicket(
        id = dto.effectiveId,
        subjectEn = dto.subject,
        subjectAr = dto.subject,
        categoryEn = formatStatusLabel(cat),
        categoryAr = formatStatusLabel(cat),
        descriptionEn = desc,
        descriptionAr = desc,
        status = status,
        priority = priority,
        createdAt = ts,
        updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
        assignedToEn = assignedEn,
        assignedToAr = assignedAr,
        requesterNameEn = if (isStudentViewer) currentUser.nameEn else "",
        requesterNameAr = if (isStudentViewer) currentUser.nameAr else "",
        rating = dto.rating,
        ratingFeedbackEn = dto.feedback?.takeIf { it.isNotBlank() },
        ratingFeedbackAr = dto.feedback?.takeIf { it.isNotBlank() },
    )
}

fun SguBackendMapper.mapSupportTicketDetail(
    detail: SupportTicketDetailData,
    usersById: Map<String, User> = emptyMap(),
    currentUser: User? = null,
): SupportTicket {
    val base = mapSupportTicket(detail.ticket, currentUser)
    val mappedMessages = detail.messages.map { msg ->
        val sender = msg.user_id?.let { usersById[it] }
        val senderName = sender?.nameEn ?: msg.user_id?.let { "#$it" }.orEmpty()
        SupportMessage(
            id = msg.id,
            ticketId = detail.ticket.effectiveId,
            senderNameEn = senderName,
            senderNameAr = sender?.nameAr ?: senderName,
            isStaff = msg.is_staff,
            bodyEn = msg.body,
            bodyAr = msg.body,
            timestamp = formatTimestamp(msg.created_at),
        )
    }
    val inferredRequester = if (base.requesterNameEn.isBlank()) {
        detail.messages
            .firstOrNull { !it.is_staff && !it.user_id.isNullOrBlank() }
            ?.user_id
            ?.let { usersById[it] }
    } else {
        null
    }
    return base.copy(
        requesterNameEn = inferredRequester?.nameEn ?: base.requesterNameEn,
        requesterNameAr = inferredRequester?.nameAr ?: base.requesterNameAr,
        messages = mappedMessages,
    )
}

fun SguBackendMapper.mapComplaint(dto: ComplaintDto): ComplaintItem {
    val cat = dto.category?.takeIf { it.isNotBlank() }.orEmpty()
    val desc = dto.description.orEmpty()
    val status = when (dto.status?.trim()?.lowercase()) {
        "in_review", "investigating" -> RequestStatus.IN_REVIEW
        "approved" -> RequestStatus.APPROVED
        "rejected", "dismissed" -> RequestStatus.REJECTED
        "resolved", "completed", "closed" -> RequestStatus.COMPLETED
        else -> RequestStatus.PENDING
    }
    val ts = formatTimestamp(dto.created_at)
    return ComplaintItem(
        id = dto.effectiveId,
        subjectEn = dto.subject,
        subjectAr = dto.subject,
        categoryEn = formatStatusLabel(cat),
        categoryAr = formatStatusLabel(cat),
        descriptionEn = desc,
        descriptionAr = desc,
        isAnonymous = dto.is_anonymous,
        status = status,
        submittedAt = ts,
        updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
        targetDepartmentEn = "",
        targetDepartmentAr = "",
        resolutionNoteEn = dto.resolution_note,
        resolutionNoteAr = dto.resolution_note,
    )
}

fun SguBackendMapper.mapServiceRequest(
    dto: ServiceRequestDto,
    currentUser: User? = null,
    serviceCatalogueById: Map<String, ServiceCatalogueDto> = emptyMap(),
    usersById: Map<String, User> = emptyMap(),
): AdminRequest {
    val status = when (dto.status?.trim()?.lowercase()) {
        "in_review", "processing" -> RequestStatus.IN_REVIEW
        "info_requested", "payment_pending" -> RequestStatus.INFO_REQUESTED
        "approved" -> RequestStatus.APPROVED
        "rejected" -> RequestStatus.REJECTED
        "completed" -> RequestStatus.COMPLETED
        else -> RequestStatus.PENDING
    }
    val catalogue = dto.service_catalogue_id?.let { serviceCatalogueById[it] }
    val ts = formatTimestamp(dto.submitted_at ?: dto.created_at)
    val title = dto.title?.takeIf { it.isNotBlank() }
        ?: dto.service_name?.takeIf { it.isNotBlank() }
        ?: catalogue?.name?.takeIf { it.isNotBlank() }
        ?: "Service Request"
    val typeLabel = dto.service_name?.takeIf { it.isNotBlank() }
        ?: catalogue?.code?.takeIf { it.isNotBlank() }?.let { formatStatusLabel(it) }.orEmpty()
    val payloadObj = dto.payload as? JsonObject
    val description = dto.notes?.takeIf { it.isNotBlank() }
        ?: dto.staff_note?.takeIf { it.isNotBlank() }
        ?: MapperUtils.formatPayloadSummary(payloadObj)
    val payloadRequesterId = MapperUtils.extractJsonLabel(
        payloadObj,
        "requester_id",
        "student_id",
        "user_id",
    )
    val payloadRequesterName = MapperUtils.extractJsonLabel(
        payloadObj,
        "requester_name",
        "student_name",
        "user_name",
    )
    val payloadRequesterNameAr = MapperUtils.extractJsonLabel(
        payloadObj,
        "requester_name_ar",
        "student_name_ar",
    )
    val matchedUser = payloadRequesterId?.let { usersById[it] }
    val isStudentViewer = currentUser?.role == UserRole.STUDENT
    val resolvedRequesterId = payloadRequesterId
        ?: if (isStudentViewer) currentUser.id else ""
    val resolvedRequesterNameEn = payloadRequesterName
        ?: matchedUser?.nameEn
        ?: if (isStudentViewer) currentUser.nameEn else ""
    val resolvedRequesterNameAr = payloadRequesterNameAr
        ?: matchedUser?.nameAr
        ?: payloadRequesterName
        ?: if (isStudentViewer) currentUser.nameAr else ""
    val mappedAttachments = dto.documents.mapNotNull { doc ->
        when (doc) {
            is JsonPrimitive -> doc.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonObject -> MapperUtils.extractJsonLabel(doc, "file_name", "name", "title", "media_file_id", "id")
            else -> null
        }
    }
    return AdminRequest(
        id = dto.effectiveId,
        titleEn = title,
        titleAr = title,
        typeEn = typeLabel,
        typeAr = typeLabel,
        requesterNameEn = resolvedRequesterNameEn,
        requesterNameAr = resolvedRequesterNameAr,
        requesterId = resolvedRequesterId,
        status = status,
        createdAt = ts,
        updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
        descriptionEn = description,
        descriptionAr = description,
        timeline = emptyList(),
        attachments = mappedAttachments,
        staffNoteEn = dto.staff_note?.takeIf { it.isNotBlank() },
        staffNoteAr = dto.staff_note?.takeIf { it.isNotBlank() },
    )
}

fun SguBackendMapper.mapFaculty(dto: FacultyDto): FacultyItem {
    return FacultyItem(
        id = dto.id,
        code = dto.code,
        nameEn = dto.name,
        nameAr = dto.name,
        deanEn = "",
        deanAr = "",
        departmentsCount = 0,
        studentsCount = 0,
        activeCoursesCount = 0,
    )
}

fun SguBackendMapper.mapDepartment(dto: DepartmentDto, facultiesById: Map<String, FacultyDto> = emptyMap()): DepartmentItem {
    val facName = dto.faculty_id?.let { facultiesById[it]?.name }.orEmpty()
    return DepartmentItem(
        id = dto.id,
        facultyId = dto.faculty_id.orEmpty(),
        code = dto.code,
        nameEn = dto.name,
        nameAr = dto.name,
        headNameEn = dto.head_name.orEmpty(),
        headNameAr = dto.head_name.orEmpty(),
        facultyNameEn = facName,
        facultyNameAr = facName,
        studentsCount = 0,
        coursesCount = 0,
    )
}

fun SguBackendMapper.mapRoom(dto: RoomDto): RoomBuildingInfo {
    val building = dto.building?.takeIf { it.isNotBlank() }.orEmpty()
    val roomTypeLabel = dto.room_type?.let { formatStatusLabel(it) }.orEmpty()
    return RoomBuildingInfo(
        id = dto.id,
        roomCode = dto.code,
        buildingEn = building,
        buildingAr = building,
        floorEn = "",
        floorAr = "",
        capacity = dto.capacity,
        typeEn = roomTypeLabel,
        typeAr = roomTypeLabel,
        facilitiesEn = dto.room_type?.let { listOf(roomTypeLabel) } ?: emptyList(),
        facilitiesAr = emptyList(),
        directionsEn = building,
        directionsAr = building,
    )
}


fun SguBackendMapper.mapRoleMatrix(matrix: List<RoleMatrixDto>): List<RolePermissionItem> {
    return matrix.map { roleDto ->
        val role = mapRoleSlug(roleDto.slug)
        val perms = roleDto.permissions.map { it.slug.lowercase() }
        val moduleNames = roleDto.permissions.mapNotNull { it.module }.distinct()
        val moduleLabel = if (moduleNames.isEmpty()) {
            roleDto.scope_level?.let { formatStatusLabel(it) } ?: "System"
        } else {
            moduleNames.joinToString(", ") { formatStatusLabel(it) }
        }
        RolePermissionItem(
            id = roleDto.id,
            role = role,
            moduleEn = "${roleDto.name} ($moduleLabel)",
            moduleAr = "${role.displayNameAr} ($moduleLabel)",
            canView = perms.isEmpty() || perms.any { it.contains("view") || it.contains("read") || it.contains("list") },
            canCreate = perms.any { it.contains("create") || it.contains("store") || it.contains("manage") },
            canEdit = perms.any { it.contains("edit") || it.contains("update") || it.contains("manage") },
            canApprove = perms.any { it.contains("approve") || it.contains("publish") || it.contains("manage") },
            canDelete = perms.any { it.contains("delete") || it.contains("destroy") || it.contains("manage") },
        )
    }
}

fun SguBackendMapper.mapAnalytics(dto: AnalyticsDto): AnalyticsSummary {
    return AnalyticsSummary(
        totalUsers = dto.total_users,
        totalCourses = dto.total_courses,
        totalEnrollments = dto.total_enrollments,
        announcementsPublished = dto.announcements_published,
        openSupportTickets = dto.open_support_tickets,
        eventsTotal = dto.events_total,
        systemTimestamp = formatTimestamp(dto.system_timestamp),
    )
}

fun SguBackendMapper.mapSystemSetting(dto: SystemSettingDto): SystemSettingItem {
    val rawValue = (dto.value ?: dto.value_json)?.toString().orEmpty()
    return SystemSettingItem(
        id = dto.id,
        key = dto.key,
        valueJson = rawValue,
        isPublic = dto.is_public,
        updatedAt = formatTimestamp(dto.updated_at),
    )
}

fun SguBackendMapper.mapDepartmentContact(dto: DepartmentDto): DepartmentContact {
    return DepartmentContact(
        id = dto.id,
        departmentEn = dto.name,
        departmentAr = dto.name,
        facultyEn = "",
        facultyAr = "",
        headNameEn = dto.head_name.orEmpty(),
        headNameAr = dto.head_name.orEmpty(),
        email = dto.email.orEmpty(),
        phone = dto.phone.orEmpty(),
        officeLocationEn = dto.office_location.orEmpty(),
        officeLocationAr = dto.office_location.orEmpty(),
        officeHoursEn = "",
        officeHoursAr = "",
    )
}

fun SguBackendMapper.parsePlatformPolicy(settings: List<SystemSettingDto>): PlatformPolicyConfig {
    if (settings.isEmpty()) return PlatformPolicyConfig()
    val byKey = settings.associateBy { it.key.trim().lowercase() }
    fun obj(key: String): JsonObject? = (byKey[key]?.value ?: byKey[key]?.value_json) as? JsonObject
    fun arr(key: String): JsonArray? = (byKey[key]?.value ?: byKey[key]?.value_json) as? JsonArray

    val maintenance = obj("maintenance_mode")
    val minVersion = obj("mobile_min_version")
    val library = obj("library_policy")
    val registration = obj("academic_registration_open")
    val chat = obj("chat_limits")
    val realtime = obj("pusher") ?: obj("realtime")
    val locales = arr("supported_locales")
        ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.takeIf { s -> s.isNotBlank() } }
        ?.takeIf { it.isNotEmpty() }
        ?: listOf("en", "ar")

    return PlatformPolicyConfig(
        maintenanceEnabled = (maintenance?.get("enabled") as? JsonPrimitive)?.booleanOrNull ?: false,
        maintenanceBanner = (maintenance?.get("message") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        minAndroidVersion = (minVersion?.get("android") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        forceUpdate = (minVersion?.get("force_update") as? JsonPrimitive)?.booleanOrNull ?: false,
        libraryMaxActiveLoans = (library?.get("max_active_loans") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 5,
        libraryLoanDays = (library?.get("loan_days") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 14,
        libraryReservationDays = (library?.get("reservation_days") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 3,
        registrationOpen = (registration?.get("open") as? JsonPrimitive)?.booleanOrNull
            ?: ((byKey["academic_registration_open"]?.value ?: byKey["academic_registration_open"]?.value_json) as? JsonPrimitive)?.booleanOrNull
            ?: true,
        registrationTermCode = (registration?.get("term_code") as? JsonPrimitive)?.contentOrNull.orEmpty(),
        chatEditWindowMinutes = (chat?.get("edit_window_minutes") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 15,
        chatMaxMediaAttachments = (chat?.get("max_media_attachments") as? JsonPrimitive)?.intOrNull?.coerceAtLeast(1) ?: 10,
        supportedLocales = locales,
        pusherAppKey = (realtime?.get("key") as? JsonPrimitive)?.contentOrNull
            ?: (realtime?.get("app_key") as? JsonPrimitive)?.contentOrNull,
        pusherCluster = (realtime?.get("cluster") as? JsonPrimitive)?.contentOrNull,
    )
}

