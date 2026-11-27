package com.example.sgumobile

import com.example.sgumobile.data.SampleData
import com.example.sgumobile.model.*
import com.example.sgumobile.navigation.CampusRbac
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import org.junit.Assert.*
import org.junit.Test

/**
 * End-to-end workflow, bilingual localization, and state-mutation verification across Modules A-P.
 */
class WorkflowAndLocalizationTest {

    @Test
    fun serviceRequest_infoRequestedFlow_updatesTimelineAndReturnsToReview() {
        val state = CampusAppState()
        state.loginAsRole(UserRole.STUDENT)

        val created = state.submitServiceRequest(
            serviceId = SampleData.universityServices.first().id,
            titleEn = "",
            titleAr = "",
            typeEn = "",
            typeAr = "",
            descriptionEn = "Need stamped transcript for scholarship.",
            descriptionAr = "مطلوب بيان درجات مختوم للمنحة.",
            attachments = listOf("id_card.pdf")
        )
        assertEquals(RequestStatus.PENDING, created.status)
        assertEquals(1, created.timeline.size)

        // Student Affairs requests additional info
        state.loginAsRole(UserRole.STAFF_STUDENT_AFFAIRS)
        assertTrue(
            state.updateRequestStatus(
                created.id,
                RequestStatus.INFO_REQUESTED,
                "Please attach scholarship invitation letter.",
                "يرجى إرفاق خطاب المنحة."
            )
        )
        val afterRequestInfo = state.uiState.value.data.adminRequests.first { it.id == created.id }
        assertEquals(RequestStatus.INFO_REQUESTED, afterRequestInfo.status)
        assertEquals(2, afterRequestInfo.timeline.size)

        // Student provides requested info -> moves back to IN_REVIEW with attachment appended
        state.loginAsRole(UserRole.STUDENT)
        state.provideRequestedInfo(
            requestId = created.id,
            responseEn = "Uploaded official scholarship letter.",
            responseAr = "تم رفع خطاب المنحة الرسمي.",
            attachmentName = "scholarship_letter.pdf"
        )
        val afterResponse = state.uiState.value.data.adminRequests.first { it.id == created.id }
        assertEquals(RequestStatus.IN_REVIEW, afterResponse.status)
        assertEquals(3, afterResponse.timeline.size)
        assertTrue("scholarship_letter.pdf" in afterResponse.attachments)
        assertTrue("id_card.pdf" in afterResponse.attachments)
    }

    @Test
    fun batchGradeWorkflow_andAttendance_enforceRbacAndUpdateCounts() {
        val state = CampusAppState()

        // Student cannot mark attendance or save attendance session
        state.loginAsRole(UserRole.STUDENT)
        assertFalse(state.markStudentAttendance("c-cs401", "u-student-1", AttendanceStatus.ABSENT))
        assertFalse(state.saveAttendanceSession("c-cs401", "Lab 9", "معمل ٩"))

        // TA marks attendance, saves session, and batch-submits drafts in SE302 (gr-6 is DRAFT)
        state.loginAsRole(UserRole.TEACHING_ASSISTANT)
        assertTrue(state.markStudentAttendance("c-cs401", "u-student-1", AttendanceStatus.PRESENT))
        assertTrue(state.saveAttendanceSession("c-cs401", "Lab 9", "معمل ٩"))
        val submittedCount = state.submitCourseGradesBatch("c-se302")
        assertTrue("Expected at least 1 draft grade submitted in c-se302", submittedCount >= 1)

        // Academic Affairs batch-publishes all APPROVED grades in CS405
        state.loginAsRole(UserRole.STAFF_ACADEMIC_AFFAIRS)
        val publishedCount = state.publishCourseGradesBatch("c-cs405")
        assertTrue("Expected at least 1 approved grade published in c-cs405", publishedCount >= 1)
    }

    @Test
    fun announcements_createEditPinDelete_enforcesRoleRestrictions() {
        val state = CampusAppState()
        state.loginAsRole(UserRole.STUDENT)
        assertFalse(state.createAnnouncement("Unauthorized", "غير مصرح", "Body", "نص", AnnouncementScope.COURSE))

        state.loginAsRole(UserRole.STAFF_DEPT_HEAD)
        val beforeCount = state.uiState.value.data.announcements.size
        assertTrue(
            state.createAnnouncement(
                titleEn = "CS401 Lab Rescheduled",
                titleAr = "تعديل موعد معمل CS401",
                bodyEn = "Moved to Tuesday 14:00 in Lab 3.",
                bodyAr = "تم النقل إلى الثلاثاء ١٤:٠٠ في معمل ٣.",
                scope = AnnouncementScope.COURSE,
                courseCode = "CS401",
                isPinned = false
            )
        )
        assertEquals(beforeCount + 1, state.uiState.value.data.announcements.size)
        val created = state.uiState.value.data.announcements.first()
        assertTrue(state.togglePinAnnouncement(created.id))
        assertTrue(state.uiState.value.data.announcements.first { it.id == created.id }.isPinned)
        assertTrue(state.editAnnouncement(created.id, "CS401 Lab Updated", "تحديث موعد معمل CS401", "Room Lab 4.", "معمل ٤.", AnnouncementScope.COURSE, true))
        assertEquals("CS401 Lab Updated", state.uiState.value.data.announcements.first { it.id == created.id }.titleEn)
        assertTrue(state.deleteAnnouncement(created.id))
        assertEquals(beforeCount, state.uiState.value.data.announcements.size)
    }

