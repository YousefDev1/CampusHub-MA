package com.sgu.app

import com.sgu.app.core.model.Course
import com.sgu.app.core.model.ExamItem
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.TranscriptEntry
import com.sgu.app.features.academic.buildUnifiedGradesView
import com.sgu.app.features.schedule.formatExamTimeRange
import com.sgu.app.features.schedule.groupExamsByDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedGradesAndScheduleTest {

    private fun sampleCourse(id: String, code: String, nameEn: String, nameAr: String, credits: Int = 3) = Course(
        id = id,
        code = code,
        nameEn = nameEn,
        nameAr = nameAr,
        credits = credits,
        instructorEn = "Dr. Ahmed",
        instructorAr = "د. أحمد",
        departmentEn = "CS",
        departmentAr = "علوم الحاسب",
        semesterEn = "Fall 2026",
        semesterAr = "خريف 2026",
        enrolledCount = 30,
        capacity = 50,
        progress = 0.5f,
        isEnrolled = true
    )

    @Test
    fun buildUnifiedGradesView_separatesMidtermPracticalAndTermGradesWithoutDuplicates() {
        val courses = listOf(
            sampleCourse("c-1", "CS301", "Operating Systems", "نظم التشغيل", credits = 3),
            sampleCourse("c-2", "CS302", "Algorithms", "الخوارزميات", credits = 3),
            sampleCourse("c-3", "CS201", "Data Structures", "هياكل البيانات", credits = 4)
        )

        val visibleGrades = listOf(
            GradeItem(
                id = "g-mid",
                courseId = "c-1",
                courseCode = "CS301",
                courseNameEn = "Operating Systems",
                courseNameAr = "نظم التشغيل",
                assessmentNameEn = "Midterm Exam",
                assessmentNameAr = "امتحان الميدتيرم",
                score = 26.0,
                maxScore = 30.0,
                weightPercentage = 30,
                letterGrade = "A",
                status = GradeStatus.PUBLISHED,
                semesterEn = "Fall 2026",
                semesterAr = "خريف 2026",
                updatedAt = "2026-11-10"
            ),
            GradeItem(
                id = "g-final-dup",
                courseId = "c-3",
                courseCode = "CS201",
                courseNameEn = "Data Structures",
                courseNameAr = "هياكل البيانات",
                assessmentNameEn = "Data Structures",
                assessmentNameAr = "هياكل البيانات",
                score = 92.0,
                maxScore = 100.0,
                weightPercentage = 100,
                letterGrade = "A",
                status = GradeStatus.PUBLISHED,
                semesterEn = "Spring 2026",
                semesterAr = "ربيع 2026",
                updatedAt = "2026-06-20"
            )
        )

        val transcriptEntries = listOf(
            TranscriptEntry(
                id = "t-1",
                semesterEn = "Spring 2026",
                semesterAr = "ربيع 2026",
                courseCode = "CS201",
                courseNameEn = "Data Structures",
                courseNameAr = "هياكل البيانات",
                credits = 4,
                letterGrade = "A",
                gradePoints = 4.0,
                semesterGpa = 3.85
            ),
            TranscriptEntry(
                id = "t-2",
                semesterEn = "Fall 2026",
                semesterAr = "خريف 2026",
                courseCode = "CS302",
                courseNameEn = "Algorithms",
                courseNameAr = "الخوارزميات",
                credits = 3,
                letterGrade = "B+",
                gradePoints = 3.3,
                semesterGpa = 3.3
            )
        )

        val studentRows = listOf(
            StudentGradeRow(
                id = "sr-1",
                courseId = "c-2",
                courseCode = "CS302",
                studentId = "s-1",
                studentNameEn = "Student",
                studentNameAr = "طالب",
                assessmentNameEn = "Algorithms",
                assessmentNameAr = "الخوارزميات",
                midtermScore = 24.0,
                courseworkScore = 18.0,
                finalScore = 50.0,
                totalScore = 92.0,
                letterGrade = "A",
                status = GradeStatus.PUBLISHED,
                lastModifiedByEn = "Dr. Ahmed",
                lastModifiedByAr = "د. أحمد",
                updatedAt = "2026-11-15"
            ),
            // Unpublished draft row must NOT appear for students
            StudentGradeRow(
                id = "sr-draft",
                courseId = "c-1",
                courseCode = "CS301",
                studentId = "s-1",
                studentNameEn = "Student",
                studentNameAr = "طالب",
                assessmentNameEn = "Operating Systems",
                assessmentNameAr = "نظم التشغيل",
                midtermScore = 10.0,
                courseworkScore = 15.0,
                finalScore = 0.0,
                totalScore = 25.0,
                letterGrade = "F",
                status = GradeStatus.DRAFT,
                lastModifiedByEn = "Dr. Ahmed",
                lastModifiedByAr = "د. أحمد",
                updatedAt = "2026-11-16"
            )
        )

        val result = buildUnifiedGradesView(
            visibleGrades = visibleGrades,
            transcriptEntries = transcriptEntries,
            studentGradeRows = studentRows,
            courses = courses,
            currentTermLabel = "Fall 2026",
            isStudent = true
        )

        // Midterm & Practical: 1 from visibleGrades (CS301) + 2 from published StudentGradeRow (CS302 midterm + practical)
        assertEquals(3, result.midtermAndPractical.size)
        assertTrue(result.midtermAndPractical.none { it.id.startsWith("sr-draft") })

        // Term groups: Current term ("Fall 2026") ordered first, then "Spring 2026" without CS201 duplicated
        assertEquals(2, result.termGroups.size)
        assertEquals("Fall 2026", result.termGroups[0].termEn)
        assertEquals(1, result.termGroups[0].courses.size)
        assertEquals("CS302", result.termGroups[0].courses[0].courseCode)
        assertEquals(3, result.termGroups[0].totalCredits)

        assertEquals("Spring 2026", result.termGroups[1].termEn)
        assertEquals(1, result.termGroups[1].courses.size)
        assertEquals("CS201", result.termGroups[1].courses[0].courseCode)
        assertEquals(4, result.termGroups[1].totalCredits)
    }

    @Test
    fun buildUnifiedGradesView_emptyInputs_returnsEmptySections() {
        val result = buildUnifiedGradesView(
            visibleGrades = emptyList(),
            transcriptEntries = emptyList(),
            studentGradeRows = emptyList(),
            courses = emptyList(),
            currentTermLabel = "",
            isStudent = true
        )
        assertTrue(result.midtermAndPractical.isEmpty())
        assertTrue(result.termGroups.isEmpty())
    }

    @Test
    fun formatExamTimeRange_formatsStartAndEndCorrectly() {
        assertEquals("09:00 - 12:00", formatExamTimeRange("09:00", 180))
        assertEquals("14:30 - 16:00", formatExamTimeRange("14:30", 90))
        assertEquals("09:00", formatExamTimeRange("09:00", 0))
        assertEquals("", formatExamTimeRange("", 120))
    }

    @Test
    fun groupExamsByDate_groupsChronologicallyAndResolvesWeekdayOrder() {
        val exams = listOf(
            ExamItem(
                id = "ex-2",
                courseId = "c-2",
                courseCode = "CS302",
                courseNameEn = "Algorithms",
                courseNameAr = "الخوارزميات",
                examTypeEn = "Final",
                examTypeAr = "نهائي",
                date = "2027-01-12", // Tuesday -> order 3
                time = "13:00",
                durationMinutes = 120,
                hall = "H-102",
                seatNumber = "B-04"
            ),
            ExamItem(
                id = "ex-1",
                courseId = "c-1",
                courseCode = "CS301",
                courseNameEn = "Operating Systems",
                courseNameAr = "نظم التشغيل",
                examTypeEn = "Final",
                examTypeAr = "نهائي",
                date = "2027-01-12", // Same Tuesday, earlier time
                time = "09:00",
                durationMinutes = 180,
                hall = "H-101",
                seatNumber = "A-18"
            ),
            ExamItem(
                id = "ex-0",
                courseId = "c-0",
                courseCode = "CS101",
                courseNameEn = "Intro to CS",
                courseNameAr = "مقدمة الحاسب",
                examTypeEn = "Final",
                examTypeAr = "نهائي",
                date = "2027-01-09", // Saturday -> order 0
                time = "10:00",
                durationMinutes = 120,
                hall = "Main Hall",
                seatNumber = "C-01"
            ),
            ExamItem(
                id = "ex-bad-date",
                courseId = "c-9",
                courseCode = "CS999",
                courseNameEn = "Seminar",
                courseNameAr = "ندوة",
                examTypeEn = "Oral",
                examTypeAr = "شفوي",
                date = "TBD",
                time = "",
                durationMinutes = 0,
                hall = "Lab 1",
                seatNumber = ""
            )
        )

        val grouped = groupExamsByDate(exams)
        assertEquals(3, grouped.size)

        // First: Saturday 2027-01-09
        assertEquals("2027-01-09", grouped[0].dateKey)
        assertEquals(0, grouped[0].dayOrder)
        assertEquals("sat", grouped[0].dayShortEn)
        assertEquals("9 Jan", grouped[0].dateShortEn)

        // Second: Tuesday 2027-01-12 with ex-1 (09:00) before ex-2 (13:00)
        assertEquals("2027-01-12", grouped[1].dateKey)
        assertEquals(3, grouped[1].dayOrder)
        assertEquals("tue", grouped[1].dayShortEn)
        assertEquals("12 Jan", grouped[1].dateShortEn)
        assertEquals(listOf("ex-1", "ex-2"), grouped[1].entries.map { it.id })

        // Third: fallback TBD date handled safely without crashing
        assertEquals("TBD", grouped[2].dateKey)
        assertEquals(1, grouped[2].entries.size)
    }
}
