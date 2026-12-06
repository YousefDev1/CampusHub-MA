package com.sgu.app.features.services

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.*
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.common.SguPermissionHelper
import com.sgu.app.core.common.SguTimeFormatters
import com.sgu.app.core.model.AdminRequest
import com.sgu.app.core.model.ComplaintItem
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.SupportMessage
import com.sgu.app.core.model.SupportTicket
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguPermission
import com.sgu.app.navigation.SguRbac
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.checkHealth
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
 * Authoritative feature ViewModel for University Services, Complaints, Support Tickets, and FAQs.
 */
@HiltViewModel
class ServicesViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()

    private val _uiState = MutableStateFlow(
        ServicesUiState(isOffline = userSessionStore.state.value.isOffline)
    )
    val uiState: StateFlow<ServicesUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        ServicesUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    private fun isOffline(): Boolean =
        syncService == null || userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError) }
        userSessionStore.postBanner(en, ar, isError)
    }

    fun checkServerHealth(onResult: (Boolean) -> Unit) {
        val service = syncService
        if (service == null || !service.isNetworkAvailable()) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            onResult(service.apiClient.checkHealth() is ApiResult.Success)
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private fun requirePermission(permission: SguPermission): Boolean =
        SguPermissionHelper.checkPermission(userSessionStore.state.value.currentUser.role, permission) { en, ar ->
            setBanner(en, ar, isError = true)
        }

    private fun formatIsoToLocalTimestamp(raw: String?): String = SguTimeFormatters.formatIsoToLocalTimestamp(raw)

    private fun formatNowLocalTimestamp(): String = SguTimeFormatters.formatNowLocalTimestamp()

    fun submitServiceRequest(serviceId: String, notes: String, onResult: (AdminRequest?) -> Unit = {}) {
        val user = userSessionStore.state.value.currentUser
        executor.launch(
            scope = viewModelScope,
            actionKey = "submit_srv_req_$serviceId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.createServiceRequest(serviceId, notes.trim().takeIf { it.isNotBlank() }, user)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onResult(null)
                            return@launch
                        }
                        val created = res.data
                        snapshotStore.update { data -> data.copy(adminRequests = listOf(created) + data.adminRequests) }
                        setBanner("Request ${created.id} submitted.", "تم تقديم الطلب رقم ${created.id}.")
                        onResult(created)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onResult(null)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun updateServiceRequestInfo(
        requestId: String,
        notes: String,
        mediaFileId: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val user = userSessionStore.state.value.currentUser
        executor.launch(
            scope = viewModelScope,
            actionKey = "update_srv_req_$requestId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                var uploadedAttachment = false
                if (!mediaFileId.isNullOrBlank()) {
                    val docRes = syncService!!.uploadServiceRequestDocument(requestId, mediaFileId)
                    if (docRes !is ApiResult.Success) {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(docRes)
                        onComplete(false)
                        return@launch
                    }
                    uploadedAttachment = true
                }
                val cleanNotes = notes.trim().takeIf { it.isNotBlank() }
                if (cleanNotes == null && uploadedAttachment) {
                    if (userSessionStore.currentGeneration() == opGeneration) {
                        setBanner("Document uploaded to request.", "تم إرفاق المستند بالطلب بنجاح.")
                        onComplete(true)
                    } else {
                        onComplete(false)
                    }
                    return@launch
                }
                when (val res = syncService!!.updateServiceRequest(requestId, cleanNotes, user)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val updated = res.data
                        snapshotStore.update { data ->
                            data.copy(adminRequests = data.adminRequests.map { if (it.id == requestId) updated else it })
                        }
                        setBanner("Service request updated.", "تم تحديث الطلب.")
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) {
                            if (uploadedAttachment) {
                                setBanner(
                                    en = "Document uploaded, but updating request notes failed. Please retry.",
                                    ar = "تم رفع المستند، لكن تعذر تحديث الملاحظات. حاول مرة أخرى.",
                                    isError = true,
                                )
                            } else {
                                handleBackendFailure(res)
                            }
                        }
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun updateRequestStatus(requestId: String, newStatus: RequestStatus, note: String? = null) {
        if (!requirePermission(SguPermission.MANAGE_STAFF_REQUESTS)) return
        val statusSlug = when (newStatus) {
            RequestStatus.PENDING -> "pending"
            RequestStatus.IN_REVIEW -> "in_review"
            RequestStatus.INFO_REQUESTED -> "info_requested"
            RequestStatus.APPROVED -> "approved"
            RequestStatus.REJECTED -> "rejected"
            RequestStatus.COMPLETED -> "completed"
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "srv_status_$requestId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.updateServiceRequestStatus(requestId, statusSlug, note?.takeIf { it.isNotBlank() })) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { snap ->
                        snap.copy(
                            adminRequests = snap.adminRequests.map { req ->
                                if (req.id == requestId) req.copy(status = newStatus) else req
                            },
                        )
                    }
                    setBanner("Request status updated.", "تم تحديث حالة الطلب.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun submitComplaint(
        subject: String,
        category: String,
        description: String,
        isAnonymous: Boolean,
        onResult: (ComplaintItem?) -> Unit = {},
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "submit_complaint_${subject.hashCode()}",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            when (
                val res = syncService!!.createComplaint(
                    category = category.trim().lowercase().replace(' ', '_').ifBlank { "general" },
                    subject = subject.trim(),
                    description = description.trim(),
                    isAnonymous = isAnonymous,
                )
            ) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) {
                        onResult(null)
                        return@launch
                    }
                    val created = res.data
                    snapshotStore.update { data -> data.copy(complaints = listOf(created) + data.complaints) }
                    setBanner("Complaint ${created.id} recorded.", "تم تسجيل الشكوى رقم ${created.id}.")
                    onResult(created)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun updateComplaintStatus(complaintId: String, status: RequestStatus, note: String?) {
        if (!requirePermission(SguPermission.MANAGE_COMPLAINTS)) return
        val statusSlug = when (status) {
            RequestStatus.PENDING -> "open"
            RequestStatus.IN_REVIEW -> "under_review"
            RequestStatus.INFO_REQUESTED -> "investigating"
            RequestStatus.APPROVED, RequestStatus.COMPLETED -> "resolved"
            RequestStatus.REJECTED -> "dismissed"
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "complaint_status_$complaintId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.updateComplaintStatus(complaintId, statusSlug, note?.takeIf { it.isNotBlank() })) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { snap ->
                        snap.copy(
                            complaints = snap.complaints.map { item ->
                                if (item.id == complaintId) {
                                    item.copy(
                                        status = status,
                                        resolutionNoteEn = note?.takeIf { it.isNotBlank() } ?: item.resolutionNoteEn,
                                        resolutionNoteAr = note?.takeIf { it.isNotBlank() } ?: item.resolutionNoteAr,
                                    )
                                } else item
                            },
                        )
                    }
                    setBanner("Complaint status updated.", "تم تحديث حالة الشكوى.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun loadSupportTicketDetail(ticketId: String) {
        val usersById = snapshotStore.current().users.associateBy { it.id }
        val user = userSessionStore.state.value.currentUser
        executor.launch(
            scope = viewModelScope,
            actionKey = "load_ticket_$ticketId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.getSupportTicketDetail(ticketId, usersById, user)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    val detailed = res.data
                    snapshotStore.update { data ->
                        data.copy(supportTickets = SguBackendMapper.upsertById(data.supportTickets, listOf(detailed)) { it.id })
                    }
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun createSupportTicket(
        subject: String,
        category: String,
        description: String,
        priority: TicketPriority,
        onResult: (SupportTicket?) -> Unit = {},
    ) {
        val user = userSessionStore.state.value.currentUser
        val normalizedPriority = when (priority) {
            TicketPriority.LOW -> "low"
            TicketPriority.MEDIUM -> "normal"
            TicketPriority.HIGH -> "high"
            TicketPriority.URGENT -> "urgent"
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "create_ticket_${subject.hashCode()}",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            when (
                val res = syncService!!.createSupportTicket(
                    category = category.trim().lowercase().replace(' ', '_').ifBlank { "it" },
                    subject = subject.trim(),
                    description = description.trim(),
                    priority = normalizedPriority,
                    currentUser = user,
                )
            ) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) {
                        onResult(null)
                        return@launch
                    }
                    val created = res.data
                    snapshotStore.update { data -> data.copy(supportTickets = listOf(created) + data.supportTickets) }
                    setBanner("Support ticket ${created.id} opened.", "تم فتح تذكرة الدعم رقم ${created.id}.")
                    onResult(created)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun replyToSupportTicket(ticketId: String, messageText: String) {
        val trimmed = messageText.trim()
        if (trimmed.isEmpty()) return
        val user = userSessionStore.state.value.currentUser
        executor.launch(
            scope = viewModelScope,
            actionKey = "reply_ticket_$ticketId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.replySupportTicket(ticketId, trimmed)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    val msg = SupportMessage(
                        id = res.data.id,
                        ticketId = ticketId,
                        senderNameEn = user.nameEn,
                        senderNameAr = user.nameAr,
                        isStaff = user.role == UserRole.STAFF_SUPPORT || user.role == UserRole.ADMIN,
                        bodyEn = res.data.body.ifBlank { trimmed },
                        bodyAr = res.data.body.ifBlank { trimmed },
                        timestamp = formatIsoToLocalTimestamp(res.data.created_at).ifBlank { formatNowLocalTimestamp() },
                    )
                    snapshotStore.update { data ->
                        data.copy(
                            supportTickets = data.supportTickets.map { tkt ->
                                if (tkt.id == ticketId) {
                                    tkt.copy(
                                        status = if (tkt.status == TicketStatus.OPEN && msg.isStaff) TicketStatus.IN_PROGRESS else tkt.status,
                                        updatedAt = msg.timestamp,
                                        messages = tkt.messages + msg,
                                    )
                                } else tkt
                            },
                        )
                    }
                    setBanner(
                        en = "Reply sent on ticket $ticketId.",
                        ar = "تم إرسال الرد على التذكرة $ticketId.",
                    )
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun updateTicketStatus(ticketId: String, status: TicketStatus) {
        if (!requirePermission(SguPermission.MANAGE_SUPPORT_TICKETS)) return
        val statusSlug = when (status) {
            TicketStatus.OPEN -> "open"
            TicketStatus.IN_PROGRESS -> "in_progress"
            TicketStatus.RESOLVED -> "resolved"
            TicketStatus.CLOSED -> "closed"
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "ticket_status_$ticketId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.updateSupportTicketStatus(ticketId, statusSlug)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { snap ->
                        snap.copy(
                            supportTickets = snap.supportTickets.map { t ->
                                if (t.id == ticketId) t.copy(status = status) else t
                            },
                        )
                    }
                    setBanner("Ticket status updated.", "تم تحديث حالة التذكرة.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun rateSupportTicket(ticketId: String, rating: Int, feedback: String) {
        val clamped = rating.coerceIn(1, 5)
        executor.launch(
            scope = viewModelScope,
            actionKey = "rate_ticket_$ticketId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.rateSupportTicket(ticketId, clamped, feedback.trim().takeIf { it.isNotBlank() })) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    val trimmedFeedback = feedback.trim().takeIf { it.isNotBlank() }
                    snapshotStore.update { snap ->
                        snap.copy(
                            supportTickets = snap.supportTickets.map { t ->
                                if (t.id == ticketId) {
                                    t.copy(
                                        rating = clamped,
                                        ratingFeedbackEn = trimmedFeedback,
                                        ratingFeedbackAr = trimmedFeedback,
                                    )
                                } else t
                            },
                        )
                    }
                    setBanner("Thank you for rating support.", "شكراً لتقييمك خدمة الدعم.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun toggleFaqHelpful(faqId: String) {
        val currentFaq = snapshotStore.current().faqs.firstOrNull { it.id == faqId }
        val nextHelpful = !(currentFaq?.isMarkedHelpful ?: false)
        executor.launch(
            scope = viewModelScope,
            actionKey = "faq_helpful_$faqId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            when (val res = syncService!!.voteFaqHelpful(faqId, nextHelpful)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launch
                    snapshotStore.update { snap ->
                        snap.copy(
                            faqs = snap.faqs.map { faq ->
                                if (faq.id == faqId) {
                                    faq.copy(isMarkedHelpful = nextHelpful, helpfulCount = res.data.helpful_count)
                                } else faq
                            },
                        )
                    }
                    setBanner("Feedback recorded.", "تم تسجيل تقييمك.")
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

}
