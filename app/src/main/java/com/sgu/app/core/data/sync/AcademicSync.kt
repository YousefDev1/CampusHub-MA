package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.coroutines.*


suspend fun SguRemoteSyncService.enrollInCourse(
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
    ).map { dto -> SguBackendMapper.mapEnrollment(dto) }
}

suspend fun SguRemoteSyncService.getCourseMaterials(courseOrOfferingId: String): ApiResult<List<CourseMaterial>> {
    return apiClient.getCourseMaterials(courseOrOfferingId).map { list ->
        list.map { SguBackendMapper.mapCourseMaterial(it, courseOrOfferingId) }
    }
}

suspend fun SguRemoteSyncService.getCourseMaterialDownloadUrl(courseOrOfferingId: String, materialId: String): ApiResult<String> =
    apiClient.getCourseMaterialDownloadUrl(courseOrOfferingId, materialId).map { it.download_url }

suspend fun SguRemoteSyncService.createCourseMaterial(
    courseOrOfferingId: String,
    title: String,
    mediaFileId: String?,
    offeringId: String? = null,
    externalUrl: String? = null,
): ApiResult<CourseMaterial> {
    return apiClient.createCourseMaterial(
        courseOrOfferingId = courseOrOfferingId,
        request = CreateCourseMaterialRequest(
            title = title,
            course_offering_id = offeringId ?: courseOrOfferingId,
            media_file_id = mediaFileId,
            external_url = externalUrl?.takeIf { it.isNotBlank() },
            is_published = true,
        ),
    ).map { SguBackendMapper.mapCourseMaterial(it, courseOrOfferingId) }
}

suspend fun SguRemoteSyncService.deleteCourseMaterial(
    courseOrOfferingId: String,
    materialId: String,
): ApiResult<Unit> = apiClient.deleteCourseMaterial(courseOrOfferingId, materialId)

suspend fun SguRemoteSyncService.createCourse(
    code: String,
    title: String,
    credits: Double = 0.0,
    departmentId: String? = null,
    institutionId: String? = null,
    isActive: Boolean = true,
): ApiResult<Course> = apiClient.createCourse(
    CreateCourseRequest(
        department_id = departmentId,
        institution_id = institutionId,
        code = code,
        title = title,
        credits = credits,
        is_active = isActive,
    )
).map { SguBackendMapper.mapCourse(it) }

suspend fun SguRemoteSyncService.updateCourse(
    courseId: String,
    code: String? = null,
    title: String? = null,
    credits: Double? = null,
    departmentId: String? = null,
    isActive: Boolean? = null,
): ApiResult<Course> = apiClient.updateCourse(
    courseId = courseId,
    request = UpdateCourseRequest(
        department_id = departmentId,
        code = code,
        title = title,
        credits = credits,
        is_active = isActive,
    ),
).map { SguBackendMapper.mapCourse(it) }

suspend fun SguRemoteSyncService.deleteCourse(courseId: String): ApiResult<Unit> =
    apiClient.deleteCourse(courseId)

suspend fun SguRemoteSyncService.restoreCourse(courseId: String): ApiResult<Course> =
    apiClient.restoreCourse(courseId).map { dto ->
        val departmentsById = MapperUtils.buildIndexedMap(cachedLookups.departments, { it.id })
        val termsById = MapperUtils.buildIndexedMap(cachedLookups.terms, { it.id })
        SguBackendMapper.mapCourse(
            dto = dto,
            offerings = cachedLookups.offerings,
            departmentsById = departmentsById,
            termsById = termsById,
        )
    }

suspend fun SguRemoteSyncService.createTimetableSlot(
    courseId: String,
    roomId: String,
    instructorId: String?,
    dayOfWeek: Int,
    startsAt: String,
    endsAt: String,
): ApiResult<TimetableEntry> = apiClient.createTimetableSlot(
    CreateTimetableSlotRequest(
        course_id = courseId,
        room_id = roomId,
        instructor_id = instructorId?.takeIf { it.isNotBlank() },
        day_of_week = dayOfWeek,
        starts_at = startsAt,
        ends_at = endsAt,
    )
).map { dto ->
    val coursesById = MapperUtils.buildIndexedMap(cachedLookups.courses, { it.id }, { it.effectiveId })
    val offeringsById = MapperUtils.buildIndexedMap(cachedLookups.offerings, { it.id }, { it.effectiveId })
    val roomsById = MapperUtils.buildIndexedMap(cachedLookups.rooms, { it.id })
    SguBackendMapper.mapTimetableEntry(dto, coursesById, offeringsById, roomsById)
}

