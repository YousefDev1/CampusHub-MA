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
    val offeringId = target.offeringId.ifBlank { target.id }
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
                val snap = repository.update { data ->
                    data.copy(
                        courses = data.courses.map {
                            if (it.id == courseId) it.copy(isEnrolled = true, enrolledCount = it.enrolledCount + 1) else it
                        },
                        enrollmentRecords = listOf(created) + data.enrollmentRecords
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Course added to your schedule.",
                        lastBannerMessageAr = "تم تسجيل المقرر في جدولك.",
                        isBannerError = false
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
    val enrollment = state.data.enrollmentRecords.firstOrNull { it.courseId == courseId }
    val enrollmentId = enrollment?.id ?: courseId
    viewModelScope.launch {
        when (val res = service.dropEnrollment(enrollmentId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        courses = data.courses.map {
                            if (it.id == courseId && it.isEnrolled) {
                                it.copy(isEnrolled = false, enrolledCount = (it.enrolledCount - 1).coerceAtLeast(0))
                            } else it
                        },
                        enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId || it.courseId == courseId }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Course dropped.",
                        lastBannerMessageAr = "تم حذف المقرر.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execUploadCourseMaterial(courseId: String, title: String, bytes: ByteArray, filename: String, mimeType: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val course = _uiState.value.data.courses.firstOrNull { it.id == courseId }
    val offeringId = course?.offeringId?.ifBlank { courseId } ?: courseId
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
        val uploadRes = service.uploadMediaToR2(filename, mimeType, bytes, category = "courses")
        val mediaId = when (uploadRes) {
            is ApiResult.Success -> uploadRes.data.effectiveMediaId.takeIf { it.isNotBlank() }
            else -> {
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(uploadRes)
                onComplete(false)
                return@launch
            }
        }
        when (val res = service.createCourseMaterial(courseId, title.trim(), mediaId, offeringId)) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(courseMaterials = listOf(created) + data.courseMaterials)
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        data = snap,
                        lastBannerMessageEn = "Course material uploaded.",
                        lastBannerMessageAr = "تم رفع المحتوى الدراسي.",
                        isBannerError = false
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
                val snap = repository.update { data ->
                    data.copy(
                        assignments = data.assignments.map {
                            if (it.id == assignmentId) {
                                it.copy(
                                    status = AssignmentStatus.SUBMITTED,
                                    submissionNote = note.trim().ifBlank { null },
                                    attachmentName = attachmentName ?: it.attachmentName,
                                    submittedAt = "Just now"
                                )
                            } else it
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        data = snap,
                        lastBannerMessageEn = "Assignment submitted.",
                        lastBannerMessageAr = "تم تسليم الواجب بنجاح.",
                        isBannerError = false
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
    val actor = _uiState.value.currentUser
    if (!actor.role.canManageGrades) {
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

internal fun CampusAppState.execGradeAssignment(assignmentId: String, score: Int, feedbackEn: String, feedbackAr: String) {
    if (!_uiState.value.currentUser.role.canManageGrades) return
    val service = requireBackendService() ?: return
    val fb = feedbackEn.trim().ifBlank { feedbackAr.trim() }
    viewModelScope.launch {
        val subsRes = service.getAssignmentSubmissions(assignmentId)
        val submissionId = when (subsRes) {
            is ApiResult.Success -> subsRes.data.firstOrNull()?.id
            else -> {
                handleBackendFailure(subsRes)
                return@launch
            }
        }
        if (submissionId.isNullOrBlank()) {
            setBanner(
                en = "No student submission found for this assignment yet.",
                ar = "لا يوجد تسليم طالب لهذا الواجب حالياً.",
                isError = true
            )
            return@launch
        }
        when (val res = service.gradeAssignmentSubmission(assignmentId, submissionId, score.toDouble(), fb.takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        assignments = data.assignments.map {
                            if (it.id == assignmentId) {
                                it.copy(
                                    status = AssignmentStatus.GRADED,
                                    submittedScore = score,
                                    feedbackEn = fb.ifBlank { null },
                                    feedbackAr = fb.ifBlank { null }
                                )
                            } else it
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Assignment graded ($score).",
                        lastBannerMessageAr = "تم تقييم الواجب ($score).",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execMarkStudentAttendance(courseId: String, studentId: String, status: AttendanceStatus) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canManageGrades) {
        setBanner("Permission denied.", "غير مصرح لك بهذا الإجراء.", isError = true)
        return
    }
    val service = requireBackendService() ?: return
    val sessionId = _uiState.value.data.timetable.firstOrNull { it.courseId == courseId }?.id ?: courseId
    viewModelScope.launch {
        when (val res = service.createAttendanceRecord(sessionId, studentId, status.name.lowercase())) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    val updatedRoster = data.courseStudents.map { student ->
                        if (student.id == studentId || student.universityId == studentId) {
                            student.copy(attendanceStatus = status)
                        } else student
                    }
                    data.copy(
                        courseStudents = updatedRoster,
                        attendanceRecords = listOf(created) + data.attendanceRecords
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Attendance recorded.",
                        lastBannerMessageAr = "تم تسجيل الحضور.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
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
    val enrollmentId = data.enrollmentRecords
        .firstOrNull { it.courseId == courseId && it.studentId == studentId }
        ?.id ?: offeringId
    val letter = CampusRepository.scoreToLetterGrade(numericScore.coerceIn(0.0, 100.0))
    viewModelScope.launch {
        when (val res = service.createGrade(enrollmentId, offeringId, studentId, numericScore, letter)) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { snapData ->
                    snapData.copy(grades = listOf(created) + snapData.grades)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Grade recorded ($letter).",
                        lastBannerMessageAr = "تم رصد الدرجة ($letter).",
                        isBannerError = false
                    )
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
                val snap = repository.update { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.SUBMITTED) else it }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Grade submitted for Department Head approval.",
                        lastBannerMessageAr = "تم إرسال الدرجة لاعتماد رئيس القسم.",
                        isBannerError = false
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
                val snap = repository.update { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.APPROVED) else it }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Grade approved and queued for publishing.",
                        lastBannerMessageAr = "تم اعتماد الدرجة وجاهزة للنشر.",
                        isBannerError = false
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
                val snap = repository.update { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT, feedbackEn = reason, feedbackAr = reason) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.DRAFT) else it }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Grade returned to Draft.",
                        lastBannerMessageAr = "تمت إعادة الدرجة إلى مسودة.",
                        isBannerError = false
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
                val snap = repository.update { data ->
                    data.copy(
                        grades = data.grades.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.id == gradeId) it.copy(status = GradeStatus.PUBLISHED) else it }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Grade published to student record.",
                        lastBannerMessageAr = "تم نشر الدرجة في سجل الطالب.",
                        isBannerError = false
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
                val snap = repository.update { data ->
                    data.copy(
                        grades = data.grades.map { if (it.courseId == courseId) it.copy(status = targetStatus) else it },
                        studentGradeRows = data.studentGradeRows.map { if (it.courseId == courseId) it.copy(status = targetStatus) else it }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "${res.data.updated_count} grades updated to ${targetStatus.labelEn}.",
                        lastBannerMessageAr = "تم تحديث ${res.data.updated_count} درجة إلى ${targetStatus.labelAr}.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execRequestGradeAmendment(gradeId: String, proposedScore: Double, reason: String, onComplete: (Boolean) -> Unit) {
    if (!_uiState.value.currentUser.role.canManageGrades) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val letter = CampusRepository.scoreToLetterGrade(proposedScore.coerceIn(0.0, 100.0))
    viewModelScope.launch {
        when (val res = service.createGradeAmendment(gradeId, proposedScore, letter, reason.trim())) {
            is ApiResult.Success -> {
                setBanner("Grade amendment request submitted.", "تم إرسال طلب تعديل الدرجة.")
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}
