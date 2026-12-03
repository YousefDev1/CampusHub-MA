package com.sgu.app

import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.CampusSnapshotStore
import com.sgu.app.data.SnapshotDiskCacheCodec
import com.sgu.app.data.mapper.toDomain
import com.sgu.app.network.FinanceAssessmentDto
import com.sgu.app.network.ProgramDto
import com.sgu.app.network.TermDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainMappersTest {

    @Test
    fun `FinanceAssessmentDto maps cents and nullable fields safely`() {
        val dto = FinanceAssessmentDto(
            id = "10",
            public_id = "pub-10",
            title = null,
            total_amount_cents = 150050L,
            paid_amount_cents = 50000L,
            currency = null,
            status = null,
        )
        val domain = dto.toDomain()
        assertEquals("pub-10", domain.id)
        assertEquals("", domain.title)
        assertEquals(1500.50, domain.totalAmount, 0.001)
        assertEquals(500.00, domain.paidAmount, 0.001)
        assertEquals(1000.50, domain.remainingAmount, 0.001)
        assertEquals("EGP", domain.currency)
    }

    @Test
    fun `ProgramDto and TermDto map to domain models`() {
        val program = ProgramDto(id = "p-1", name = "Computer Science", code = "CS", total_credits = 132.0).toDomain()
        val term = TermDto(id = "t-1", name = "Fall 2026", code = "2026F", is_current = true).toDomain()

        assertEquals("p-1", program.id)
        assertEquals("Computer Science", program.name)
        assertEquals(132.0, program.totalCredits!!, 0.001)
        assertEquals("t-1", term.id)
        assertTrue(term.isCurrent)
    }

    @Test
    fun `SnapshotDiskCacheCodec round-trips domain financeAssessments, programs, and terms`() {
        val snapshot = CampusDataSnapshot(
            financeAssessments = listOf(
                FinanceAssessmentDto(id = "f-1", title = "Tuition", total_amount = 2000.0, paid_amount = 500.0).toDomain()
            ),
            programs = listOf(ProgramDto(id = "p-1", name = "Engineering", code = "ENG").toDomain()),
            terms = listOf(TermDto(id = "t-1", name = "Spring 2027", code = "2027S").toDomain()),
        )
        val encoded = SnapshotDiskCacheCodec.encode(snapshot)!!
        val decoded = SnapshotDiskCacheCodec.decode(encoded)!!

        assertEquals(1, decoded.financeAssessments.size)
        assertEquals("Tuition", decoded.financeAssessments.first().title)
        assertEquals(1, decoded.programs.size)
        assertEquals("Engineering", decoded.programs.first().name)
        assertEquals(1, decoded.terms.size)
        assertEquals("Spring 2027", decoded.terms.first().name)
    }

    @Test
    fun `CampusRepository implements CampusSnapshotStore contract`() {
        val store: CampusSnapshotStore = CampusRepository()
        store.update { it.copy(currentTermLabel = "Fall 2026") }
        assertEquals("Fall 2026", store.current().currentTermLabel)
        store.clear()
        assertEquals("", store.current().currentTermLabel)
    }
}
