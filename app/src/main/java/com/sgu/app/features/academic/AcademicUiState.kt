package com.sgu.app.features.academic

import androidx.compose.runtime.Immutable

@Immutable
data class AcademicUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
    val loadingCourseDetailIds: Set<String> = emptySet(),
    val rosterByCourse: Map<String, List<GradeRosterEntry>> = emptyMap(),
    val loadingRosterCourseIds: Set<String> = emptySet(),
)

/**
 * Lightweight projection of a course offering roster entry used by the
 * instructor grade-entry UI (student identity + the enrollment required to
 * create a grade record).
 */
@Immutable
data class GradeRosterEntry(
    val studentId: String,
    val nameEn: String,
    val nameAr: String,
    val enrollmentId: String,
    val studentNumber: String = "",
    val email: String = "",
)