    @Test
    fun chatGroupsClubsLibraryAndPreferences_mutationsUpdateSnapshotCleanly() {
        val state = CampusAppState()
        state.loginAsRole(UserRole.STUDENT)

        // Start new conversation with support agent & mark read
        val newConvId = state.startNewConversation("u-sup-1", "Hello, I need VPN setup help.")
        assertTrue(state.uiState.value.data.conversations.any { it.id == newConvId })
        state.markConversationRead(newConvId)
        assertEquals(0, state.uiState.value.data.conversations.first { it.id == newConvId }.unreadCount)

        // Group join & discussion + Club join
        val group = state.uiState.value.data.studentGroups.first()
        val wasJoined = group.isJoined
        state.toggleJoinGroup(group.id)
        assertEquals(!wasJoined, state.uiState.value.data.studentGroups.first { it.id == group.id }.isJoined)
        state.createGroupDiscussion(group.id, "Exam Prep Notes", "ملخصات الامتحان", "Sharing slides.", "مشاركة الشرائح.")
        assertEquals("Exam Prep Notes", state.uiState.value.data.studentGroups.first { it.id == group.id }.discussions.first().titleEn)

        val club = state.uiState.value.data.universityClubs.first()
        val wasClubMember = club.isMember
        state.toggleJoinClub(club.id)
        assertEquals(!wasClubMember, state.uiState.value.data.universityClubs.first { it.id == club.id }.isMember)

        // Library reserve & duplicate borrow guard
        val book = state.uiState.value.data.libraryBooks.first { it.isAvailable && !it.borrowedByMe }
        val wasReserved = book.isReserved
        state.reserveBook(book.id)
        assertEquals(!wasReserved, state.uiState.value.data.libraryBooks.first { it.id == book.id }.isReserved)
        assertTrue(state.borrowBook(book.id))
        assertFalse("Borrowing an already-borrowed book must fail", state.borrowBook(book.id))
        assertTrue(state.returnBook(book.id))

        // Preferences, Privacy, 2FA, Notification delete & FAQ helpful toggle
        val prefs = NotificationPreferences(quietHoursEnabled = true, socialActivity = true)
        state.updateNotificationPreferences(prefs)
        assertTrue(state.uiState.value.notificationPreferences.quietHoursEnabled)

        val privacy = PrivacySettings(showPhone = true, allowDirectMessages = false)
        state.updatePrivacySettings(privacy)
        assertTrue(state.uiState.value.privacySettings.showPhone)

        val twoFaBefore = state.uiState.value.currentUser.twoFactorEnabled
        state.toggleTwoFactor()
        assertEquals(!twoFaBefore, state.uiState.value.currentUser.twoFactorEnabled)

        val faq = state.uiState.value.data.faqs.first()
        val helpfulBefore = faq.isMarkedHelpful
        state.toggleFaqHelpful(faq.id)
        assertEquals(!helpfulBefore, state.uiState.value.data.faqs.first { it.id == faq.id }.isMarkedHelpful)

        val notifCount = state.uiState.value.data.notifications.size
        state.deleteNotification(state.uiState.value.data.notifications.first().id)
        assertEquals(notifCount - 1, state.uiState.value.data.notifications.size)
    }

    @Test
    fun navigationAndSimulationModes_coverAllStatesAndAuthRoutes() {
        val state = CampusAppState()
        assertTrue(CampusRbac.isAuthRoute(CampusRoute.Splash))
        assertTrue(CampusRbac.isAuthRoute(CampusRoute.Welcome))
        assertFalse(CampusRbac.isAuthRoute(CampusRoute.StudentHome))
        assertFalse(CampusRbac.isAuthRoute(CampusRoute.AdminDashboard))

        // Every simulation mode can be activated and reset
        UiSimulationMode.entries.forEach { mode ->
            state.setSimulationMode(mode)
            assertEquals(mode, state.uiState.value.simulationMode)
            assertTrue(mode.labelEn.isNotBlank() && mode.labelAr.isNotBlank())
        }
        state.setSimulationMode(UiSimulationMode.NORMAL)

        // Bottom tab resets back stack cleanly, navigateTo pushes, navigateBack pops
        state.loginAsRole(UserRole.STUDENT)
        assertTrue(state.navigateTo(CampusRoute.ServicesHub))
        assertTrue(state.navigateTo(CampusRoute.LibraryCatalog))
        assertEquals(3, state.uiState.value.backStack.size)
        assertTrue(state.navigateBack())
        assertEquals(CampusRoute.ServicesHub, state.uiState.value.currentRoute)
        assertTrue(state.selectBottomTab(CampusRoute.CoursesList))
        assertEquals(listOf(CampusRoute.CoursesList), state.uiState.value.backStack)
    }
}
