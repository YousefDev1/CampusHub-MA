package com.sgu.app.model

import androidx.compose.runtime.Immutable

/**
 * Pure domain model for a student's financial assessment / tuition invoice.
 * Decoupled from Retrofit/kotlinx.serialization DTOs.
 */
@Immutable
data class FinanceAssessment(
    val id: String,
    val studentId: String? = null,
    val termId: String? = null,
    val title: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val currency: String = "EGP",
    val status: String = "",
    val dueAt: String? = null,
    val createdAt: String? = null,
) {
    val remainingAmount: Double get() = (totalAmount - paidAmount).coerceAtLeast(0.0)
}

/**
 * Pure domain model for an academic degree program.
 */
@Immutable
data class AcademicProgram(
    val id: String,
    val institutionId: String? = null,
    val departmentId: String? = null,
    val name: String,
    val code: String,
    val degreeType: String? = null,
    val totalCredits: Double? = null,
    val isActive: Boolean = true,
)

/**
 * Pure domain model for an academic term / semester.
 */
@Immutable
data class AcademicTerm(
    val id: String,
    val institutionId: String? = null,
    val name: String,
    val code: String,
    val startsOn: String? = null,
    val endsOn: String? = null,
    val isCurrent: Boolean = false,
)
