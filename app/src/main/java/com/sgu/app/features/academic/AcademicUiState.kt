package com.sgu.app.features.academic

import androidx.compose.runtime.Immutable
import com.sgu.app.core.model.CourseStudent

@Immutable
data class AcademicUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
    val loadingCourseDetailIds: Set<String> = emptySet(),
    val isLoadingRoster: Boolean = false,
    val activeRoster: List<CourseStudent> = emptyList(),
)