suspend fun SguRemoteSyncService.updateTimetableSlot(
    sessionId: String,
    courseId: String?,
    roomId: String?,
    instructorId: String?,
    dayOfWeek: Int?,
    startsAt: String?,
    endsAt: String?,
): ApiResult<TimetableEntry> = apiClient.updateTimetableSlot(
    sessionId = sessionId,
    request = UpdateTimetableSlotRequest(
        course_id = courseId,
        room_id = roomId,
        instructor_id = instructorId?.takeIf { it.isNotBlank() },
        day_of_week = dayOfWeek,
        starts_at = startsAt,
        ends_at = endsAt,
    )
).map { dto ->
    val coursesById = MapperUtils.buildIndexedMap(cachedLookups.courses, { it.id }, { it.effectiveId })
    val offeringsById = MapperUtils.buildIndexedMap(cachedLookups.offerings, { it.id }, { it.effectiveId })
    val roomsById = MapperUtils.buildIndexedMap(cachedLookups.rooms, { it.id })
    SguBackendMapper.mapTimetableEntry(dto, coursesById, offeringsById, roomsById)
}

suspend fun SguRemoteSyncService.deleteTimetableSlot(sessionId: String): ApiResult<Unit> =
    apiClient.deleteTimetableSlot(sessionId)

suspend fun SguRemoteSyncService.deleteEnrollment(enrollmentId: String): ApiResult<Unit> =
    apiClient.deleteEnrollment(enrollmentId)

suspend fun SguRemoteSyncService.getEnrollmentsPage(
    page: Int,
    perPage: Int = 50,
): ApiResult<Pair<List<EnrollmentRecord>, Boolean>> {
    return apiClient.getEnrollments(page = page, perPage = perPage).map { res ->
        val lookups = cachedLookups
        val coursesById = MapperUtils.buildIndexedMap(lookups.courses, { it.id }, { it.effectiveId })
        val offeringsById = MapperUtils.buildIndexedMap(lookups.offerings, { it.id }, { it.effectiveId })
        val termsById = MapperUtils.buildIndexedMap(lookups.terms, { it.id })
        val usersById = MapperUtils.buildIndexedMap(
            lookups.users,
            { it.id },
            { it.studentNumericId.takeIf { sid -> sid.isNotBlank() } },
        )
        val mapped = res.data.map { dto ->
            SguBackendMapper.mapEnrollment(
                dto = dto,
                coursesById = coursesById,
                offeringsById = offeringsById,
                termsById = termsById,
                usersById = usersById,
            )
        }
        val current = res.meta?.current_page ?: page
        val last = res.meta?.last_page ?: if (res.data.size >= perPage) current + 1 else current
        mapped to (current < last)
    }
}

suspend fun SguRemoteSyncService.adminCreateEnrollment(
    studentId: String,
    courseOfferingId: String,
    institutionId: String? = null,
    courseSectionId: String? = null,
): ApiResult<EnrollmentRecord> = apiClient.createEnrollment(
    CreateEnrollmentRequest(
        institution_id = institutionId,
        student_id = studentId,
        course_offering_id = courseOfferingId,
        course_section_id = courseSectionId,
    )
).map { SguBackendMapper.mapEnrollment(it) }

suspend fun SguRemoteSyncService.getOfferingRoster(offeringId: String): ApiResult<List<CourseRosterEntryDto>> =
    apiClient.getOfferingRoster(offeringId)

