package com.sgu.app.core.network

import kotlinx.serialization.builtins.ListSerializer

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

suspend fun SguApiClient.getClassSessions(
    page: Int = 1,
    perPage: Int = 50,
): ApiResult<PaginatedApiResponse<ClassSessionDto>> = executeJson(
    method = "GET",
    path = "/class-sessions",
    queryParams = mapOf("page" to page.toString(), "per_page" to perPage.toString()),
    deserializer = PaginatedApiResponse.serializer(ClassSessionDto.serializer()),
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

