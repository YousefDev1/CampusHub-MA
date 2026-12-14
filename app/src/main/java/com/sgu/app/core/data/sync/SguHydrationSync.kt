package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.data.mapper.mapPaymentTransaction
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


internal data class AcademicRawBundle(
    val delta: DeltaSyncResponseData?,
    val dashboard: RoleDashboardDto?,
    val academicProfile: AcademicProfileDto?,
    val courses: List<CourseDto>,
    val offerings: List<CourseOfferingDto>,
    val enrollments: List<EnrollmentDto>,
    val grades: List<GradeDto>,
    val classSessions: List<ClassSessionDto>,
    val examSessions: List<ExamSessionDto>,
    val attendance: List<AttendanceRecordDto>,
    val attendanceExcuses: List<AttendanceExcuseDto>,
    val assignments: List<AssignmentDto>,
)

internal data class CommunityRawBundle(
    val announcements: List<AnnouncementDto>,
    val events: List<EventDto>,
    val books: List<LibraryBookDto>,
    val reservations: List<LibraryReservationDto>,
    val loanHistory: List<LibraryLoanDto>,
    val posts: List<CommunityPostDto>,
    val savedPosts: List<CommunityPostDto>,
    val notifications: List<NotificationDto>,
    val notificationPrefs: List<NotificationPreferenceRowDto>,
)

internal data class ServicesOrgRawBundle(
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
    val departmentContacts: List<DepartmentDto>,
    val rooms: List<RoomDto>,
    val programs: List<ProgramDto>,
    val terms: List<TermDto>,
    val devices: List<DeviceDto>,
    val authSessions: List<AuthSessionDto>,
    val auditLogs: List<AuditLogDto>,
    val analytics: AnalyticsDto?,
    val settings: List<SystemSettingDto>,
    val platformSettings: List<SystemSettingDto>,
    val financeAssessments: List<FinanceAssessmentDto>,
    val paymentTransactions: List<PaymentTransactionDto>,
)

internal data class RoleFetchPlan(
    val syncDelta: Boolean,
    val academicProfile: Boolean,
    val coursesAndOfferings: Boolean,
    val enrollments: Boolean,
    val grades: Boolean,
    val timetableAndExams: Boolean,
    val attendance: Boolean,
    val attendanceExcuses: Boolean,
    val assignments: Boolean,
    val materials: Boolean,
    val eventsAndCommunity: Boolean,
    val library: Boolean,
    val serviceCatalogueAndFaqs: Boolean,
    val roomsAndTerms: Boolean,
    val facultiesAndDepartments: Boolean,
    val programs: Boolean,
    val directoryUsers: Boolean,
    val adminAnalytics: Boolean,
    val finance: Boolean,
) {
    companion object {
        fun forRole(role: UserRole): RoleFetchPlan {
            val isStudent = role == UserRole.STUDENT
            val isAdmin = role == UserRole.ADMIN
            val isTa = role == UserRole.TEACHING_ASSISTANT
            val isAcademicRole = isStudent ||
                isTa ||
                role == UserRole.STAFF_DEPT_HEAD ||
                role == UserRole.STAFF_ACADEMIC_AFFAIRS ||
                isAdmin
            return RoleFetchPlan(
                syncDelta = true,
                academicProfile = isStudent,
                coursesAndOfferings = isAcademicRole,
                enrollments = isAcademicRole,
                grades = isAcademicRole,
                timetableAndExams = isAcademicRole,
                attendance = isStudent || isTa,
                attendanceExcuses = isStudent || isTa,
                assignments = isAcademicRole,
                materials = isStudent || isTa,
                eventsAndCommunity = true,
                library = true,
                serviceCatalogueAndFaqs = true,
                roomsAndTerms = true,
                facultiesAndDepartments = true,
                programs = isStudent || role == UserRole.STAFF_ACADEMIC_AFFAIRS || role == UserRole.STAFF_DEPT_HEAD || isAdmin,
                directoryUsers = !isStudent,
                adminAnalytics = isAdmin,
                finance = isStudent || role == UserRole.STAFF_FINANCE || isAdmin,
            )
        }
    }
}

