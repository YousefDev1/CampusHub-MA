package com.sgu.app.data

import com.sgu.app.data.mapper.MapperUtils
import com.sgu.app.data.mapper.toDomain
import com.sgu.app.model.*
import com.sgu.app.network.*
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
    val snapshot: CampusDataSnapshot,
    val syncWarnings: List<String> = emptyList(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
)

/**
 * Coordinates live authentication, initial parallel snapshot hydration, ETag delta sync,
 * and write-through mutations against [CampusApiClient] and [TokenStorage].
 *
 * Strictly live backend responses only; zero static or dummy data.
 */
class RemoteCampusSyncService(
    private val apiClient: CampusApiClient,
    private val tokenStorage: TokenStorage,
) {

    private data class ReferenceLookups(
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
    private var cachedLookups = ReferenceLookups()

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
        val res = apiClient.completeTwoFactorLogin(challengeToken = challengeToken, code = code)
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

        val baseUser = BackendMapper.mapUser(meDto)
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

        val baseUser = BackendMapper.mapUser(meDto)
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

    suspend fun syncDelta(currentSnapshot: CampusDataSnapshot): ApiResult<CampusDataSnapshot> {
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
        val merged = BackendMapper.mergeDeltaEntities(
            current = currentSnapshot,
            delta = deltaData.entities,
            coursesById = coursesById,
            offeringsById = offeringsById,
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

    suspend fun logout(allDevices: Boolean = false): ApiResult<Unit> {
        cachedLookups = ReferenceLookups()
        apiClient.clearResponseCache()
        return if (allDevices) apiClient.logoutAll() else apiClient.logout()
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
        ).map { BackendMapper.mapUser(it) }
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

    suspend fun getCourseMaterials(courseOrOfferingId: String): ApiResult<List<CourseMaterial>> {
        return apiClient.getCourseMaterials(courseOrOfferingId).map { list ->
            list.map { BackendMapper.mapCourseMaterial(it, courseOrOfferingId) }
        }
    }

    suspend fun createCourseMaterial(
        courseOrOfferingId: String,
        title: String,
        mediaFileId: String?,
        offeringId: String? = null,
    ): ApiResult<CourseMaterial> {
        return apiClient.createCourseMaterial(
            courseOrOfferingId = courseOrOfferingId,
            request = CreateCourseMaterialRequest(
                title = title,
                course_offering_id = offeringId ?: courseOrOfferingId,
                media_file_id = mediaFileId,
                is_published = true,
            ),
        ).map { BackendMapper.mapCourseMaterial(it, courseOrOfferingId) }
    }

    suspend fun getCourseMaterialDownloadUrl(courseOrOfferingId: String, materialId: String): ApiResult<String> =
        apiClient.getCourseMaterialDownloadUrl(courseOrOfferingId, materialId).map { it.download_url }

    suspend fun deleteCourseMaterial(courseOrOfferingId: String, materialId: String): ApiResult<Unit> =
        apiClient.deleteCourseMaterial(courseOrOfferingId, materialId)

    suspend fun registerEvent(eventPublicId: String): ApiResult<EventRegistrationDto> =
        apiClient.registerForEvent(eventPublicId)

    suspend fun unregisterEvent(eventPublicId: String): ApiResult<Unit> =
        apiClient.unregisterEvent(eventPublicId)

    suspend fun checkInEvent(
        eventPublicId: String,
        registrationId: String? = null,
        qrCode: String? = null,
        userId: String? = null,
        studentId: String? = null,
    ): ApiResult<Unit> = apiClient.checkInEvent(
        eventPublicId,
        EventCheckInRequest(registrationId, qrCode, userId, studentId),
    )

    suspend fun submitEventFeedback(eventPublicId: String, rating: Int, comment: String?): ApiResult<Unit> =
        apiClient.submitEventFeedback(eventPublicId, EventFeedbackRequest(rating, comment))

    suspend fun getEventAttendees(eventPublicId: String): ApiResult<List<EventAttendeeDto>> =
        apiClient.getEventAttendees(eventPublicId).map { it.data }

    suspend fun markNotificationRead(notificationPublicId: String): ApiResult<Unit> =
        apiClient.markNotificationRead(notificationPublicId)

    suspend fun markAllNotificationsRead(): ApiResult<Unit> =
        apiClient.markAllNotificationsRead()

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

    suspend fun saveAttendanceSession(
        classSessionId: String,
        records: List<AttendanceSessionRecordInput>,
    ): ApiResult<SaveAttendanceSessionResponse> {
        return apiClient.saveAttendanceSession(
            SaveAttendanceSessionRequest(class_session_id = classSessionId, records = records)
        )
    }

    suspend fun submitAttendanceExcuse(
        attendanceRecordId: String,
        studentId: String?,
        reason: String,
        attachmentMediaId: String? = null,
    ): ApiResult<Unit> {
        return apiClient.submitAttendanceExcuse(
            AttendanceExcuseRequest(
                attendance_record_id = attendanceRecordId,
                student_id = studentId,
                reason = reason,
                attachment_media_id = attachmentMediaId,
            )
        )
    }

    suspend fun approveAttendanceExcuse(excuseId: String): ApiResult<Unit> =
        apiClient.approveAttendanceExcuse(excuseId)

    suspend fun rejectAttendanceExcuse(excuseId: String): ApiResult<Unit> =
        apiClient.rejectAttendanceExcuse(excuseId)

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

    suspend fun createAssignment(
        courseOfferingId: String,
        title: String,
        description: String?,
        maxScore: Double,
        weight: Double,
        dueAt: String?,
    ): ApiResult<Assignment> {
        return apiClient.createAssignment(
            CreateAssignmentRequest(
                course_offering_id = courseOfferingId,
                title = title,
                description = description,
                max_score = maxScore,
                weight = weight,
                due_at = dueAt,
            )
        ).map { BackendMapper.mapAssignment(it) }
    }

    suspend fun getAssignmentSubmissions(assignmentId: String): ApiResult<List<AssignmentSubmissionDto>> =
        apiClient.getAssignmentSubmissions(assignmentId).map { it.data }

    suspend fun submitAssignment(
        assignmentPublicId: String,
        studentId: String,
        content: String? = null,
        attachmentMediaId: String? = null,
    ): ApiResult<AssignmentSubmissionDto> {
        return apiClient.submitAssignment(
            assignmentPublicId = assignmentPublicId,
            request = SubmitAssignmentRequest(
                student_id = studentId,
                content = content,
                attachment_media_id = attachmentMediaId,
            ),
        )
    }

    suspend fun gradeAssignmentSubmission(
        assignmentId: String,
        submissionId: String,
        score: Double,
        feedback: String?,
    ): ApiResult<AssignmentSubmissionDto> =
        apiClient.gradeAssignmentSubmission(assignmentId, submissionId, GradeSubmissionRequest(score, feedback))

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
                status = "draft",
            )
        ).map { BackendMapper.mapGrade(it) }
    }

    suspend fun updateGrade(
        gradeId: String,
        numericScore: Double? = null,
        letterGrade: String? = null,
        status: String? = null,
        reason: String? = null,
    ): ApiResult<GradeItem> {
        return apiClient.updateGrade(
            gradeId,
            UpdateGradeRequest(
                total_score = numericScore,
                numeric_score = numericScore,
                letter_grade = letterGrade,
                status = status,
                reason = reason,
            ),
        ).map { BackendMapper.mapGrade(it) }
    }

    suspend fun batchUpdateGrades(
        courseOfferingId: String?,
        gradeIds: List<String>?,
        status: String,
    ): ApiResult<BatchGradesResponse> =
        apiClient.batchUpdateGrades(BatchGradesRequest(courseOfferingId, gradeIds, status))

    suspend fun publishGrade(gradeId: String): ApiResult<GradeItem> =
        apiClient.publishGrade(gradeId).map { BackendMapper.mapGrade(it) }

    suspend fun createGradeAmendment(
        gradeId: String,
        proposedScore: Double,
        proposedLetter: String?,
        reason: String,
    ): ApiResult<Unit> = apiClient.createGradeAmendment(
        gradeId,
        CreateGradeAmendmentRequest(proposedScore, proposedLetter, reason),
    )

    suspend fun createAndPublishAnnouncement(
        title: String,
        body: String,
        priority: String,
        publishImmediately: Boolean = true,
        titleAr: String? = null,
        bodyAr: String? = null,
        scope: String? = null,
        courseOfferingId: String? = null,
    ): ApiResult<Announcement> {
        val created = apiClient.createAnnouncement(
            CreateAnnouncementRequest(
                title = title,
                body = body,
                priority = priority,
                title_ar = titleAr,
                body_ar = bodyAr,
                scope = scope,
                course_offering_id = courseOfferingId,
            )
        )
        if (created !is ApiResult.Success) return created.map { BackendMapper.mapAnnouncement(it) }
        val finalDto = if (publishImmediately) {
            val id = created.data.effectiveId.orEmpty()
            if (id.isNotBlank()) {
                (apiClient.publishAnnouncement(id) as? ApiResult.Success)?.data ?: created.data
            } else {
                created.data
            }
        } else {
            created.data
        }
        return ApiResult.Success(BackendMapper.mapAnnouncement(finalDto), created.statusCode, created.requestId)
    }

    suspend fun editAnnouncement(
        id: String,
        title: String?,
        body: String?,
        priority: String?,
        isPinned: Boolean? = null,
        titleAr: String? = null,
        bodyAr: String? = null,
        scope: String? = null,
        courseOfferingId: String? = null,
    ): ApiResult<Announcement> {
        return apiClient.editAnnouncement(
            id,
            UpdateAnnouncementRequest(
                title = title,
                body = body,
                priority = priority,
                is_pinned = isPinned,
                title_ar = titleAr,
                body_ar = bodyAr,
                scope = scope,
                course_offering_id = courseOfferingId,
            ),
        ).map { BackendMapper.mapAnnouncement(it) }
    }

    suspend fun deleteAnnouncement(id: String): ApiResult<Unit> = apiClient.deleteAnnouncement(id)

    suspend fun markAnnouncementRead(id: String): ApiResult<Unit> = apiClient.markAnnouncementRead(id)

    suspend fun togglePinAnnouncement(id: String): ApiResult<TogglePinResponseDto> =
        apiClient.togglePinAnnouncement(id)

    suspend fun createCommunityPost(
        content: String,
        groupId: String? = null,
        visibility: String = "public",
        mediaIds: List<String>? = null,
    ): ApiResult<SocialPost> {
        return apiClient.createCommunityPost(
            CreateCommunityPostRequest(
                content = content,
                group_id = groupId,
                visibility = visibility,
                media_ids = mediaIds?.takeIf { it.isNotEmpty() },
            )
        ).map { dto -> BackendMapper.mapCommunityPost(dto) }
    }

    suspend fun togglePostLike(postId: String): ApiResult<LikeToggleResponse> =
        apiClient.togglePostLike(postId)

    suspend fun togglePostSave(postId: String): ApiResult<SavePostResponse> =
        apiClient.togglePostSave(postId)

    suspend fun getPostComments(postId: String, usersById: Map<String, User> = emptyMap()): ApiResult<List<PostComment>> =
        apiClient.getPostComments(postId).map { page ->
            page.data.map { BackendMapper.mapPostComment(it, usersById) }
        }

    suspend fun addPostComment(postId: String, body: String, usersById: Map<String, User> = emptyMap()): ApiResult<PostComment> =
        apiClient.addPostComment(postId, body).map { BackendMapper.mapPostComment(it, usersById) }

    suspend fun deleteSocialPost(postId: String): ApiResult<Unit> = apiClient.deleteSocialPost(postId)

    suspend fun createCommunityGroup(name: String, isPrivate: Boolean = false): ApiResult<StudentGroup> =
        apiClient.createCommunityGroup(CreateSocialGroupRequest(name, isPrivate))
            .map { BackendMapper.mapStudentGroup(it, setOf(it.id)) }

    suspend fun joinCommunityGroup(groupId: String): ApiResult<GroupMembershipResponse> =
        apiClient.joinCommunityGroup(groupId)

    suspend fun leaveCommunityGroup(groupId: String): ApiResult<GroupMembershipResponse> =
        apiClient.leaveCommunityGroup(groupId)

    suspend fun borrowBook(bookId: String): ApiResult<LibraryLoanDto> =
        apiClient.createLibraryLoan(CreateLibraryLoanRequest(book_id = bookId))

    suspend fun returnBook(loanId: String): ApiResult<Unit> = apiClient.returnBook(loanId)

    suspend fun reserveBook(bookId: String): ApiResult<LibraryReservationDto> =
        apiClient.reserveBook(bookId)

    suspend fun cancelReservation(reservationId: String): ApiResult<Unit> =
        apiClient.cancelReservation(reservationId)

    suspend fun createPaymentIntent(
        assessmentId: String,
        provider: String = "stripe",
        amount: Double? = null,
        currency: String? = null,
    ): ApiResult<PaymentIntentDto> {
        return apiClient.createPaymentIntent(
            CreatePaymentIntentRequest(
                assessment_id = assessmentId,
                provider = provider,
                amount = amount,
                currency = currency,
            )
        )
    }

    suspend fun requestRefund(transactionId: String, amount: Double?, reason: String): ApiResult<Unit> =
        apiClient.requestRefund(RefundRequest(transactionId, amount, reason))

    suspend fun uploadMediaToR2(
        filename: String,
        mimeType: String,
        bytes: ByteArray,
        category: String,
    ): ApiResult<MediaConfirmResponse> {
        val allowedCategories = setOf(
            "users", "avatars", "profile", "courses", "assignments",
            "assignment_submission", "announcements", "events",
            "administrative-documents", "community", "support", "general"
        )
        val rawCat = category.trim().lowercase()
        val normalizedCategory = when {
            rawCat in allowedCategories -> rawCat
            rawCat == "assignment" -> "assignments"
            rawCat == "avatar" || rawCat == "profile_avatar" -> "avatars"
            rawCat == "materials" -> "courses"
            rawCat == "chat" -> "general"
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

    suspend fun getMediaDownloadUrl(mediaId: String): ApiResult<String> {
        val getRes = apiClient.getMediaDownloadUrl(mediaId).map { it.download_url }
        if (getRes is ApiResult.Success && getRes.data.isNotBlank()) return getRes
        return apiClient.getMediaDownloadUrlPost(mediaId).map { it.download_url }
    }

    suspend fun getCommunityPostsMapped(
        usersById: Map<String, User>,
        savedPostIds: Set<String>,
    ): ApiResult<List<SocialPost>> = apiClient.getCommunityPosts(perPage = 50).map { page ->
        page.data.map { BackendMapper.mapCommunityPost(it, usersById, savedPostIds) }
    }

    suspend fun getPersonalDetails(): ApiResult<StudentPersonalDetailsDto?> =
        apiClient.getPersonalDetails()

    suspend fun upsertPersonalDetails(
        request: UpsertStudentPersonalDetailsRequest,
    ): ApiResult<StudentPersonalDetailsDto?> =
        apiClient.upsertPersonalDetails(request)

    suspend fun getConversations(
        currentUser: User? = null,
        usersById: Map<String, User> = emptyMap(),
    ): ApiResult<List<ChatConversation>> {
        return apiClient.getConversations().map { page ->
            page.data.map { dto ->
                BackendMapper.mapConversation(dto, usersById, currentUser?.id)
            }
        }
    }

    suspend fun getConversationMessages(
        conversationId: String,
        currentUser: User? = null,
        usersById: Map<String, User> = emptyMap(),
    ): ApiResult<List<ChatMessage>> {
        return apiClient.getConversationMessages(conversationId).map { page ->
            page.data
                .asReversed()
                .map { dto ->
                    BackendMapper.mapChatMessage(dto, conversationId, currentUser, usersById)
                }
                .sortedWith(compareBy<ChatMessage>({ it.timestamp }, { it.id }))
        }
    }

    suspend fun sendConversationMessage(
        conversationId: String,
        body: String?,
        mediaIds: List<String>? = null,
        replyToMessageId: String? = null,
        clientMessageId: String? = null,
        currentUser: User? = null,
    ): ApiResult<ChatMessage> {
        val messageType = if (!mediaIds.isNullOrEmpty()) "media" else "text"
        return apiClient.sendConversationMessage(
            conversationId = conversationId,
            request = SendMessageRequest(
                body = body,
                client_message_id = clientMessageId,
                message_type = messageType,
                media_ids = mediaIds?.takeIf { it.isNotEmpty() },
                reply_to_message_id = replyToMessageId,
            ),
        ).map { dto ->
            BackendMapper.mapChatMessage(dto, conversationId, currentUser)
        }
    }

    suspend fun createDirectConversation(
        recipientId: String,
        usersById: Map<String, User>,
        currentUserId: String? = null,
    ): ApiResult<ChatConversation> {
        return apiClient.createConversation(
            CreateConversationRequest(type = "direct", recipient_id = recipientId)
        ).map { BackendMapper.mapConversation(it, usersById, currentUserId) }
    }

    suspend fun createGroupConversation(
        title: String,
        memberIds: List<String>,
        usersById: Map<String, User>,
        currentUserId: String? = null,
    ): ApiResult<ChatConversation> {
        return apiClient.createConversation(
            CreateConversationRequest(type = "group", title = title, member_ids = memberIds)
        ).map { BackendMapper.mapConversation(it, usersById, currentUserId) }
    }

    suspend fun editMessage(messageId: String, body: String, conversationId: String, currentUser: User?): ApiResult<ChatMessage> =
        apiClient.editMessage(messageId, body).map {
            BackendMapper.mapChatMessage(it, conversationId, currentUser)
        }

    suspend fun deleteMessage(messageId: String): ApiResult<Unit> = apiClient.deleteMessage(messageId)

    suspend fun addMessageReaction(messageId: String, emoji: String): ApiResult<Unit> =
        apiClient.addMessageReaction(messageId, emoji)

    suspend fun removeMessageReaction(messageId: String, reactionCode: String): ApiResult<Unit> =
        apiClient.removeMessageReaction(messageId, reactionCode)

    suspend fun markConversationRead(conversationId: String, lastMessageId: String? = null): ApiResult<Unit> =
        apiClient.markConversationRead(conversationId, lastMessageId)

    suspend fun blockUser(userId: String): ApiResult<Unit> = apiClient.blockUser(userId)

    suspend fun unblockUser(userId: String): ApiResult<Unit> = apiClient.unblockUser(userId)

    suspend fun reportContent(
        targetType: String,
        targetId: String,
        reason: String,
        details: String? = null,
    ): ApiResult<Unit> = apiClient.reportContent(
        StoreContentReportRequest(targetType, targetId, reason, details)
    )

    suspend fun getSupportTicketDetail(
        ticketId: String,
        usersById: Map<String, User> = emptyMap(),
        currentUser: User? = null,
    ): ApiResult<SupportTicket> = apiClient.getSupportTicketDetail(ticketId).map {
        BackendMapper.mapSupportTicketDetail(it, usersById, currentUser)
    }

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

    suspend fun replySupportTicket(ticketId: String, body: String): ApiResult<SupportTicketMessageDto> =
        apiClient.replySupportTicket(ticketId, body)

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

    suspend fun createServiceRequest(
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
        ).map { dto -> BackendMapper.mapServiceRequest(dto, currentUser) }
    }

    suspend fun updateServiceRequest(
        requestId: String,
        notes: String?,
        currentUser: User? = null,
        payload: JsonObject? = null,
    ): ApiResult<AdminRequest> {
        return apiClient.updateServiceRequest(
            requestId,
            UpdateServiceRequestBody(payload = payload, notes = notes),
        ).map { dto -> BackendMapper.mapServiceRequest(dto, currentUser) }
    }

    suspend fun uploadServiceRequestDocument(requestId: String, mediaFileId: String): ApiResult<Unit> =
        apiClient.uploadServiceRequestDocument(requestId, mediaFileId)

    suspend fun createUser(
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
        ).map { BackendMapper.mapDirectoryUser(it) }
    }

    suspend fun assignUserRole(userId: String, roleSlug: String, institutionId: Int? = null): ApiResult<User> =
        apiClient.assignUserRole(userId, AssignUserRoleRequest(roleSlug, institutionId))
            .map { BackendMapper.mapDirectoryUser(it) }

    suspend fun toggleUserActive(userId: String, active: Boolean): ApiResult<User> =
        apiClient.updateUser(userId, UpdateUserRequest(status = if (active) "active" else "inactive"))
            .map { BackendMapper.mapDirectoryUser(it) }

    suspend fun deleteUser(userId: String): ApiResult<Unit> = apiClient.deleteUser(userId)

    suspend fun createFaculty(institutionId: String, name: String, code: String): ApiResult<FacultyItem> =
        apiClient.createFaculty(CreateFacultyRequest(institution_id = institutionId, name = name, code = code))
            .map { BackendMapper.mapFaculty(it) }

    suspend fun deleteFaculty(facultyId: String): ApiResult<Unit> = apiClient.deleteFaculty(facultyId)

    suspend fun createDepartment(
        institutionId: String,
        facultyId: String,
        name: String,
        code: String,
    ): ApiResult<DepartmentItem> = apiClient.createDepartment(
        CreateDepartmentRequest(institution_id = institutionId, faculty_id = facultyId, name = name, code = code)
    ).map { BackendMapper.mapDepartment(it) }

    suspend fun deleteDepartment(departmentId: String): ApiResult<Unit> =
        apiClient.deleteDepartment(departmentId)

    suspend fun createCourse(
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
    ).map { BackendMapper.mapCourse(it) }

    suspend fun deleteCourse(courseId: String): ApiResult<Unit> = apiClient.deleteCourse(courseId)

    suspend fun search(query: String, type: String = "all", limit: Int = 20): ApiResult<SearchResponseData> =
        apiClient.search(query, type, limit)

    suspend fun updateSystemSetting(key: String, value: JsonElement, isPublic: Boolean? = null): ApiResult<SystemSettingItem> =
        apiClient.updateSystemSetting(key, UpdateSystemSettingRequest(value = value, is_public = isPublic))
            .map { BackendMapper.mapSystemSetting(it) }

    suspend fun createAuditLog(
        action: String,
        subjectType: String? = null,
        subjectId: String? = null,
        metadata: JsonObject? = null,
    ): ApiResult<Unit> = apiClient.createAuditLog(CreateAuditLogRequest(action, subjectType, subjectId, metadata))

    suspend fun registerDevice(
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

    // -----------------------------------------------------------------------
    // Initial Parallel Snapshot Hydration (Modularized into 3 SRP Bundles)
    // -----------------------------------------------------------------------

    private suspend fun <T> fetchAllPages(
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

    private fun <T> extractWarning(label: String, res: ApiResult<T>, warnings: MutableList<String>): T? = when (res) {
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

    private data class AcademicRawBundle(
        val delta: DeltaSyncResponseData?,
        val dashboard: RoleDashboardDto?,
        val courses: List<CourseDto>,
        val offerings: List<CourseOfferingDto>,
        val enrollments: List<EnrollmentDto>,
        val grades: List<GradeDto>,
        val classSessions: List<ClassSessionDto>,
        val examSessions: List<ExamSessionDto>,
        val attendance: List<AttendanceRecordDto>,
        val assignments: List<AssignmentDto>,
    )

    private data class CommunityRawBundle(
        val announcements: List<AnnouncementDto>,
        val events: List<EventDto>,
        val books: List<LibraryBookDto>,
        val reservations: List<LibraryReservationDto>,
        val loanHistory: List<LibraryLoanDto>,
        val posts: List<CommunityPostDto>,
        val savedPosts: List<CommunityPostDto>,
        val groups: List<SocialGroupDto>,
        val clubs: List<SocialGroupDto>,
        val notifications: List<NotificationDto>,
        val notificationPrefs: List<NotificationPreferenceRowDto>,
        val finance: List<FinanceAssessmentDto>,
        val financeTx: List<PaymentTransactionDto>,
    )

    private data class ServicesOrgRawBundle(
        val users: List<DirectoryUserDto>,
        val rolesMatrix: List<RoleMatrixDto>,
        val tickets: List<SupportTicketDto>,
        val complaints: List<ComplaintDto>,
        val serviceCatalogue: List<ServiceCatalogueDto>,
        val requests: List<ServiceRequestDto>,
        val faqs: List<FaqDto>,
        val conversations: List<ConversationDto>,
        val blockedUsers: List<UserBlockDto>,
        val faculties: List<FacultyDto>,
        val departments: List<DepartmentDto>,
        val rooms: List<RoomDto>,
        val programs: List<ProgramDto>,
        val terms: List<TermDto>,
        val devices: List<DeviceDto>,
        val authSessions: List<AuthSessionDto>,
        val auditLogs: List<AuditLogDto>,
        val analytics: AnalyticsDto?,
        val settings: List<SystemSettingDto>,
    )

    private data class RoleFetchPlan(
        val syncDelta: Boolean,
        val coursesAndOfferings: Boolean,
        val enrollments: Boolean,
        val grades: Boolean,
        val timetableAndExams: Boolean,
        val attendance: Boolean,
        val assignments: Boolean,
        val materials: Boolean,
        val eventsAndCommunity: Boolean,
        val library: Boolean,
        val finance: Boolean,
        val serviceCatalogueAndFaqs: Boolean,
        val roomsAndTerms: Boolean,
        val facultiesAndDepartments: Boolean,
        val programs: Boolean,
        val directoryUsers: Boolean,
        val adminAnalytics: Boolean,
    ) {
        companion object {
            fun forRole(role: UserRole): RoleFetchPlan {
                val isStudent = role == UserRole.STUDENT
                val isAdmin = role == UserRole.ADMIN
                val isAcademicRole = isStudent ||
                    role == UserRole.TEACHING_ASSISTANT ||
                    role == UserRole.STAFF_DEPT_HEAD ||
                    role == UserRole.STAFF_ACADEMIC_AFFAIRS ||
                    isAdmin
                val needsGrades = isStudent || role.canManageGrades || role.canApproveGrades || role.canPublishGrades
                return RoleFetchPlan(
                    syncDelta = true,
                    coursesAndOfferings = isAcademicRole,
                    enrollments = isStudent || role.canManageGrades || role.canApproveGrades || role.canPublishGrades,
                    grades = needsGrades,
                    timetableAndExams = isAcademicRole,
                    attendance = isStudent || role.canManageGrades || role.canApproveGrades || isAdmin,
                    assignments = isAcademicRole,
                    materials = isStudent || role == UserRole.TEACHING_ASSISTANT,
                    eventsAndCommunity = true,
                    library = true,
                    finance = isStudent || role == UserRole.STAFF_ACADEMIC_AFFAIRS || isAdmin,
                    serviceCatalogueAndFaqs = true,
                    roomsAndTerms = true,
                    facultiesAndDepartments = true,
                    programs = isStudent || role == UserRole.STAFF_ACADEMIC_AFFAIRS || role == UserRole.STAFF_DEPT_HEAD || isAdmin,
                    directoryUsers = !isStudent,
                    adminAnalytics = isAdmin,
                )
            }
        }
    }

    private suspend fun fetchAcademicRaw(
        gate: Semaphore,
        dashboardPath: String,
        plan: RoleFetchPlan,
        warnings: MutableList<String>,
    ): AcademicRawBundle = coroutineScope {
        val deltaD = if (plan.syncDelta) async { gate.withPermit { apiClient.syncDelta(tokenStorage.getLastSyncTimestamp()) } } else null
        val dashD = async { gate.withPermit { apiClient.getDashboard(dashboardPath) } }
        val coursesD = if (plan.coursesAndOfferings || plan.grades) {
            async { fetchAllPages(gate, maxPages = 3) { p -> apiClient.getCourses(page = p, perPage = 100) } }
        } else null
        val offeringsD = if (plan.coursesAndOfferings || plan.grades) {
            async { fetchAllPages(gate, maxPages = 3) { p -> apiClient.getOfferings(page = p, perPage = 100) } }
        } else null
        val enrollD = if (plan.enrollments) {
            async { fetchAllPages(gate, maxPages = 6) { p -> apiClient.getEnrollments(page = p, perPage = 100) } }
        } else null
        val gradesD = if (plan.grades) async { gate.withPermit { apiClient.getGrades(perPage = 100) } } else null
        val clsD = if (plan.timetableAndExams) {
            async { fetchAllPages(gate, maxPages = 4) { p -> apiClient.getClassSessions(page = p, perPage = 100) } }
        } else null
        val examD = if (plan.timetableAndExams) {
            async { fetchAllPages(gate, maxPages = 4) { p -> apiClient.getExamSessions(page = p, perPage = 100) } }
        } else null
        val attD = if (plan.attendance) async { gate.withPermit { apiClient.getAttendance(perPage = 100) } } else null
        val asgD = if (plan.assignments) async { gate.withPermit { apiClient.getAssignments(perPage = 100) } } else null

        val delta = deltaD?.let { extractWarning("/sync/delta", it.await(), warnings) }
        delta?.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
        AcademicRawBundle(
            delta = delta,
            dashboard = extractWarning(dashboardPath, dashD.await(), warnings),
            courses = coursesD?.let { extractWarning("/courses", it.await(), warnings)?.data }.orEmpty(),
            offerings = offeringsD?.let { extractWarning("/offerings", it.await(), warnings)?.data }.orEmpty(),
            enrollments = enrollD?.let { extractWarning("/enrollments", it.await(), warnings)?.data }.orEmpty(),
            grades = gradesD?.let { extractWarning("/grades", it.await(), warnings)?.data }.orEmpty(),
            classSessions = clsD?.let { extractWarning("/class-sessions", it.await(), warnings)?.data }.orEmpty(),
            examSessions = examD?.let { extractWarning("/exam-sessions", it.await(), warnings)?.data }.orEmpty(),
            attendance = attD?.let { extractWarning("/attendance", it.await(), warnings)?.data }.orEmpty(),
            assignments = asgD?.let { extractWarning("/assignments", it.await(), warnings)?.data }.orEmpty(),
        )
    }

    private suspend fun fetchCommunityRaw(
        gate: Semaphore,
        plan: RoleFetchPlan,
        warnings: MutableList<String>,
    ): CommunityRawBundle = coroutineScope {
        val annD = async { gate.withPermit { apiClient.getAnnouncements(perPage = 50) } }
        val notifD = async { gate.withPermit { apiClient.getNotifications(perPage = 50) } }
        val evtD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getEvents(perPage = 50) } } else null
        val booksD = if (plan.library) async { gate.withPermit { apiClient.getLibraryBooks(perPage = 50) } } else null
        val resD = if (plan.library) async { gate.withPermit { apiClient.getLibraryReservations(perPage = 50) } } else null
        val histD = if (plan.library) async { gate.withPermit { apiClient.getLibraryHistory(perPage = 50) } } else null
        val postsD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getCommunityPosts(perPage = 50) } } else null
        val savedD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getSavedPosts(perPage = 50) } } else null
        val grpD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getCommunityGroups(perPage = 50) } } else null
        val clubD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getCommunityClubs(perPage = 50) } } else null
        val prefD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getNotificationPreferences() } } else null
        val finD = if (plan.finance) async { gate.withPermit { apiClient.getFinanceAssessments(perPage = 50) } } else null
        val finTxD = if (plan.finance) async { gate.withPermit { apiClient.getFinanceTransactions(perPage = 50) } } else null

        CommunityRawBundle(
            announcements = extractWarning("/announcements", annD.await(), warnings)?.data.orEmpty(),
            events = evtD?.let { extractWarning("/events", it.await(), warnings)?.data }.orEmpty(),
            books = booksD?.let { extractWarning("/library/books", it.await(), warnings)?.data }.orEmpty(),
            reservations = resD?.let { extractWarning("/library/reservations", it.await(), warnings)?.data }.orEmpty(),
            loanHistory = histD?.let { extractWarning("/library/history", it.await(), warnings)?.data }.orEmpty(),
            posts = postsD?.let { extractWarning("/community/posts", it.await(), warnings)?.data }.orEmpty(),
            savedPosts = savedD?.let { extractWarning("/community/saved", it.await(), warnings)?.data }.orEmpty(),
            groups = grpD?.let { extractWarning("/community/groups", it.await(), warnings)?.data }.orEmpty(),
            clubs = clubD?.let { extractWarning("/community/clubs", it.await(), warnings)?.data }.orEmpty(),
            notifications = extractWarning("/notifications", notifD.await(), warnings)?.data.orEmpty(),
            notificationPrefs = prefD?.let { extractWarning("/notifications/preferences", it.await(), warnings) }.orEmpty(),
            finance = finD?.let { extractWarning("/finance/assessments", it.await(), warnings)?.data }.orEmpty(),
            financeTx = finTxD?.let { extractWarning("/finance/transactions", it.await(), warnings)?.data }.orEmpty(),
        )
    }

    private suspend fun fetchServicesOrgRaw(
        gate: Semaphore,
        plan: RoleFetchPlan,
        warnings: MutableList<String>,
    ): ServicesOrgRawBundle = coroutineScope {
        val usersD = if (plan.directoryUsers) async { gate.withPermit { apiClient.getUsers(perPage = 100) } } else null
        val tktD = async { gate.withPermit { apiClient.getSupportTickets(perPage = 50) } }
        val cmpD = async { gate.withPermit { apiClient.getComplaints(perPage = 50) } }
        val catD = if (plan.serviceCatalogueAndFaqs) async { gate.withPermit { apiClient.getServiceCatalogue() } } else null
        val reqD = async { gate.withPermit { apiClient.getServiceRequests(perPage = 50) } }
        val faqD = if (plan.serviceCatalogueAndFaqs) async { gate.withPermit { apiClient.getFaqs() } } else null
        val convD = async { gate.withPermit { apiClient.getConversations(perPage = 50) } }
        val blkD = async { gate.withPermit { apiClient.getBlockedUsers() } }
        val facD = if (plan.facultiesAndDepartments) async { gate.withPermit { apiClient.getFaculties(perPage = 50) } } else null
        val depD = if (plan.facultiesAndDepartments) async { gate.withPermit { apiClient.getDepartments(perPage = 50) } } else null
        val roomD = if (plan.roomsAndTerms) async { fetchAllPages(gate, maxPages = 3) { p -> apiClient.getRooms(page = p, perPage = 100) } } else null
        val prgD = if (plan.programs) async { gate.withPermit { apiClient.getPrograms(perPage = 50) } } else null
        val trmD = if (plan.roomsAndTerms) async { gate.withPermit { apiClient.getTerms(perPage = 50) } } else null
        val devD = async { gate.withPermit { apiClient.getDevices() } }
        val sesD = async { gate.withPermit { apiClient.getSessions() } }
        val anaD = if (plan.adminAnalytics) async { gate.withPermit { apiClient.getAnalytics() } } else null

        ServicesOrgRawBundle(
            users = usersD?.let { extractWarning("/users", it.await(), warnings)?.data }.orEmpty(),
            rolesMatrix = emptyList(),
            tickets = extractWarning("/support-tickets", tktD.await(), warnings)?.data.orEmpty(),
            complaints = extractWarning("/complaints", cmpD.await(), warnings)?.data.orEmpty(),
            serviceCatalogue = catD?.let { extractWarning("/service-catalogue", it.await(), warnings) }.orEmpty(),
            requests = extractWarning("/service-requests", reqD.await(), warnings)?.data.orEmpty(),
            faqs = faqD?.let { extractWarning("/faqs", it.await(), warnings) }.orEmpty(),
            conversations = extractWarning("/conversations", convD.await(), warnings)?.data.orEmpty(),
            blockedUsers = extractWarning("/me/blocks", blkD.await(), warnings).orEmpty(),
            faculties = facD?.let { extractWarning("/faculties", it.await(), warnings)?.data }.orEmpty(),
            departments = depD?.let { extractWarning("/departments", it.await(), warnings)?.data }.orEmpty(),
            rooms = roomD?.let { extractWarning("/rooms", it.await(), warnings)?.data }.orEmpty(),
            programs = prgD?.let { extractWarning("/programs", it.await(), warnings)?.data }.orEmpty(),
            terms = trmD?.let { extractWarning("/terms", it.await(), warnings)?.data }.orEmpty(),
            devices = extractWarning("/devices", devD.await(), warnings).orEmpty(),
            authSessions = extractWarning("/auth/sessions", sesD.await(), warnings).orEmpty(),
            auditLogs = emptyList(),
            analytics = anaD?.let { extractWarning("/analytics", it.await(), warnings) },
            settings = emptyList(),
        )
    }

    private suspend fun fetchInitialSnapshot(
        user: User,
        institutionId: String,
        institutionName: String,
        currentDeviceUuid: String?,
        currentDeviceName: String? = null,
        privacySettingsJson: JsonObject? = null,
    ): SyncHydrationResult = coroutineScope {
        val dashboardPath = when {
            user.role == UserRole.ADMIN -> "/admin/dashboard"
            user.role == UserRole.TEACHING_ASSISTANT -> "/instructor/dashboard"
            user.role.isStaff -> "/staff/dashboard"
            else -> "/me/dashboard"
        }
        val plan = RoleFetchPlan.forRole(user.role)
        val hydrationGate = Semaphore(permits = 4)
        val warnings = mutableListOf<String>()

        val acadDeferred = async { fetchAcademicRaw(hydrationGate, dashboardPath, plan, warnings) }
        val commDeferred = async { fetchCommunityRaw(hydrationGate, plan, warnings) }
        val svcDeferred = async { fetchServicesOrgRaw(hydrationGate, plan, warnings) }

        val acad = acadDeferred.await()
        val comm = commDeferred.await()
        val svc = svcDeferred.await()

        // Real FCM push token registration is performed exclusively via SguPushTokenManager
        // using FirebaseMessaging.getInstance().token -> POST /devices/register.
        val effectiveDeviceDtos = svc.devices

        val materialList = if (!plan.materials) emptyList() else acad.courses.take(10).map { cDto ->
            async {
                hydrationGate.withPermit {
                    cDto.effectiveId to extractWarning(
                        "/courses/${cDto.effectiveId}/materials",
                        apiClient.getCourseMaterials(cDto.effectiveId),
                        warnings,
                    ).orEmpty()
                }
            }
        }.awaitAll().flatMap { (courseId, mats) ->
            mats.map { BackendMapper.mapCourseMaterial(it, courseId) }
        }

        val resolvedInstitutionNumericId = acad.dashboard?.institution_id?.takeIf { it.isNotBlank() }
            ?: svc.faculties.firstNotNullOfOrNull { it.institution_id?.takeIf { s -> s.isNotBlank() } }
            ?: svc.departments.firstNotNullOfOrNull { it.institution_id?.takeIf { s -> s.isNotBlank() } }
            ?: acad.courses.firstNotNullOfOrNull { it.institution_id?.takeIf { s -> s.isNotBlank() } }
            ?: acad.offerings.firstNotNullOfOrNull { it.institution_id?.takeIf { s -> s.isNotBlank() } }
            ?: acad.enrollments.firstNotNullOfOrNull { it.institution_id?.takeIf { s -> s.isNotBlank() } }
            ?: ""

        val deltaStudentId = acad.delta?.entities?.enrollments
            ?.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
        val resolvedStudentNumericId = deltaStudentId
            ?: comm.finance.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
            ?: acad.enrollments.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
            ?: acad.grades.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
            ?: acad.attendance.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
            ?: ""

        val studentFilteredGrades = if (user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank()) {
            extractWarning(
                "/grades?student_id=$resolvedStudentNumericId",
                hydrationGate.withPermit {
                    apiClient.getGrades(page = 1, perPage = 100, studentId = resolvedStudentNumericId)
                },
                warnings,
            )?.data.orEmpty()
        } else {
            emptyList()
        }

        buildHydrationResult(
            user = user,
            institutionId = institutionId,
            institutionName = institutionName,
            currentDeviceUuid = currentDeviceUuid,
            privacySettingsJson = privacySettingsJson,
            resolvedInstitutionNumericId = resolvedInstitutionNumericId,
            resolvedStudentNumericId = resolvedStudentNumericId,
            acad = acad,
            comm = comm,
            svc = svc,
            effectiveDeviceDtos = effectiveDeviceDtos,
            materialList = materialList,
            studentFilteredGrades = studentFilteredGrades,
            warnings = warnings,
        )
    }

    private fun buildHydrationResult(
        user: User,
        institutionId: String,
        institutionName: String,
        currentDeviceUuid: String?,
        privacySettingsJson: JsonObject?,
        resolvedInstitutionNumericId: String,
        resolvedStudentNumericId: String,
        acad: AcademicRawBundle,
        comm: CommunityRawBundle,
        svc: ServicesOrgRawBundle,
        effectiveDeviceDtos: List<DeviceDto>,
        materialList: List<CourseMaterial>,
        studentFilteredGrades: List<GradeDto>,
        warnings: List<String>,
    ): SyncHydrationResult {
        val scopedEnrollmentDtos = if (user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank()) {
            acad.enrollments.filter { it.student_id == resolvedStudentNumericId }.ifEmpty { acad.enrollments }
        } else {
            acad.enrollments
        }
        val scopedGradeDtos = when {
            studentFilteredGrades.isNotEmpty() -> studentFilteredGrades
            user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank() ->
                acad.grades.filter { it.student_id == resolvedStudentNumericId }.ifEmpty { acad.grades }
            else -> acad.grades
        }
        val scopedAttendanceDtos = if (user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank()) {
            acad.attendance.filter { it.student_id == resolvedStudentNumericId }.ifEmpty { acad.attendance }
        } else {
            acad.attendance
        }

        val facultiesById = MapperUtils.buildIndexedMap(svc.faculties, { it.id })
        val departmentsById = MapperUtils.buildIndexedMap(svc.departments, { it.id })
        val termsById = MapperUtils.buildIndexedMap(svc.terms, { it.id })
        val roomsById = MapperUtils.buildIndexedMap(svc.rooms, { it.id })
        val serviceCatalogueById = MapperUtils.buildIndexedMap(svc.serviceCatalogue, { it.id })
        val currentTerm = svc.terms.firstOrNull { it.is_current } ?: svc.terms.firstOrNull()
        val primaryProgramCredits = svc.programs.firstOrNull()?.total_credits?.toInt() ?: 0

        val enrichedUser = user.copy(
            totalRequiredCredits = if (user.totalRequiredCredits == 0 && primaryProgramCredits > 0) primaryProgramCredits else user.totalRequiredCredits,
            institutionNumericId = resolvedInstitutionNumericId.ifBlank { user.institutionNumericId },
            studentNumericId = resolvedStudentNumericId.ifBlank { user.studentNumericId },
        )

        val directoryUsers = svc.users.map { BackendMapper.mapDirectoryUser(it, institutionName) }
        val hydratedUsers = BackendMapper.upsertById(directoryUsers, listOf(enrichedUser), prependNew = true) { it.id }
        val usersById = MapperUtils.buildIndexedMap(
            hydratedUsers,
            { it.id },
            { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
        )

        cachedLookups = ReferenceLookups(
            courses = acad.courses,
            offerings = acad.offerings,
            enrollments = scopedEnrollmentDtos,
            departments = svc.departments,
            terms = svc.terms,
            rooms = svc.rooms,
            serviceCatalogue = svc.serviceCatalogue,
            users = hydratedUsers,
        )

        val coursesById = MapperUtils.buildIndexedMap(acad.courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(acad.offerings, { it.id }, { it.effectiveId })
        val enrollmentsById = MapperUtils.buildIndexedMap(scopedEnrollmentDtos, { it.id }, { it.effectiveId })
        val booksById = MapperUtils.buildIndexedMap(comm.books, { it.id }, { it.effectiveId })
        val activeLoansByBookKey = comm.loanHistory
            .filter { !it.status.equals("returned", ignoreCase = true) }
            .associateBy { it.book?.effectiveId ?: it.book_id.orEmpty() }
        val activeReservationsByBookKey = comm.reservations
            .filter { it.status.equals("reserved", ignoreCase = true) }
            .associateBy { it.book_id.orEmpty() }

        val enrolledOfferingIds = scopedEnrollmentDtos
            .filter { !it.status.equals("dropped", ignoreCase = true) }
            .mapNotNull { it.course_offering_id }
            .toSet()

        val mappedGrades = scopedGradeDtos.map {
            BackendMapper.mapGrade(it, coursesById, offeringsById, enrollmentsById, enrichedUser, termsById, usersById)
        }
        val mappedStudentGradeRows = scopedGradeDtos.map {
            BackendMapper.mapStudentGradeRow(it, coursesById, offeringsById, enrollmentsById, enrichedUser, termsById, usersById)
        }
        val mappedEnrollments = scopedEnrollmentDtos.map {
            BackendMapper.mapEnrollment(it, coursesById, offeringsById, enrichedUser, termsById, usersById)
        }
        val sectionToOfferingId = buildMap {
            acad.enrollments.forEach { enr ->
                val sec = enr.course_section_id
                val off = enr.course_offering_id
                if (!sec.isNullOrBlank() && !off.isNullOrBlank()) put(sec, off)
            }
        }
        val mappedCourses = acad.courses.map { cDto ->
            BackendMapper.mapCourse(
                dto = cDto,
                offerings = acad.offerings,
                enrolledOfferingIds = enrolledOfferingIds,
                departmentsById = departmentsById,
                termsById = termsById,
                classSessions = acad.classSessions,
                sectionToOfferingId = sectionToOfferingId,
                currentTermId = currentTerm?.id,
            )
        }

        val gradePointsByGradeId = scopedGradeDtos.associate { it.effectiveId to it.grade_points }
        val publishedGrades = mappedGrades.filter { it.status == GradeStatus.PUBLISHED }
        val calculatedUserGpa = CampusRepository.calculateGpa(
            publishedGrades.map { grade ->
                val credits = mappedCourses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 3
                val points = gradePointsByGradeId[grade.id]?.takeIf { it > 0.0 }
                    ?: CampusRepository.letterToGradePoints(grade.letterGrade)
                credits to points
            }
        ).takeIf { it > 0.0 }
        val completedFromEnrollments = mappedEnrollments
            .filter { it.statusEn.equals("Completed", ignoreCase = true) }
            .sumOf { it.credits }
        val completedFromPublishedGrades = publishedGrades
            .filter { !it.letterGrade.equals("F", ignoreCase = true) }
            .sumOf { grade -> mappedCourses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 3 }
        val completedCredits = if (completedFromEnrollments > 0) completedFromEnrollments else completedFromPublishedGrades

        val mappedTranscript = publishedGrades.map { grade ->
            val credits = mappedCourses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 3
            val pts = gradePointsByGradeId[grade.id]?.takeIf { it > 0.0 }
                ?: CampusRepository.letterToGradePoints(grade.letterGrade)
            BackendMapper.mapTranscriptEntry(grade, credits, pts)
        }

        val activeStudentSectionIds = scopedEnrollmentDtos
            .filter { !it.status.equals("dropped", ignoreCase = true) }
            .mapNotNull { it.course_section_id?.takeIf { sid -> sid.isNotBlank() } }
            .toSet()
        val scopedClassSessions = if (user.role == UserRole.STUDENT && activeStudentSectionIds.isNotEmpty()) {
            acad.classSessions.filter { it.course_section_id in activeStudentSectionIds }.ifEmpty { acad.classSessions }
        } else {
            acad.classSessions
        }

        val finalUser = enrichedUser.copy(
            gpa = enrichedUser.gpa ?: calculatedUserGpa,
            completedCredits = if (enrichedUser.completedCredits > 0) enrichedUser.completedCredits else completedCredits,
        )

        val savedPostIdSet = comm.savedPosts.map { it.effectiveId }.toSet()
        val combinedSessions = BackendMapper.mergeActiveSessions(
            devices = effectiveDeviceDtos,
            authSessions = svc.authSessions,
            currentDeviceUuid = currentDeviceUuid,
        )

        val hydrated = CampusDataSnapshot(
            users = BackendMapper.upsertById(hydratedUsers, listOf(finalUser), prependNew = true) { it.id },
            activeSessions = combinedSessions,
            courses = mappedCourses,
            courseMaterials = materialList,
            enrollmentRecords = mappedEnrollments,
            grades = mappedGrades,
            transcriptEntries = mappedTranscript,
            studentGradeRows = mappedStudentGradeRows,
            announcements = comm.announcements.map { BackendMapper.mapAnnouncement(it, usersById) },
            campusEvents = comm.events.map { BackendMapper.mapEvent(it) },
            libraryBooks = comm.books.map { bookDto ->
                BackendMapper.mapLibraryBook(
                    dto = bookDto,
                    activeLoan = activeLoansByBookKey[bookDto.effectiveId] ?: activeLoansByBookKey[bookDto.id],
                    reservation = activeReservationsByBookKey[bookDto.effectiveId] ?: activeReservationsByBookKey[bookDto.id],
                )
            },
            libraryLoanHistory = comm.loanHistory.map { BackendMapper.mapLibraryLoanHistory(it, booksById) },
            socialPosts = comm.posts.map { BackendMapper.mapCommunityPost(it, usersById, savedPostIdSet) },
            savedPostIds = savedPostIdSet,
            studentGroups = comm.groups.map { BackendMapper.mapStudentGroup(it) },
            universityClubs = comm.clubs.map { BackendMapper.mapUniversityClub(it) },
            conversations = svc.conversations.map { BackendMapper.mapConversation(it, usersById, finalUser.id) },
            blockedUsers = svc.blockedUsers.map { BackendMapper.mapBlockedUser(it) },
            notifications = comm.notifications.map { BackendMapper.mapNotification(it) },
            timetable = scopedClassSessions.map { BackendMapper.mapTimetableEntry(it, coursesById, offeringsById, roomsById, sectionToOfferingId) },
            exams = acad.examSessions.map { BackendMapper.mapExamItem(it, coursesById, offeringsById, roomsById) },
            attendanceRecords = scopedAttendanceDtos.map {
                BackendMapper.mapAttendance(it, coursesById, offeringsById, enrollmentsById, finalUser, usersById)
            },
            assignments = acad.assignments.map { BackendMapper.mapAssignment(it, coursesById, offeringsById) },
            supportTickets = svc.tickets.map { BackendMapper.mapSupportTicket(it, finalUser) },
            complaints = svc.complaints.map { BackendMapper.mapComplaint(it) },
            universityServices = svc.serviceCatalogue.map { BackendMapper.mapServiceCatalogue(it) },
            adminRequests = svc.requests.map { BackendMapper.mapServiceRequest(it, finalUser, serviceCatalogueById, usersById) },
            faqs = svc.faqs.map { BackendMapper.mapFaq(it) },
            faculties = svc.faculties.map { BackendMapper.mapFaculty(it) },
            departments = svc.departments.map { BackendMapper.mapDepartment(it, facultiesById) },
            roomsAndBuildings = svc.rooms.map { BackendMapper.mapRoom(it) },
            rolePermissions = BackendMapper.mapRoleMatrix(svc.rolesMatrix),
            auditLogs = svc.auditLogs.map { BackendMapper.mapAuditLog(it) },
            analyticsSummary = svc.analytics?.let { BackendMapper.mapAnalytics(it) },
            systemSettings = svc.settings.map { BackendMapper.mapSystemSetting(it) },
            financeAssessments = comm.finance.map { it.toDomain() },
            paymentTransactions = comm.financeTx.map { BackendMapper.mapPaymentTransaction(it) },
            programs = svc.programs.map { it.toDomain() },
            terms = svc.terms.map { it.toDomain() },
            currentTermLabel = currentTerm?.name.orEmpty(),
            institutionId = institutionId,
            institutionName = institutionName,
            institutionNumericId = resolvedInstitutionNumericId,
            studentNumericId = resolvedStudentNumericId,
        )

        val finalSnapshot = if (acad.delta != null) {
            val merged = BackendMapper.mergeDeltaEntities(
                current = hydrated,
                delta = acad.delta.entities,
                coursesById = coursesById,
                offeringsById = offeringsById,
                currentUser = finalUser,
            )
            applyDeltaDeletions(merged, acad.delta.deletions as? JsonObject)
        } else {
            hydrated
        }

        return SyncHydrationResult(
            user = finalUser,
            snapshot = finalSnapshot,
            syncWarnings = warnings,
            privacySettings = BackendMapper.mapPrivacySettings(privacySettingsJson),
            notificationPreferences = BackendMapper.mapNotificationPreferences(comm.notificationPrefs),
        )
    }

    private fun applyDeltaDeletions(
        snapshot: CampusDataSnapshot,
        deletions: JsonObject?,
    ): CampusDataSnapshot {
        if (deletions == null || deletions.isEmpty()) return snapshot
        fun idsFor(key: String): Set<String> =
            (deletions[key] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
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

    // -----------------------------------------------------------------------
    // Newly Activated Backend Endpoints (Beta 20)
    // -----------------------------------------------------------------------

    suspend fun deleteNotification(notificationId: String): ApiResult<Unit> =
        apiClient.deleteNotification(notificationId).map { Unit }

    suspend fun updateServiceRequestStatus(
        requestId: String,
        status: String,
        staffNote: String? = null,
    ): ApiResult<ServiceRequestDto> =
        apiClient.updateServiceRequestStatus(requestId, status, staffNote)

    suspend fun updateComplaintStatus(
        complaintId: String,
        status: String,
        resolutionNote: String? = null,
    ): ApiResult<ComplaintDto> =
        apiClient.updateComplaintStatus(complaintId, status, resolutionNote)

    suspend fun updateSupportTicketStatus(
        ticketId: String,
        status: String,
    ): ApiResult<SupportTicketDto> =
        apiClient.updateSupportTicketStatus(ticketId, status)

    suspend fun rateSupportTicket(
        ticketId: String,
        rating: Int,
        feedback: String? = null,
    ): ApiResult<SupportTicketDto> =
        apiClient.rateSupportTicket(ticketId, rating, feedback)

    suspend fun voteFaqHelpful(
        faqId: String,
        isHelpful: Boolean = true,
    ): ApiResult<FaqHelpfulResponseDto> =
        apiClient.voteFaqHelpful(faqId, isHelpful)

    suspend fun createGroupPost(
        groupId: String,
        content: String,
    ): ApiResult<CommunityPostDto> =
        apiClient.createGroupPost(groupId, content)

    suspend fun updateRolePermissions(
        roleSlugOrId: String,
        permissionIds: List<String>,
    ): ApiResult<RoleMatrixDto> =
        apiClient.updateRolePermissions(roleSlugOrId, permissionIds)

    suspend fun getOfferingRoster(offeringId: String): ApiResult<List<CourseRosterEntryDto>> =
        apiClient.getOfferingRoster(offeringId)

    suspend fun getCourseSections(
        courseOfferingId: String? = null,
        courseId: String? = null,
    ): ApiResult<List<CourseSectionDto>> =
        apiClient.getCourseSections(courseOfferingId, courseId)

    suspend fun getUsersPage(
        page: Int,
        perPage: Int = 50,
    ): ApiResult<Pair<List<User>, Boolean>> {
        return apiClient.getUsers(page = page, perPage = perPage).map { res ->
            val current = res.meta?.current_page ?: page
            val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
            res.data.map { BackendMapper.mapDirectoryUser(it) } to (current < last)
        }
    }

    suspend fun getAnnouncementsPage(
        page: Int,
        perPage: Int = 25,
    ): ApiResult<Pair<List<Announcement>, Boolean>> {
        return apiClient.getAnnouncements(page = page, perPage = perPage).map { res ->
            val current = res.meta?.current_page ?: page
            val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
            res.data.map { BackendMapper.mapAnnouncement(it) } to (current < last)
        }
    }

    suspend fun getNotificationsPage(
        page: Int,
        perPage: Int = 20,
    ): ApiResult<PaginatedNotificationsPage> {
        return apiClient.getNotifications(page = page, perPage = perPage).map { res ->
            val current = res.meta?.current_page ?: page
            val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
            PaginatedNotificationsPage(
                items = res.data.map { BackendMapper.mapNotification(it) },
                currentPage = current,
                lastPage = last,
            )
        }
    }

    suspend fun registerPushDevice(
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

    suspend fun fetchAdminDashboardSummary(): ApiResult<Pair<AnalyticsSummary?, List<FacultyItem>>> = coroutineScope {
        val anaD = async { apiClient.getAnalytics() }
        val facD = async { apiClient.getFaculties(perPage = 50) }
        val anaRes = anaD.await()
        val facRes = facD.await()
        when {
            anaRes is ApiResult.Success -> {
                val faculties = (facRes as? ApiResult.Success)?.data?.data?.map { BackendMapper.mapFaculty(it) }.orEmpty()
                ApiResult.Success(BackendMapper.mapAnalytics(anaRes.data) to faculties)
            }
            anaRes is ApiResult.HttpError -> anaRes
            anaRes is ApiResult.NetworkError -> anaRes
            else -> ApiResult.NetworkError(IllegalStateException("Unable to load analytics"))
        }
    }

    suspend fun fetchAdminManageBundle(): Triple<List<User>, List<FacultyItem>, List<Announcement>> = coroutineScope {
        val usersD = async { apiClient.getUsers(page = 1, perPage = 50) }
        val facD = async { apiClient.getFaculties(perPage = 50) }
        val annD = async { apiClient.getAnnouncements(page = 1, perPage = 25) }
        val users = (usersD.await() as? ApiResult.Success)?.data?.data?.map { BackendMapper.mapDirectoryUser(it) }.orEmpty()
        val facs = (facD.await() as? ApiResult.Success)?.data?.data?.map { BackendMapper.mapFaculty(it) }.orEmpty()
        val anns = (annD.await() as? ApiResult.Success)?.data?.data?.map { BackendMapper.mapAnnouncement(it) }.orEmpty()
        Triple(users, facs, anns)
    }

    suspend fun fetchCoursesOnly(currentUser: User? = null): ApiResult<List<Course>> =
        fetchCourseRegistrationBundle(currentUser).map { it.first }

    suspend fun fetchCourseRegistrationBundle(
        currentUser: User? = null,
    ): ApiResult<Pair<List<Course>, List<EnrollmentRecord>>> = coroutineScope {
        val coursesD = async { apiClient.getCourses(page = 1, perPage = 100) }
        val offeringsD = async { apiClient.getOfferings(page = 1, perPage = 100) }
        val enrollmentsD = async { apiClient.getEnrollments(page = 1, perPage = 100) }
        val classSessionsD = async { apiClient.getClassSessions(page = 1, perPage = 100) }
        val departmentsD = async { apiClient.getDepartments(page = 1, perPage = 50) }
        val termsD = async { apiClient.getTerms(page = 1, perPage = 50) }

        val coursesRes = coursesD.await()
        if (coursesRes !is ApiResult.Success) {
            return@coroutineScope coursesRes.map { emptyList<Course>() to emptyList() }
        }

        val courses = coursesRes.data.data
        val offerings = (offeringsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.offerings
        val rawEnrollments = (enrollmentsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.enrollments
        val classSessions = (classSessionsD.await() as? ApiResult.Success)?.data?.data.orEmpty()
        val departments = (departmentsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.departments
        val terms = (termsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.terms

        val studentKeys = if (currentUser != null && currentUser.role == UserRole.STUDENT) {
            setOf(currentUser.id, currentUser.studentNumericId, currentUser.universityId)
                .filter { it.isNotBlank() }
                .toSet()
        } else {
            emptySet()
        }
        val scopedEnrollments = if (studentKeys.isNotEmpty()) {
            rawEnrollments.filter { dto ->
                val sid = dto.student_id
                sid.isNullOrBlank() || sid in studentKeys
            }
        } else {
            rawEnrollments
        }

        cachedLookups = cachedLookups.copy(
            courses = courses,
            offerings = offerings,
            enrollments = scopedEnrollments,
            departments = departments,
            terms = terms,
        )

        val coursesById = MapperUtils.buildIndexedMap(courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(offerings, { it.id }, { it.effectiveId })
        val departmentsById = MapperUtils.buildIndexedMap(departments, { it.id })
        val termsById = MapperUtils.buildIndexedMap(terms, { it.id })
        val currentTerm = terms.firstOrNull { it.is_current } ?: terms.firstOrNull()
        val sectionToOfferingId = buildMap {
            scopedEnrollments.forEach { enr ->
                val sec = enr.course_section_id
                val off = enr.course_offering_id
                if (!sec.isNullOrBlank() && !off.isNullOrBlank()) put(sec, off)
            }
        }
        val enrolledOfferingIds = scopedEnrollments
            .filter { !it.status.equals("dropped", ignoreCase = true) }
            .mapNotNull { it.course_offering_id }
            .toSet()

        val mappedCourses = courses.map { dto ->
            BackendMapper.mapCourse(
                dto = dto,
                offerings = offerings,
                enrolledOfferingIds = enrolledOfferingIds,
                departmentsById = departmentsById,
                termsById = termsById,
                classSessions = classSessions,
                sectionToOfferingId = sectionToOfferingId,
                currentTermId = currentTerm?.id,
            )
        }
        val mappedEnrollments = scopedEnrollments.map { dto ->
            BackendMapper.mapEnrollment(
                dto = dto,
                coursesById = coursesById,
                offeringsById = offeringsById,
                currentUser = currentUser,
                termsById = termsById,
            )
        }

        ApiResult.Success(mappedCourses to mappedEnrollments)
    }

    suspend fun fetchGradesOnly(currentUser: User): ApiResult<Pair<List<GradeItem>, List<StudentGradeRow>>> = coroutineScope {
        val studentFilterId = if (currentUser.role == UserRole.STUDENT) {
            currentUser.studentNumericId.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val gradesD = async { apiClient.getGrades(page = 1, perPage = 100, studentId = studentFilterId) }
        val coursesD = async { apiClient.getCourses(page = 1, perPage = 100) }
        val offeringsD = async { apiClient.getOfferings(page = 1, perPage = 100) }
        val enrollmentsD = async { apiClient.getEnrollments(page = 1, perPage = 100) }
        val termsD = async { apiClient.getTerms(page = 1, perPage = 50) }
        val usersD = if (currentUser.role != UserRole.STUDENT) {
            async { apiClient.getUsers(page = 1, perPage = 100) }
        } else null

        val gradesRes = gradesD.await()
        if (gradesRes !is ApiResult.Success) {
            return@coroutineScope gradesRes.map { emptyList<GradeItem>() to emptyList() }
        }

        val courses = (coursesD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.courses
        val offerings = (offeringsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.offerings
        val enrollments = (enrollmentsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.enrollments
        val terms = (termsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.terms
        val fetchedUsers = (usersD?.await() as? ApiResult.Success)?.data?.data?.map {
            BackendMapper.mapDirectoryUser(it)
        }
        val baseUsers = fetchedUsers ?: cachedLookups.users
        val mergedUsers = BackendMapper.upsertById(baseUsers, listOf(currentUser), prependNew = true) { it.id }

        cachedLookups = cachedLookups.copy(
            courses = courses,
            offerings = offerings,
            enrollments = enrollments,
            terms = terms,
            users = mergedUsers,
        )

        val coursesById = MapperUtils.buildIndexedMap(courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(offerings, { it.id }, { it.effectiveId })
        val enrollmentsById = MapperUtils.buildIndexedMap(enrollments, { it.id }, { it.effectiveId })
        val termsById = MapperUtils.buildIndexedMap(terms, { it.id })
        val usersById = MapperUtils.buildIndexedMap(
            mergedUsers,
            { it.id },
            { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
        )

        gradesRes.map { res ->
            val items = res.data.map { dto ->
                BackendMapper.mapGrade(dto, coursesById, offeringsById, enrollmentsById, currentUser, termsById, usersById)
            }
            val rows = res.data.map { dto ->
                BackendMapper.mapStudentGradeRow(dto, coursesById, offeringsById, enrollmentsById, currentUser, termsById, usersById)
            }
            items to rows
        }
    }

    suspend fun fetchTimetableOnly(): ApiResult<List<TimetableEntry>> = coroutineScope {
        val sessionsD = async { apiClient.getClassSessions(page = 1, perPage = 100) }
        val coursesD = async { apiClient.getCourses(page = 1, perPage = 100) }
        val offeringsD = async { apiClient.getOfferings(page = 1, perPage = 100) }
        val roomsD = async { apiClient.getRooms(page = 1, perPage = 100) }
        val enrollmentsD = async { apiClient.getEnrollments(page = 1, perPage = 100) }

        val sessionsRes = sessionsD.await()
        if (sessionsRes !is ApiResult.Success) {
            return@coroutineScope sessionsRes.map { emptyList() }
        }

        val courses = (coursesD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.courses
        val offerings = (offeringsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.offerings
        val rooms = (roomsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.rooms
        val enrollments = (enrollmentsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.enrollments

        cachedLookups = cachedLookups.copy(
            courses = courses,
            offerings = offerings,
            rooms = rooms,
            enrollments = enrollments,
        )

        val coursesById = MapperUtils.buildIndexedMap(courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(offerings, { it.id }, { it.effectiveId })
        val roomsById = MapperUtils.buildIndexedMap(rooms, { it.id })
        val sectionToOfferingId = buildMap {
            enrollments.forEach { enr ->
                val sec = enr.course_section_id
                val off = enr.course_offering_id
                if (!sec.isNullOrBlank() && !off.isNullOrBlank()) put(sec, off)
            }
        }

        sessionsRes.map { res ->
            res.data.map { dto ->
                BackendMapper.mapTimetableEntry(dto, coursesById, offeringsById, roomsById, sectionToOfferingId)
            }
        }
    }

    suspend fun fetchExamsOnly(): ApiResult<List<ExamItem>> = coroutineScope {
        val examsD = async { apiClient.getExamSessions(page = 1, perPage = 100) }
        val coursesD = async { apiClient.getCourses(page = 1, perPage = 100) }
        val offeringsD = async { apiClient.getOfferings(page = 1, perPage = 100) }
        val roomsD = async { apiClient.getRooms(page = 1, perPage = 100) }

        val examsRes = examsD.await()
        if (examsRes !is ApiResult.Success) {
            return@coroutineScope examsRes.map { emptyList() }
        }

        val courses = (coursesD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.courses
        val offerings = (offeringsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.offerings
        val rooms = (roomsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.rooms

        cachedLookups = cachedLookups.copy(
            courses = courses,
            offerings = offerings,
            rooms = rooms,
        )

        val coursesById = MapperUtils.buildIndexedMap(courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(offerings, { it.id }, { it.effectiveId })
        val roomsById = MapperUtils.buildIndexedMap(rooms, { it.id })

        examsRes.map { res ->
            res.data.map { dto ->
                BackendMapper.mapExamItem(dto, coursesById, offeringsById, roomsById)
            }
        }
    }

    suspend fun fetchAttendanceOnly(): ApiResult<List<AttendanceRecord>> = coroutineScope {
        val attD = async { apiClient.getAttendance(page = 1, perPage = 100) }
        val coursesD = async { apiClient.getCourses(page = 1, perPage = 100) }
        val offeringsD = async { apiClient.getOfferings(page = 1, perPage = 100) }
        val enrollmentsD = async { apiClient.getEnrollments(page = 1, perPage = 100) }

        val attRes = attD.await()
        if (attRes !is ApiResult.Success) {
            return@coroutineScope attRes.map { emptyList() }
        }

        val courses = (coursesD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.courses
        val offerings = (offeringsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.offerings
        val enrollments = (enrollmentsD.await() as? ApiResult.Success)?.data?.data ?: cachedLookups.enrollments

        cachedLookups = cachedLookups.copy(
            courses = courses,
            offerings = offerings,
            enrollments = enrollments,
        )

        val coursesById = MapperUtils.buildIndexedMap(courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(offerings, { it.id }, { it.effectiveId })
        val enrollmentsById = MapperUtils.buildIndexedMap(enrollments, { it.id }, { it.effectiveId })
        val usersById = MapperUtils.buildIndexedMap(
            cachedLookups.users,
            { it.id },
            { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
        )

        attRes.map { res ->
            res.data.map { dto ->
                BackendMapper.mapAttendance(dto, coursesById, offeringsById, enrollmentsById, usersById = usersById)
            }
        }
    }

    suspend fun fetchEventsOnly(currentUser: User): ApiResult<List<CampusEvent>> = coroutineScope {
        val allD = async { apiClient.getEvents(page = 1, perPage = 50) }
        val myD = async { apiClient.getMyEvents() }
        val registeredIds = (myD.await() as? ApiResult.Success)?.data?.mapNotNull { it.effectiveId }?.toSet().orEmpty()
        allD.await().map { res ->
            res.data.map { dto ->
                val ev = BackendMapper.mapEvent(dto)
                if (ev.id in registeredIds) ev.copy(isRegistered = true) else ev
            }
        }
    }

    suspend fun fetchLibraryBooksOnly(): ApiResult<List<LibraryBook>> = coroutineScope {
        val booksD = async { apiClient.getLibraryBooks(page = 1, perPage = 50) }
        val resD = async { apiClient.getLibraryReservations(page = 1, perPage = 50) }
        val reservationsByBook = (resD.await() as? ApiResult.Success)?.data?.data
            ?.mapNotNull { r -> r.book_id?.let { it to r } }?.toMap().orEmpty()
        booksD.await().map { page ->
            page.data.map { dto ->
                BackendMapper.mapLibraryBook(dto, reservation = reservationsByBook[dto.effectiveId])
            }
        }
    }

    suspend fun fetchServicesOnly(currentUser: User): ApiResult<Pair<List<UniversityService>, List<AdminRequest>>> = coroutineScope {
        val catD = async { apiClient.getServiceCatalogue() }
        val reqD = async { apiClient.getServiceRequests(page = 1, perPage = 50) }
        val catalogueDtos = (catD.await() as? ApiResult.Success)?.data ?: cachedLookups.serviceCatalogue
        cachedLookups = cachedLookups.copy(serviceCatalogue = catalogueDtos)
        val catalogueById = MapperUtils.buildIndexedMap(catalogueDtos, { it.id })
        val usersById = MapperUtils.buildIndexedMap(cachedLookups.users, { it.id })
        val services = catalogueDtos.map { BackendMapper.mapServiceCatalogue(it) }
        reqD.await().map { reqPage ->
            services to reqPage.data.map { BackendMapper.mapServiceRequest(it, currentUser, catalogueById, usersById) }
        }
    }

    suspend fun fetchSupportOnly(currentUser: User): ApiResult<Pair<List<SupportTicket>, List<ComplaintItem>>> = coroutineScope {
        val tktD = async { apiClient.getSupportTickets(page = 1, perPage = 50) }
        val cmpD = async { apiClient.getComplaints(page = 1, perPage = 50) }
        val complaints = (cmpD.await() as? ApiResult.Success)?.data?.data?.map { BackendMapper.mapComplaint(it) }.orEmpty()
        tktD.await().map { tktPage ->
            tktPage.data.map { BackendMapper.mapSupportTicket(it, currentUser) } to complaints
        }
    }

    suspend fun fetchSessionsOnly(currentDeviceUuid: String?): ApiResult<List<ActiveSession>> = coroutineScope {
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
            BackendMapper.mergeActiveSessions(
                devices = devices,
                authSessions = sessions,
                currentDeviceUuid = currentDeviceUuid,
            )
        )
    }


    data class StudentHomeSummary(
        val updatedUser: User?,
        val timetable: List<TimetableEntry>,
        val conversations: List<ChatConversation>,
        val notifications: List<NotificationItem>,
    )

    suspend fun fetchStudentHomeSummary(
        currentUser: User,
        usersById: Map<String, User>,
    ): ApiResult<StudentHomeSummary> = coroutineScope {
        val meD = async { apiClient.me() }
        val ttD = async { apiClient.getClassSessions(page = 1, perPage = 100) }
        val convD = async { apiClient.getConversations(page = 1, perPage = 50) }
        val notifD = async { apiClient.getNotifications(page = 1, perPage = 50) }

        val meRes = meD.await()
        val ttRes = ttD.await()
        val convRes = convD.await()
        val notifRes = notifD.await()

        val anySuccess = meRes is ApiResult.Success || ttRes is ApiResult.Success ||
            convRes is ApiResult.Success || notifRes is ApiResult.Success
        if (!anySuccess) {
            return@coroutineScope when {
                meRes is ApiResult.HttpError -> meRes
                meRes is ApiResult.NetworkError -> meRes
                else -> ApiResult.NetworkError(IllegalStateException("Unable to refresh student home"))
            }
        }

        val mappedUser = (meRes as? ApiResult.Success)?.data?.let { dto ->
            BackendMapper.mapUser(
                dto = dto,
                totalRequiredCredits = currentUser.totalRequiredCredits,
                institutionNumericId = currentUser.institutionNumericId,
                studentNumericId = currentUser.studentNumericId
            ).copy(avatarUrl = currentUser.avatarUrl, avatarLocalPath = currentUser.avatarLocalPath)
        }
        val lookups = cachedLookups
        val coursesById = MapperUtils.buildIndexedMap(lookups.courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(lookups.offerings, { it.id }, { it.effectiveId })
        val roomsById = MapperUtils.buildIndexedMap(lookups.rooms, { it.id })
        val sectionToOfferingId = buildMap {
            lookups.enrollments.forEach { enr ->
                val sec = enr.course_section_id
                val off = enr.course_offering_id
                if (!sec.isNullOrBlank() && !off.isNullOrBlank()) put(sec, off)
            }
        }
        val timetable = (ttRes as? ApiResult.Success)?.data?.data?.map {
            BackendMapper.mapTimetableEntry(it, coursesById, offeringsById, roomsById, sectionToOfferingId)
        }.orEmpty()
        val conversations = (convRes as? ApiResult.Success)?.data?.data?.map {
            BackendMapper.mapConversation(it, usersById, currentUser.id)
        }.orEmpty()
        val notifications = (notifRes as? ApiResult.Success)?.data?.data?.map {
            BackendMapper.mapNotification(it)
        }.orEmpty()

        ApiResult.Success(
            StudentHomeSummary(
                updatedUser = mappedUser,
                timetable = timetable,
                conversations = conversations,
                notifications = notifications
            )
        )
    }

}
