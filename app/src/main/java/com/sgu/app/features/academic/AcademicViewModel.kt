package com.sgu.app.features.academic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.*
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.common.SguPermissionHelper
import com.sgu.app.core.common.SguTimeFormatters
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.core.model.CourseStudent
import com.sgu.app.core.model.ExcuseStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt
import com.sgu.app.navigation.SguPermission
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.AttendanceSessionRecordInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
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

    private fun requireSyncService(): SguRemoteSyncService? {
        val s = syncService
        if (s == null) {
            setBanner("Backend service unavailable.", "خدمة الخادم غير متاحة.", isError = true)
        }
        return s
    }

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
                coroutineScope {
                val materialsD = async { syncService!!.getCourseMaterials(offeringId) }
                val rosterD = async { syncService!!.getOfferingRoster(offeringId) }
                val materialsRes = materialsD.await()
                val rosterRes = rosterD.await()
                if (userSessionStore.currentGeneration() != opGeneration) return@coroutineScope

                val loadedMaterials = (materialsRes as? ApiResult.Success)?.data
                val loadedStudents = (rosterRes as? ApiResult.Success)?.data?.map { entry ->
                    val sid = entry.student_id.orEmpty().ifBlank { entry.university_id.orEmpty() }
                    val nameEn = entry.name.ifBlank { sid }
                    val nameAr = entry.name_ar?.takeIf { it.isNotBlank() } ?: nameEn
                    CourseStudent(
                        id = sid.ifBlank { entry.enrollment_id.orEmpty() },
                        universityId = entry.university_id?.takeIf { it.isNotBlank() }
                            ?: entry.student_number?.takeIf { it.isNotBlank() }
                            ?: sid,
                        nameEn = nameEn,
                        nameAr = nameAr,
                        email = entry.email.orEmpty(),
                        avatarInitials = SguBackendMapper.initialsFromName(nameEn),
                        attendanceRate = (entry.attendance_summary?.attendance_rate ?: 0.0).roundToInt(),
                        currentScore = 0.0,
                        courseId = courseId,
                    )
                }
                if (loadedMaterials == null && loadedStudents == null) return@coroutineScope

                snapshotStore.update { data ->
                    val updatedMaterials = if (loadedMaterials != null) {
                        val normalized = loadedMaterials.map {
                            if (it.courseId.isBlank() || it.courseId == offeringId) it.copy(courseId = courseId) else it
                        }
                        normalized + data.courseMaterials.filterNot { it.courseId == courseId }
                    } else {
                        data.courseMaterials
                    }
                    val updatedStudents = if (loadedStudents != null) {
                        loadedStudents + data.courseStudents.filterNot { it.courseId == courseId || it.courseId.isBlank() }
                    } else {
                        data.courseStudents
                    }
                    data.copy(
                        courseMaterials = updatedMaterials,
                        courseStudents = updatedStudents,
                    )
                }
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

    private fun requirePermission(permission: SguPermission): Boolean =
        SguPermissionHelper.checkPermission(userSessionStore.state.value.currentUser.role, permission) { en, ar ->
            setBanner(en, ar, isError = true)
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

    fun dropCourse(courseId: String) {
        val snap = snapshotStore.current()
        val course = snap.courses.firstOrNull { it.id == courseId }
        val enrollment = snap.enrollmentRecords.firstOrNull {
            it.courseId == courseId || (course != null && course.offeringId.isNotBlank() && it.courseId == course.offeringId)
        }
        val enrollmentId = enrollment?.id?.takeIf { it.isNotBlank() }
        if (enrollmentId == null) {
            setBanner(
                en = "Cannot drop course: enrollment record not found. Pull to refresh and try again.",
                ar = "تعذر حذف المقرر: لم يتم العثور على سجل التسجيل. حدّث الصفحة وحاول مرة أخرى.",
                isError = true,
            )
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "drop_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.dropEnrollment(enrollmentId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        snapshotStore.update { data ->
                            data.copy(
                                courses = data.courses.map {
                                    if (it.id == courseId && it.isEnrolled) {
                                        it.copy(isEnrolled = false, enrolledCount = (it.enrolledCount - 1).coerceAtLeast(0))
                                    } else it
                                },
                                enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId || it.courseId == courseId },
                            )
                        }
                        setBanner("Course dropped.", "تم حذف المقرر.")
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

    fun submitAssignment(
        assignmentId: String,
        note: String,
        mediaPublicId: String? = null,
        attachmentName: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val studentId = resolveStudentNumericId()
        executor.launch(
            scope = viewModelScope,
            actionKey = "submit_assign_$assignmentId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (
                    val res = syncService!!.submitAssignment(
                        assignmentPublicId = assignmentId,
                        studentId = studentId,
                        content = note.trim().takeIf { it.isNotBlank() },
                        attachmentMediaId = mediaPublicId,
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val submittedTime = formatIsoToLocalTimestamp(res.data.submitted_at ?: res.data.created_at)
                            .ifBlank { formatNowLocalTimestamp() }
                        snapshotStore.update { data ->
                            data.copy(
                                assignments = data.assignments.map {
                                    if (it.id == assignmentId) {
                                        it.copy(
                                            status = AssignmentStatus.SUBMITTED,
                                            submissionNote = note.trim().ifBlank { null },
                                            attachmentName = attachmentName ?: it.attachmentName,
                                            submittedAt = submittedTime,
                                        )
                                    } else it
                                },
                            )
                        }
                        setBanner("Assignment submitted.", "تم تسليم الواجب بنجاح.")
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun submitAttendanceExcuse(
        attendanceRecordId: String?,
        reason: String,
        mediaPublicId: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val recordId = attendanceRecordId?.takeIf { it.isNotBlank() } ?: run {
            setBanner("Select an attendance record before submitting an excuse.", "اختر سجل حضور أولاً قبل إرسال العذر.", isError = true)
            onComplete(false)
            return
        }
        val studentId = resolveStudentNumericId().takeIf { it.isNotBlank() }
        executor.launch(
            scope = viewModelScope,
            actionKey = "excuse_$recordId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (
                    val res = syncService!!.submitAttendanceExcuse(
                        attendanceRecordId = recordId,
                        studentId = studentId,
                        reason = reason.trim(),
                        attachmentMediaId = mediaPublicId?.takeIf { it.isNotBlank() },
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            setBanner("Attendance excuse submitted.", "تم تقديم عذر الغياب.")
                            onComplete(true)
                        } else {
                            onComplete(false)
                        }
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun loadSessionRoster(offeringId: String) {
        if (offeringId.isBlank() || isOffline()) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "load_roster_$offeringId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isLoadingRoster = true) }
            try {
                when (val res = syncService!!.getOfferingRoster(offeringId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val students = res.data.map { entry ->
                            val sid = entry.student_id.orEmpty().ifBlank { entry.university_id.orEmpty() }
                            val nameEn = entry.name.ifBlank { sid }
                            val nameAr = entry.name_ar?.takeIf { it.isNotBlank() } ?: nameEn
                            CourseStudent(
                                id = sid.ifBlank { entry.enrollment_id.orEmpty() },
                                universityId = entry.university_id?.takeIf { it.isNotBlank() }
                                    ?: entry.student_number?.takeIf { it.isNotBlank() }
                                    ?: sid,
                                nameEn = nameEn,
                                nameAr = nameAr,
                                email = entry.email.orEmpty(),
                                avatarInitials = SguBackendMapper.initialsFromName(nameEn),
                                attendanceRate = (entry.attendance_summary?.attendance_rate ?: 0.0).roundToInt(),
                                currentScore = 0.0,
                                attendanceStatus = AttendanceStatus.PRESENT,
                                courseId = offeringId,
                            )
                        }
                        _uiState.update { it.copy(activeRoster = students) }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isLoadingRoster = false) }
            }
        }
    }

    fun approveAttendanceExcuse(excuseId: String) {
        if (!requirePermission(SguPermission.MANAGE_ATTENDANCE)) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "approve_excuse_$excuseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.approveAttendanceExcuse(excuseId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        snapshotStore.update { data ->
                            data.copy(
                                attendanceExcuses = data.attendanceExcuses.map {
                                    if (it.id == excuseId) it.copy(status = ExcuseStatus.APPROVED) else it
                                }
                            )
                        }
                        setBanner("Attendance excuse approved.", "تمت الموافقة على عذر الغياب.")
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun rejectAttendanceExcuse(excuseId: String) {
        if (!requirePermission(SguPermission.MANAGE_ATTENDANCE)) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "reject_excuse_$excuseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.rejectAttendanceExcuse(excuseId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        snapshotStore.update { data ->
                            data.copy(
                                attendanceExcuses = data.attendanceExcuses.map {
                                    if (it.id == excuseId) it.copy(status = ExcuseStatus.REJECTED) else it
                                }
                            )
                        }
                        setBanner("Attendance excuse rejected.", "تم رفض عذر الغياب.")
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun saveAttendanceSession(
        classSessionId: String,
        records: List<Pair<String, AttendanceStatus>>,
        remarks: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!requirePermission(SguPermission.MANAGE_ATTENDANCE)) {
            onComplete(false)
            return
        }
        val payload = records.map { (studentId, status) ->
            AttendanceSessionRecordInput(student_id = studentId, status = status.name.lowercase(), remarks = remarks)
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "save_att_$classSessionId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.saveAttendanceSession(classSessionId, payload)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            val mapped = res.data.records.map { SguBackendMapper.mapAttendance(it) }
                            if (mapped.isNotEmpty()) {
                                snapshotStore.update { data ->
                                    data.copy(
                                        attendanceRecords = SguBackendMapper.upsertById(
                                            data.attendanceRecords,
                                            mapped,
                                            prependNew = true,
                                        ) { it.id }
                                    )
                                }
                            }
                            setBanner("Saved ${res.data.saved_count} attendance records.", "تم حفظ ${res.data.saved_count} سجل حضور.")
                            onComplete(true)
                        } else {
                            onComplete(false)
                        }
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }
}