internal suspend fun SguRemoteSyncService.fetchAcademicRaw(
    gate: Semaphore,
    dashboardPath: String,
    plan: RoleFetchPlan,
    studentIdHint: String?,
    warnings: MutableList<String>,
): AcademicRawBundle = coroutineScope {
    val deltaD = if (plan.syncDelta) async { gate.withPermit { apiClient.syncDelta(tokenStorage.getLastSyncTimestamp()) } } else null
    val dashD = async { gate.withPermit { apiClient.getDashboard(dashboardPath) } }
    val profileD = if (plan.academicProfile) async { gate.withPermit { apiClient.getAcademicProfile() } } else null
    val coursesD = if (plan.coursesAndOfferings || plan.grades) {
        async { fetchAllPages(gate, maxPages = 3) { p -> apiClient.getCourses(page = p, perPage = 100) } }
    } else null
    val offeringsD = if (plan.coursesAndOfferings || plan.grades) {
        async { fetchAllPages(gate, maxPages = 3) { p -> apiClient.getOfferings(page = p, perPage = 100) } }
    } else null
    val enrollD = if (plan.enrollments) {
        async { fetchAllPages(gate, maxPages = 6) { p -> apiClient.getEnrollments(page = p, perPage = 100) } }
    } else null
    val gradesD = if (plan.grades) {
        async { gate.withPermit { apiClient.getGrades(perPage = 100, studentId = studentIdHint?.takeIf { it.isNotBlank() }) } }
    } else null
    val clsD = if (plan.timetableAndExams) {
        async { fetchAllPages(gate, maxPages = 4) { p -> apiClient.getClassSessions(page = p, perPage = 100) } }
    } else null
    val examD = if (plan.timetableAndExams) {
        async { fetchAllPages(gate, maxPages = 4) { p -> apiClient.getExamSessions(page = p, perPage = 100) } }
    } else null
    val attD = if (plan.attendance) async { gate.withPermit { apiClient.getAttendance(perPage = 100) } } else null
    val excusesD = if (plan.attendanceExcuses) async { gate.withPermit { apiClient.getAttendanceExcuses(perPage = 50) } } else null
    val asgD = if (plan.assignments) async { gate.withPermit { apiClient.getAssignments(perPage = 100) } } else null

    val delta = deltaD?.let { extractWarning("/sync/delta", it.await(), warnings) }
    delta?.effectiveSyncTimestamp?.let { tokenStorage.saveLastSyncTimestamp(it) }
    AcademicRawBundle(
        delta = delta,
        dashboard = extractWarning(dashboardPath, dashD.await(), warnings),
        academicProfile = profileD?.let { extractWarning("/me/academic-profile", it.await(), warnings) },
        courses = coursesD?.let { extractWarning("/courses", it.await(), warnings)?.data }.orEmpty(),
        offerings = offeringsD?.let { extractWarning("/offerings", it.await(), warnings)?.data }.orEmpty(),
        enrollments = enrollD?.let { extractWarning("/enrollments", it.await(), warnings)?.data }.orEmpty(),
        grades = gradesD?.let { extractWarning("/grades", it.await(), warnings)?.data }.orEmpty(),
        classSessions = clsD?.let { extractWarning("/class-sessions", it.await(), warnings)?.data }.orEmpty(),
        examSessions = examD?.let { extractWarning("/exam-sessions", it.await(), warnings)?.data }.orEmpty(),
        attendance = attD?.let { extractWarning("/attendance", it.await(), warnings)?.data }.orEmpty(),
        attendanceExcuses = excusesD?.let { extractWarning("/attendance/excuses", it.await(), warnings)?.data }.orEmpty(),
        assignments = asgD?.let { extractWarning("/assignments", it.await(), warnings)?.data }.orEmpty(),
    )
}

