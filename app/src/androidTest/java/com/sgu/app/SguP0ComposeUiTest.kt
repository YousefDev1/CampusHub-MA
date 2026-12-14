package com.sgu.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.model.AttendanceExcuse
import com.sgu.app.core.model.CourseStudent
import com.sgu.app.core.model.ExcuseStatus
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.features.academic.InstructorAttendanceScreen
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SguP0ComposeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun instructorAttendanceScreenRendersSessionRosterAndExcuseReviewActions() {
        var approvedExcuseId: String? = null
        val session = TimetableEntry(
            id = "sess_1",
            courseId = "c_1",
            courseCode = "CS301",
            courseNameEn = "Algorithms",
            courseNameAr = "الخوارزميات",
            dayOfWeekEn = "Monday",
            dayOfWeekAr = "الاثنين",
            startTime = "10:00",
            endTime = "11:30",
            room = "A-101",
            buildingEn = "Building A",
            buildingAr = "مبنى أ",
            typeEn = "Lab",
            typeAr = "معمل",
            instructorEn = "TA Ahmed",
            instructorAr = "م. أحمد",
            dayIndex = 1,
            offeringId = "off_1",
        )
        val student = CourseStudent(
            id = "stu_1",
            universityId = "20260123",
            nameEn = "Omar Hassan",
            nameAr = "عمر حسن",
            email = "omar@sgu.edu.eg",
            avatarInitials = "OH",
            attendanceRate = 95,
            currentScore = 88.0,
        )
        val excuse = AttendanceExcuse(
            id = "exc_99",
            attendanceRecordId = "att_99",
            studentId = "stu_1",
            studentNameEn = "Omar Hassan",
            studentNameAr = "عمر حسن",
            courseCode = "CS301",
            courseNameEn = "Algorithms",
            courseNameAr = "الخوارزميات",
            sessionDate = "2026-10-05",
            reason = "Medical appointment",
            status = ExcuseStatus.PENDING,
        )

        composeRule.setContent {
            SguTheme(darkTheme = false, isArabic = false) {
                InstructorAttendanceScreen(
                    isArabic = false,
                    timetable = listOf(session),
                    roster = listOf(student),
                    excuses = listOf(excuse),
                    isLoadingRoster = false,
                    isMutating = false,
                    isRefreshing = false,
                    onRefresh = {},
                    onLoadRoster = {},
                    onSaveSession = { _, _, _ -> },
                    onApproveExcuse = { approvedExcuseId = it },
                    onRejectExcuse = {},
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithText("Omar Hassan").assertIsDisplayed()
        composeRule.onNodeWithText("Excuses (1)").performClick()
        composeRule.onNodeWithText("Medical appointment").assertIsDisplayed()
        composeRule.onNodeWithText("Approve").performClick()
        assertEquals("exc_99", approvedExcuseId)
    }
}
