package com.example.sgumobile.data

import com.example.sgumobile.model.*
import com.example.sgumobile.network.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class SyncHydrationResult(
    val user: User,
    val snapshot: CampusDataSnapshot,
    val syncWarnings: List<String> = emptyList(),
)

/**
 * Coordinates live authentication, initial parallel snapshot hydration, delta sync,
 * and write-through mutations against [CampusApiClient] and [TokenStorage].
 *
 * Strictly zero fallback to static/fake SampleData.
 */
class RemoteCampusSyncService(
    private val apiClient: CampusApiClient,
    private val tokenStorage: TokenStorage,
) {

    suspend fun login(
        email: String,
        password: String,
        deviceId: String,
        deviceName: String,
    ): ApiResult<SyncHydrationResult> {
        val loginResult = apiClient.login(
            email = email,
            password = password,
            deviceId = deviceId,
            deviceName = deviceName,
        )
        if (loginResult !is ApiResult.Success) {
            return when (loginResult) {
                is ApiResult.HttpError -> loginResult
                is ApiResult.NetworkError -> loginResult
                is ApiResult.Success -> error("Unreachable")
            }
        }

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

        val baseUser = BackendMapper.mapUser(meDto)
        val (enrichedUser, snapshot, warnings) = fetchInitialSnapshot(
            user = baseUser,
            institutionId = meDto.institution?.id.orEmpty(),
            institutionName = meDto.institution?.name.orEmpty(),
            currentDeviceUuid = deviceId,
        )
        return ApiResult.Success(
            SyncHydrationResult(enrichedUser, snapshot, warnings),
            statusCode = meResult.statusCode,
            requestId = meResult.requestId,
        )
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

        val baseUser = BackendMapper.mapUser(meDto)
        val (enrichedUser, snapshot, warnings) = fetchInitialSnapshot(
            user = baseUser,
            institutionId = meDto.institution?.id.orEmpty(),
            institutionName = meDto.institution?.name.orEmpty(),
            currentDeviceUuid = currentDeviceUuid,
        )
        return ApiResult.Success(
            SyncHydrationResult(enrichedUser, snapshot, warnings),
            statusCode = meResult.statusCode,
            requestId = meResult.requestId,
        )
    }

    suspend fun syncDelta(currentSnapshot: CampusDataSnapshot): ApiResult<CampusDataSnapshot> {
        val deltaResult = apiClient.syncDelta(tokenStorage.getLastSyncTimestamp())
        return deltaResult.map { deltaData ->
            deltaData.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
            val merged = BackendMapper.mergeDeltaEntities(
                current = currentSnapshot,
                delta = deltaData.entities,
            )
            applyDeltaDeletions(merged, deltaData.deletions)
        }
    }

    suspend fun logout(allDevices: Boolean = false): ApiResult<Unit> {
        return if (allDevices) apiClient.logoutAll() else apiClient.logout()
    }

    // -----------------------------------------------------------------------
    // Auth, Account & Security Endpoints
    // -----------------------------------------------------------------------

    suspend fun register(
        name: String,
        email: String,
        password: String,
        universityId: String?,
        facultyId: String?,
        departmentId: String?,
    ): ApiResult<LoginResponseData> {
        return apiClient.register(
            RegisterRequest(
                name = name,
                email = email,
                password = password,
                university_id = universityId,
                faculty_id = facultyId,
                department_id = departmentId,
            )
        )
    }

    suspend fun forgotPassword(email: String): ApiResult<Unit> = apiClient.forgotPassword(email)

    suspend fun verifyOtp(email: String, otp: String): ApiResult<Unit> = apiClient.verifyOtp(email, otp)

    suspend fun resetPassword(email: String, otp: String, password: String): ApiResult<Unit> =
        apiClient.resetPassword(email, otp, password)

    suspend fun updateProfile(
        name: String,
        nameAr: String?,
        phone: String?,
        bio: String?,
        bioAr: String?,
        avatarMediaId: String? = null,
    ): ApiResult<User> {
        return apiClient.updateProfile(
            UpdateProfileRequest(
                name = name,
                name_ar = nameAr,
                phone = phone,
                bio = bio,
                bio_ar = bioAr,
                avatar_media_id = avatarMediaId,
            )
        ).map { BackendMapper.mapUser(it) }
    }

    suspend fun changePassword(currentPassword: String, newPassword: String): ApiResult<Unit> =
        apiClient.changePassword(ChangePasswordRequest(currentPassword, newPassword))

    suspend fun toggleTwoFactor(enabled: Boolean): ApiResult<Unit> = apiClient.toggleTwoFactor(enabled)

    suspend fun updatePrivacySettings(jsonPayload: String): ApiResult<Unit> =
        apiClient.updatePrivacySettings(jsonPayload)

    suspend fun requestDataExport(): ApiResult<Unit> = apiClient.requestDataExport()

    suspend fun requestAccountDeactivation(): ApiResult<Unit> = apiClient.requestAccountDeactivation()

    suspend fun revokeDevice(deviceId: String): ApiResult<Unit> = apiClient.deleteDevice(deviceId)

    // -----------------------------------------------------------------------
    // Write-through Mutations
    // -----------------------------------------------------------------------

    suspend fun enrollInCourse(
        institutionId: String,
        studentId: String,
        courseOfferingId: String,
        courseSectionId: String? = null,
    ): ApiResult<EnrollmentRecord> {
        return apiClient.createEnrollment(
            CreateEnrollmentRequest(
                institution_id = institutionId,
                student_id = studentId,
                course_offering_id = courseOfferingId,
                course_section_id = courseSectionId,
            )
        ).map { dto -> BackendMapper.mapEnrollment(dto) }
    }

    suspend fun dropEnrollment(enrollmentId: String): ApiResult<Unit> =
        apiClient.dropEnrollment(enrollmentId)

    suspend fun registerEvent(eventPublicId: String): ApiResult<Unit> =
        apiClient.registerForEvent(eventPublicId)

    suspend fun unregisterEvent(eventPublicId: String): ApiResult<Unit> =
        apiClient.unregisterEvent(eventPublicId)

    suspend fun checkInEvent(eventPublicId: String): ApiResult<Unit> =
        apiClient.checkInEvent(eventPublicId)

    suspend fun submitEventFeedback(eventPublicId: String, rating: Int, comment: String): ApiResult<Unit> =
        apiClient.submitEventFeedback(eventPublicId, EventFeedbackRequest(rating, comment))

    suspend fun markNotificationRead(notificationPublicId: String): ApiResult<Unit> =
        apiClient.markNotificationRead(notificationPublicId)

    suspend fun markAllNotificationsRead(): ApiResult<Unit> =
        apiClient.markAllNotificationsRead()

    suspend fun deleteNotification(notificationPublicId: String): ApiResult<Unit> =
        apiClient.deleteNotification(notificationPublicId)

    suspend fun updateNotificationPreferences(
        channel: String,
        category: String,
        isEnabled: Boolean,
        quietHoursStart: String? = null,
        quietHoursEnd: String? = null,
    ): ApiResult<Unit> {
        return apiClient.updateNotificationPreferences(
            NotificationPreferencesRequest(
                channel = channel,
                category = category,
                is_enabled = isEnabled,
                quiet_hours_start = quietHoursStart,
                quiet_hours_end = quietHoursEnd,
            )
        )
    }

    suspend fun submitAttendanceExcuse(
        attendanceRecordId: String?,
        reason: String,
        mediaPublicId: String? = null,
    ): ApiResult<Unit> {
        return apiClient.submitAttendanceExcuse(
            AttendanceExcuseRequest(
                attendance_record_id = attendanceRecordId,
                reason = reason,
                media_public_id = mediaPublicId,
            )
        )
    }

    suspend fun createAttendanceRecord(
        classSessionId: String,
        studentId: String,
        status: String,
    ): ApiResult<AttendanceRecord> {
        return apiClient.createAttendance(
            CreateAttendanceRequest(
                class_session_id = classSessionId,
                student_id = studentId,
                status = status,
            )
        ).map { BackendMapper.mapAttendance(it) }
    }

    suspend fun submitAssignment(
        assignmentPublicId: String,
        studentId: String,
        mediaPublicId: String? = null,
        notes: String? = null,
    ): ApiResult<Unit> {
        return apiClient.submitAssignment(
            assignmentPublicId = assignmentPublicId,
            request = SubmitAssignmentRequest(
                student_id = studentId,
                media_public_id = mediaPublicId,
                notes = notes,
            ),
        )
    }

    suspend fun createGrade(
        enrollmentId: String,
        courseOfferingId: String,
        studentId: String,
        numericScore: Double,
        letterGrade: String?,
    ): ApiResult<GradeItem> {
        return apiClient.createGrade(
            CreateGradeRequest(
                enrollment_id = enrollmentId,
                course_offering_id = courseOfferingId,
                student_id = studentId,
                numeric_score = numericScore,
                letter_grade = letterGrade,
            )
        ).map { BackendMapper.mapGrade(it) }
    }

    suspend fun submitGrade(gradeId: String): ApiResult<Unit> = apiClient.submitGrade(gradeId)

    suspend fun approveGrade(gradeId: String): ApiResult<Unit> = apiClient.approveGrade(gradeId)

    suspend fun rejectGrade(gradeId: String, note: String): ApiResult<Unit> = apiClient.rejectGrade(gradeId, note)

    suspend fun publishGrade(gradeId: String): ApiResult<Unit> = apiClient.publishGrade(gradeId)

    suspend fun createAnnouncement(
        title: String,
        body: String,
        priority: String,
        scope: String,
        courseId: String?,
    ): ApiResult<Announcement> {
        return apiClient.createAnnouncement(
            CreateAnnouncementRequest(
                title = title,
                body = body,
                priority = priority,
                scope = scope,
                course_id = courseId,
            )
        ).map { BackendMapper.mapAnnouncement(it) }
    }

    suspend fun editAnnouncement(
        id: String,
        title: String,
        body: String,
        priority: String,
        scope: String,
        courseId: String?,
    ): ApiResult<Announcement> {
        return apiClient.editAnnouncement(
            id,
            CreateAnnouncementRequest(title, body, priority, scope, courseId),
        ).map { BackendMapper.mapAnnouncement(it) }
    }

    suspend fun deleteAnnouncement(id: String): ApiResult<Unit> = apiClient.deleteAnnouncement(id)

    suspend fun createCommunityPost(
        content: String,
        groupId: String? = null,
        visibility: String = "public",
        mediaPublicId: String? = null,
    ): ApiResult<SocialPost> {
        return apiClient.createCommunityPost(
            CreateCommunityPostRequest(
                content = content,
                group_id = groupId,
                visibility = visibility,
                media_public_id = mediaPublicId,
            )
        ).map { dto -> BackendMapper.mapCommunityPost(dto) }
    }

    suspend fun togglePostLike(postId: String): ApiResult<Unit> = apiClient.togglePostLike(postId)

    suspend fun addPostComment(postId: String, body: String): ApiResult<Unit> =
        apiClient.addPostComment(postId, body)

    suspend fun deleteSocialPost(postId: String): ApiResult<Unit> = apiClient.deleteSocialPost(postId)

    suspend fun toggleJoinGroup(groupId: String): ApiResult<Unit> = apiClient.toggleJoinGroup(groupId)

    suspend fun toggleJoinClub(clubId: String): ApiResult<Unit> = apiClient.toggleJoinClub(clubId)

    suspend fun borrowBook(bookId: String): ApiResult<LibraryLoanDto> {
        return apiClient.createLibraryLoan(
            CreateLibraryLoanRequest(book_id = bookId)
        )
    }

    suspend fun returnBook(bookId: String): ApiResult<Unit> = apiClient.returnBook(bookId)

    suspend fun reserveBook(bookId: String): ApiResult<Unit> = apiClient.reserveBook(bookId)

    suspend fun createPaymentIntent(
        assessmentId: String,
        amount: Double,
        currency: String = "EGP",
    ): ApiResult<PaymentIntentDto> {
        return apiClient.createPaymentIntent(
            CreatePaymentIntentRequest(
                assessment_id = assessmentId,
                amount = amount,
                currency = currency,
            )
        )
    }

    suspend fun uploadMediaToR2(
        filename: String,
        mimeType: String,
        bytes: ByteArray,
        category: String,
    ): ApiResult<MediaConfirmResponse> {
        val normalizedCategory = when (category.trim().lowercase()) {
            "assignments", "assignment", "assignment_submission" -> "assignments"
            else -> "general"
        }
        val initResult = apiClient.mediaUploadInit(
            MediaUploadInitRequest(
                filename = filename,
                mime_type = mimeType,
                size_bytes = bytes.size.toLong(),
                category = normalizedCategory,
            )
        )
        val initData = when (initResult) {
            is ApiResult.Success -> initResult.data
            is ApiResult.HttpError -> return initResult
            is ApiResult.NetworkError -> return initResult
        }

        val presignedUrl = initData.upload_url
        if (presignedUrl.isNullOrBlank()) {
            return ApiResult.HttpError(
                statusCode = 502,
                code = "R2_UPLOAD_URL_MISSING",
                message = "Backend /media/upload-init did not return a presigned upload_url for Cloudflare R2.",
            )
        }

        val uploadResult = apiClient.uploadBinaryToPresignedUrl(
            uploadUrl = presignedUrl,
            bytes = bytes,
            contentType = mimeType,
        )
        when (uploadResult) {
            is ApiResult.Success -> Unit
            is ApiResult.HttpError -> return uploadResult
            is ApiResult.NetworkError -> return uploadResult
        }

        val mediaId = initData.effectiveMediaId
        if (mediaId.isBlank()) {
            return ApiResult.HttpError(
                statusCode = 502,
                code = "MEDIA_ID_MISSING",
                message = "Backend /media/upload-init did not return a media identifier.",
            )
        }
        return apiClient.mediaConfirm(
            MediaConfirmRequest(
                media_id = mediaId,
                media_public_id = initData.media_public_id,
            )
        )
    }

    suspend fun getConversationMessages(
        conversationId: String,
        currentUser: User? = null,
        usersById: Map<String, User> = emptyMap(),
    ): ApiResult<List<ChatMessage>> {
        return apiClient.getConversationMessages(conversationId).map { page ->
            page.data.map { dto ->
                BackendMapper.mapChatMessage(dto, conversationId, currentUser, usersById)
            }
        }
    }

    suspend fun sendConversationMessage(
        conversationId: String,
        body: String,
        mediaPublicId: String? = null,
        currentUser: User? = null,
    ): ApiResult<ChatMessage> {
        return apiClient.sendConversationMessage(
            conversationId = conversationId,
            request = SendMessageRequest(body = body, media_public_id = mediaPublicId),
        ).map { dto ->
            BackendMapper.mapChatMessage(dto, conversationId, currentUser)
        }
    }

    suspend fun createConversation(
        participantId: String,
        initialMessage: String?,
        usersById: Map<String, User>,
    ): ApiResult<ChatConversation> {
        return apiClient.createConversation(
            CreateConversationRequest(participantId, initialMessage)
        ).map { BackendMapper.mapConversation(it, usersById) }
    }

    suspend fun markConversationRead(conversationId: String): ApiResult<Unit> =
        apiClient.markConversationRead(conversationId)

    suspend fun createSupportTicket(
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
        ).map { dto -> BackendMapper.mapSupportTicket(dto, currentUser) }
    }

    suspend fun replySupportTicket(ticketId: String, message: String): ApiResult<Unit> =
        apiClient.replySupportTicket(ticketId, message)

    suspend fun updateTicketStatus(ticketId: String, status: String): ApiResult<Unit> =
        apiClient.updateTicketStatus(ticketId, status)

    suspend fun rateSupportTicket(ticketId: String, rating: Int, feedback: String?): ApiResult<Unit> =
        apiClient.rateSupportTicket(ticketId, rating, feedback)

    suspend fun createComplaint(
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
        ).map { dto -> BackendMapper.mapComplaint(dto) }
    }

    suspend fun updateComplaintStatus(complaintId: String, status: String, note: String?): ApiResult<Unit> =
        apiClient.updateComplaintStatus(complaintId, status, note)

    suspend fun createServiceRequest(
        serviceCatalogueId: String,
        notes: String? = null,
        currentUser: User? = null,
    ): ApiResult<AdminRequest> {
        return apiClient.createServiceRequest(
            CreateServiceRequestBody(
                service_catalogue_id = serviceCatalogueId,
                notes = notes,
            )
        ).map { dto -> BackendMapper.mapServiceRequest(dto, currentUser) }
    }

    suspend fun updateServiceRequestStatus(requestId: String, status: String, note: String?): ApiResult<Unit> =
        apiClient.updateServiceRequestStatus(requestId, status, note)

    suspend fun toggleFaqHelpful(faqId: String): ApiResult<Unit> = apiClient.toggleFaqHelpful(faqId)

    suspend fun createUser(
        name: String,
        email: String,
        password: String,
        roleSlug: String?,
        institutionId: String?,
    ): ApiResult<User> {
        return apiClient.createUser(
            CreateUserRequest(name, email, password, roleSlug, institutionId)
        ).map { BackendMapper.mapDirectoryUser(it) }
    }

    suspend fun updateUserRole(userId: String, roleSlug: String): ApiResult<Unit> =
        apiClient.updateUserRole(userId, roleSlug)

    suspend fun toggleUserActive(userId: String, active: Boolean): ApiResult<Unit> =
        apiClient.toggleUserActive(userId, active)

    suspend fun deleteUser(userId: String): ApiResult<Unit> = apiClient.deleteUser(userId)

    suspend fun createFaculty(institutionId: String, name: String, code: String): ApiResult<FacultyItem> {
        return apiClient.createFaculty(CreateFacultyRequest(institutionId, name, code))
            .map { BackendMapper.mapFaculty(it) }
    }

    suspend fun deleteFaculty(facultyId: String): ApiResult<Unit> = apiClient.deleteFaculty(facultyId)

    suspend fun createDepartment(
        institutionId: String,
        facultyId: String,
        name: String,
        code: String,
    ): ApiResult<DepartmentItem> {
        return apiClient.createDepartment(CreateDepartmentRequest(institutionId, facultyId, name, code))
            .map { BackendMapper.mapDepartment(it) }
    }

    suspend fun deleteDepartment(departmentId: String): ApiResult<Unit> =
        apiClient.deleteDepartment(departmentId)

    suspend fun createCourse(
        institutionId: String,
        departmentId: String,
        code: String,
        title: String,
        credits: Int,
    ): ApiResult<Course> {
        return apiClient.createCourse(
            CreateCourseRequest(institutionId, departmentId, code, title, credits)
        ).map { BackendMapper.mapCourse(it) }
    }

    suspend fun deleteCourse(courseId: String): ApiResult<Unit> = apiClient.deleteCourse(courseId)

    suspend fun toggleRolePermission(permissionId: String, field: String, enabled: Boolean): ApiResult<Unit> =
        apiClient.toggleRolePermission(permissionId, field, enabled)

    suspend fun registerDevice(
        deviceUuid: String,
        pushToken: String,
        platform: String = "android",
    ): ApiResult<DeviceDto> {
        return apiClient.registerDevice(
            RegisterDeviceRequest(
                device_uuid = deviceUuid,
                platform = platform,
                push_token = pushToken,
            )
        )
    }

    // -----------------------------------------------------------------------
    // Initial Parallel Snapshot Hydration (100% Backend-Backed)
    // -----------------------------------------------------------------------

    private suspend fun fetchInitialSnapshot(
        user: User,
        institutionId: String,
        institutionName: String,
        currentDeviceUuid: String?,
    ): SyncHydrationResult = coroutineScope {
        val deltaDeferred = async { apiClient.syncDelta(tokenStorage.getLastSyncTimestamp()) }
        val coursesDeferred = async { apiClient.getCourses(perPage = 100) }
        val offeringsDeferred = async { apiClient.getOfferings(perPage = 100) }
        val enrollmentsDeferred = async { apiClient.getEnrollments(perPage = 100) }
        val gradesDeferred = async { apiClient.getGrades(perPage = 100) }
        val announcementsDeferred = async { apiClient.getAnnouncements(perPage = 50) }
        val eventsDeferred = async { apiClient.getEvents(perPage = 50) }
        val libraryDeferred = async { apiClient.getLibraryBooks(perPage = 50) }
        val postsDeferred = async { apiClient.getCommunityPosts(perPage = 50) }
        val notificationsDeferred = async { apiClient.getNotifications(perPage = 50) }
        val classSessionsDeferred = async { apiClient.getClassSessions(perPage = 100) }
        val examSessionsDeferred = async { apiClient.getExamSessions(perPage = 100) }
        val attendanceDeferred = async { apiClient.getAttendance(perPage = 100) }
        val assignmentsDeferred = async { apiClient.getAssignments(perPage = 100) }
        val financeDeferred = async { apiClient.getFinanceAssessments(perPage = 50) }
        val usersDeferred = async { apiClient.getUsers(perPage = 100) }
        val ticketsDeferred = async { apiClient.getSupportTickets(perPage = 50) }
        val complaintsDeferred = async { apiClient.getComplaints(perPage = 50) }
        val requestsDeferred = async { apiClient.getServiceRequests(perPage = 50) }
        val facultiesDeferred = async { apiClient.getFaculties(perPage = 50) }
        val departmentsDeferred = async { apiClient.getDepartments(perPage = 50) }
        val roomsDeferred = async { apiClient.getRooms(perPage = 100) }
        val programsDeferred = async { apiClient.getPrograms(perPage = 50) }
        val termsDeferred = async { apiClient.getTerms(perPage = 50) }
        val devicesDeferred = async { apiClient.getDevices() }
        val auditLogsDeferred = async { apiClient.getAuditLogs(perPage = 50) }

        val warnings = mutableListOf<String>()
        fun <T> extract(label: String, res: ApiResult<T>): T? = when (res) {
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

        val deltaData = extract("/sync/delta", deltaDeferred.await())
        deltaData?.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }

        val courseDtos = extract("/courses", coursesDeferred.await())?.data.orEmpty()
        val offeringDtos = extract("/offerings", offeringsDeferred.await())?.data.orEmpty()
        val enrollmentDtos = extract("/enrollments", enrollmentsDeferred.await())?.data.orEmpty()
        val gradeDtos = extract("/grades", gradesDeferred.await())?.data.orEmpty()
        val announcementDtos = extract("/announcements", announcementsDeferred.await())?.data.orEmpty()
        val eventDtos = extract("/events", eventsDeferred.await())?.data.orEmpty()
        val bookDtos = extract("/library/books", libraryDeferred.await())?.data.orEmpty()
        val postDtos = extract("/community/posts", postsDeferred.await())?.data.orEmpty()
        val notificationDtos = extract("/notifications", notificationsDeferred.await())?.data.orEmpty()
        val classSessionDtos = extract("/class-sessions", classSessionsDeferred.await())?.data.orEmpty()
        val examSessionDtos = extract("/exam-sessions", examSessionsDeferred.await())?.data.orEmpty()
        val attendanceDtos = extract("/attendance", attendanceDeferred.await())?.data.orEmpty()
        val assignmentDtos = extract("/assignments", assignmentsDeferred.await())?.data.orEmpty()
        val financeDtos = extract("/finance/assessments", financeDeferred.await())?.data.orEmpty()
        val userDtos = extract("/users", usersDeferred.await())?.data.orEmpty()
        val ticketDtos = extract("/support-tickets", ticketsDeferred.await())?.data.orEmpty()
        val complaintDtos = extract("/complaints", complaintsDeferred.await())?.data.orEmpty()
        val requestDtos = extract("/service-requests", requestsDeferred.await())?.data.orEmpty()
        val facultyDtos = extract("/faculties", facultiesDeferred.await())?.data.orEmpty()
        val departmentDtos = extract("/departments", departmentsDeferred.await())?.data.orEmpty()
        val roomDtos = extract("/rooms", roomsDeferred.await())?.data.orEmpty()
        val programDtos = extract("/programs", programsDeferred.await())?.data.orEmpty()
        val termDtos = extract("/terms", termsDeferred.await())?.data.orEmpty()
        val deviceDtos = extract("/devices", devicesDeferred.await()).orEmpty()
        val auditLogDtos = extract("/audit-logs", auditLogsDeferred.await())?.data.orEmpty()

        val facultiesById = facultyDtos.associateBy { it.id }
        val departmentsById = departmentDtos.associateBy { it.id }
        val termsById = termDtos.associateBy { it.id }
        val currentTerm = termDtos.firstOrNull { it.is_current } ?: termDtos.firstOrNull()
        val primaryProgramCredits = programDtos.firstOrNull()?.total_credits?.toInt() ?: 0

        val enrichedUser = if (user.totalRequiredCredits == 0 && primaryProgramCredits > 0) {
            user.copy(totalRequiredCredits = primaryProgramCredits)
        } else {
            user
        }

        val directoryUsers = userDtos.map { BackendMapper.mapDirectoryUser(it, institutionName) }
        val hydratedUsers = BackendMapper.upsertById(
            existing = directoryUsers,
            incoming = listOf(enrichedUser),
            prependNew = true,
        ) { it.id }
        val usersById = hydratedUsers.associateBy { it.id }

        val coursesById = buildMap {
            courseDtos.forEach { dto ->
                put(dto.id, dto)
                put(dto.effectiveId, dto)
            }
        }
        val offeringsById = buildMap {
            offeringDtos.forEach { dto ->
                put(dto.id, dto)
                put(dto.effectiveId, dto)
            }
        }
        val enrollmentsById = buildMap {
            enrollmentDtos.forEach { dto ->
                put(dto.id, dto)
                put(dto.effectiveId, dto)
            }
        }
        val enrolledOfferingIds = enrollmentDtos
            .mapNotNull { it.course_offering_id }
            .toSet()

        val mappedGrades = gradeDtos.map {
            BackendMapper.mapGrade(it, coursesById, offeringsById, enrollmentsById, enrichedUser, termsById)
        }
        val mappedEnrollments = enrollmentDtos.map {
            BackendMapper.mapEnrollment(it, coursesById, offeringsById, enrichedUser, termsById)
        }
        val mappedCourses = courseDtos.map {
            BackendMapper.mapCourse(it, offeringDtos, enrolledOfferingIds, departmentsById, termsById)
        }

        val calculatedUserGpa = CampusRepository.calculateGpa(
            mappedGrades
                .filter { it.status == GradeStatus.PUBLISHED }
                .map { grade ->
                    val credits = mappedCourses.firstOrNull { it.id == grade.courseId }?.credits ?: 3
                    credits to CampusRepository.letterToGradePoints(grade.letterGrade)
                }
        ).takeIf { it > 0.0 }
        val completedCredits = mappedEnrollments
            .filter { it.statusEn.equals("Completed", ignoreCase = true) }
            .sumOf { it.credits }

        val finalUser = enrichedUser.copy(
            gpa = enrichedUser.gpa ?: calculatedUserGpa,
            completedCredits = if (enrichedUser.completedCredits > 0) enrichedUser.completedCredits else completedCredits,
        )

        val hydrated = CampusDataSnapshot(
            users = BackendMapper.upsertById(hydratedUsers, listOf(finalUser), prependNew = true) { it.id },
            activeSessions = deviceDtos.map { BackendMapper.mapDeviceToSession(it, currentDeviceUuid) },
            courses = mappedCourses,
            enrollmentRecords = mappedEnrollments,
            grades = mappedGrades,
            announcements = announcementDtos.map { BackendMapper.mapAnnouncement(it, usersById) },
            campusEvents = eventDtos.map { BackendMapper.mapEvent(it) },
            libraryBooks = bookDtos.map { BackendMapper.mapLibraryBook(it) },
            socialPosts = postDtos.map { BackendMapper.mapCommunityPost(it, usersById) },
            notifications = notificationDtos.map { BackendMapper.mapNotification(it) },
            timetable = classSessionDtos.map { BackendMapper.mapTimetableEntry(it, coursesById, offeringsById) },
            exams = examSessionDtos.map { BackendMapper.mapExamItem(it, coursesById, offeringsById) },
            attendanceRecords = attendanceDtos.map {
                BackendMapper.mapAttendance(it, coursesById, offeringsById, enrollmentsById, finalUser)
            },
            assignments = assignmentDtos.map { BackendMapper.mapAssignment(it, coursesById, offeringsById) },
            supportTickets = ticketDtos.map { BackendMapper.mapSupportTicket(it, finalUser) },
            complaints = complaintDtos.map { BackendMapper.mapComplaint(it) },
            adminRequests = requestDtos.map { BackendMapper.mapServiceRequest(it, finalUser) },
            faculties = facultyDtos.map { BackendMapper.mapFaculty(it) },
            departments = departmentDtos.map { BackendMapper.mapDepartment(it, facultiesById) },
            roomsAndBuildings = roomDtos.map { BackendMapper.mapRoom(it) },
            auditLogs = auditLogDtos.map { BackendMapper.mapAuditLog(it) },
            financeAssessments = financeDtos,
            programs = programDtos,
            terms = termDtos,
            currentTermLabel = currentTerm?.name.orEmpty(),
            institutionId = institutionId,
            institutionName = institutionName,
        )

        val finalSnapshot = if (deltaData != null) {
            val merged = BackendMapper.mergeDeltaEntities(
                current = hydrated,
                delta = deltaData.entities,
                coursesById = coursesById,
                offeringsById = offeringsById,
                currentUser = finalUser,
            )
            applyDeltaDeletions(merged, deltaData.deletions)
        } else {
            hydrated
        }

        SyncHydrationResult(finalUser, finalSnapshot, warnings)
    }

    private fun applyDeltaDeletions(
        snapshot: CampusDataSnapshot,
        deletions: kotlinx.serialization.json.JsonObject?,
    ): CampusDataSnapshot {
        if (deletions == null || deletions.isEmpty()) return snapshot
        fun idsFor(key: String): Set<String> =
            (deletions[key] as? JsonArray)
                ?.mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull }
                ?.toSet()
                .orEmpty()

        val deletedNotifs = idsFor("notifications")
        val deletedAnnouncements = idsFor("announcements")
        val deletedEnrollments = idsFor("enrollments")
        val deletedAssignments = idsFor("assignments")
        val deletedTimetable = idsFor("timetable_events")

        return snapshot.copy(
            notifications = if (deletedNotifs.isEmpty()) snapshot.notifications else snapshot.notifications.filterNot { it.id in deletedNotifs },
            announcements = if (deletedAnnouncements.isEmpty()) snapshot.announcements else snapshot.announcements.filterNot { it.id in deletedAnnouncements },
            enrollmentRecords = if (deletedEnrollments.isEmpty()) snapshot.enrollmentRecords else snapshot.enrollmentRecords.filterNot { it.id in deletedEnrollments },
            assignments = if (deletedAssignments.isEmpty()) snapshot.assignments else snapshot.assignments.filterNot { it.id in deletedAssignments },
            timetable = if (deletedTimetable.isEmpty()) snapshot.timetable else snapshot.timetable.filterNot { it.id in deletedTimetable },
        )
    }
}