internal suspend fun SguRemoteSyncService.fetchCommunityRaw(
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
    val prefD = if (plan.eventsAndCommunity) async { gate.withPermit { apiClient.getNotificationPreferences() } } else null

    CommunityRawBundle(
        announcements = extractWarning("/announcements", annD.await(), warnings)?.data.orEmpty(),
        events = evtD?.let { extractWarning("/events", it.await(), warnings)?.data }.orEmpty(),
        books = booksD?.let { extractWarning("/library/books", it.await(), warnings)?.data }.orEmpty(),
        reservations = resD?.let { extractWarning("/library/reservations", it.await(), warnings)?.data }.orEmpty(),
        loanHistory = histD?.let { extractWarning("/library/history", it.await(), warnings)?.data }.orEmpty(),
        posts = postsD?.let { extractWarning("/community/posts", it.await(), warnings)?.data }.orEmpty(),
        savedPosts = savedD?.let { extractWarning("/community/saved", it.await(), warnings)?.data }.orEmpty(),
        notifications = extractWarning("/notifications", notifD.await(), warnings)?.data.orEmpty(),
        notificationPrefs = prefD?.let { extractWarning("/notifications/preferences", it.await(), warnings) }.orEmpty(),
    )
}

internal suspend fun SguRemoteSyncService.fetchServicesOrgRaw(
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
    val depContactsD = async { gate.withPermit { apiClient.getDepartmentContacts() } }
    val roomD = if (plan.roomsAndTerms) async { fetchAllPages(gate, maxPages = 3) { p -> apiClient.getRooms(page = p, perPage = 100) } } else null
    val prgD = if (plan.programs) async { gate.withPermit { apiClient.getPrograms(perPage = 50) } } else null
    val trmD = if (plan.roomsAndTerms) async { gate.withPermit { apiClient.getTerms(perPage = 50) } } else null
    val devD = async { gate.withPermit { apiClient.getDevices() } }
    val sesD = async { gate.withPermit { apiClient.getSessions() } }
    val anaD = if (plan.adminAnalytics) async { gate.withPermit { apiClient.getAnalytics() } } else null
    val platformD = async { gate.withPermit { apiClient.getPlatformSettings() } }
    val assessD = if (plan.finance) async { gate.withPermit { apiClient.getFinanceAssessments(perPage = 50) } } else null
    val txD = if (plan.finance) async { gate.withPermit { apiClient.getFinanceTransactions(perPage = 50) } } else null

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
        departmentContacts = extractWarning("/departments/contacts", depContactsD.await(), warnings).orEmpty(),
        rooms = roomD?.let { extractWarning("/rooms", it.await(), warnings)?.data }.orEmpty(),
        programs = prgD?.let { extractWarning("/programs", it.await(), warnings)?.data }.orEmpty(),
        terms = trmD?.let { extractWarning("/terms", it.await(), warnings)?.data }.orEmpty(),
        devices = extractWarning("/devices", devD.await(), warnings).orEmpty(),
        authSessions = extractWarning("/auth/sessions", sesD.await(), warnings).orEmpty(),
        auditLogs = emptyList(),
        analytics = anaD?.let { extractWarning("/analytics", it.await(), warnings) },
        settings = emptyList(),
        platformSettings = extractWarning("/platform/settings", platformD.await(), warnings).orEmpty(),
        financeAssessments = assessD?.let { extractWarning("/finance/assessments", it.await(), warnings)?.data }.orEmpty(),
        paymentTransactions = txD?.let { extractWarning("/finance/transactions", it.await(), warnings)?.data }.orEmpty(),
    )
}

internal suspend fun SguRemoteSyncService.fetchInitialSnapshot(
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

    val studentIdHint = if (user.role == UserRole.STUDENT) {
        user.studentNumericId.takeIf { it.isNotBlank() }
    } else null

    val acadDeferred = async { fetchAcademicRaw(hydrationGate, dashboardPath, plan, studentIdHint, warnings) }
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
        mats.map { SguBackendMapper.mapCourseMaterial(it, courseId) }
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
    val resolvedStudentNumericId = acad.academicProfile?.student_id?.takeIf { it.isNotBlank() }
        ?: user.studentNumericId.takeIf { it.isNotBlank() }
        ?: deltaStudentId
        ?: acad.enrollments.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
        ?: acad.grades.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
        ?: acad.attendance.firstNotNullOfOrNull { it.student_id?.takeIf { sid -> sid.isNotBlank() } }
        ?: ""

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
        warnings = warnings,
    )
}

