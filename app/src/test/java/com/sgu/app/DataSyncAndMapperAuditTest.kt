package com.sgu.app

import com.sgu.app.core.data.*
import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.AssignmentDto
import com.sgu.app.core.network.*
import com.sgu.app.core.network.CommunityPostDto
import com.sgu.app.core.network.CourseDto
import com.sgu.app.core.network.CourseOfferingDto
import com.sgu.app.core.network.DepartmentDto
import com.sgu.app.core.network.EnrollmentDto
import com.sgu.app.core.network.FacultyDto
import com.sgu.app.core.network.GradeDto
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.network.LibraryBookDto
import com.sgu.app.core.network.LibraryLoanDto
import com.sgu.app.core.network.ServiceRequestDto
import com.sgu.app.core.network.SupportTicketDetailData
import com.sgu.app.core.network.SupportTicketDto
import com.sgu.app.core.network.SupportTicketMessageDto
import com.sgu.app.core.network.TermDto
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.TimeZone

class DataSyncAndMapperAuditTest {

    private lateinit var server: MockWebServer
    private lateinit var tokenStorage: InMemoryTokenStorage
    private lateinit var apiClient: SguApiClient
    private lateinit var syncService: SguRemoteSyncService
    private lateinit var originalDefaultTimeZone: TimeZone

