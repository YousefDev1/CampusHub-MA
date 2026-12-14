package com.sgu.app.core.network

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

// -----------------------------------------------------------------------
// Academic Core (`/courses`, `/offerings`, `/materials`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getCourses(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<CourseDto>> = executeJson(
    method = "GET",
    path = "/courses",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CourseDto.serializer()),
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

suspend fun SguApiClient.dropEnrollment(enrollmentId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/enrollments/$enrollmentId")

suspend fun SguApiClient.getClassSessions(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ClassSessionDto>> = executeJson(
    method = "GET",
    path = "/class-sessions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ClassSessionDto.serializer()),
)

suspend fun SguApiClient.getExamSessions(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ExamSessionDto>> = executeJson(
    method = "GET",
    path = "/exam-sessions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ExamSessionDto.serializer()),
)

// -----------------------------------------------------------------------
// Academic Operations (`/attendance`, `/grades`, `/assignments`)
// -----------------------------------------------------------------------

suspend fun SguApiClient.getAttendance(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AttendanceRecordDto>> = executeJson(
    method = "GET",
    path = "/attendance",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AttendanceRecordDto.serializer()),
)

suspend fun SguApiClient.saveAttendanceSession(
    request: SaveAttendanceSessionRequest,
): ApiResult<SaveAttendanceSessionResponse> = executeJson(
    method = "POST",
    path = "/attendance/sessions",
    jsonBody = json.encodeToString(SaveAttendanceSessionRequest.serializer(), request),
    deserializer = ApiResponse.serializer(SaveAttendanceSessionResponse.serializer()),
).map { it.data }

suspend fun SguApiClient.getAttendanceExcuses(
    page: Int = 1,
    perPage: Int = 50,
    status: String? = null,
): ApiResult<PaginatedApiResponse<AttendanceExcuseDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (!status.isNullOrBlank()) put("status", status)
    }
    return executeJson(
        method = "GET",
        path = "/attendance/excuses",
        queryParams = query,
        deserializer = PaginatedApiResponse.serializer(AttendanceExcuseDto.serializer()),
    )
}

suspend fun SguApiClient.submitAttendanceExcuse(
    request: AttendanceExcuseRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/attendance/excuses",
    jsonBody = json.encodeToString(AttendanceExcuseRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
)

suspend fun SguApiClient.approveAttendanceExcuse(excuseId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/attendance/excuses/$excuseId/approve",
    jsonBody = "{}",
)

suspend fun SguApiClient.rejectAttendanceExcuse(excuseId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/attendance/excuses/$excuseId/reject",
    jsonBody = "{}",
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

suspend fun SguApiClient.getAssignments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AssignmentDto>> = executeJson(
    method = "GET",
    path = "/assignments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AssignmentDto.serializer()),
)

suspend fun SguApiClient.getAssignmentSubmissions(
    assignmentId: String,
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AssignmentSubmissionDto>> = executeJson(
    method = "GET",
    path = "/assignments/$assignmentId/submissions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AssignmentSubmissionDto.serializer()),
)

suspend fun SguApiClient.submitAssignment(
    assignmentPublicId: String,
    request: SubmitAssignmentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<AssignmentSubmissionDto> = executeJson(
    method = "POST",
    path = "/assignments/$assignmentPublicId/submit",
    jsonBody = json.encodeToString(SubmitAssignmentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(AssignmentSubmissionDto.serializer()),
).map { it.data }

suspend fun SguApiClient.getOfferingRoster(
    offeringId: String,
): ApiResult<List<CourseRosterEntryDto>> = executeJson(
    method = "GET",
    path = "/offerings/$offeringId/roster",
    deserializer = ApiResponse.serializer(ListSerializer(CourseRosterEntryDto.serializer())),
).map { it.data }

suspend fun SguApiClient.getCourseSections(
    courseOfferingId: String? = null,
    courseId: String? = null,
    perPage: Int = 100,
): ApiResult<List<CourseSectionDto>> {
    val query = buildMap<String, String> {
        put("per_page", perPage.toString())
        if (!courseOfferingId.isNullOrBlank()) put("course_offering_id", courseOfferingId)
        if (!courseId.isNullOrBlank()) put("course_id", courseId)
    }
    return executeJson(
        method = "GET",
        path = "/course-sections",
        queryParams = query,
        deserializer = ApiResponse.serializer(ListSerializer(CourseSectionDto.serializer())),
    ).map { it.data }
}
