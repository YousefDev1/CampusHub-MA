package com.sgu.app

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.SguSnapshotCacheCodec
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.model.AttendanceExcuse
import com.sgu.app.core.model.ChatAttachment
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.DepartmentContact
import com.sgu.app.core.model.ExcuseStatus
import com.sgu.app.core.model.FinanceAssessment
import com.sgu.app.core.model.PaymentTransactionItem
import com.sgu.app.core.model.PlatformPolicyConfig
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.InMemoryTokenStorage
import com.sgu.app.core.network.SguApiClient
import com.sgu.app.features.finance.FinanceViewModel
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceAndViewOnlyRbacTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private fun awaitCondition(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(15)
        }
        assertTrue("Timed out waiting for async condition", condition())
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun testUser(role: UserRole): User = User(
        id = "u_${role.name.lowercase()}",
        nameEn = "Test ${role.displayNameEn}",
        nameAr = "مستخدم ${role.displayNameAr}",
        email = "${role.name.lowercase()}@sgu.edu.eg",
        role = role,
        universityId = "20260001",
        facultyEn = "Engineering",
        facultyAr = "الهندسة",
        departmentEn = "CS",
        departmentAr = "علوم الحاسب",
        avatarInitials = "TU",
    )

    private fun newSessionStore(role: UserRole): UserSessionStore = UserSessionStore("dev-fin-test").apply {
        update { it.copy(isAuthenticated = true, currentUser = testUser(role)) }
    }

    @Test
    fun rbacEnforcesViewOnlyForNonStudentsWithAttendanceException() {
        val nonStudentRoles = UserRole.entries.filter { it != UserRole.STUDENT }
        for (role in nonStudentRoles) {
            assertFalse("$role must not manage personal finance", SguRbac.canPerform(role, SguPermission.MANAGE_PERSONAL_FINANCE))
            assertFalse("$role must not access SubmitServiceRequest", SguRbac.canAccessRoute(role, SguRoute.SubmitServiceRequest()))
            assertFalse("$role must not access CreateTicket", SguRbac.canAccessRoute(role, SguRoute.CreateTicket))
            assertFalse("$role must not access SubmitComplaint", SguRbac.canAccessRoute(role, SguRoute.SubmitComplaint))
            assertFalse("$role must not access CourseRegistration", SguRbac.canAccessRoute(role, SguRoute.CourseRegistration))
        }

        // Student permissions
        assertTrue(SguRbac.canPerform(UserRole.STUDENT, SguPermission.MANAGE_PERSONAL_FINANCE))
        assertTrue(SguRbac.canAccessRoute(UserRole.STUDENT, SguRoute.FinanceHub))
        assertTrue(SguRbac.canAccessRoute(UserRole.STUDENT, SguRoute.FinanceTransactions))
        assertFalse(SguRbac.canAccessRoute(UserRole.STUDENT, SguRoute.InstructorAttendance))

        // Teaching Assistant explicit exception: Attendance & Excuses
        assertTrue(SguRbac.canPerform(UserRole.TEACHING_ASSISTANT, SguPermission.MANAGE_ATTENDANCE))
        assertTrue(SguRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, SguRoute.InstructorAttendance))

        // Finance staff and Admin can view FinanceHub, but cannot initiate personal payments
        assertTrue(SguRbac.canAccessRoute(UserRole.STAFF_FINANCE, SguRoute.FinanceHub))
        assertTrue(SguRbac.canAccessRoute(UserRole.ADMIN, SguRoute.FinanceHub))
        assertFalse(SguRbac.canAccessRoute(UserRole.STAFF_GENERAL, SguRoute.FinanceHub))
    }

    @Test
    fun financeViewModelReusesIdempotencyKeyAcrossRetriesAndClearsOnSuccess() {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(503).setBody("""{"message":"Service busy"}"""))
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """{"data":{"id":"pi_1","assessment_id":"ass_1","provider":"stripe","amount":5000.0,"currency":"EGP","status":"requires_payment_method","client_secret":"sec_123"}}"""
                )
            )
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[],"meta":{"current_page":1,"last_page":1}}"""))
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[],"meta":{"current_page":1,"last_page":1}}"""))

            val tokenStorage = InMemoryTokenStorage("tok_student", "ref_student")
            val apiClient = SguApiClient(tokenStorage = tokenStorage, baseUrl = server.url("/api/v1").toString().trimEnd('/'))
            val syncService = SguRemoteSyncService(apiClient = apiClient, tokenStorage = tokenStorage)
            val snapshotStore = SguRepository(SguDataSnapshot())
            val sessionStore = newSessionStore(UserRole.STUDENT)

            val vm = FinanceViewModel(syncService, snapshotStore, sessionStore)

            var firstResult: Boolean? = null
            vm.createPaymentIntent(assessmentId = "ass_1", provider = "stripe", amount = 5000.0) { firstResult = it }
            awaitCondition { firstResult != null && !vm.uiState.value.isMutating }
            assertEquals(false, firstResult)
            val key1 = vm.uiState.value.pendingIdempotencyKey
            assertNotNull("Pending idempotency key should be retained on retryable failure", key1)

            var secondResult: Boolean? = null
            vm.createPaymentIntent(assessmentId = "ass_1", provider = "stripe", amount = 5000.0) { secondResult = it }
            awaitCondition { secondResult != null && !vm.uiState.value.isMutating }
            assertEquals(true, secondResult)
            assertEquals(null, vm.uiState.value.pendingIdempotencyKey)
            assertEquals("pi_1", vm.uiState.value.lastPaymentIntent?.id)

            val req1 = server.takeRequest()
            val req2 = server.takeRequest()
            assertEquals(key1, req1.getHeader("Idempotency-Key"))
            assertEquals(key1, req2.getHeader("Idempotency-Key"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun financeViewModelRejectsNonStudentMutationsAndShortRefundReason() {
        val snapshotStore = SguRepository(SguDataSnapshot())
        val sessionStore = newSessionStore(UserRole.STAFF_FINANCE)
        val tokenStorage = InMemoryTokenStorage("tok_fin", "ref_fin")
        val apiClient = SguApiClient(tokenStorage = tokenStorage, baseUrl = "https://example.invalid/api/v1")
        val vm = FinanceViewModel(SguRemoteSyncService(apiClient, tokenStorage), snapshotStore, sessionStore)

        var allowed: Boolean? = null
        vm.createPaymentIntent("ass_1", "stripe", 100.0) { allowed = it }
        assertEquals(false, allowed)
        assertTrue(vm.uiState.value.isBannerError)

        sessionStore.update { it.copy(currentUser = testUser(UserRole.STUDENT)) }
        var refundOk: Boolean? = null
        vm.requestRefund(transactionId = "tx_1", amount = 100.0, reason = "no") { refundOk = it }
        assertEquals(false, refundOk)
        assertTrue(vm.uiState.value.isBannerError)
    }

    @Test
    fun snapshotCacheCodecRoundTripsFinanceExcusesPolicyAndAttachments() {
        val original = SguDataSnapshot(
            financeAssessments = listOf(
                FinanceAssessment(
                    id = "fa_1",
                    studentId = "42",
                    termId = "t1",
                    feeTypeCode = "TUITION",
                    title = "Fall Tuition",
                    totalAmount = 15000.0,
                    paidAmount = 5000.0,
                    currency = "EGP",
                    status = "partially_paid",
                    dueAt = "2026-10-15",
                    createdAt = "2026-09-01",
                )
            ),
            paymentTransactions = listOf(
                PaymentTransactionItem(
                    id = "tx_1",
                    assessmentId = "fa_1",
                    paymentIntentId = "pi_1",
                    providerTransactionId = "ch_1",
                    amount = 5000.0,
                    currency = "EGP",
                    type = "charge",
                    status = "succeeded",
                    provider = "stripe",
                    createdAt = "2026-09-10",
                )
            ),
            attendanceExcuses = listOf(
                AttendanceExcuse(
                    id = "exc_1",
                    attendanceRecordId = "att_1",
                    studentId = "42",
                    studentNameEn = "Yousef",
                    studentNameAr = "يوسف",
                    courseCode = "CS301",
                    courseNameEn = "Algorithms",
                    courseNameAr = "الخوارزميات",
                    sessionDate = "2026-10-05",
                    reason = "Medical report",
                    status = ExcuseStatus.PENDING,
                )
            ),
            platformPolicy = PlatformPolicyConfig(
                maintenanceEnabled = false,
                minAndroidVersion = "1.2.0",
                libraryMaxActiveLoans = 5,
                libraryLoanDays = 14,
                libraryReservationDays = 3,
                registrationOpen = true,
            ),
            departmentContacts = listOf(
                DepartmentContact(
                    id = "dep_1",
                    departmentEn = "Computer Science",
                    departmentAr = "علوم الحاسب",
                    facultyEn = "",
                    facultyAr = "",
                    headNameEn = "Dr. Ahmed",
                    headNameAr = "د. أحمد",
                    email = "cs@sgu.edu.eg",
                    phone = "0100000000",
                    officeLocationEn = "Bldg A",
                    officeLocationAr = "مبنى أ",
                    officeHoursEn = "9-3",
                    officeHoursAr = "9-3",
                )
            ),
            timetable = listOf(
                TimetableEntry(
                    id = "tt_1",
                    courseId = "c_1",
                    courseCode = "CS301",
                    courseNameEn = "Algorithms",
                    courseNameAr = "الخوارزميات",
                    dayOfWeekEn = "Sunday",
                    dayOfWeekAr = "الأحد",
                    startTime = "09:00",
                    endTime = "10:30",
                    room = "A-101",
                    buildingEn = "Bldg A",
                    buildingAr = "مبنى أ",
                    typeEn = "Lecture",
                    typeAr = "محاضرة",
                    instructorEn = "Dr. Ali",
                    instructorAr = "د. علي",
                    dayIndex = 0,
                    offeringId = "off_1",
                )
            ),
            chatMessages = listOf(
                ChatMessage(
                    id = "m_1",
                    conversationId = "conv_1",
                    senderId = "u_1",
                    senderNameEn = "Ali",
                    senderNameAr = "علي",
                    textEn = "See attached",
                    textAr = "انظر المرفق",
                    timestamp = "2026-10-01 10:00",
                    isFromMe = true,
                    attachment = ChatAttachment(id = "att_1", fileName = "syllabus.pdf", fileType = "pdf", fileSize = "1 MB"),
                )
            ),
        )

        val encoded = SguSnapshotCacheCodec.encode(original)
        val decoded = SguSnapshotCacheCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.financeAssessments.size)
        assertEquals(10000.0, decoded.financeAssessments.first().remainingAmount, 0.01)
        assertEquals(1, decoded.paymentTransactions.size)
        assertEquals(1, decoded.attendanceExcuses.size)
        assertEquals(5, decoded.platformPolicy.libraryMaxActiveLoans)
        assertEquals("off_1", decoded.timetable.first().offeringId)
        assertEquals("syllabus.pdf", decoded.chatMessages.first().attachment?.fileName)
    }
}
