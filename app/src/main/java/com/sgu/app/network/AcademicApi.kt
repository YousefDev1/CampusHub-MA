package com.sgu.app.network

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject

// -----------------------------------------------------------------------
// Academic Core (`/courses`, `/offerings`, `/materials`, `/enrollments`, `/class-sessions`, `/exam-sessions`)
// -----------------------------------------------------------------------

suspend fun CampusApiClient.getCourses(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<CourseDto>> = executeJson(
    method = "GET",
    path = "/courses",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CourseDto.serializer()),
)

suspend fun CampusApiClient.createCourse(
    request: CreateCourseRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<CourseDto> = executeJson(
    method = "POST",
    path = "/courses",
    jsonBody = json.encodeToString(CreateCourseRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(CourseDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteCourse(courseId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/courses/$courseId")

suspend fun CampusApiClient.getOfferings(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<CourseOfferingDto>> = executeJson(
    method = "GET",
    path = "/offerings",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(CourseOfferingDto.serializer()),
)

suspend fun CampusApiClient.getCourseMaterials(courseOrOfferingId: String): ApiResult<List<CourseMaterialDto>> = executeJson(
    method = "GET",
    path = "/courses/$courseOrOfferingId/materials",
    deserializer = ApiResponse.serializer(ListSerializer(CourseMaterialDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.createCourseMaterial(
    courseOrOfferingId: String,
    request: CreateCourseMaterialRequest,
): ApiResult<CourseMaterialDto> = executeJson(
    method = "POST",
    path = "/courses/$courseOrOfferingId/materials",
    jsonBody = json.encodeToString(CreateCourseMaterialRequest.serializer(), request),
    deserializer = ApiResponse.serializer(CourseMaterialDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getCourseMaterialDownloadUrl(
    courseOrOfferingId: String,
    materialId: String,
): ApiResult<MaterialDownloadResponseDto> = executeJson(
    method = "GET",
    path = "/courses/$courseOrOfferingId/materials/$materialId/download",
    deserializer = ApiResponse.serializer(MaterialDownloadResponseDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.deleteCourseMaterial(
    courseOrOfferingId: String,
    materialId: String,
): ApiResult<Unit> = executeUnit(
    method = "DELETE",
    path = "/courses/$courseOrOfferingId/materials/$materialId",
)

suspend fun CampusApiClient.getEnrollments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<EnrollmentDto>> = executeJson(
    method = "GET",
    path = "/enrollments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(EnrollmentDto.serializer()),
)

suspend fun CampusApiClient.createEnrollment(
    request: CreateEnrollmentRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<EnrollmentDto> = executeJson(
    method = "POST",
    path = "/enrollments",
    jsonBody = json.encodeToString(CreateEnrollmentRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(EnrollmentDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.dropEnrollment(enrollmentId: String): ApiResult<Unit> =
    executeUnit(method = "DELETE", path = "/enrollments/$enrollmentId")

suspend fun CampusApiClient.getClassSessions(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ClassSessionDto>> = executeJson(
    method = "GET",
    path = "/class-sessions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ClassSessionDto.serializer()),
)

suspend fun CampusApiClient.getExamSessions(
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

suspend fun CampusApiClient.getAttendance(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AttendanceRecordDto>> = executeJson(
    method = "GET",
    path = "/attendance",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AttendanceRecordDto.serializer()),
)

suspend fun CampusApiClient.createAttendance(
    request: CreateAttendanceRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<AttendanceRecordDto> = executeJson(
    method = "POST",
    path = "/attendance",
    jsonBody = json.encodeToString(CreateAttendanceRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(AttendanceRecordDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.saveAttendanceSession(
    request: SaveAttendanceSessionRequest,
): ApiResult<SaveAttendanceSessionResponse> = executeJson(
    method = "POST",
    path = "/attendance/sessions",
    jsonBody = json.encodeToString(SaveAttendanceSessionRequest.serializer(), request),
    deserializer = ApiResponse.serializer(SaveAttendanceSessionResponse.serializer()),
).map { it.data }

suspend fun CampusApiClient.getAttendanceExcuses(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AttendanceExcuseDto>> = executeJson(
    method = "GET",
    path = "/attendance/excuses",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AttendanceExcuseDto.serializer()),
)

suspend fun CampusApiClient.submitAttendanceExcuse(
    request: AttendanceExcuseRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/attendance/excuses",
    jsonBody = json.encodeToString(AttendanceExcuseRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
)

suspend fun CampusApiClient.approveAttendanceExcuse(excuseId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/attendance/excuses/$excuseId/approve",
    jsonBody = "{}",
)

suspend fun CampusApiClient.rejectAttendanceExcuse(excuseId: String): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/attendance/excuses/$excuseId/reject",
    jsonBody = "{}",
)

suspend fun CampusApiClient.getGrades(
    page: Int = 1,
    perPage: Int = 50,
    studentId: String? = null,
    courseOfferingId: String? = null,
): ApiResult<PaginatedApiResponse<GradeDto>> {
    val query = buildMap {
        put("page", page.toString())
        put("per_page", perPage.toString())
        if (!studentId.isNullOrBlank()) put("student_id", studentId)
        if (!courseOfferingId.isNullOrBlank()) put("course_offering_id", courseOfferingId)
    }
    return executeJson(
        method = "GET",
        path = "/grades",
        queryParams = query,
        deserializer = PaginatedApiResponse.serializer(GradeDto.serializer()),
    )
}

suspend fun CampusApiClient.createGrade(
    request: CreateGradeRequest,
    idempotencyKey: String = newIdempotencyKey(),
): ApiResult<GradeDto> = executeJson(
    method = "POST",
    path = "/grades",
    jsonBody = json.encodeToString(CreateGradeRequest.serializer(), request),
    idempotencyKey = idempotencyKey,
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.updateGrade(
    gradeId: String,
    request: UpdateGradeRequest,
): ApiResult<GradeDto> = executeJson(
    method = "PUT",
    path = "/grades/$gradeId",
    jsonBody = json.encodeToString(UpdateGradeRequest.serializer(), request),
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.batchUpdateGrades(
    request: BatchGradesRequest,
): ApiResult<BatchGradesResponse> = executeJson(
    method = "POST",
    path = "/grades/batch",
    jsonBody = json.encodeToString(BatchGradesRequest.serializer(), request),
    deserializer = ApiResponse.serializer(BatchGradesResponse.serializer()),
).map { it.data }

suspend fun CampusApiClient.publishGrade(gradeId: String): ApiResult<GradeDto> = executeJson(
    method = "POST",
    path = "/grades/$gradeId/publish",
    jsonBody = "{}",
    deserializer = ApiResponse.serializer(GradeDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.createGradeAmendment(
    gradeId: String,
    request: CreateGradeAmendmentRequest,
): ApiResult<Unit> = executeUnit(
    method = "POST",
    path = "/grades/$gradeId/amendments",
    jsonBody = json.encodeToString(CreateGradeAmendmentRequest.serializer(), request),
)

suspend fun CampusApiClient.getAssignments(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AssignmentDto>> = executeJson(
    method = "GET",
    path = "/assignments",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AssignmentDto.serializer()),
)

suspend fun CampusApiClient.createAssignment(request: CreateAssignmentRequest): ApiResult<AssignmentDto> = executeJson(
    method = "POST",
    path = "/assignments",
    jsonBody = json.encodeToString(CreateAssignmentRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AssignmentDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getAssignmentSubmissions(
    assignmentId: String,
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<AssignmentSubmissionDto>> = executeJson(
    method = "GET",
    path = "/assignments/$assignmentId/submissions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(AssignmentSubmissionDto.serializer()),
)

suspend fun CampusApiClient.submitAssignment(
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

suspend fun CampusApiClient.gradeAssignmentSubmission(
    assignmentId: String,
    submissionId: String,
    request: GradeSubmissionRequest,
): ApiResult<AssignmentSubmissionDto> = executeJson(
    method = "POST",
    path = "/assignments/$assignmentId/submissions/$submissionId/grade",
    jsonBody = json.encodeToString(GradeSubmissionRequest.serializer(), request),
    deserializer = ApiResponse.serializer(AssignmentSubmissionDto.serializer()),
).map { it.data }

suspend fun CampusApiClient.getOfferingRoster(
    offeringId: String,
): ApiResult<List<CourseRosterEntryDto>> = executeJson(
    method = "GET",
    path = "/offerings/$offeringId/roster",
    deserializer = ApiResponse.serializer(ListSerializer(CourseRosterEntryDto.serializer())),
).map { it.data }

suspend fun CampusApiClient.getCourseSections(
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
