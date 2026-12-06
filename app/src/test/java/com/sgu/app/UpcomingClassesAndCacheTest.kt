package com.sgu.app

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguSnapshotCacheCodec
import com.sgu.app.core.model.ChatConversation
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.AttendanceRecord
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.SguEvent
import com.sgu.app.core.model.ExamItem
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.RoomBuildingInfo
import com.sgu.app.core.model.SocialPost
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.model.UserRole
import com.sgu.app.features.dashboard.resolveUpcomingClasses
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
        val snapshot = SguDataSnapshot(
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
        val encoded = SguSnapshotCacheCodec.encode(snapshot)
        assertNotNull(encoded)
        val decoded = SguSnapshotCacheCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.conversations.size)
        assertEquals(1, decoded.chatMessages.size)
        assertEquals("See you in lab", decoded.chatMessages.first().textEn)
    }

    @Test
    fun `snapshot disk cache persists grades exams attendance events posts and rooms`() {
        val snapshot = SguDataSnapshot(
            grades = listOf(
                GradeItem(
                    id = "g1", courseId = "c1", courseCode = "CS101",
                    courseNameEn = "Intro to CS", courseNameAr = "مقدمة حاسب",
                    assessmentNameEn = "Midterm", assessmentNameAr = "ميدتيرم",
                    score = 92.0, maxScore = 100.0, weightPercentage = 30,
                    letterGrade = "A", status = GradeStatus.PUBLISHED,
                    semesterEn = "Fall 2026", semesterAr = "خريف 2026", updatedAt = "2026-11-30"
                )
            ),
            exams = listOf(
                ExamItem(
                    id = "e1", courseId = "c1", courseCode = "CS101",
                    courseNameEn = "Intro to CS", courseNameAr = "مقدمة حاسب",
                    examTypeEn = "Final", examTypeAr = "نهائي",
                    date = "2027-01-10", time = "09:00", durationMinutes = 120,
                    hall = "Hall A", seatNumber = "14"
                )
            ),
            attendanceRecords = listOf(
                AttendanceRecord(
                    id = "a1", courseId = "c1", courseCode = "CS101",
                    courseNameEn = "Intro to CS", courseNameAr = "مقدمة حاسب",
                    date = "2026-11-29", status = AttendanceStatus.PRESENT,
                    attendedSessions = 8, totalSessions = 10
                )
            ),
            events = listOf(
                SguEvent(
                    id = "ev1", titleEn = "Tech Day", titleAr = "يوم التقنية",
                    descriptionEn = "Annual summit", descriptionAr = "ملتقى سنوي",
                    date = "2026-12-10", time = "10:00", locationEn = "Aud 1", locationAr = "مدرج 1",
                    categoryEn = "Tech", categoryAr = "تقنية", organizerEn = "SGU", organizerAr = "SGU",
                    attendeesCount = 120, isRegistered = true
                )
            ),
            socialPosts = listOf(
                SocialPost(
                    id = "p1", authorNameEn = "Omar", authorNameAr = "عمر",
                    authorRole = UserRole.STUDENT, authorAvatarInitials = "OA",
                    contentEn = "Hello SGU", contentAr = "أهلاً", timestamp = "12:00",
                    likesCount = 5, commentsCount = 1, isLiked = true
                )
            ),
            roomsAndBuildings = listOf(
                RoomBuildingInfo(
                    id = "r1", roomCode = "SGU-H101", buildingEn = "Main", buildingAr = "الرئيسي",
                    floorEn = "1st", floorAr = "الأول", capacity = 80, typeEn = "Hall", typeAr = "مدرج",
                    facilitiesEn = emptyList(), facilitiesAr = emptyList(), directionsEn = "", directionsAr = ""
                )
            )
        )
        val encoded = SguSnapshotCacheCodec.encode(snapshot)
        assertNotNull(encoded)
        val decoded = SguSnapshotCacheCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.grades.size)
        assertEquals("CS101", decoded.grades.first().courseCode)
        assertEquals(1, decoded.exams.size)
        assertEquals(1, decoded.attendanceRecords.size)
        assertEquals(1, decoded.events.size)
        assertEquals(1, decoded.socialPosts.size)
        assertEquals(1, decoded.roomsAndBuildings.size)
    }
}
