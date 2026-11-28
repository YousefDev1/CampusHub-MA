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
// Module J – University Services & Administrative Requests
// ========================================================================

internal fun CampusAppState.execSubmitServiceRequest(serviceId: String, notes: String, onResult: (AdminRequest?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val user = _uiState.value.currentUser
    viewModelScope.launch {
        when (val res = service.createServiceRequest(serviceId, notes.trim().takeIf { it.isNotBlank() }, user)) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(adminRequests = listOf(created) + data.adminRequests)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Request ${created.id} submitted.",
                        lastBannerMessageAr = "تم تقديم الطلب رقم ${created.id}.",
                        isBannerError = false
                    )
                }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execUpdateServiceRequestInfo(requestId: String, notes: String, mediaFileId: String?, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val user = _uiState.value.currentUser
    viewModelScope.launch {
        if (!mediaFileId.isNullOrBlank()) {
            val docRes = service.uploadServiceRequestDocument(requestId, mediaFileId)
            if (docRes !is ApiResult.Success) {
                handleBackendFailure(docRes)
                onComplete(false)
                return@launch
            }
        }
        when (val res = service.updateServiceRequest(requestId, notes.trim().takeIf { it.isNotBlank() }, user)) {
            is ApiResult.Success -> {
                val updated = res.data
                val snap = repository.update { data ->
                    data.copy(adminRequests = data.adminRequests.map { if (it.id == requestId) updated else it })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Service request updated.",
                        lastBannerMessageAr = "تم تحديث الطلب.",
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

internal fun CampusAppState.execUpdateRequestStatus(requestId: String, newStatus: RequestStatus, note: String?) {
    if (!requirePermission(CampusPermission.MANAGE_STAFF_REQUESTS)) return
    val service = requireBackendService() ?: return
    val statusSlug = when (newStatus) {
        RequestStatus.PENDING -> "pending"
        RequestStatus.IN_REVIEW -> "in_review"
        RequestStatus.INFO_REQUESTED -> "payment_pending"
        RequestStatus.APPROVED -> "approved"
        RequestStatus.REJECTED -> "rejected"
        RequestStatus.COMPLETED -> "completed"
    }
    viewModelScope.launch {
        when (val res = service.updateServiceRequestStatus(requestId, statusSlug, note?.takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                repository.update { snap ->
                    snap.copy(
                        adminRequests = snap.adminRequests.map { req ->
                            if (req.id == requestId) req.copy(status = newStatus) else req
                        }
                    )
                }
                setBanner(en = "Request status updated.", ar = "تم تحديث حالة الطلب.")
            }
            else -> handleBackendFailure(res)
        }
    }
}

// ========================================================================
// Module K – Complaints & Campus IT Support
// ========================================================================

internal fun CampusAppState.execSubmitComplaint(subject: String, category: String, description: String, isAnonymous: Boolean, onResult: (ComplaintItem?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    viewModelScope.launch {
        when (
            val res = service.createComplaint(
                category = category.trim().lowercase().replace(' ', '_').ifBlank { "general" },
                subject = subject.trim(),
                description = description.trim(),
                isAnonymous = isAnonymous
            )
        ) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(complaints = listOf(created) + data.complaints)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Complaint ${created.id} recorded.",
                        lastBannerMessageAr = "تم تسجيل الشكوى رقم ${created.id}.",
                        isBannerError = false
                    )
                }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execUpdateComplaintStatus(complaintId: String, status: RequestStatus, note: String?) {
    if (!requirePermission(CampusPermission.MANAGE_COMPLAINTS)) return
    val service = requireBackendService() ?: return
    val statusSlug = when (status) {
        RequestStatus.PENDING -> "open"
        RequestStatus.IN_REVIEW -> "under_review"
        RequestStatus.INFO_REQUESTED -> "investigating"
        RequestStatus.APPROVED, RequestStatus.COMPLETED -> "resolved"
        RequestStatus.REJECTED -> "dismissed"
    }
    viewModelScope.launch {
        when (val res = service.updateComplaintStatus(complaintId, statusSlug, note?.takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                repository.update { snap ->
                    snap.copy(
                        complaints = snap.complaints.map { item ->
                            if (item.id == complaintId) {
                                item.copy(
                                    status = status,
                                    resolutionNoteEn = note?.takeIf { it.isNotBlank() } ?: item.resolutionNoteEn,
                                    resolutionNoteAr = note?.takeIf { it.isNotBlank() } ?: item.resolutionNoteAr
                                )
                            } else item
                        }
                    )
                }
                setBanner(en = "Complaint status updated.", ar = "تم تحديث حالة الشكوى.")
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execLoadSupportTicketDetail(ticketId: String) {
    val service = requireBackendService() ?: return
    val usersById = _uiState.value.data.users.associateBy { it.id }
    val user = _uiState.value.currentUser
    viewModelScope.launch {
        when (val res = service.getSupportTicketDetail(ticketId, usersById, user)) {
            is ApiResult.Success -> {
                val detailed = res.data
                val snap = repository.update { data ->
                    data.copy(supportTickets = BackendMapper.upsertById(data.supportTickets, listOf(detailed)) { it.id })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execCreateSupportTicket(subject: String, category: String, description: String, priority: TicketPriority, onResult: (SupportTicket?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val user = _uiState.value.currentUser
    val normalizedPriority = when (priority) {
        TicketPriority.LOW -> "low"
        TicketPriority.MEDIUM -> "normal"
        TicketPriority.HIGH -> "high"
        TicketPriority.URGENT -> "urgent"
    }
    viewModelScope.launch {
        when (
            val res = service.createSupportTicket(
                category = category.trim().lowercase().replace(' ', '_').ifBlank { "it" },
                subject = subject.trim(),
                description = description.trim(),
                priority = normalizedPriority,
                currentUser = user
            )
        ) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(supportTickets = listOf(created) + data.supportTickets)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Support ticket ${created.id} opened.",
                        lastBannerMessageAr = "تم فتح تذكرة الدعم رقم ${created.id}.",
                        isBannerError = false
                    )
                }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execReplyToSupportTicket(ticketId: String, messageText: String) {
    val trimmed = messageText.trim()
    if (trimmed.isEmpty()) return
    val service = requireBackendService() ?: return
    val user = _uiState.value.currentUser
    viewModelScope.launch {
        when (val res = service.replySupportTicket(ticketId, trimmed)) {
            is ApiResult.Success -> {
                val msg = SupportMessage(
                    id = res.data.id,
                    ticketId = ticketId,
                    senderNameEn = user.nameEn,
                    senderNameAr = user.nameAr,
                    isStaff = user.role == UserRole.STAFF_SUPPORT || user.role == UserRole.ADMIN,
                    bodyEn = res.data.body.ifBlank { trimmed },
                    bodyAr = res.data.body.ifBlank { trimmed },
                    timestamp = BackendMapper.formatTimestamp(res.data.created_at).ifBlank { "Just now" }
                )
                val snap = repository.update { data ->
                    data.copy(
                        supportTickets = data.supportTickets.map { tkt ->
                            if (tkt.id == ticketId) {
                                tkt.copy(
                                    status = if (tkt.status == TicketStatus.OPEN && msg.isStaff) TicketStatus.IN_PROGRESS else tkt.status,
                                    updatedAt = msg.timestamp,
                                    messages = tkt.messages + msg
                                )
                            } else tkt
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execUpdateTicketStatus(ticketId: String, status: TicketStatus) {
    if (!requirePermission(CampusPermission.MANAGE_SUPPORT_TICKETS)) return
    val service = requireBackendService() ?: return
    val statusSlug = when (status) {
        TicketStatus.OPEN -> "open"
        TicketStatus.IN_PROGRESS -> "in_progress"
        TicketStatus.RESOLVED -> "resolved"
        TicketStatus.CLOSED -> "closed"
    }
    viewModelScope.launch {
        when (val res = service.updateSupportTicketStatus(ticketId, statusSlug)) {
            is ApiResult.Success -> {
                repository.update { snap ->
                    snap.copy(
                        supportTickets = snap.supportTickets.map { t ->
                            if (t.id == ticketId) t.copy(status = status) else t
                        }
                    )
                }
                setBanner(en = "Ticket status updated.", ar = "تم تحديث حالة التذكرة.")
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execRateSupportTicket(ticketId: String, rating: Int, feedback: String) {
    val service = requireBackendService() ?: return
    val clamped = rating.coerceIn(1, 5)
    viewModelScope.launch {
        when (val res = service.rateSupportTicket(ticketId, clamped, feedback.trim().takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                repository.update { snap ->
                    snap.copy(
                        supportTickets = snap.supportTickets.map { t ->
                            if (t.id == ticketId) {
                                t.copy(
                                    rating = clamped,
                                    ratingFeedbackEn = feedback.trim().takeIf { it.isNotBlank() },
                                    ratingFeedbackAr = feedback.trim().takeIf { it.isNotBlank() }
                                )
                            } else t
                        }
                    )
                }
                setBanner(en = "Thank you for rating support.", ar = "شكراً لتقييمك خدمة الدعم.")
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execToggleFaqHelpful(faqId: String) {
    val service = requireBackendService() ?: return
    val currentFaq = _uiState.value.data.faqs.firstOrNull { it.id == faqId }
    val nextHelpful = !(currentFaq?.isMarkedHelpful ?: false)
    viewModelScope.launch {
        when (val res = service.voteFaqHelpful(faqId, nextHelpful)) {
            is ApiResult.Success -> {
                repository.update { snap ->
                    snap.copy(
                        faqs = snap.faqs.map { faq ->
                            if (faq.id == faqId) {
                                faq.copy(
                                    isMarkedHelpful = nextHelpful,
                                    helpfulCount = res.data.helpful_count
                                )
                            } else faq
                        }
                    )
                }
                setBanner(en = "Feedback recorded.", ar = "تم تسجيل تقييمك.")
            }
            else -> handleBackendFailure(res)
        }
    }
}


// ========================================================================
// Module P – System Administration CRUD & Governance
// ========================================================================

internal fun CampusAppState.execAdminCreateUser(name: String, email: String, password: String, role: UserRole, nameAr: String?, phone: String?, onResult: (User?) -> Unit) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) {
        onResult(null)
        return
    }
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val institutionIntId = resolveInstitutionNumericId().toIntOrNull()
    val roleSlug = roleToBackendSlug(role)
    viewModelScope.launch {
        when (
            val res = service.createUser(
                name = name.trim(),
                nameAr = nameAr?.trim()?.takeIf { it.isNotBlank() },
                email = email.trim(),
                password = password,
                roleSlug = roleSlug,
                institutionId = institutionIntId,
                phone = phone?.trim()?.takeIf { it.isNotBlank() }
            )
        ) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(users = listOf(created) + data.users)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "User ${created.nameEn} created.",
                        lastBannerMessageAr = "تم إنشاء حساب ${created.nameAr}.",
                        isBannerError = false
                    )
                }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execAdminUpdateUserRole(userId: String, newRole: UserRole) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    val roleSlug = roleToBackendSlug(newRole)
    val instIntId = resolveInstitutionNumericId().toIntOrNull()
    viewModelScope.launch {
        when (val res = service.assignUserRole(userId, roleSlug, instIntId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(users = data.users.map { if (it.id == userId) it.copy(role = newRole) else it })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "User role updated to ${newRole.displayNameEn}.",
                        lastBannerMessageAr = "تم تحديث الدور إلى ${newRole.displayNameAr}.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminToggleUserActive(userId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val target = repository.current().users.firstOrNull { it.id == userId } ?: return
    val service = requireBackendService() ?: return
    val nextActive = !target.isActive
    viewModelScope.launch {
        when (val res = service.toggleUserActive(userId, nextActive)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(users = data.users.map { if (it.id == userId) it.copy(isActive = nextActive) else it })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminDeleteUser(userId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    if (userId == _uiState.value.currentUser.id) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteUser(userId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(users = data.users.filterNot { it.id == userId })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminCreateFaculty(code: String, name: String, onResult: (FacultyItem?) -> Unit) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) {
        onResult(null)
        return
    }
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val institutionId = resolveInstitutionNumericId()
    viewModelScope.launch {
        when (val res = service.createFaculty(institutionId, name.trim(), code.uppercase().trim())) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(faculties = listOf(created) + data.faculties)
                }
                _uiState.update { it.copy(data = snap) }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execAdminDeleteFaculty(facultyId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteFaculty(facultyId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        faculties = data.faculties.filterNot { it.id == facultyId },
                        departments = data.departments.filterNot { it.facultyId == facultyId }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminCreateDepartment(facultyId: String, code: String, name: String, onResult: (DepartmentItem?) -> Unit) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) {
        onResult(null)
        return
    }
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val institutionId = resolveInstitutionNumericId()
    viewModelScope.launch {
        when (val res = service.createDepartment(institutionId, facultyId, name.trim(), code.uppercase().trim())) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(
                        departments = listOf(created) + data.departments,
                        faculties = data.faculties.map {
                            if (it.id == facultyId) it.copy(departmentsCount = it.departmentsCount + 1) else it
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execAdminDeleteDepartment(departmentId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteDepartment(departmentId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(departments = data.departments.filterNot { it.id == departmentId })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminCreateCourse(departmentId: String, code: String, title: String, credits: Int, onResult: (Course?) -> Unit) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) {
        onResult(null)
        return
    }
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val institutionId = resolveInstitutionNumericId()
    viewModelScope.launch {
        when (
            val res = service.createCourse(
                institutionId = institutionId,
                departmentId = departmentId,
                code = code.uppercase().trim(),
                title = title.trim(),
                credits = credits.coerceIn(1, 6).toDouble()
            )
        ) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(courses = listOf(created) + data.courses)
                }
                _uiState.update { it.copy(data = snap) }
                onResult(created)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execAdminDeleteCourse(courseId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteCourse(courseId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(courses = data.courses.filterNot { it.id == courseId })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminCreateEnrollment(courseId: String, studentId: String, onResult: (EnrollmentRecord?) -> Unit) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) {
        onResult(null)
        return
    }
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val state = _uiState.value
    val course = state.data.courses.firstOrNull { it.id == courseId } ?: run {
        onResult(null)
        return
    }
    val offeringId = course.offeringId.ifBlank { course.id }
    val instId = course.institutionNumericId.ifBlank { resolveInstitutionNumericId() }
    viewModelScope.launch {
        when (val res = service.enrollInCourse(instId, studentId, offeringId)) {
            is ApiResult.Success -> {
                val record = res.data
                val snap = repository.update { data ->
                    data.copy(
                        enrollmentRecords = listOf(record) + data.enrollmentRecords,
                        courses = data.courses.map {
                            if (it.id == courseId) it.copy(enrolledCount = it.enrolledCount + 1) else it
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
                onResult(record)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execAdminRemoveEnrollment(enrollmentId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.dropEnrollment(enrollmentId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminToggleRolePermission(permissionId: String, field: String) {
    if (!requirePermission(CampusPermission.ADMIN_GOVERNANCE)) return
    setBanner(
        en = "Role permission matrix is read-only from /roles/matrix; assign roles to users via User Management.",
        ar = "مصفوفة الصلاحيات للعرض فقط من الخادم؛ يمكنك تعيين الأدوار عبر إدارة المستخدمين.",
        isError = true
    )
}

internal fun CampusAppState.execAdminUpdateSystemSetting(key: String, value: String, isPublic: Boolean) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    val element: JsonElement = JsonPrimitive(value)
    viewModelScope.launch {
        when (val res = service.updateSystemSetting(key.trim(), element, isPublic)) {
            is ApiResult.Success -> {
                val updated = res.data
                val snap = repository.update { data ->
                    data.copy(systemSettings = BackendMapper.upsertById(data.systemSettings, listOf(updated)) { it.id })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Setting '$key' saved.",
                        lastBannerMessageAr = "تم حفظ الإعداد '$key'.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAdminLogAudit(action: String, subjectType: String?, subjectId: String?) {
    if (!requirePermission(CampusPermission.ADMIN_AUDIT_LOGS)) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        service.createAuditLog(action, subjectType, subjectId)
    }
}
