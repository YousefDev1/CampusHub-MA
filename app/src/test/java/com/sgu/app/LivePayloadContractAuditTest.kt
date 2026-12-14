package com.sgu.app

import com.sgu.app.core.data.SguBackendMapper
import com.sgu.app.core.data.mapAttendanceExcuse
import com.sgu.app.core.data.mapper.mapPaymentTransaction
import com.sgu.app.core.data.parsePlatformPolicy
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.network.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Feeds sanitized live-like JSON payloads (and optional local live dumps)
 * directly into every Android Kotlinx Serialization DTO to expose any
 * type, nullability, PHP empty-array-vs-object, or field mismatch.
 */
class LivePayloadContractAuditTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Test
    fun auditAll40BundledContractFixturesAgainstAndroidDtos() {
        val loader = javaClass.classLoader
            ?: error("Test ClassLoader unavailable")
        val failures = auditAll40Contracts { name ->
            loader.getResourceAsStream("contracts/$name.json")
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        }
        if (failures.isNotEmpty()) {
            fail("BUNDLED CONTRACT JSON DESERIALIZATION FAILURES (${failures.size}):\n" + failures.joinToString("\n"))
        }

        // Also verify nullable personal_details contract when backend returns {"data": null}
        val nullPersonal = json.decodeFromString(
            ApiResponse.serializer(StudentPersonalDetailsDto.serializer().nullable),
            """{"data": null}""",
        )
        assertNull(nullPersonal.data)
    }

    @Test
    fun auditOptionalLocalLiveDumpAgainstAndroidDtos() {
        val overridePath = System.getenv("SGU_LIVE_CONTRACTS_DIR")?.takeIf { it.isNotBlank() }
        val dir = overridePath?.let(::File) ?: File("/tmp/sgu_live_full")
        assumeTrue(
            "Optional local live payload dump not found at ${dir.path}; skipping live override audit.",
            dir.exists() && dir.isDirectory,
        )

        val failures = auditAll40Contracts { name ->
            val file = File(dir, "$name.json")
            if (file.exists()) file.readText(Charsets.UTF_8) else null
        }
        if (failures.isNotEmpty()) {
            fail("LIVE PRODUCTION JSON DESERIALIZATION FAILURES (${failures.size}):\n" + failures.joinToString("\n"))
        }
    }

    private fun auditAll40Contracts(loadPayload: (String) -> String?): List<String> {
        val failures = mutableListOf<String>()

        fun <T> check(name: String, block: (String) -> T) {
            val raw = loadPayload(name)
            if (raw == null) {
                failures += "$name: fixture missing"
                return
            }
            runCatching { block(raw) }.onFailure { err ->
                failures += "$name -> ${err::class.simpleName}: ${err.message?.take(220)}"
            }
        }

        check("auth_me") { json.decodeFromString(ApiResponse.serializer(AuthMeDto.serializer()), it) }
        check("academic_profile") { json.decodeFromString(ApiResponse.serializer(AcademicProfileDto.serializer()), it) }
        check("personal_details") { json.decodeFromString(ApiResponse.serializer(StudentPersonalDetailsDto.serializer().nullable), it) }
        check("courses") { json.decodeFromString(PaginatedApiResponse.serializer(CourseDto.serializer()), it) }
        check("offerings") { json.decodeFromString(PaginatedApiResponse.serializer(CourseOfferingDto.serializer()), it) }
        check("enrollments") { json.decodeFromString(PaginatedApiResponse.serializer(EnrollmentDto.serializer()), it) }
        check("class_sessions") { json.decodeFromString(PaginatedApiResponse.serializer(ClassSessionDto.serializer()), it) }
        check("exam_sessions") { json.decodeFromString(PaginatedApiResponse.serializer(ExamSessionDto.serializer()), it) }
        check("grades") { json.decodeFromString(PaginatedApiResponse.serializer(GradeDto.serializer()), it) }
        check("assignments") { json.decodeFromString(PaginatedApiResponse.serializer(AssignmentDto.serializer()), it) }
        check("attendance") { json.decodeFromString(PaginatedApiResponse.serializer(AttendanceRecordDto.serializer()), it) }
        check("announcements") { json.decodeFromString(PaginatedApiResponse.serializer(AnnouncementDto.serializer()), it) }
        check("notifications") { json.decodeFromString(PaginatedApiResponse.serializer(NotificationDto.serializer()), it) }
        check("notif_prefs") { json.decodeFromString(ApiResponse.serializer(ListSerializer(NotificationPreferenceRowDto.serializer())), it) }
        check("events") { json.decodeFromString(PaginatedApiResponse.serializer(EventDto.serializer()), it) }
        check("service_catalogue") { json.decodeFromString(ApiResponse.serializer(ListSerializer(ServiceCatalogueDto.serializer())), it) }
        check("service_requests") { json.decodeFromString(PaginatedApiResponse.serializer(ServiceRequestDto.serializer()), it) }
        check("complaints") { json.decodeFromString(PaginatedApiResponse.serializer(ComplaintDto.serializer()), it) }
        check("support_tickets") { json.decodeFromString(PaginatedApiResponse.serializer(SupportTicketDto.serializer()), it) }
        check("faqs") { json.decodeFromString(ApiResponse.serializer(ListSerializer(FaqDto.serializer())), it) }
        check("conversations") { json.decodeFromString(PaginatedApiResponse.serializer(ConversationDto.serializer()), it) }
        check("community_posts") { json.decodeFromString(PaginatedApiResponse.serializer(CommunityPostDto.serializer()), it) }
        check("library_books") { json.decodeFromString(PaginatedApiResponse.serializer(LibraryBookDto.serializer()), it) }
        check("library_reservations") { json.decodeFromString(PaginatedApiResponse.serializer(LibraryReservationDto.serializer()), it) }
        check("library_history") { json.decodeFromString(PaginatedApiResponse.serializer(LibraryLoanDto.serializer()), it) }
        check("faculties") { json.decodeFromString(PaginatedApiResponse.serializer(FacultyDto.serializer()), it) }
        check("departments") { json.decodeFromString(PaginatedApiResponse.serializer(DepartmentDto.serializer()), it) }
        check("rooms") { json.decodeFromString(PaginatedApiResponse.serializer(RoomDto.serializer()), it) }
        check("dept_contacts") { json.decodeFromString(ApiResponse.serializer(ListSerializer(DepartmentDto.serializer())), it) }
        check("admin_users") { json.decodeFromString(PaginatedApiResponse.serializer(DirectoryUserDto.serializer()), it) }
        check("admin_roles") { json.decodeFromString(ApiResponse.serializer(ListSerializer(AuthRoleDto.serializer())), it) }
        check("admin_audit_logs") { json.decodeFromString(PaginatedApiResponse.serializer(AuditLogDto.serializer()), it) }
        check("admin_analytics") { json.decodeFromString(ApiResponse.serializer(AnalyticsDto.serializer()), it) }
        check("admin_system_settings") { json.decodeFromString(ApiResponse.serializer(ListSerializer(SystemSettingDto.serializer())), it) }
        check("finance_assessments") {
            val res = json.decodeFromString(PaginatedApiResponse.serializer(FinanceAssessmentDto.serializer()), it)
            val mapped = res.data.map { dto -> dto.toDomain() }
            assertEquals(2, mapped.size)
            assertEquals(8500.0, mapped[0].remainingAmount, 0.01)
            assertTrue(mapped[1].isPayable)
        }
        check("finance_transactions") {
            val res = json.decodeFromString(PaginatedApiResponse.serializer(PaymentTransactionDto.serializer()), it)
            val mapped = res.data.map { dto -> SguBackendMapper.mapPaymentTransaction(dto) }
            assertEquals(1, mapped.size)
            assertTrue(mapped[0].isRefundEligible)
        }
        check("attendance_excuses") {
            val res = json.decodeFromString(PaginatedApiResponse.serializer(AttendanceExcuseDto.serializer()), it)
            val mapped = res.data.map { dto -> SguBackendMapper.mapAttendanceExcuse(dto, emptyMap()) }
            assertEquals(2, mapped.size)
        }
        check("platform_settings") {
            val res = json.decodeFromString(ApiResponse.serializer(ListSerializer(SystemSettingDto.serializer())), it)
            val policy = SguBackendMapper.parsePlatformPolicy(res.data)
            assertEquals(5, policy.libraryMaxActiveLoans)
            assertEquals(14, policy.libraryLoanDays)
            assertEquals(3, policy.libraryReservationDays)
            assertTrue(policy.registrationOpen)
        }

        return failures
    }
}
