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

suspend fun SguRemoteSyncService.dropEnrollment(enrollmentId: String): ApiResult<Unit> =
    apiClient.dropEnrollment(enrollmentId)

suspend fun SguRemoteSyncService.getCourseMaterials(courseOrOfferingId: String): ApiResult<List<CourseMaterial>> {
    return apiClient.getCourseMaterials(courseOrOfferingId).map { list ->
        list.map { SguBackendMapper.mapCourseMaterial(it, courseOrOfferingId) }
    }
}

suspend fun SguRemoteSyncService.createCourseMaterial(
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
    ).map { SguBackendMapper.mapCourseMaterial(it, courseOrOfferingId) }
}

suspend fun SguRemoteSyncService.getCourseMaterialDownloadUrl(courseOrOfferingId: String, materialId: String): ApiResult<String> =
    apiClient.getCourseMaterialDownloadUrl(courseOrOfferingId, materialId).map { it.download_url }

suspend fun SguRemoteSyncService.deleteCourseMaterial(courseOrOfferingId: String, materialId: String): ApiResult<Unit> =
    apiClient.deleteCourseMaterial(courseOrOfferingId, materialId)


suspend fun SguRemoteSyncService.saveAttendanceSession(
    classSessionId: String,
    records: List<AttendanceSessionRecordInput>,
): ApiResult<SaveAttendanceSessionResponse> {
    return apiClient.saveAttendanceSession(
        SaveAttendanceSessionRequest(class_session_id = classSessionId, records = records)
    )
}

suspend fun SguRemoteSyncService.submitAttendanceExcuse(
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

suspend fun SguRemoteSyncService.approveAttendanceExcuse(excuseId: String): ApiResult<Unit> =
    apiClient.approveAttendanceExcuse(excuseId)

suspend fun SguRemoteSyncService.rejectAttendanceExcuse(excuseId: String): ApiResult<Unit> =
    apiClient.rejectAttendanceExcuse(excuseId)

suspend fun SguRemoteSyncService.createAttendanceRecord(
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
    ).map { SguBackendMapper.mapAttendance(it) }
}

suspend fun SguRemoteSyncService.createAssignment(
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
    ).map { SguBackendMapper.mapAssignment(it) }
}

suspend fun SguRemoteSyncService.getAssignmentSubmissions(assignmentId: String): ApiResult<List<AssignmentSubmissionDto>> =
    apiClient.getAssignmentSubmissions(assignmentId).map { it.data }

suspend fun SguRemoteSyncService.submitAssignment(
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

suspend fun SguRemoteSyncService.gradeAssignmentSubmission(
    assignmentId: String,
    submissionId: String,
    score: Double,
    feedback: String?,
): ApiResult<AssignmentSubmissionDto> =
    apiClient.gradeAssignmentSubmission(assignmentId, submissionId, GradeSubmissionRequest(score, feedback))

suspend fun SguRemoteSyncService.createGrade(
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
    ).map { SguBackendMapper.mapGrade(it) }
}

suspend fun SguRemoteSyncService.updateGrade(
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
    ).map { SguBackendMapper.mapGrade(it) }
}

suspend fun SguRemoteSyncService.batchUpdateGrades(
    courseOfferingId: String?,
    gradeIds: List<String>?,
    status: String,
): ApiResult<BatchGradesResponse> =
    apiClient.batchUpdateGrades(BatchGradesRequest(courseOfferingId, gradeIds, status))

suspend fun SguRemoteSyncService.publishGrade(gradeId: String): ApiResult<GradeItem> =
    apiClient.publishGrade(gradeId).map { SguBackendMapper.mapGrade(it) }

suspend fun SguRemoteSyncService.createGradeAmendment(
    gradeId: String,
    proposedScore: Double,
    proposedLetter: String?,
    reason: String,
): ApiResult<Unit> = apiClient.createGradeAmendment(
    gradeId,
    CreateGradeAmendmentRequest(proposedScore, proposedLetter, reason),
)


suspend fun SguRemoteSyncService.getOfferingRoster(offeringId: String): ApiResult<List<CourseRosterEntryDto>> =
    apiClient.getOfferingRoster(offeringId)

suspend fun SguRemoteSyncService.getCourseSections(
    courseOfferingId: String? = null,
    courseId: String? = null,
): ApiResult<List<CourseSectionDto>> =
    apiClient.getCourseSections(courseOfferingId, courseId)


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
    val mergedUsers = SguBackendMapper.upsertById(baseUsers, listOf(currentUser), prependNew = true) { it.id }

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

suspend fun SguRemoteSyncService.fetchExamsOnly(): ApiResult<List<ExamItem>> = coroutineScope {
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
            SguBackendMapper.mapExamItem(dto, coursesById, offeringsById, roomsById)
        }
    }
}

suspend fun SguRemoteSyncService.fetchAttendanceOnly(): ApiResult<List<AttendanceRecord>> = coroutineScope {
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
            SguBackendMapper.mapAttendance(dto, coursesById, offeringsById, enrollmentsById, usersById = usersById)
        }
    }
}


data class StudentHomeSummary(
    val updatedUser: User?,
    val timetable: List<TimetableEntry>,
    val conversations: List<ChatConversation>,
    val notifications: List<NotificationItem>,
)

suspend fun SguRemoteSyncService.fetchStudentHomeSummary(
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
    }.orEmpty()
    val conversations = (convRes as? ApiResult.Success)?.data?.data?.map {
        SguBackendMapper.mapConversation(it, usersById, currentUser.id)
    }.orEmpty()
    val notifications = (notifRes as? ApiResult.Success)?.data?.data?.map {
        SguBackendMapper.mapNotification(it)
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
