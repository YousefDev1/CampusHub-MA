package com.sgu.app

import com.sgu.app.core.domain.academic.AcademicGradingRules
import org.junit.Assert.assertEquals
import org.junit.Test

class AcademicGradingRulesTest {

    @Test
    fun `scoreToLetterGrade maps boundaries accurately`() {
        assertEquals("A+", AcademicGradingRules.scoreToLetterGrade(95.0))
        assertEquals("A", AcademicGradingRules.scoreToLetterGrade(90.0))
        assertEquals("B+", AcademicGradingRules.scoreToLetterGrade(80.0))
        assertEquals("D", AcademicGradingRules.scoreToLetterGrade(50.0))
        assertEquals("F", AcademicGradingRules.scoreToLetterGrade(49.9))
    }

    @Test
    fun `calculateGpa computes weighted average and handles empty`() {
        assertEquals(0.0, AcademicGradingRules.calculateGpa(emptyList()), 0.001)
        val gpa = AcademicGradingRules.calculateGpa(listOf(3 to 4.0, 3 to 3.0))
        assertEquals(3.5, gpa, 0.001)
    }
}
