package com.sgu.app.feature.academic

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.CampusSnapshotStore
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.common.GuardedMutationExecutor
import com.sgu.app.feature.common.CampusErrorFormatter
import com.sgu.app.feature.common.CampusPermissionHelper
import com.sgu.app.feature.common.CampusTimeFormatters
import com.sgu.app.model.AttendanceStatus
import com.sgu.app.model.AssignmentStatus
import com.sgu.app.model.GradeStatus
import com.sgu.app.navigation.CampusPermission
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.network.ApiResult
import com.sgu.app.network.AttendanceSessionRecordInput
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
    private val syncService: RemoteCampusSyncService?,
    private val snapshotStore: CampusSnapshotStore,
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

    private fun requireSyncService(): RemoteCampusSyncService? {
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
    }

    private fun setOfflineBanner() {
        setBanner(
            en = "No internet connection. Check your network and try again.",
            ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = CampusErrorFormatter.formatFailure(res) ?: return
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

    private fun requirePermission(permission: CampusPermission): Boolean =
        CampusPermissionHelper.checkPermission(userSessionStore.state.value.currentUser.role, permission) { en, ar ->
            setBanner(en, ar, isError = true)
        }

    private fun formatIsoToLocalTimestamp(raw: String?): String = CampusTimeFormatters.formatIsoToLocalTimestamp(raw)

    private fun formatNowLocalTimestamp(): String = CampusTimeFormatters.formatNowLocalTimestamp()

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

    fun approveAttendanceExcuse(excuseId: String) {
        if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "approve_excuse_$excuseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.approveAttendanceExcuse(excuseId)) {
                is ApiResult.Success -> if (userSessionStore.currentGeneration() == opGeneration) setBanner("Attendance excuse approved.", "تمت الموافقة على عذر الغياب.")
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun rejectAttendanceExcuse(excuseId: String) {
        if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "reject_excuse_$excuseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.rejectAttendanceExcuse(excuseId)) {
                is ApiResult.Success -> if (userSessionStore.currentGeneration() == opGeneration) setBanner("Attendance excuse rejected.", "تم رفض عذر الغياب.")
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun saveAttendanceSession(
        classSessionId: String,
        records: List<Pair<String, AttendanceStatus>>,
        remarks: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) {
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

    fun createGrade(courseId: String, studentId: String, numericScore: Double, onComplete: (Boolean) -> Unit = {}) {
        val actor = userSessionStore.state.value.currentUser
        if (!actor.role.canManageGrades) {
            setBanner("Permission denied.", "غير مصرح لك بهذا الإجراء.", isError = true)
            onComplete(false)
            return
        }
        val data = snapshotStore.current()
        val course = data.courses.firstOrNull { it.id == courseId }
        val offeringId = course?.offeringId?.ifBlank { course.id } ?: courseId
        val cachedEnrollmentId = data.enrollmentRecords
            .firstOrNull { (it.courseId == courseId || it.courseId == offeringId) && it.studentId == studentId }
            ?.id?.takeIf { it.isNotBlank() }
        val letter = CampusRepository.scoreToLetterGrade(numericScore.coerceIn(0.0, 100.0))

        executor.launch(
            scope = viewModelScope,
            actionKey = "create_grade_${courseId}_$studentId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                val enrollmentId = cachedEnrollmentId ?: run {
                    when (val rosterRes = syncService!!.getOfferingRoster(offeringId)) {
                        is ApiResult.Success -> rosterRes.data
                            .firstOrNull { it.student_id == studentId || it.university_id == studentId }
                            ?.enrollment_id?.takeIf { it.isNotBlank() }
                        else -> null
                    }
                }
                if (enrollmentId.isNullOrBlank()) {
                    if (userSessionStore.currentGeneration() == opGeneration) {
                        setBanner(
                            en = "Cannot record grade: student enrollment record not found for this course.",
                            ar = "تعذر رصد الدرجة: لم يتم العثور على سجل تسجيل الطالب في هذا المقرر.",
                            isError = true,
                        )
                    }
                    onComplete(false)
                    return@launch
                }
                when (val res = syncService!!.createGrade(enrollmentId, offeringId, studentId, numericScore, letter)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val created = res.data
                        snapshotStore.update { snapData ->
                            snapData.copy(grades = listOf(created) + snapData.grades)
                        }
                        setBanner("Grade recorded ($letter).", "تم رصد الدرجة ($letter).")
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

    fun submitGradeForApproval(gradeId: String) {
        if (!userSessionStore.state.value.currentUser.role.canManageGrades) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "submit_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.updateGrade(gradeId = gradeId, status = "submitted")) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it },
                        )
                    }
                    setBanner("Grade submitted for Department Head approval.", "تم إرسال الدرجة لاعتماد رئيس القسم.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun approveGrade(gradeId: String) {
        if (!userSessionStore.state.value.currentUser.role.canApproveGrades) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "approve_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.updateGrade(gradeId = gradeId, status = "approved")) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it },
                        )
                    }
                    setBanner("Grade approved and queued for publishing.", "تم اعتماد الدرجة وجاهزة للنشر.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun rejectGradeToDraft(gradeId: String, reason: String) {
        if (!userSessionStore.state.value.currentUser.role.canApproveGrades) return
        val cleanReason = reason.trim()
        executor.launch(
            scope = viewModelScope,
            actionKey = "reject_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (
                val res = syncService!!.updateGrade(
                    gradeId = gradeId,
                    status = "draft",
                    reason = cleanReason.takeIf { it.isNotBlank() },
                )
            ) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            grades = data.grades.map {
                                if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT, feedbackEn = cleanReason, feedbackAr = cleanReason) else it
                            },
                            studentGradeRows = data.studentGradeRows.map {
                                if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT) else it
                            },
                        )
                    }
                    setBanner("Grade returned to Draft.", "تمت إعادة الدرجة إلى مسودة.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun publishGrade(gradeId: String) {
        if (!userSessionStore.state.value.currentUser.role.canPublishGrades) return
        executor.launch(
            scope = viewModelScope,
            actionKey = "publish_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.publishGrade(gradeId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it },
                        )
                    }
                    setBanner("Grade published to student record.", "تم نشر الدرجة في سجل الطالب.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun batchUpdateGrades(courseId: String, targetStatus: GradeStatus) {
        if (!userSessionStore.state.value.currentUser.role.canManageGrades) return
        val snap = snapshotStore.current()
        val course = snap.courses.firstOrNull { it.id == courseId }
        val offeringId = course?.offeringId?.ifBlank { courseId } ?: courseId
        val gradeIds = snap.grades.filter { it.courseId == courseId }.map { it.id }
        executor.launch(
            scope = viewModelScope,
            actionKey = "batch_grade_${courseId}_${targetStatus.name}",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.batchUpdateGrades(offeringId, gradeIds.takeIf { it.isNotEmpty() }, targetStatus.name.lowercase())) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            grades = data.grades.map { if (it.courseId == courseId) it.copy(status = targetStatus) else it },
                            studentGradeRows = data.studentGradeRows.map { if (it.courseId == courseId) it.copy(status = targetStatus) else it },
                        )
                    }
                    setBanner("${res.data.updated_count} grades updated to ${targetStatus.labelEn}.", "تم تحديث ${res.data.updated_count} درجة إلى ${targetStatus.labelAr}.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

}
