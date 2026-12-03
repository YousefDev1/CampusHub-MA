package com.sgu.app.feature.communication

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusSnapshotStore
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.data.UserSessionStore
import com.sgu.app.feature.common.CampusErrorFormatter
import com.sgu.app.feature.common.CampusPermissionHelper
import com.sgu.app.feature.common.CampusTimeFormatters
import com.sgu.app.feature.common.GuardedMutationExecutor
import com.sgu.app.model.*
import com.sgu.app.navigation.CampusPermission
import com.sgu.app.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

private const val NOTIFICATIONS_PAGE_SIZE = 50

@HiltViewModel
class AnnouncementsEventsViewModel @Inject constructor(
    private val syncService: RemoteCampusSyncService?,
    private val snapshotStore: CampusSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()
    private val _uiState = MutableStateFlow(CommunicationUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<CommunicationUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        CommunicationUiState(isOffline = session.isOffline)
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
    }

    private fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = CampusErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private fun requirePermission(permission: CampusPermission): Boolean =
        CampusPermissionHelper.checkPermission(userSessionStore.state.value.currentUser.role, permission) { en, ar ->
            setBanner(en, ar, isError = true)
        }

    private fun formatIsoToLocalTimestamp(raw: String?): String = CampusTimeFormatters.formatIsoToLocalTimestamp(raw)
    private fun formatNowLocalTimestamp(): String = CampusTimeFormatters.formatNowLocalTimestamp()

    private inline fun launchGuardedAction(
        actionKey: String,
        showLoading: Boolean = true,
        crossinline onRejected: () -> Unit = {},
        crossinline block: suspend (RemoteCampusSyncService, Long) -> Unit,
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = actionKey,
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onRejected() },
            onDuplicate = { onRejected() },
        ) { opGeneration ->
            if (showLoading) _uiState.update { it.copy(isMutating = true) }
            try {
                block(syncService!!, opGeneration)
            } finally {
                if (showLoading) _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    private inline fun <T> executeMutation(
        actionKey: String,
        bannerEn: String? = null,
        bannerAr: String? = null,
        crossinline call: suspend () -> ApiResult<T>,
        crossinline reduce: (CampusDataSnapshot, T) -> CampusDataSnapshot,
    ) {
        launchGuardedAction(actionKey = actionKey) { _, opGeneration ->
            when (val res = call()) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    snapshotStore.update { data -> reduce(data, res.data) }
                    if (bannerEn != null && bannerAr != null) setBanner(bannerEn, bannerAr)
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    private inline fun updateDataSnapshot(
        bannerEn: String? = null,
        bannerAr: String? = null,
        isBannerError: Boolean = false,
        crossinline transform: (CampusDataSnapshot) -> CampusDataSnapshot,
    ): CampusDataSnapshot {
        val snap = snapshotStore.update { transform(it) }
        if (bannerEn != null && bannerAr != null) setBanner(bannerEn, bannerAr, isBannerError)
        return snap
    }

    private inline fun <T> executePagination(
        isLoading: Boolean,
        hasMore: Boolean,
        crossinline setLoading: (CommunicationUiState, Boolean) -> CommunicationUiState,
        noinline fetch: suspend (RemoteCampusSyncService) -> ApiResult<T>,
        crossinline reduceData: (CampusDataSnapshot, T) -> CampusDataSnapshot,
        crossinline applySuccess: (CommunicationUiState, CampusDataSnapshot, T) -> CommunicationUiState,
    ) {
        if (isLoading || !hasMore) return
        launchGuardedAction(actionKey = "paginate_", showLoading = false) { service, opGeneration ->
            _uiState.update { setLoading(it, true) }
            try {
                when (val res = fetch(service)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                        val snap = snapshotStore.update { data -> reduceData(data, res.data) }
                        _uiState.update { applySuccess(it, snap, res.data) }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { setLoading(it, false) }
            }
        }
    }

fun createAnnouncement(titleEn: String, titleAr: String, bodyEn: String, bodyAr: String, scope: AnnouncementScope, courseId: String?, priority: String, onComplete: (Boolean) -> Unit) {
    val actor = userSessionStore.state.value.currentUser
    if (!actor.role.canPostOfficialAnnouncements) {
        onComplete(false)
        return
    }
    val service = syncService ?: run {
        onComplete(false)
        return
    }
    viewModelScope.launch {
        when (
            val res = syncService!!.createAndPublishAnnouncement(
                title = titleEn.trim().ifBlank { titleAr.trim() },
                body = bodyEn.trim().ifBlank { bodyAr.trim() },
                priority = priority,
                publishImmediately = true
            )
        ) {
            is ApiResult.Success -> {
                val resolvedCourseCode = courseId?.takeIf { it.isNotBlank() }?.let { cid ->
                    snapshotStore.current().courses.firstOrNull { it.id == cid }?.code?.ifBlank { cid } ?: cid
                }
                val created = res.data.copy(
                    scope = scope,
                    courseCode = resolvedCourseCode ?: res.data.courseCode,
                    titleAr = titleAr.trim().ifBlank { res.data.titleAr },
                    bodyAr = bodyAr.trim().ifBlank { res.data.bodyAr },
                )
                updateDataSnapshot(
                    bannerEn = "Announcement published.",
                    bannerAr = "تم نشر الإعلان.",
                ) { data ->
                    data.copy(announcements = listOf(created) + data.announcements)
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

fun editAnnouncement(announcementId: String, titleEn: String, titleAr: String, bodyEn: String, bodyAr: String, scope: AnnouncementScope, onComplete: (Boolean) -> Unit) {
    if (!userSessionStore.state.value.currentUser.role.canPostOfficialAnnouncements) {
        onComplete(false)
        return
    }
    val service = syncService ?: run {
        onComplete(false)
        return
    }
    viewModelScope.launch {
        when (
            val res = syncService!!.editAnnouncement(
                id = announcementId,
                title = titleEn.trim().ifBlank { titleAr.trim() },
                body = bodyEn.trim().ifBlank { bodyAr.trim() },
                priority = null
            )
        ) {
            is ApiResult.Success -> {
                val updated = res.data.copy(
                    scope = scope,
                    titleAr = titleAr.trim().ifBlank { res.data.titleAr },
                    bodyAr = bodyAr.trim().ifBlank { res.data.bodyAr },
                )
                updateDataSnapshot(
                    bannerEn = "Announcement updated.",
                    bannerAr = "تم تحديث الإعلان.",
                ) { data ->
                    data.copy(announcements = data.announcements.map { if (it.id == announcementId) updated else it })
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

fun deleteAnnouncement(announcementId: String) {
    if (!userSessionStore.state.value.currentUser.role.canPostOfficialAnnouncements) return
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.deleteAnnouncement(announcementId)) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Announcement deleted.",
                    bannerAr = "تم حذف الإعلان.",
                ) { data ->
                    data.copy(announcements = data.announcements.filterNot { it.id == announcementId })
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun markAnnouncementRead(announcementId: String) {
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.markAnnouncementRead(announcementId)) {
            is ApiResult.Success -> {
                updateDataSnapshot { data ->
                    data.copy(announcements = data.announcements.map { if (it.id == announcementId) it.copy(isRead = true) else it })
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun togglePinAnnouncement(announcementId: String) {
    if (!userSessionStore.state.value.currentUser.role.canPostOfficialAnnouncements) return
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.togglePinAnnouncement(announcementId)) {
            is ApiResult.Success -> {
                val pinned = res.data.is_pinned
                updateDataSnapshot(
                    bannerEn = if (pinned) "Announcement pinned." else "Announcement unpinned.",
                    bannerAr = if (pinned) "تم تثبيت الإعلان." else "تم إلغاء تثبيت الإعلان.",
                ) { data ->
                    data.copy(announcements = data.announcements.map { if (it.id == announcementId) it.copy(isPinned = pinned) else it })
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

// ========================================================================
// Module H – Campus Events (RSVP, Check-In, Feedback)
// ========================================================================

fun toggleEventRsvp(eventId: String) {
    val service = syncService ?: return
    val event = snapshotStore.current().campusEvents.firstOrNull { it.id == eventId } ?: return
    val targetRegistered = !event.isRegistered
    viewModelScope.launch {
        if (targetRegistered) {
            when (val res = syncService!!.registerEvent(eventId)) {
                is ApiResult.Success -> {
                    val ticketId = res.data.id.orEmpty()
                    updateDataSnapshot(
                        bannerEn = "RSVP confirmed. Digital pass ready.",
                        bannerAr = "تم تأكيد التسجيل والتذكرة الرقمية جاهزة.",
                    ) { data ->
                        data.copy(
                            campusEvents = data.campusEvents.map { ev ->
                                if (ev.id == eventId) {
                                    ev.copy(
                                        isRegistered = true,
                                        attendeesCount = ev.attendeesCount + 1,
                                        ticketCode = ticketId.ifBlank { ev.ticketCode }
                                    )
                                } else ev
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        } else {
            when (val res = syncService!!.unregisterEvent(eventId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot(
                        bannerEn = "Registration cancelled.",
                        bannerAr = "تم إلغاء التسجيل.",
                    ) { data ->
                        data.copy(
                            campusEvents = data.campusEvents.map { ev ->
                                if (ev.id == eventId) {
                                    ev.copy(
                                        isRegistered = false,
                                        attendeesCount = (ev.attendeesCount - 1).coerceAtLeast(0),
                                        ticketCode = ""
                                    )
                                } else ev
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }
}

fun checkInEvent(eventId: String, registrationOrQrCode: String? = null) {
    if (!requirePermission(CampusPermission.CHECK_IN_EVENTS)) return
    val service = syncService ?: return
    viewModelScope.launch {
        val cleanCode = registrationOrQrCode?.trim()?.takeIf { it.isNotBlank() }
        when (val res = syncService!!.checkInEvent(eventId, registrationId = cleanCode, qrCode = cleanCode)) {
            is ApiResult.Success -> {
                updateDataSnapshot(
                    bannerEn = "Checked in to event.",
                    bannerAr = "تم تسجيل الحضور للفعالية.",
                ) { data ->
                    data.copy(
                        campusEvents = data.campusEvents.map {
                            if (it.id == eventId) it.copy(isRegistered = true, isCheckedIn = true) else it
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun submitEventFeedback(eventId: String, rating: Int, commentEn: String, commentAr: String, onComplete: (Boolean) -> Unit) {
    val service = syncService ?: run {
        onComplete(false)
        return
    }
    val user = userSessionStore.state.value.currentUser
    val body = commentEn.trim().ifBlank { commentAr.trim() }
    viewModelScope.launch {
        when (val res = syncService!!.submitEventFeedback(eventId, rating.coerceIn(1, 5), body.takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                val feedback = EventFeedback(
                    id = "${eventId}-${System.currentTimeMillis()}",
                    eventId = eventId,
                    authorNameEn = user.nameEn,
                    authorNameAr = user.nameAr,
                    rating = rating.coerceIn(1, 5),
                    commentEn = body,
                    commentAr = body,
                    timestamp = formatNowLocalTimestamp()
                )
                updateDataSnapshot(
                    bannerEn = "Thank you for your event feedback.",
                    bannerAr = "شكراً لمشاركة تقييمك للفعالية.",
                ) { data ->
                    data.copy(eventFeedbacks = listOf(feedback) + data.eventFeedbacks)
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

// ========================================================================

    fun loadMoreAnnouncements() {
        val state = _uiState.value
        val nextPage = state.announcementsPage + 1
        executePagination(
            isLoading = state.isLoadingMoreAnnouncements,
            hasMore = state.announcementsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreAnnouncements = loading) },
            fetch = { it.getAnnouncementsPage(page = nextPage, perPage = 25) },
            reduceData = { data, (items, _) ->
                data.copy(announcements = BackendMapper.upsertById(data.announcements, items) { it.id })
            },
            applySuccess = { s, _, (_, hasMore) ->
                s.copy(announcementsPage = nextPage, announcementsHasMore = hasMore, isLoadingMoreAnnouncements = false)
            },
        )
    }
}