    @Before
    fun setUp() {
        originalDefaultTimeZone = TimeZone.getDefault()
        server = MockWebServer()
        server.start()
        tokenStorage = InMemoryTokenStorage(
            initialAccessToken = "test-access-token",
            initialRefreshToken = "test-refresh-token",
        )
        apiClient = SguApiClient(
            tokenStorage = tokenStorage,
            baseUrl = server.url("/api/v1").toString(),
        )
        syncService = SguRemoteSyncService(apiClient, tokenStorage)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalDefaultTimeZone)
        server.shutdown()
    }

    private fun testUser(
        id: String,
        nameEn: String,
        nameAr: String,
        role: UserRole,
        studentNumericId: String = "",
    ) = User(
        id = id,
        nameEn = nameEn,
        nameAr = nameAr,
        email = "$id@sgu.edu.eg",
        role = role,
        universityId = id,
        facultyEn = "Engineering",
        facultyAr = "الهندسة",
        departmentEn = "CS",
        departmentAr = "علوم الحاسب",
        avatarInitials = "TU",
        studentNumericId = studentNumericId,
    )

    // -----------------------------------------------------------------------
    // 1. T-018 (ISSUE-09): No positional (index + 1) or size == 1 heuristics
    // -----------------------------------------------------------------------

    @Test
    fun buildIndexedMap_neverSynthesizesPositionalNumericKeys() {
        val courses = listOf(
            CourseDto(id = "01CRS_A", public_id = "01PUB_A", code = "CS101", title = "Intro"),
            CourseDto(id = "01CRS_B", code = "CS102", title = "Data Structures"),
        )
        val indexed = MapperUtils.buildIndexedMap(courses, { it.id }, { it.effectiveId })
        assertEquals("01CRS_A", indexed["01CRS_A"]?.id)
        assertEquals("01CRS_A", indexed["01PUB_A"]?.id)
        assertEquals("01CRS_B", indexed["01CRS_B"]?.id)
        assertNull(indexed["1"])
        assertNull(indexed["2"])
    }

    @Test
    fun mappers_doNotFalseMatchUnrelatedSingleItemsWhenSizeIsOne() {
        val singleDept = mapOf("dept-1" to DepartmentDto(id = "dept-1", name = "Math", code = "MATH"))
        val singleTerm = mapOf("term-1" to TermDto(id = "term-1", name = "Spring 2027"))
        val singleFaculty = mapOf("fac-1" to FacultyDto(id = "fac-1", name = "Science", code = "SCI"))
        val singleCourse = mapOf("crs-1" to CourseDto(id = "crs-1", code = "MATH101", title = "Calculus"))
        val singleOffering = mapOf("off-1" to CourseOfferingDto(id = "off-1", course_id = "crs-1", term_id = "term-1"))
        val singleBook = mapOf("bk-1" to LibraryBookDto(id = "bk-1", title = "Clean Code", author = "Uncle Bob"))

        val mappedCourse = SguBackendMapper.mapCourse(
            dto = CourseDto(id = "crs-99", department_id = "dept-999", code = "CS999", title = "Compilers"),
            offerings = listOf(CourseOfferingDto(id = "off-1", course_id = "crs-1", term_id = "term-1")),
            enrolledOfferingIds = setOf("off-1"),
            departmentsById = singleDept,
            termsById = singleTerm,
            isSingleCourseCatalog = true,
            hasAnyActiveEnrollment = true,
        )
        assertFalse(mappedCourse.isEnrolled)
        assertEquals("", mappedCourse.offeringId)
        assertEquals("", mappedCourse.departmentEn)
        assertEquals("", mappedCourse.semesterEn)

        val mappedEnrollment = SguBackendMapper.mapEnrollment(
            dto = EnrollmentDto(id = "enr-9", course_offering_id = "off-999", status = "enrolled"),
            coursesById = singleCourse,
            offeringsById = singleOffering,
            termsById = singleTerm,
        )
        assertEquals("off-999", mappedEnrollment.courseCode)
        assertEquals("", mappedEnrollment.courseNameEn)
        assertEquals("", mappedEnrollment.semesterEn)

        val mappedGrade = SguBackendMapper.mapGrade(
            dto = GradeDto(id = "grd-9", course_offering_id = "off-999", numeric_score = 88.0),
            coursesById = singleCourse,
            offeringsById = singleOffering,
            termsById = singleTerm,
        )
        assertEquals("off-999", mappedGrade.courseCode)
        assertEquals("", mappedGrade.courseNameEn)
        assertEquals("", mappedGrade.semesterEn)

        val mappedAssignment = SguBackendMapper.mapAssignment(
            dto = AssignmentDto(id = "asg-9", course_offering_id = "off-999", title = "HW 1"),
            coursesById = singleCourse,
            offeringsById = singleOffering,
        )
        assertEquals("off-999", mappedAssignment.courseCode)

        val mappedLoan = SguBackendMapper.mapLibraryLoanHistory(
            dto = LibraryLoanDto(id = "ln-9", book_id = "bk-999", status = "borrowed"),
            booksById = singleBook,
        )
        assertEquals("", mappedLoan.titleEn)
        assertEquals("", mappedLoan.authorEn)

        val mappedDepartment = SguBackendMapper.mapDepartment(
            dto = DepartmentDto(id = "dep-9", faculty_id = "fac-999", name = "AI", code = "AI"),
            facultiesById = singleFaculty,
        )
        assertEquals("", mappedDepartment.facultyNameEn)
    }

    @Test
    fun mapServiceRequestAndTicket_readDtoRequesterAndDoNotStampStaffViewer() {
        val staffUser = testUser(id = "staff-1", nameEn = "Staff Member", nameAr = "موظف", role = UserRole.STAFF_STUDENT_AFFAIRS)
        val studentUser = testUser(id = "stu-1", nameEn = "Nour Tarek", nameAr = "نور طارق", role = UserRole.STUDENT)

        // Staff viewer with no requester in DTO payload -> must NOT stamp Staff Member
        val reqNoPayloadRequester = SguBackendMapper.mapServiceRequest(
            dto = ServiceRequestDto(id = "sr-1", title = "Transcript", status = "payment_pending"),
            currentUser = staffUser,
        )
        assertEquals("", reqNoPayloadRequester.requesterNameEn)
        assertEquals("", reqNoPayloadRequester.requesterId)
        assertEquals(RequestStatus.INFO_REQUESTED, reqNoPayloadRequester.status)

        // Staff viewer with requester in payload -> resolves payload requester (and usersById)
        val reqWithPayload = SguBackendMapper.mapServiceRequest(
            dto = ServiceRequestDto(
                id = "sr-2",
                title = "Certificate",
                status = "info_requested",
                payload = buildJsonObject {
                    put("requester_id", "stu-1")
                    put("requester_name", "Nour Tarek")
                },
            ),
            currentUser = staffUser,
            usersById = mapOf("stu-1" to studentUser),
        )
        assertEquals("stu-1", reqWithPayload.requesterId)
        assertEquals("Nour Tarek", reqWithPayload.requesterNameEn)
        assertEquals("نور طارق", reqWithPayload.requesterNameAr)
        assertEquals(RequestStatus.INFO_REQUESTED, reqWithPayload.status)

        // Student viewer fallback remains intact when viewing own request
        val studentOwnReq = SguBackendMapper.mapServiceRequest(
            dto = ServiceRequestDto(id = "sr-3", title = "Enrollment Proof", status = "pending"),
            currentUser = studentUser,
        )
        assertEquals("stu-1", studentOwnReq.requesterId)
        assertEquals("Nour Tarek", studentOwnReq.requesterNameEn)

        // Support ticket for staff viewer must NOT stamp staff user, and detail resolves from user message
        val staffTicketView = SguBackendMapper.mapSupportTicket(
            dto = SupportTicketDto(id = "tk-1", subject = "Portal error"),
            currentUser = staffUser,
        )
        assertEquals("", staffTicketView.requesterNameEn)

        val detailTicket = SguBackendMapper.mapSupportTicketDetail(
            detail = SupportTicketDetailData(
                ticket = SupportTicketDto(id = "tk-1", subject = "Portal error"),
                messages = listOf(
                    SupportTicketMessageDto(id = "m-1", user_id = "stu-1", body = "Help", is_staff = false),
                ),
            ),
            usersById = mapOf("stu-1" to studentUser),
            currentUser = staffUser,
        )
        assertEquals("Nour Tarek", detailTicket.requesterNameEn)
    }

    // -----------------------------------------------------------------------
    // 2. T-019 (ISSUE-10): UTC / offset timestamps convert to local timezone
    // -----------------------------------------------------------------------

    @Test
    fun timestampFormatting_convertsUtcAndOffsetsToDefaultTimezoneDeterministically() {
        TimeZone.setDefault(TimeZone.getTimeZone("GMT+02:00"))

        assertEquals("2026-12-01 12:00", SguBackendMapper.formatTimestamp("2026-12-01T10:00:00Z"))
        assertEquals("2026-12-01 12:00", MapperUtils.formatTimestamp("2026-12-01T10:00:00.123456Z"))
        assertEquals("2026-12-02 01:30", MapperUtils.formatTimestamp("2026-12-01T23:30:00Z"))
        assertEquals("2026-12-01 09:00", MapperUtils.formatTimestamp("2026-12-01T10:00:00+03:00"))
        assertEquals("2026-12-01 14:00", MapperUtils.formatTimestamp("2026-12-01 14:00:00"))

        assertEquals("2026-12-02", MapperUtils.extractDate("2026-12-01T23:30:00Z"))
        assertEquals("01:30", MapperUtils.extractTime("2026-12-01T23:30:00Z"))
        assertEquals("09:00", MapperUtils.extractTime("09:00:00"))
        assertEquals("", MapperUtils.extractTime("2026-12-01"))
        assertEquals(
            90,
            MapperUtils.computeDurationMinutes("2026-12-01T10:00:00Z", "2026-12-01T13:30:00+02:00"),
        )
    }

    // -----------------------------------------------------------------------
    // 3. ISSUE-27: Community hashtags & category mapping
    // -----------------------------------------------------------------------

    @Test
    fun mapCommunityPost_extractsHashtagsAndInfersCategory() {
        val taggedPost = SguBackendMapper.mapCommunityPost(
            CommunityPostDto(
                id = "post-1",
                content = "Sharing our #Research findings on #AI models",
            )
        )
        assertEquals(listOf("Research", "AI"), taggedPost.tags)
        assertEquals("Research", taggedPost.categoryEn)

        val plainPost = SguBackendMapper.mapCommunityPost(
            CommunityPostDto(id = "post-2", content = "Hello campus!")
        )
        assertTrue(plainPost.tags.isEmpty())
        assertEquals("", plainPost.categoryEn)
    }

    // -----------------------------------------------------------------------
    // 4. T-014 (ISSUE-05): fetch*Only preserves relations & real student grades
    // -----------------------------------------------------------------------

    @Test
    fun fetchOnlyMethods_fetchLookupsAndPreserveEntityRelations() = runBlocking {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val taUser = testUser(id = "ta-1", nameEn = "Dr. Hany", nameAr = "د. هاني", role = UserRole.TEACHING_ASSISTANT)

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/courses") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"crs-1","department_id":"dep-1","code":"CS301","title":"Algorithms","credits":3}]}"""
                    )
                    path.endsWith("/offerings") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"off-1","course_id":"crs-1","term_id":"trm-1","capacity":40,"enrolled_count":28}]}"""
                    )
                    path.endsWith("/enrollments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"enr-42","student_id":"stu-42","course_offering_id":"off-1","course_section_id":"sec-1","status":"enrolled"}]}"""
                    )
                    path.endsWith("/departments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"dep-1","name":"Computer Science","code":"CS"}]}"""
                    )
                    path.endsWith("/terms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"trm-1","name":"Fall 2026","code":"F26","is_current":true}]}"""
                    )
                    path.endsWith("/rooms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"rm-1","building":"Engineering B","code":"B-204","capacity":60,"room_type":"lecture_hall"}]}"""
                    )
                    path.endsWith("/users") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"stu-42","name":"Mona Adel","name_ar":"منى عادل","email":"mona@sgu.edu.eg","status":"active","roles":[{"id":1,"slug":"student","name":"Student"}]}]}"""
                    )
                    path.endsWith("/grades") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"grd-1","enrollment_id":"enr-42","course_offering_id":"off-1","student_id":"stu-42","numeric_score":91.5,"letter_grade":"A","status":"submitted","updated_at":"2026-12-01T10:00:00Z"}]}"""
                    )
                    path.endsWith("/class-sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"cls-1","course_section_id":"sec-1","room_id":"rm-1","day_of_week":2,"starts_at":"09:00:00","ends_at":"10:30:00"}]}"""
                    )
                    path.endsWith("/exam-sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"exm-1","course_offering_id":"off-1","room_id":"rm-1","exam_type":"final","starts_at":"2026-12-20T09:00:00Z","ends_at":"2026-12-20T11:00:00Z"}]}"""
                    )
                    path.endsWith("/attendance") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"att-1","enrollment_id":"enr-42","student_id":"stu-42","status":"present","present_count":9,"absent_count":1,"recorded_at":"2026-12-01T09:00:00Z"}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val coursesRes = syncService.fetchCoursesOnly()
        assertTrue(coursesRes is ApiResult.Success)
        val course = (coursesRes as ApiResult.Success).data.single()
        assertTrue(course.isEnrolled)
        assertEquals("Computer Science", course.departmentEn)
        assertEquals("Fall 2026", course.semesterEn)
        assertEquals(28, course.enrolledCount)

        val gradesRes = syncService.fetchGradesOnly(taUser)
        assertTrue(gradesRes is ApiResult.Success)
        val (gradeItems, gradeRows) = (gradesRes as ApiResult.Success).data
        assertEquals(1, gradeItems.size)
        assertEquals("CS301", gradeItems.single().courseCode)
        assertEquals("stu-42", gradeItems.single().studentId)
        assertEquals("Mona Adel", gradeItems.single().studentNameEn)
        val row = gradeRows.single()
        assertEquals("stu-42", row.studentId)
        assertEquals("Mona Adel", row.studentNameEn)
        assertEquals("منى عادل", row.studentNameAr)
        assertEquals("CS301", row.courseCode)
        assertEquals(91.5, row.totalScore, 0.01)
        assertEquals(91.5, row.finalScore, 0.01)
        assertEquals("2026-12-01 10:00", row.updatedAt)

        val timetableRes = syncService.fetchTimetableOnly()
        assertTrue(timetableRes is ApiResult.Success)
        val entry = (timetableRes as ApiResult.Success).data.single()
        assertEquals("CS301", entry.courseCode)
        assertEquals("Algorithms", entry.courseNameEn)
        assertEquals("B-204", entry.room)
        assertEquals("Engineering B", entry.buildingEn)

        val examsRes = syncService.fetchExamsOnly()
        assertTrue(examsRes is ApiResult.Success)
        val exam = (examsRes as ApiResult.Success).data.single()
        assertEquals("CS301", exam.courseCode)
        assertEquals("Algorithms", exam.courseNameEn)
        assertEquals("B-204", exam.hall)
        assertEquals(120, exam.durationMinutes)

        val attRes = syncService.fetchAttendanceOnly()
        assertTrue(attRes is ApiResult.Success)
        val att = (attRes as ApiResult.Success).data.single()
        assertEquals("CS301", att.courseCode)
        assertEquals("Algorithms", att.courseNameEn)
        assertEquals("Mona Adel", att.studentNameEn)
    }

    // -----------------------------------------------------------------------
    // 5. T-015 (ISSUE-06): Role/capability-aware initial hydration for TA/Staff
    // -----------------------------------------------------------------------

    @Test
    fun login_teachingAssistantHydratesCoursesTimetableRoomsTermsAndStudentGradeRows() = runBlocking {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/auth/login") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"user":{"id":"ta-1","name":"Dr. Hany","email":"hany@sgu.edu.eg"},"access_token":"tok-ta","refresh_token":"ref-ta"}}"""
                    )
                    path.endsWith("/auth/me") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"id":"ta-1","name":"Dr. Hany","email":"hany@sgu.edu.eg","status":"active","roles":[{"id":6,"slug":"instructor","name":"Instructor"}]}}"""
                    )
                    path.endsWith("/instructor/dashboard") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"role":"instructor","user_id":"ta-1","institution_id":1}}"""
                    )
                    path.endsWith("/sync/delta") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":{"server_time":"2026-12-01T10:00:00Z","entities":{}}}"""
                    )
                    path.endsWith("/courses") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"crs-1","department_id":"dep-1","code":"CS201","title":"Operating Systems","credits":3}]}"""
                    )
                    path.endsWith("/offerings") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"off-1","course_id":"crs-1","term_id":"trm-1","capacity":50,"enrolled_count":35}]}"""
                    )
                    path.endsWith("/enrollments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"enr-7","student_id":"stu-7","course_offering_id":"off-1","course_section_id":"sec-7","status":"enrolled"}]}"""
                    )
                    path.endsWith("/grades") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"grd-7","enrollment_id":"enr-7","course_offering_id":"off-1","student_id":"stu-7","numeric_score":86.0,"letter_grade":"A-","status":"draft"}]}"""
                    )
                    path.endsWith("/class-sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"cls-7","course_section_id":"sec-7","room_id":"rm-7","day_of_week":1,"starts_at":"10:00:00","ends_at":"11:30:00"}]}"""
                    )
                    path.endsWith("/rooms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"rm-7","building":"Main","code":"LAB-3","capacity":30,"room_type":"computer_lab"}]}"""
                    )
                    path.endsWith("/terms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"trm-1","name":"Fall 2026","code":"F26","is_current":true}]}"""
                    )
                    path.endsWith("/users") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"stu-7","name":"Youssef Karim","email":"youssef@sgu.edu.eg","status":"active","roles":[{"id":1,"slug":"student","name":"Student"}]}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val res = syncService.login("hany@sgu.edu.eg", "Secret123!", "dev-ta", "Pixel")
        assertTrue(res is ApiResult.Success)
        val snap = (res as ApiResult.Success).data.snapshot

        assertEquals(1, snap.courses.size)
        assertEquals("CS201", snap.courses.single().code)
        assertEquals("Fall 2026", snap.currentTermLabel)
        assertEquals(1, snap.roomsAndBuildings.size)
        assertEquals("LAB-3", snap.roomsAndBuildings.single().roomCode)
        assertEquals(1, snap.timetable.size)
        assertEquals("LAB-3", snap.timetable.single().room)
        assertEquals(1, snap.studentGradeRows.size)
        val gradeRow = snap.studentGradeRows.single()
        assertEquals("stu-7", gradeRow.studentId)
        assertEquals("Youssef Karim", gradeRow.studentNameEn)
        assertEquals("CS201", gradeRow.courseCode)
    }

    @Test
    fun fetchCourseRegistrationBundle_scopesEnrollmentsToCurrentStudentAndMapsInstructorAndSchedule() = runBlocking {
        val studentUser = testUser(
            id = "01STU1",
            nameEn = "Omar Ahmed",
            nameAr = "عمر أحمد",
            role = UserRole.STUDENT,
        ).copy(studentNumericId = "1", universityId = "20230001")

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val path = request.requestUrl?.encodedPath.orEmpty()
                return when {
                    path.endsWith("/courses") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"crs-1","department_id":"dep-1","code":"CS301","title":"Algorithms","credits":3},{"id":"crs-2","department_id":"dep-1","code":"CS302","title":"Networks","credits":3}]}"""
                    )
                    path.endsWith("/offerings") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"off-closed","course_id":"crs-1","term_id":"trm-old","capacity":30,"enrolled_count":30,"status":"closed"},{"id":"off-open","course_id":"crs-1","term_id":"trm-cur","capacity":40,"enrolled_count":12,"status":"open"},{"id":"off-2","course_id":"crs-2","term_id":"trm-cur","capacity":50,"enrolled_count":10,"status":"open"}]}"""
                    )
                    path.endsWith("/enrollments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"enr-1","student_id":"1","course_offering_id":"off-open","status":"enrolled","enrolled_at":"2026-09-01T08:00:00Z"},{"id":"enr-99","student_id":"99","course_offering_id":"off-2","status":"enrolled","enrolled_at":"2026-09-01T08:00:00Z"}]}"""
                    )
                    path.endsWith("/class-sessions") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"cls-1","course_offering_id":"off-open","day_of_week":1,"starts_at":"09:00:00","ends_at":"10:30:00","instructor_name":"Dr. Salma"}]}"""
                    )
                    path.endsWith("/departments") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"dep-1","name":"Computer Science","code":"CS"}]}"""
                    )
                    path.endsWith("/terms") -> MockResponse().setResponseCode(200).setBody(
                        """{"data":[{"id":"trm-old","name":"Spring 2026","code":"S26","is_current":false},{"id":"trm-cur","name":"Fall 2026","code":"F26","is_current":true}]}"""
                    )
                    else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                }
            }
        }

        val res = syncService.fetchCourseRegistrationBundle(studentUser)
        assertTrue(res is ApiResult.Success)
        val (courses, enrollments) = (res as ApiResult.Success).data

        val cs301 = courses.first { it.code == "CS301" }
        assertTrue(cs301.isEnrolled)
        assertEquals("off-open", cs301.offeringId)
        assertEquals("Fall 2026", cs301.semesterEn)
        assertEquals("Dr. Salma", cs301.instructorEn)
        assertTrue(cs301.scheduleSummaryEn.contains("09:00"))

        val cs302 = courses.first { it.code == "CS302" }
        assertFalse("Other student's enrollment must not mark CS302 as enrolled", cs302.isEnrolled)

        assertEquals(1, enrollments.size)
        assertEquals("enr-1", enrollments.single().id)
        assertEquals("1", enrollments.single().studentId)
    }
}
