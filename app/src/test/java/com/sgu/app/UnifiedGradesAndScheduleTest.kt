package com.sgu.app

import com.sgu.app.core.model.Course
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.features.academic.buildSimpleCourseGrades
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
    fun buildSimpleCourseGrades_mergesPublishedGradesAndHidesDraftsForStudents() {
        val courses = listOf(
            sampleCourse("c-1", "CS301", "Operating Systems", "نظم التشغيل", credits = 3),
            sampleCourse("c-2", "CS302", "Algorithms", "الخوارزميات", credits = 3),
            sampleCourse("c-3", "CS201", "Data Structures", "هياكل البيانات", credits = 4)
        )

        val visibleGrades = listOf(
            GradeItem(
                id = "g-1",
                courseId = "c-3",
                courseCode = "CS201",
                courseNameEn = "Data Structures",
                courseNameAr = "هياكل البيانات",
                assessmentNameEn = "Data Structures",
                assessmentNameAr = "هياكل البيانات",
                score = 92.0,
                maxScore = 100.0,
                courseworkScore = 36.0,
                finalScore = 56.0,
                weightPercentage = 100,
                letterGrade = "A",
                status = GradeStatus.PUBLISHED,
                semesterEn = "Spring 2026",
                semesterAr = "ربيع 2026",
                updatedAt = "2026-06-20"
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
                midtermScore = 0.0,
                courseworkScore = 34.0,
                finalScore = 51.0,
                totalScore = 85.0,
                letterGrade = "B+",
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
                midtermScore = 0.0,
                courseworkScore = 15.0,
                finalScore = 0.0,
                totalScore = 15.0,
                letterGrade = "F",
                status = GradeStatus.DRAFT,
                lastModifiedByEn = "Dr. Ahmed",
                lastModifiedByAr = "د. أحمد",
                updatedAt = "2026-11-16"
            )
        )

        val result = buildSimpleCourseGrades(
            visibleGrades = visibleGrades,
            studentGradeRows = studentRows,
            courses = courses,
            isStudent = true
        )

        assertEquals(2, result.size)
        assertTrue(result.none { it.id == "sr-draft" })
        assertEquals("CS201", result[0].courseCode)
        assertEquals(36.0, result[0].courseworkScore, 0.01)
        assertEquals(56.0, result[0].finalScore, 0.01)
        assertEquals("CS302", result[1].courseCode)
        assertEquals(34.0, result[1].courseworkScore, 0.01)
    }

    @Test
    fun buildSimpleCourseGrades_emptyInputs_returnsEmptyList() {
        val result = buildSimpleCourseGrades(
            visibleGrades = emptyList(),
            studentGradeRows = emptyList(),
            courses = emptyList(),
            isStudent = true
        )
        assertTrue(result.isEmpty())
    }
}
