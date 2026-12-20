package com.sgu.app.features.academic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.*
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.common.SguTimeFormatters
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Authoritative feature ViewModel for Academic mutations: course enrollment/drop,
 * material download URLs, assignment submissions, attendance sessions/excuses,
 * and the grade workflow (draft -> submitted -> approved -> published).
 */
@HiltViewModel
class AcademicViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()

    private val _uiState = MutableStateFlow(
        AcademicUiState(isOffline = userSessionStore.state.value.isOffline)
    )
    val uiState: StateFlow<AcademicUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        AcademicUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun isOffline(): Boolean =
        syncService == null || userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
        }
        userSessionStore.postBanner(en, ar, isError)
    }

    fun loadCourseDetailsIfNeeded(courseId: String) {
        if (isOffline()) return
        val course = snapshotStore.current().courses.firstOrNull { it.id == courseId } ?: return
        val offeringId = course.offeringId.ifBlank { course.id }
        executor.launch(
            scope = viewModelScope,
            actionKey = "load_course_detail_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {},
            onDuplicate = {},
        ) { opGeneration ->
            _uiState.update { it.copy(loadingCourseDetailIds = it.loadingCourseDetailIds + courseId) }
            try {
                when (val materialsRes = syncService!!.getCourseMaterials(offeringId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val loadedMaterials = materialsRes.data
                        snapshotStore.update { data ->
                            val normalized = loadedMaterials.map {
                                if (it.courseId.isBlank() || it.courseId == offeringId) it.copy(courseId = courseId) else it
                            }
                            data.copy(
                                courseMaterials = normalized + data.courseMaterials.filterNot { it.courseId == courseId },
                            )
                        }
                    }
                    else -> Unit
                }
            } finally {
                _uiState.update { it.copy(loadingCourseDetailIds = it.loadingCourseDetailIds - courseId) }
            }
        }
    }

    private fun setOfflineBanner() {
        setBanner(
            en = "No internet connection. Check your network and try again.",
            ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private fun resolveInstitutionNumericId(): String {
        val snap = snapshotStore.current()
        return snap.institutionNumericId
            .ifBlank { userSessionStore.state.value.currentUser.institutionNumericId }
            .ifBlank { snap.institutionId }
    }

    private fun resolveStudentNumericId(): String {
        val user = userSessionStore.state.value.currentUser
        val snap = snapshotStore.current()
        return user.studentNumericId
            .ifBlank { snap.studentNumericId }
            .ifBlank { user.id }
    }

    private fun formatIsoToLocalTimestamp(raw: String?): String = SguTimeFormatters.formatIsoToLocalTimestamp(raw)

    private fun formatNowLocalTimestamp(): String = SguTimeFormatters.formatNowLocalTimestamp()

    fun enrollInCourse(courseId: String) {
        val target = snapshotStore.current().courses.firstOrNull { it.id == courseId } ?: return
        if (target.isEnrolled) return
        val offeringId = target.offeringId.takeIf { it.isNotBlank() }
        if (offeringId == null) {
            setBanner("No open offering is available for this course.", "لا توجد شعبة مفتوحة للتسجيل في هذا المقرر حالياً.", isError = true)
            return
        }
        val instId = target.institutionNumericId.ifBlank { resolveInstitutionNumericId() }
        val studentId = resolveStudentNumericId()
        executor.launch(
            scope = viewModelScope,
            actionKey = "enroll_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.enrollInCourse(instId, studentId, offeringId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val created = res.data
                        snapshotStore.update { data ->
                            data.copy(
                                courses = data.courses.map {
                                    if (it.id == courseId) it.copy(isEnrolled = true, enrolledCount = it.enrolledCount + 1) else it
                                },
                                enrollmentRecords = listOf(created) + data.enrollmentRecords,
                            )
                        }
                        setBanner("Course added to your schedule.", "تم تسجيل المقرر في جدولك.")
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun fetchCourseMaterialDownloadUrl(courseId: String, materialId: String, onResult: (String?) -> Unit) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "mat_dl_$materialId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            when (val res = syncService!!.getCourseMaterialDownloadUrl(courseId, materialId)) {
                is ApiResult.Success -> onResult(res.data)
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }
}
