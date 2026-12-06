package com.sgu.app

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.SguSnapshotCacheCodec
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.network.ProgramDto
import com.sgu.app.core.network.TermDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainMappersTest {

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
    fun `SguSnapshotCacheCodec round-trips domain programs and terms`() {
        val snapshot = SguDataSnapshot(
            programs = listOf(ProgramDto(id = "p-1", name = "Engineering", code = "ENG").toDomain()),
            terms = listOf(TermDto(id = "t-1", name = "Spring 2027", code = "2027S").toDomain()),
        )
        val encoded = SguSnapshotCacheCodec.encode(snapshot)!!
        val decoded = SguSnapshotCacheCodec.decode(encoded)!!

        assertEquals(1, decoded.programs.size)
        assertEquals("Engineering", decoded.programs.first().name)
        assertEquals(1, decoded.terms.size)
        assertEquals("Spring 2027", decoded.terms.first().name)
    }

    @Test
    fun `SguRepository implements SguSnapshotStore contract`() {
        val store: SguSnapshotStore = SguRepository()
        store.update { it.copy(currentTermLabel = "Fall 2026") }
        assertEquals("Fall 2026", store.current().currentTermLabel)
        store.clear()
        assertEquals("", store.current().currentTermLabel)
    }
}
