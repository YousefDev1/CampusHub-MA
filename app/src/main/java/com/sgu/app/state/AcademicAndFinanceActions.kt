package com.sgu.app.state

import com.sgu.app.navigation.CampusPermission

import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusRepository
import com.sgu.app.model.*
import com.sgu.app.network.ApiResult
import com.sgu.app.network.AttendanceSessionRecordInput
import com.sgu.app.network.PaymentIntentDto
import com.sgu.app.network.TwoFactorSetupDto
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

// ========================================================================
// Module D – Courses, Materials, Assignments, Attendance & Finance
// ========================================================================

internal fun CampusAppState.execEnrollInCourse(courseId: String) {
    val service = requireBackendService() ?: return
    val state = _uiState.value
    val target = state.data.courses.firstOrNull { it.id == courseId } ?: return
    if (target.isEnrolled) return
    val offeringId = target.offeringId.takeIf { it.isNotBlank() }
    if (offeringId == null) {
        setBanner(
            en = "No open offering is available for this course.",
            ar = "لا توجد شعبة مفتوحة للتسجيل في هذا المقرر حالياً.",
            isError = true
        )
        return
    }
    val instId = target.institutionNumericId.ifBlank { resolveInstitutionNumericId() }
    val studentId = resolveStudentNumericId()
    viewModelScope.launch {
        when (
            val res = service.enrollInCourse(
                institutionId = instId,
                studentId = studentId,
                courseOfferingId = offeringId
            )
        ) {
            is ApiResult.Success -> {
                val created = res.data
                updateDataSnapshot(
                    bannerEn = "Course added to your schedule.",
                    bannerAr = "تم تسجيل المقرر في جدولك.",
                ) { data ->
                    data.copy(
                        courses = data.courses.map {
                            if (it.id == courseId) it.copy(isEnrolled = true, enrolledCount = it.enrolledCount + 1) else it
                        },
                        enrollmentRecords = listOf(created) + data.enrollmentRecords
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execDropCourse(courseId: String) {
    val service = requireBackendService() ?: return
    val state = _uiState.value
    val course = state.data.courses.firstOrNull { it.id == courseId }
    val enrollment = state.data.enrollmentRecords.firstOrNull {
        it.courseId == courseId || (course != null && course.offeringId.isNotBlank() && it.courseId == course.offeringId)
    }
    val enrollmentId = enrollment?.id?.takeIf { it.isNotBlank() }
    if (enrollmentId == null) {
        setBanner(
            en = "Cannot drop course: enrollment record not found. Pull to refresh and try again.",
            ar = "تعذر حذف المقرر: لم يتم العثور على سجل التسجيل. حدّث الصفحة وحاول مرة أخرى.",
            isError = true
        )
        return
    }
    viewModelScope.launch {
        when (val res = service.dropEnrollment(enrollmentId)) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Course dropped.",
                    bannerAr = "تم حذف المقرر.",
                ) { data ->
                    data.copy(
                        courses = data.courses.map {
                            if (it.id == courseId && it.isEnrolled) {
                                it.copy(isEnrolled = false, enrolledCount = (it.enrolledCount - 1).coerceAtLeast(0))
                            } else it
                        },
                        enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId || it.courseId == courseId }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}


internal fun CampusAppState.execFetchCourseMaterialDownloadUrl(courseId: String, materialId: String, onResult: (String?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    viewModelScope.launch {
        when (val res = service.getCourseMaterialDownloadUrl(courseId, materialId)) {
            is ApiResult.Success -> onResult(res.data)
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execSubmitAssignment(assignmentId: String, note: String, mediaPublicId: String?, attachmentName: String?, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val studentId = resolveStudentNumericId()
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
        when (
            val res = service.submitAssignment(
                assignmentPublicId = assignmentId,
                studentId = studentId,
                content = note.trim().takeIf { it.isNotBlank() },
                attachmentMediaId = mediaPublicId
            )
        ) {
            is ApiResult.Success -> {
                val submittedTime = formatIsoToLocalTimestamp(res.data.submitted_at ?: res.data.created_at)
                    .ifBlank { formatNowLocalTimestamp() }
                updateDataSnapshot(
                    bannerEn = "Assignment submitted.",
                    bannerAr = "تم تسليم الواجب بنجاح.",
                    updateUi = { it, snap -> it.copy(isLoading = false, data = snap) }
                ) { data ->
                    data.copy(
                        assignments = data.assignments.map {
                            if (it.id == assignmentId) {
                                it.copy(
                                    status = AssignmentStatus.SUBMITTED,
                                    submissionNote = note.trim().ifBlank { null },
                                    attachmentName = attachmentName ?: it.attachmentName,
                                    submittedAt = submittedTime
                                )
                            } else it
                        }
                    )
                }
                onComplete(true)
            }
            else -> {
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execSubmitAttendanceExcuse(attendanceRecordId: String?, reason: String, mediaPublicId: String?, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val recordId = attendanceRecordId?.takeIf { it.isNotBlank() } ?: run {
        setBanner(
            en = "Select an attendance record before submitting an excuse.",
            ar = "اختر سجل حضور أولاً قبل إرسال العذر.",
            isError = true
        )
        onComplete(false)
        return
    }
    val studentId = resolveStudentNumericId().takeIf { it.isNotBlank() }
    viewModelScope.launch {
        // Note: AttendanceExcuseRequest in AcademicApiModels currently has no attachment_media_id field.
        when (val res = service.submitAttendanceExcuse(recordId, studentId, reason.trim())) {
            is ApiResult.Success -> {
                setBanner("Attendance excuse submitted.", "تم تقديم عذر الغياب.")
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execApproveAttendanceExcuse(excuseId: String) {
    if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.approveAttendanceExcuse(excuseId)) {
            is ApiResult.Success -> setBanner("Attendance excuse approved.", "تمت الموافقة على عذر الغياب.")
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execRejectAttendanceExcuse(excuseId: String) {
    if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.rejectAttendanceExcuse(excuseId)) {
            is ApiResult.Success -> setBanner("Attendance excuse rejected.", "تم رفض عذر الغياب.")
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execSaveAttendanceSession(classSessionId: String, records: List<Pair<String, AttendanceStatus>>, remarks: String?, onComplete: (Boolean) -> Unit) {
    if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val payload = records.map { (studentId, status) ->
        AttendanceSessionRecordInput(
            student_id = studentId,
            status = status.name.lowercase(),
            remarks = remarks
        )
    }
    viewModelScope.launch {
        when (val res = service.saveAttendanceSession(classSessionId, payload)) {
            is ApiResult.Success -> {
                setBanner("Saved ${res.data.saved_count} attendance records.", "تم حفظ ${res.data.saved_count} سجل حضور.")
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execCreatePaymentIntent(assessmentId: String, amount: Double, currency: String, onResult: (PaymentIntentDto?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    viewModelScope.launch {
        // Note: CreatePaymentIntentRequest in ApiModels takes assessment_id + provider; server resolves amount & currency.
        when (val res = service.createPaymentIntent(assessmentId, provider = "stripe")) {
            is ApiResult.Success -> {
                setBanner("Payment intent created.", "تم إنشاء طلب الدفع.")
                onResult(res.data)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execRequestRefund(transactionId: String, amount: Double?, reason: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    viewModelScope.launch {
        when (val res = service.requestRefund(transactionId, amount, reason.trim())) {
            is ApiResult.Success -> {
                setBanner("Refund request submitted.", "تم إرسال طلب الاسترداد.")
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}



// ========================================================================
// Module E – Grades Workflow (Draft -> Submitted -> Approved -> Published)
// ========================================================================

internal fun CampusAppState.execCreateGrade(courseId: String, studentId: String, numericScore: Double, onComplete: (Boolean) -> Unit) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canManageGrades) {
        setBanner("Permission denied.", "غير مصرح لك بهذا الإجراء.", isError = true)
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val data = _uiState.value.data
    val course = data.courses.firstOrNull { it.id == courseId }
    val offeringId = course?.offeringId?.ifBlank { course.id } ?: courseId
    val cachedEnrollmentId = data.enrollmentRecords
        .firstOrNull { (it.courseId == courseId || it.courseId == offeringId) && it.studentId == studentId }
        ?.id?.takeIf { it.isNotBlank() }
    val letter = CampusRepository.scoreToLetterGrade(numericScore.coerceIn(0.0, 100.0))
    viewModelScope.launch {
        val enrollmentId = cachedEnrollmentId ?: run {
            when (val rosterRes = service.getOfferingRoster(offeringId)) {
                is ApiResult.Success -> rosterRes.data
                    .firstOrNull { it.student_id == studentId || it.university_id == studentId }
                    ?.enrollment_id?.takeIf { it.isNotBlank() }
                else -> null
            }
        }
        if (enrollmentId.isNullOrBlank()) {
            setBanner(
                en = "Cannot record grade: student enrollment record not found for this course.",
                ar = "تعذر رصد الدرجة: لم يتم العثور على سجل تسجيل الطالب في هذا المقرر.",
                isError = true
            )
            onComplete(false)
            return@launch
        }
        when (val res = service.createGrade(enrollmentId, offeringId, studentId, numericScore, letter)) {
            is ApiResult.Success -> {
                val created = res.data
                updateDataSnapshot(
                    bannerEn = "Grade recorded ($letter).",
                    bannerAr = "تم رصد الدرجة ($letter).",
                ) { snapData ->
                    snapData.copy(grades = listOf(created) + snapData.grades)
                }
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execSubmitGradeForApproval(gradeId: String) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canManageGrades) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.updateGrade(gradeId = gradeId, status = "submitted")) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Grade submitted for Department Head approval.",
                    bannerAr = "تم إرسال الدرجة لاعتماد رئيس القسم.",
                ) { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execApproveGrade(gradeId: String) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canApproveGrades) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.updateGrade(gradeId = gradeId, status = "approved")) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Grade approved and queued for publishing.",
                    bannerAr = "تم اعتماد الدرجة وجاهزة للنشر.",
                ) { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execRejectGradeToDraft(gradeId: String, reason: String) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canApproveGrades) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.updateGrade(gradeId = gradeId, status = "draft")) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Grade returned to Draft.",
                    bannerAr = "تمت إعادة الدرجة إلى مسودة.",
                ) { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT, feedbackEn = reason, feedbackAr = reason) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT) else it }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execPublishGrade(gradeId: String) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canPublishGrades) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.publishGrade(gradeId)) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Grade published to student record.",
                    bannerAr = "تم نشر الدرجة في سجل الطالب.",
                ) { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execBatchUpdateGrades(courseId: String, targetStatus: GradeStatus) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canManageGrades) return
    val service = requireBackendService() ?: return
    val course = _uiState.value.data.courses.firstOrNull { it.id == courseId }
    val offeringId = course?.offeringId?.ifBlank { courseId } ?: courseId
    val gradeIds = _uiState.value.data.grades.filter { it.courseId == courseId }.map { it.id }
    viewModelScope.launch {
        when (val res = service.batchUpdateGrades(offeringId, gradeIds.takeIf { it.isNotEmpty() }, targetStatus.name.lowercase())) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "${res.data.updated_count} grades updated to ${targetStatus.labelEn}.",
                    bannerAr = "تم تحديث ${res.data.updated_count} درجة إلى ${targetStatus.labelAr}.",
                ) { data ->
                    data.copy(
                        grades = data.grades.map { if (it.courseId == courseId) it.copy(status = targetStatus) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.courseId == courseId) it.copy(status = targetStatus) else it }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

