package com.sgu.app.core.network

import kotlinx.serialization.builtins.ListSerializer

// -----------------------------------------------------------------------
// Academic Core (`/courses`, `/offerings`, `/materials`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getCourses(
    page: Int = 1,
    perPage: Int = 50,
    archived: Boolean = false,
    facultyId: String? = null,
): ApiResult<PaginatedApiResponse<CourseDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (archived) put("archived", "1")
        if (!facultyId.isNullOrBlank()) put("faculty_id", facultyId)
    }
    return executeJson(
        method = "GET",
        path = if (archived) "/admin/courses" else "/courses",
        queryParams = query,
        deserializer = PaginatedApiResponse.serializer(CourseDto.serializer()),
    )
}

suspend fun SguApiClient.restoreCourse(
    courseId: String,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CourseDto> = executeJson(
    method = "POST",
    path = "/admin/courses/$courseId/restore",
    jsonBody = "{}",
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CourseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.createCourse(
    request: CreateCourseRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CourseDto> = executeJson(
    method = "POST",
    path = "/admin/courses",
    jsonBody = json.encodeToString(CreateCourseRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CourseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateCourse(
    courseId: String,
    request: UpdateCourseRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CourseDto> = executeJson(
    method = "PATCH",
    path = "/admin/courses/$courseId",
    jsonBody = json.encodeToString(UpdateCourseRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CourseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteCourse(courseId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/admin/courses/$courseId",
)

suspend fun SguApiClient.getOfferings(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<CourseOfferingDto>> = executeJson(
    method = "GET",
    path = "/offerings",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CourseOfferingDto.serializer()),
)

suspend fun SguApiClient.getCourseMaterials(courseOrOfferingId: String): ApiResult<List<CourseMaterialDto>> = executeJson(
    method = "GET",
    path = "/courses/$courseOrOfferingId/materials",
    deserializer = ApiResponse.serializer(ListSerializer(CourseMaterialDto.serializer())),
).map { it.data }

suspend fun SguApiClient.getCourseMaterialDownloadUrl(
    courseOrOfferingId: String,
    materialId: String,
): ApiResult<MaterialDownloadResponseDto> = executeJson(
    method = "GET",
    path = "/courses/$courseOrOfferingId/materials/$materialId/download",
    deserializer = ApiResponse.serializer(MaterialDownloadResponseDto.serializer()),
).map { it.data }

suspend fun SguApiClient.createCourseMaterial(
    courseOrOfferingId: String,
    request: CreateCourseMaterialRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CourseMaterialDto> = executeJson(
    method = "POST",
    path = "/courses/$courseOrOfferingId/materials",
    jsonBody = json.encodeToString(CreateCourseMaterialRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CourseMaterialDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteCourseMaterial(
    courseOrOfferingId: String,
    materialId: String,
): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/courses/$courseOrOfferingId/materials/$materialId",
)

suspend fun SguApiClient.getOfferingRoster(
    offeringId: String,
): ApiResult<List<CourseRosterEntryDto>> = executeJson(
    method = "GET",
    path = "/offerings/$offeringId/roster",
    deserializer = ApiResponse.serializer(ListSerializer(CourseRosterEntryDto.serializer())),
).map { it.data }

suspend fun SguApiClient.getEnrollments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<EnrollmentDto>> = executeJson(
    method = "GET",
    path = "/enrollments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(EnrollmentDto.serializer()),
)

suspend fun SguApiClient.createEnrollment(
    request: CreateEnrollmentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<EnrollmentDto> = executeJson(
    method = "POST",
    path = "/enrollments",
    jsonBody = json.encodeToString(CreateEnrollmentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(EnrollmentDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteEnrollment(enrollmentId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/enrollments/$enrollmentId",
)

suspend fun SguApiClient.getClassSessions(
    page: Int = 1,
    perPage: Int = 100,
    facultyId: String? = null,
): ApiResult<PaginatedApiResponse<ClassSessionDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (!facultyId.isNullOrBlank()) put("faculty_id", facultyId)
    }
    return executeJson(
        method = "GET",
        path = "/timetable",
        queryParams = query,
        deserializer = PaginatedApiResponse.serializer(ClassSessionDto.serializer()),
    )
}

suspend fun SguApiClient.createTimetableSlot(
    request: CreateTimetableSlotRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ClassSessionDto> = executeJson(
    method = "POST",
    path = "/timetable",
    jsonBody = json.encodeToString(CreateTimetableSlotRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(ClassSessionDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateTimetableSlot(
    sessionId: String,
    request: UpdateTimetableSlotRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<ClassSessionDto> = executeJson(
    method = "PATCH",
    path = "/timetable/$sessionId",
    jsonBody = json.encodeToString(UpdateTimetableSlotRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(ClassSessionDto.serializer()),
).map { it.data }

suspend fun SguApiClient.deleteTimetableSlot(sessionId: String): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/timetable/$sessionId",
)

suspend fun SguApiClient.getGrades(
    page: Int = 1,
    perPage: Int = 50,
    studentId: String? = null,
    courseOfferingId: String? = null,
    termId: String? = null,
): ApiResult<PaginatedApiResponse<GradeDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (!studentId.isNullOrBlank()) put("student_id", studentId)
        if (!courseOfferingId.isNullOrBlank()) put("course_offering_id", courseOfferingId)
        if (!termId.isNullOrBlank()) put("term_id", termId)
    }
    return executeJson(
        method = "GET",
        path = "/grades",
        queryParams = query,
        deserializer = PaginatedApiResponse.serializer(GradeDto.serializer()),
    )
}

suspend fun SguApiClient.createGrade(
    request: CreateGradeRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<GradeDto> = executeJson(
    method = "POST",
    path = "/grades",
    jsonBody = json.encodeToString(CreateGradeRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

suspend fun SguApiClient.updateGrade(
    gradeId: String,
    request: UpdateGradeRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<GradeDto> = executeJson(
    method = "PUT",
    path = "/grades/$gradeId",
    jsonBody = json.encodeToString(UpdateGradeRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

suspend fun SguApiClient.publishGrade(
    gradeId: String,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<GradeDto> = executeJson(
    method = "POST",
    path = "/grades/$gradeId/publish",
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

suspend fun SguApiClient.unpublishGrade(
    gradeId: String,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<GradeDto> = executeJson(
    method = "POST",
    path = "/grades/$gradeId/unpublish",
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