internal fun SguRemoteSyncService.buildHydrationResult(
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
    warnings: List<String>,
): SyncHydrationResult {
    val scopedEnrollmentDtos = if (user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank()) {
        acad.enrollments.filter { it.student_id.isNullOrBlank() || it.student_id == resolvedStudentNumericId }
    } else {
        acad.enrollments
    }
    val scopedGradeDtos = if (user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank()) {
        acad.grades.filter { it.student_id.isNullOrBlank() || it.student_id == resolvedStudentNumericId }
    } else {
        acad.grades
    }
    val scopedAttendanceDtos = if (user.role == UserRole.STUDENT && resolvedStudentNumericId.isNotBlank()) {
        acad.attendance.filter { it.student_id.isNullOrBlank() || it.student_id == resolvedStudentNumericId }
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
    val prof = acad.academicProfile

    val enrichedUser = user.copy(
        universityId = prof?.university_id?.takeIf { it.isNotBlank() } ?: user.universityId,
        academicLevelEn = prof?.academic_level?.takeIf { it.isNotBlank() } ?: user.academicLevelEn,
        academicLevelAr = prof?.academic_level?.takeIf { it.isNotBlank() } ?: user.academicLevelAr,
        gpa = prof?.gpa ?: user.gpa,
        completedCredits = prof?.completed_credits ?: user.completedCredits,
        totalRequiredCredits = prof?.total_required_credits
            ?: if (user.totalRequiredCredits == 0 && primaryProgramCredits > 0) primaryProgramCredits else user.totalRequiredCredits,
        advisorNameEn = prof?.advisor_name?.takeIf { it.isNotBlank() } ?: user.advisorNameEn,
        advisorNameAr = prof?.advisor_name?.takeIf { it.isNotBlank() } ?: user.advisorNameAr,
        facultyEn = prof?.faculty_name?.takeIf { it.isNotBlank() } ?: user.facultyEn,
        facultyAr = prof?.faculty_name?.takeIf { it.isNotBlank() } ?: user.facultyAr,
        departmentEn = prof?.department_name?.takeIf { it.isNotBlank() } ?: user.departmentEn,
        departmentAr = prof?.department_name?.takeIf { it.isNotBlank() } ?: user.departmentAr,
        standing = prof?.standing?.takeIf { it.isNotBlank() } ?: user.standing,
        institutionNumericId = resolvedInstitutionNumericId.ifBlank { user.institutionNumericId },
        studentNumericId = resolvedStudentNumericId.ifBlank { user.studentNumericId },
    )

    val directoryUsers = svc.users.map { SguBackendMapper.mapDirectoryUser(it, institutionName) }
    val hydratedUsers = SguBackendMapper.upsertById(directoryUsers, listOf(enrichedUser), prependNew = true) { it.id }
    val usersById = MapperUtils.buildIndexedMap(
        hydratedUsers,
        { it.id },
        { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
    )

    cachedLookups = SguRemoteSyncService.ReferenceLookups(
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
        .filter { it.status.equals("active", ignoreCase = true) || it.status.equals("reserved", ignoreCase = true) }
        .associateBy { it.book_id.orEmpty() }

    val enrolledOfferingIds = scopedEnrollmentDtos
        .filter { !it.status.equals("dropped", ignoreCase = true) }
        .mapNotNull { it.course_offering_id }
        .toSet()

    val mappedGrades = scopedGradeDtos.map {
        SguBackendMapper.mapGrade(it, coursesById, offeringsById, enrollmentsById, enrichedUser, termsById, usersById)
    }
    val mappedStudentGradeRows = scopedGradeDtos.map {
        SguBackendMapper.mapStudentGradeRow(it, coursesById, offeringsById, enrollmentsById, enrichedUser, termsById, usersById)
    }
    val mappedEnrollments = scopedEnrollmentDtos.map {
        SguBackendMapper.mapEnrollment(it, coursesById, offeringsById, enrichedUser, termsById, usersById)
    }
    val sectionToOfferingId = buildMap {
        acad.enrollments.forEach { enr ->
            val sec = enr.course_section_id
            val off = enr.course_offering_id
            if (!sec.isNullOrBlank() && !off.isNullOrBlank()) put(sec, off)
        }
    }
    val mappedCourses = acad.courses.map { cDto ->
        SguBackendMapper.mapCourse(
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
    val calculatedUserGpa = SguRepository.calculateGpa(
        publishedGrades.mapNotNull { grade ->
            val credits = mappedCourses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: return@mapNotNull null
            val points = gradePointsByGradeId[grade.id]?.takeIf { it > 0.0 }
                ?: SguRepository.letterToGradePoints(grade.letterGrade)
            credits to points
        }
    ).takeIf { it > 0.0 }
    val completedFromEnrollments = mappedEnrollments
        .filter { it.statusEn.equals("Completed", ignoreCase = true) }
        .sumOf { it.credits }
    val completedFromPublishedGrades = publishedGrades
        .filter { !it.letterGrade.equals("F", ignoreCase = true) }
        .sumOf { grade -> mappedCourses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 0 }
    val completedCredits = if (completedFromEnrollments > 0) completedFromEnrollments else completedFromPublishedGrades

    val mappedTranscript = publishedGrades.map { grade ->
        val credits = mappedCourses.firstOrNull { it.id == grade.courseId }?.credits?.takeIf { it > 0 } ?: 0
        val pts = gradePointsByGradeId[grade.id]?.takeIf { it > 0.0 }
            ?: SguRepository.letterToGradePoints(grade.letterGrade)
        SguBackendMapper.mapTranscriptEntry(grade, credits, pts)
    }

    val activeStudentSectionIds = scopedEnrollmentDtos
        .filter { !it.status.equals("dropped", ignoreCase = true) }
        .mapNotNull { it.course_section_id?.takeIf { sid -> sid.isNotBlank() } }
        .toSet()
    val scopedClassSessions = if (user.role == UserRole.STUDENT && activeStudentSectionIds.isNotEmpty()) {
        acad.classSessions.filter { it.course_section_id.isNullOrBlank() || it.course_section_id in activeStudentSectionIds }
    } else {
        acad.classSessions
    }

    val finalUser = enrichedUser.copy(
        gpa = enrichedUser.gpa ?: calculatedUserGpa,
        completedCredits = if (enrichedUser.completedCredits > 0) enrichedUser.completedCredits else completedCredits,
    )

    val savedPostIdSet = comm.savedPosts.map { it.effectiveId }.toSet()
    val combinedSessions = SguBackendMapper.mergeActiveSessions(
        devices = effectiveDeviceDtos,
        authSessions = svc.authSessions,
        currentDeviceUuid = currentDeviceUuid,
    )

    val hydrated = SguDataSnapshot(
        users = SguBackendMapper.upsertById(hydratedUsers, listOf(finalUser), prependNew = true) { it.id },
        activeSessions = combinedSessions,
        courses = mappedCourses,
        courseMaterials = materialList,
        enrollmentRecords = mappedEnrollments,
        grades = mappedGrades,
        transcriptEntries = mappedTranscript,
        studentGradeRows = mappedStudentGradeRows,
        announcements = comm.announcements.map { SguBackendMapper.mapAnnouncement(it, usersById) },
        events = comm.events.map { SguBackendMapper.mapEvent(it) },
        libraryBooks = comm.books.map { bookDto ->
            SguBackendMapper.mapLibraryBook(
                dto = bookDto,
                activeLoan = activeLoansByBookKey[bookDto.effectiveId] ?: activeLoansByBookKey[bookDto.id],
                reservation = activeReservationsByBookKey[bookDto.effectiveId] ?: activeReservationsByBookKey[bookDto.id],
            )
        },
        libraryLoanHistory = comm.loanHistory.map { SguBackendMapper.mapLibraryLoanHistory(it, booksById) },
        socialPosts = comm.posts.map { SguBackendMapper.mapCommunityPost(it, usersById, savedPostIdSet) },
        savedPostIds = savedPostIdSet,
        conversations = svc.conversations.map { SguBackendMapper.mapConversation(it, usersById, finalUser.id) },
        blockedUsers = svc.blockedUsers.map { SguBackendMapper.mapBlockedUser(it) },
        notifications = comm.notifications.map { SguBackendMapper.mapNotification(it) },
        timetable = scopedClassSessions.map { SguBackendMapper.mapTimetableEntry(it, coursesById, offeringsById, roomsById, sectionToOfferingId) },
        exams = acad.examSessions.map { SguBackendMapper.mapExamItem(it, coursesById, offeringsById, roomsById) },
        attendanceRecords = scopedAttendanceDtos.map {
            SguBackendMapper.mapAttendance(it, coursesById, offeringsById, enrollmentsById, finalUser, usersById)
        },
        attendanceExcuses = acad.attendanceExcuses.map {
            SguBackendMapper.mapAttendanceExcuse(it, usersById)
        },
        financeAssessments = svc.financeAssessments.map { it.toDomain() },
        paymentTransactions = svc.paymentTransactions.map { SguBackendMapper.mapPaymentTransaction(it) },
        assignments = acad.assignments.map { SguBackendMapper.mapAssignment(it, coursesById, offeringsById) },
        supportTickets = svc.tickets.map { SguBackendMapper.mapSupportTicket(it, finalUser, usersById) },
        complaints = svc.complaints.map { SguBackendMapper.mapComplaint(it) },
        universityServices = svc.serviceCatalogue.map { SguBackendMapper.mapServiceCatalogue(it) },
        adminRequests = svc.requests.map { SguBackendMapper.mapServiceRequest(it, finalUser, serviceCatalogueById, usersById) },
        faqs = svc.faqs.map { SguBackendMapper.mapFaq(it) },
        faculties = svc.faculties.map { SguBackendMapper.mapFaculty(it) },
        departments = svc.departments.map { SguBackendMapper.mapDepartment(it, facultiesById) },
        departmentContacts = (svc.departmentContacts.ifEmpty { svc.departments }).map { SguBackendMapper.mapDepartmentContact(it) },
        roomsAndBuildings = svc.rooms.map { SguBackendMapper.mapRoom(it) },
        rolePermissions = SguBackendMapper.mapRoleMatrix(svc.rolesMatrix),
        auditLogs = svc.auditLogs.map { SguBackendMapper.mapAuditLog(it) },
        analyticsSummary = svc.analytics?.let { SguBackendMapper.mapAnalytics(it) },
        systemSettings = svc.settings.map { SguBackendMapper.mapSystemSetting(it) },
        platformPolicy = SguBackendMapper.parsePlatformPolicy(svc.platformSettings),
        programs = svc.programs.map { it.toDomain() },
        terms = svc.terms.map { it.toDomain() },
        currentTermLabel = currentTerm?.name.orEmpty(),
        institutionId = institutionId,
        institutionName = institutionName,
        institutionNumericId = resolvedInstitutionNumericId,
        studentNumericId = resolvedStudentNumericId,
    )

    val finalSnapshot = if (acad.delta != null) {
        val merged = SguBackendMapper.mergeDeltaEntities(
            current = hydrated,
            delta = acad.delta.entities,
            coursesById = coursesById,
            offeringsById = offeringsById,
            currentUser = finalUser,
            roomsById = roomsById,
            termsById = termsById,
            usersById = usersById,
            sectionToOfferingId = sectionToOfferingId,
        )
        applyDeltaDeletions(merged, acad.delta.deletions as? JsonObject)
    } else {
        hydrated
    }

    return SyncHydrationResult(
        user = finalUser,
        snapshot = finalSnapshot,
        syncWarnings = warnings,
        privacySettings = SguBackendMapper.mapPrivacySettings(privacySettingsJson),
        notificationPreferences = SguBackendMapper.mapNotificationPreferences(comm.notificationPrefs),
    )
}

internal fun SguRemoteSyncService.applyDeltaDeletions(
    snapshot: SguDataSnapshot,
    deletions: JsonObject?,
): SguDataSnapshot {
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

