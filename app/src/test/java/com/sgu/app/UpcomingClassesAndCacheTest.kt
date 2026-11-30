package com.sgu.app

import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.SnapshotDiskCacheCodec
import com.sgu.app.model.ChatConversation
import com.sgu.app.model.ChatMessage
import com.sgu.app.model.TimetableEntry
import com.sgu.app.model.UserRole
import com.sgu.app.ui.screens.student.resolveUpcomingClasses
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpcomingClassesAndCacheTest {

    private fun slot(id: String, dayIndex: Int, dayEn: String, start: String, end: String) = TimetableEntry(
        id = id,
        courseId = id,
        courseCode = id,
        courseNameEn = id,
        courseNameAr = id,
        dayOfWeekEn = dayEn,
        dayOfWeekAr = dayEn,
        startTime = start,
        endTime = end,
        room = "H101",
        buildingEn = "Main",
        buildingAr = "Main",
        typeEn = "Lecture",
        typeAr = "محاضرة",
        instructorEn = "Dr. Sara",
        instructorAr = "Dr. Sara",
        dayIndex = dayIndex
    )

    private val sampleTimetable = listOf(
        slot("SAT-9", 0, "Saturday", "09:00", "10:30"),
        slot("SAT-11", 0, "Saturday", "11:00", "12:30"),
        slot("MON-14", 2, "Monday", "14:00", "15:30"),
        slot("TUE-930", 3, "Tuesday", "09:30", "11:00"),
        slot("TUE-14", 3, "Tuesday", "14:00", "15:30"),
        slot("THU-14", 5, "Thursday", "14:00", "15:30")
    )

    @Test
    fun `monday afternoon after 15_30 picks tuesday upcoming classes instead of saturday`() {
        val (upcoming, hasToday) = resolveUpcomingClasses(
            timetable = sampleTimetable,
            nowDayIndex = 2, // Monday
            nowMinutesOfDay = 17 * 60 + 22, // 17:22
            limit = 2
        )
        assertFalse(hasToday)
        assertEquals(listOf("TUE-930", "TUE-14"), upcoming.map { it.id })
    }

    @Test
    fun `monday morning returns monday remaining classes as today schedule`() {
        val (upcoming, hasToday) = resolveUpcomingClasses(
            timetable = sampleTimetable,
            nowDayIndex = 2, // Monday
            nowMinutesOfDay = 10 * 60, // 10:00
            limit = 2
        )
        assertTrue(hasToday)
        assertEquals(listOf("MON-14"), upcoming.map { it.id })
    }

    @Test
    fun `friday wraps around week cycle to saturday morning`() {
        val (upcoming, hasToday) = resolveUpcomingClasses(
            timetable = sampleTimetable,
            nowDayIndex = 6, // Friday
            nowMinutesOfDay = 12 * 60,
            limit = 2
        )
        assertFalse(hasToday)
        assertEquals(listOf("SAT-9", "SAT-11"), upcoming.map { it.id })
    }

    @Test
    fun `snapshot disk cache persists conversations and chat messages`() {
        val snapshot = CampusDataSnapshot(
            conversations = listOf(
                ChatConversation(
                    id = "c1",
                    participantNameEn = "Dr. Sara",
                    participantNameAr = "د. سارة",
                    participantRole = UserRole.TEACHING_ASSISTANT,
                    lastMessageEn = "See you in lab",
                    lastMessageAr = "نتقابل في المعمل",
                    timestamp = "14:10",
                    unreadCount = 1,
                    isOnline = false,
                    avatarInitials = "DS",
                    isGroup = false,
                    participantId = "u2"
                )
            ),
            chatMessages = listOf(
                ChatMessage(
                    id = "m1",
                    conversationId = "c1",
                    senderId = "u2",
                    senderNameEn = "Dr. Sara",
                    senderNameAr = "د. سارة",
                    textEn = "See you in lab",
                    textAr = "نتقابل في المعمل",
                    timestamp = "14:10",
                    isFromMe = false,
                    isRead = true
                )
            )
        )
        val encoded = SnapshotDiskCacheCodec.encode(snapshot)
        assertNotNull(encoded)
        val decoded = SnapshotDiskCacheCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.conversations.size)
        assertEquals(1, decoded.chatMessages.size)
        assertEquals("See you in lab", decoded.chatMessages.first().textEn)
    }
}