suspend fun SguRemoteSyncService.createGrade(
    enrollmentId: String?,
    courseOfferingId: String,
    studentId: String,
    numericScore: Double? = null,
    letterGrade: String? = null,
    gradePoints: Double? = null,
    status: String = "draft",
    courseworkScore: Double? = null,
    finalScore: Double? = null,
): ApiResult<GradeDto> = apiClient.createGrade(
    CreateGradeRequest(
        enrollment_id = enrollmentId,
        course_offering_id = courseOfferingId,
        student_id = studentId,
        coursework_score = courseworkScore,
        final_score = finalScore,
        numeric_score = numericScore,
        letter_grade = letterGrade,
        grade_points = gradePoints,
        status = status,
    )
)

suspend fun SguRemoteSyncService.publishGrade(
    gradeId: String,
): ApiResult<GradeDto> = apiClient.publishGrade(gradeId)

suspend fun SguRemoteSyncService.unpublishGrade(
    gradeId: String,
): ApiResult<GradeDto> = apiClient.unpublishGrade(gradeId)


suspend fun SguRemoteSyncService.fetchCoursesOnly(currentUser: User? = null): ApiResult<List<Course>> =
    fetchCourseRegistrationBundle(currentUser).map { it.first }

suspend fun SguRemoteSyncService.fetchCourseRegistrationBundle(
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
        SguBackendMapper.mapCourse(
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
        SguBackendMapper.mapEnrollment(
            dto = dto,
            coursesById = coursesById,
            offeringsById = offeringsById,
            currentUser = currentUser,
            termsById = termsById,
        )
    }

    ApiResult.Success(mappedCourses to mappedEnrollments)
}

suspend fun SguRemoteSyncService.fetchGradesOnly(currentUser: User): ApiResult<Pair<List<GradeItem>, List<StudentGradeRow>>> = coroutineScope {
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
        SguBackendMapper.mapDirectoryUser(it)
    }
    val baseUsers = fetchedUsers ?: cachedLookups.users
    val mergedUsers = MapperUtils.upsertById(baseUsers, listOf(currentUser), prependNew = true) { it.id }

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
            SguBackendMapper.mapGrade(dto, coursesById, offeringsById, enrollmentsById, currentUser, termsById, usersById)
        }
        val rows = res.data.map { dto ->
            SguBackendMapper.mapStudentGradeRow(dto, coursesById, offeringsById, enrollmentsById, currentUser, termsById, usersById)
        }
        items to rows
    }
}

suspend fun SguRemoteSyncService.fetchTimetableOnly(): ApiResult<List<TimetableEntry>> = coroutineScope {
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
            SguBackendMapper.mapTimetableEntry(dto, coursesById, offeringsById, roomsById, sectionToOfferingId)
        }
    }
}

data class StudentHomeSummary(
    val updatedUser: User?,
    val timetable: List<TimetableEntry>?,
    val notifications: List<NotificationItem>?,
)

suspend fun SguRemoteSyncService.fetchStudentHomeSummary(
    currentUser: User,
    usersById: Map<String, User>,
): ApiResult<StudentHomeSummary> = coroutineScope {
    val meD = async { apiClient.me() }
    val ttD = async { apiClient.getClassSessions(page = 1, perPage = 100) }
    val notifD = async { apiClient.getNotifications(page = 1, perPage = 50) }

    val meRes = meD.await()
    val ttRes = ttD.await()
    val notifRes = notifD.await()

    val anySuccess = meRes is ApiResult.Success || ttRes is ApiResult.Success ||
        notifRes is ApiResult.Success
    if (!anySuccess) {
        return@coroutineScope when {
            meRes is ApiResult.HttpError -> meRes
            meRes is ApiResult.NetworkError -> meRes
            else -> ApiResult.NetworkError(IllegalStateException("Unable to refresh student home"))
        }
    }

    val mappedUser = (meRes as? ApiResult.Success)?.data?.let { dto ->
        SguBackendMapper.mapUser(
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
        SguBackendMapper.mapTimetableEntry(it, coursesById, offeringsById, roomsById, sectionToOfferingId)
    }
    val notifications = (notifRes as? ApiResult.Success)?.data?.data?.map {
        SguBackendMapper.mapNotification(it)
    }

    ApiResult.Success(
        StudentHomeSummary(
            updatedUser = mappedUser,
            timetable = timetable,
            notifications = notifications
        )
    )
}
