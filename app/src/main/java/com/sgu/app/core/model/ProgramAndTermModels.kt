package com.sgu.app.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * Pure domain model for an academic degree program.
 */
@Immutable
@Serializable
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
@Serializable
data class AcademicTerm(
    val id: String,
    val institutionId: String? = null,
    val name: String,
    val code: String,
    val startsOn: String? = null,
    val endsOn: String? = null,
    val isCurrent: Boolean = false,
)
