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
                updateDataSnapshot(
                    bannerEn = "Request ${created.id} submitted.",
                    bannerAr = "تم تقديم الطلب رقم ${created.id}.",
                ) { data ->
                    data.copy(adminRequests = listOf(created) + data.adminRequests)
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
                updateDataSnapshot(
                    bannerEn = "Service request updated.",
                    bannerAr = "تم تحديث الطلب.",
                ) { data ->
                    data.copy(adminRequests = data.adminRequests.map { if (it.id == requestId) updated else it })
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
        RequestStatus.INFO_REQUESTED -> "info_requested"
        RequestStatus.APPROVED -> "approved"
        RequestStatus.REJECTED -> "rejected"
        RequestStatus.COMPLETED -> "completed"
    }
    viewModelScope.launch {
        when (val res = service.updateServiceRequestStatus(requestId, statusSlug, note?.takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Request status updated.",
                    bannerAr = "تم تحديث حالة الطلب.",
                ) { snap ->
                    snap.copy(
                        adminRequests = snap.adminRequests.map { req ->
                            if (req.id == requestId) req.copy(status = newStatus) else req
                        }
                    )
                }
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
                updateDataSnapshot(
                    bannerEn = "Complaint ${created.id} recorded.",
                    bannerAr = "تم تسجيل الشكوى رقم ${created.id}.",
                ) { data ->
                    data.copy(complaints = listOf(created) + data.complaints)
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
                updateDataSnapshot(
                    bannerEn = "Complaint status updated.",
                    bannerAr = "تم تحديث حالة الشكوى.",
                ) { snap ->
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
                updateDataSnapshot { data ->
                    data.copy(supportTickets = BackendMapper.upsertById(data.supportTickets, listOf(detailed)) { it.id })
                }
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
                updateDataSnapshot(
                    bannerEn = "Support ticket ${created.id} opened.",
                    bannerAr = "تم فتح تذكرة الدعم رقم ${created.id}.",
                ) { data ->
                    data.copy(supportTickets = listOf(created) + data.supportTickets)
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
                    timestamp = formatIsoToLocalTimestamp(res.data.created_at).ifBlank { formatNowLocalTimestamp() }
                )
                updateDataSnapshot { data ->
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
                updateDataSnapshot(
                    bannerEn = "Ticket status updated.",
                    bannerAr = "تم تحديث حالة التذكرة.",
                ) { snap ->
                    snap.copy(
                        supportTickets = snap.supportTickets.map { t ->
                            if (t.id == ticketId) t.copy(status = status) else t
                        }
                    )
                }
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
                val trimmedFeedback = feedback.trim().takeIf { it.isNotBlank() }
                updateDataSnapshot(
                    bannerEn = "Thank you for rating support.",
                    bannerAr = "شكراً لتقييمك خدمة الدعم.",
                ) { snap ->
                    snap.copy(
                        supportTickets = snap.supportTickets.map { t ->
                            if (t.id == ticketId) {
                                t.copy(
                                    rating = clamped,
                                    ratingFeedbackEn = trimmedFeedback,
                                    ratingFeedbackAr = trimmedFeedback
                                )
                            } else t
                        }
                    )
                }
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
                updateDataSnapshot(
                    bannerEn = "Feedback recorded.",
                    bannerAr = "تم تسجيل تقييمك.",
                ) { snap ->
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
                updateDataSnapshot(
                    bannerEn = "User ${created.nameEn} created.",
                    bannerAr = "تم إنشاء حساب ${created.nameAr}.",
                ) { data ->
                    data.copy(users = listOf(created) + data.users)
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


internal fun CampusAppState.execAdminToggleUserActive(userId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val target = repository.current().users.firstOrNull { it.id == userId } ?: return
    val service = requireBackendService() ?: return
    val nextActive = !target.isActive
    executeMutation(
        call = { service.toggleUserActive(userId, nextActive) },
        reduce = { data, _ ->
            data.copy(users = data.users.map { if (it.id == userId) it.copy(isActive = nextActive) else it })
        }
    )
}

internal fun CampusAppState.execAdminDeleteUser(userId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN || userId == _uiState.value.currentUser.id) return
    val service = requireBackendService() ?: return
    executeMutation(
        call = { service.deleteUser(userId) },
        reduce = { data, _ ->
            data.copy(
                users = data.users.filterNot { it.id == userId },
                analyticsSummary = data.analyticsSummary?.let { s -> s.copy(totalUsers = (s.totalUsers - 1).coerceAtLeast(0)) }
            )
        }
    )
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
                updateDataSnapshot { data ->
                    data.copy(faculties = listOf(created) + data.faculties)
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

internal fun CampusAppState.execAdminDeleteFaculty(facultyId: String) {
    if (_uiState.value.currentUser.role != UserRole.ADMIN) return
    val service = requireBackendService() ?: return
    executeMutation(
        call = { service.deleteFaculty(facultyId) },
        reduce = { data, _ ->
            data.copy(
                faculties = data.faculties.filterNot { it.id == facultyId },
                departments = data.departments.filterNot { it.facultyId == facultyId }
            )
        }
    )
}








