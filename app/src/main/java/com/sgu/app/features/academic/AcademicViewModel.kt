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
import com.sgu.app.core.domain.academic.AcademicGradingRules
import com.sgu.app.core.model.CourseStudent
import com.sgu.app.core.model.GradeStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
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

    fun approveAttendanceExcuse(excuseId: String) {
        if (!requirePermission(SguPermission.MANAGE_ATTENDANCE)) return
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
        if (!requirePermission(SguPermission.MANAGE_ATTENDANCE)) return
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
        val letter = SguRepository.scoreToLetterGrade(numericScore.coerceIn(0.0, 100.0))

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
                        val actor = userSessionStore.state.value.currentUser
                        snapshotStore.update { snapData ->
                            val resolvedCourse = snapData.courses.firstOrNull {
                                it.id == courseId || it.offeringId == offeringId
                            }
                            val resolvedEnrollment = snapData.enrollmentRecords.firstOrNull {
                                (it.courseId == courseId || it.courseCode == resolvedCourse?.code) &&
                                    (it.studentId == studentId || it.studentId == created.studentId)
                            }
                            val resolvedStudentUser = snapData.users.firstOrNull {
                                it.id == studentId ||
                                    it.studentNumericId == studentId ||
                                    it.universityId == studentId
                            }
                            val resolvedStudentNameEn =
                                (resolvedStudentUser?.nameEn ?: resolvedEnrollment?.studentNameEn)
                                    ?.takeIf { it.isNotBlank() }
                                    ?: created.studentNameEn.ifBlank { studentId }
                            val resolvedStudentNameAr =
                                (resolvedStudentUser?.nameAr ?: resolvedEnrollment?.studentNameAr)
                                    ?.takeIf { it.isNotBlank() }
                                    ?: created.studentNameAr.ifBlank { resolvedStudentNameEn }
                            val normalizedCreated = created.copy(
                                courseId = resolvedCourse?.id?.takeIf { it.isNotBlank() } ?: created.courseId.ifBlank { courseId },
                                courseCode = resolvedCourse?.code?.takeIf { it.isNotBlank() } ?: created.courseCode,
                                courseNameEn = resolvedCourse?.nameEn?.takeIf { it.isNotBlank() } ?: created.courseNameEn,
                                courseNameAr = resolvedCourse?.nameAr?.takeIf { it.isNotBlank() } ?: created.courseNameAr,
                                studentId = created.studentId.ifBlank { studentId },
                                studentNameEn = resolvedStudentNameEn,
                                studentNameAr = resolvedStudentNameAr,
                            )
                            val newRow = StudentGradeRow(
                                id = normalizedCreated.id,
                                courseId = normalizedCreated.courseId,
                                courseCode = normalizedCreated.courseCode,
                                studentId = normalizedCreated.studentId,
                                studentNameEn = normalizedCreated.studentNameEn,
                                studentNameAr = normalizedCreated.studentNameAr,
                                assessmentNameEn = normalizedCreated.assessmentNameEn.ifBlank { "Coursework & Final" },
                                assessmentNameAr = normalizedCreated.assessmentNameAr.ifBlank { "أعمال السنة والنهائي" },
                                midtermScore = 0.0,
                                courseworkScore = 0.0,
                                finalScore = normalizedCreated.score,
                                totalScore = normalizedCreated.score,
                                maxScore = normalizedCreated.maxScore,
                                letterGrade = normalizedCreated.letterGrade,
                                status = normalizedCreated.status,
                                lastModifiedByEn = actor.nameEn,
                                lastModifiedByAr = actor.nameAr,
                                updatedAt = normalizedCreated.updatedAt,
                            )
                            snapData.copy(
                                grades = listOf(normalizedCreated) + snapData.grades.filterNot { it.id == normalizedCreated.id },
                                studentGradeRows = listOf(newRow) + snapData.studentGradeRows.filterNot { it.id == newRow.id },
                            )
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

    fun instructorUpdateGrade(
        gradeId: String,
        numericScore: Double,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val actor = userSessionStore.state.value.currentUser
        if (!actor.role.canManageGrades) {
            setBanner(
                en = "Your role does not have permission to edit grades.",
                ar = "دورك الوظيفي لا يملك صلاحية تعديل الدرجات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        if (numericScore !in 0.0..100.0) {
            setBanner(
                en = "Score must be between 0 and 100.",
                ar = "يجب أن تكون الدرجة بين 0 و 100.",
                isError = true,
            )
            onComplete(false)
            return
        }
        val letter = AcademicGradingRules.scoreToLetterGrade(numericScore)
        executor.launch(
            scope = viewModelScope,
            actionKey = "update_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (
                    val res = syncService!!.updateGrade(
                        gradeId = gradeId,
                        numericScore = numericScore,
                        letterGrade = letter,
                    )
                ) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val updated = res.data
                        val nowLabel = formatNowLocalTimestamp()
                        snapshotStore.update { data ->
                            data.copy(
                                grades = data.grades.map {
                                    if (it.id == gradeId) it.copy(score = updated.score, letterGrade = letter, updatedAt = updated.updatedAt.ifBlank { nowLabel })
                                    else it
                                },
                                studentGradeRows = data.studentGradeRows.map {
                                    if (it.id == gradeId) it.copy(
                                        finalScore = updated.score,
                                        totalScore = updated.score,
                                        letterGrade = letter,
                                        lastModifiedByEn = actor.nameEn,
                                        lastModifiedByAr = actor.nameAr,
                                        updatedAt = updated.updatedAt.ifBlank { nowLabel },
                                    ) else it
                                },
                            )
                        }
                        setBanner("Grade updated ($letter).", "تم تعديل الدرجة ($letter).")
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

    fun batchUpdateGrades(courseId: String, targetStatus: GradeStatus) {
        val role = userSessionStore.state.value.currentUser.role
        val hasPermission = when (targetStatus) {
            GradeStatus.APPROVED -> role.canApproveGrades
            GradeStatus.PUBLISHED -> role.canPublishGrades
            GradeStatus.DRAFT -> role.canApproveGrades
            GradeStatus.SUBMITTED -> role.canManageGrades
        }
        if (!hasPermission) {
            setBanner(
                en = "Your role does not have permission for this batch grade action.",
                ar = "دورك الوظيفي لا يملك صلاحية تنفيذ هذا الإجراء الجماعي على الدرجات.",
                isError = true,
            )
            return
        }
        val expectedSourceStatus = when (targetStatus) {
            GradeStatus.SUBMITTED -> GradeStatus.DRAFT
            GradeStatus.APPROVED -> GradeStatus.SUBMITTED
            GradeStatus.PUBLISHED -> GradeStatus.APPROVED
            GradeStatus.DRAFT -> GradeStatus.SUBMITTED
        }
        val snap = snapshotStore.current()
        val course = snap.courses.firstOrNull { it.id == courseId }
        val offeringId = course?.offeringId?.ifBlank { courseId } ?: courseId
        val hasAnyLocalCourseGrade = snap.grades.any { it.courseId == courseId } ||
            snap.studentGradeRows.any { it.courseId == courseId }
        val eligibleIds = buildSet {
            snap.grades
                .filter { it.courseId == courseId && it.status == expectedSourceStatus }
                .forEach { add(it.id) }
            snap.studentGradeRows
                .filter { it.courseId == courseId && it.status == expectedSourceStatus }
                .forEach { add(it.id) }
        }
        if (hasAnyLocalCourseGrade && eligibleIds.isEmpty()) {
            setBanner(
                en = "No grades in ${expectedSourceStatus.labelEn} status for this action.",
                ar = "لا توجد درجات في حالة ${expectedSourceStatus.labelAr} لتنفيذ هذا الإجراء.",
                isError = true,
            )
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "batch_grade_${courseId}_${targetStatus.name}",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (
                val res = syncService!!.batchUpdateGrades(
                    courseOfferingId = offeringId,
                    gradeIds = eligibleIds.takeIf { it.isNotEmpty() }?.toList(),
                    status = targetStatus.name.lowercase(),
                )
            ) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { data ->
                        data.copy(
                            grades = data.grades.map {
                                if (it.id in eligibleIds || (it.courseId == courseId && it.status == expectedSourceStatus)) {
                                    it.copy(status = targetStatus)
                                } else it
                            },
                            studentGradeRows = data.studentGradeRows.map {
                                if (it.id in eligibleIds || (it.courseId == courseId && it.status == expectedSourceStatus)) {
                                    it.copy(status = targetStatus)
                                } else it
                            },
                        )
                    }
                    setBanner("${res.data.updated_count} grades updated to ${targetStatus.labelEn}.", "تم تحديث ${res.data.updated_count} درجة إلى ${targetStatus.labelAr}.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

}
