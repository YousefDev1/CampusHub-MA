package com.sgu.app.core.domain.academic

import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.UserRole
import kotlin.math.roundToInt

/**
 * Pure-Kotlin academic grading and grade-governance domain rules.
 * Independent of Android, Compose, and data-layer persistence.
 */
object AcademicGradingRules {

    /**
     * Converts a percentage score (0..100) into the SGU standard letter grade.
     */
    fun scoreToLetterGrade(percent: Double): String = when {
        percent >= 95.0 -> "A+"
        percent >= 90.0 -> "A"
        percent >= 85.0 -> "A-"
        percent >= 80.0 -> "B+"
        percent >= 75.0 -> "B"
        percent >= 70.0 -> "B-"
        percent >= 65.0 -> "C+"
        percent >= 60.0 -> "C"
        percent >= 55.0 -> "D+"
        percent >= 50.0 -> "D"
        else -> "F"
    }

    fun letterToGradePoints(letter: String): Double = when (letter.uppercase()) {
        "A+", "A" -> 4.0
        "A-" -> 3.7
        "B+" -> 3.3
        "B" -> 3.0
        "B-" -> 2.7
        "C+" -> 2.3
        "C" -> 2.0
        "D+" -> 1.7
        "D" -> 1.0
        else -> 0.0
    }

    /**
     * Computes weighted GPA from course credit/grade-point pairs, rounded to 2 decimal places.
     */
    fun calculateGpa(entries: List<Pair<Int, Double>>): Double {
        val totalCredits = entries.sumOf { it.first }
        if (totalCredits <= 0) return 0.0
        val weighted = entries.sumOf { it.first * it.second }
        return ((weighted / totalCredits) * 100.0).roundToInt() / 100.0
    }

    /**
     * Enforces SGU grade governance lifecycle:
     * - Draft -> Submitted: TA, Dept Head, Academic Affairs, Admin
     * - Submitted -> Approved / Draft (return): Dept Head, Academic Affairs, Admin
     * - Approved -> Published: Academic Affairs, Admin
     */
    fun canTransitionGradeStatus(
        role: UserRole,
        from: GradeStatus,
        to: GradeStatus
    ): Boolean = when {
        from == GradeStatus.DRAFT && to == GradeStatus.SUBMITTED ->
            role.canManageGrades
        from == GradeStatus.SUBMITTED && to == GradeStatus.APPROVED ->
            role.canApproveGrades
        from == GradeStatus.SUBMITTED && to == GradeStatus.DRAFT ->
            role.canApproveGrades
        from == GradeStatus.APPROVED && to == GradeStatus.PUBLISHED ->
            role.canPublishGrades
        else -> false
    }
}
