package com.sgu.app.features.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.common.SguTimeFormatters
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.registerEvent
import com.sgu.app.core.data.submitEventFeedback
import com.sgu.app.core.data.unregisterEvent
import com.sgu.app.core.model.EventFeedback
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EventsViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()
    private val _uiState = MutableStateFlow(EventsUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<EventsUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        EventsUiState(isOffline = session.isOffline)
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

    private fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private inline fun updateDataSnapshot(
        bannerEn: String? = null,
        bannerAr: String? = null,
        isBannerError: Boolean = false,
        crossinline transform: (SguDataSnapshot) -> SguDataSnapshot,
    ): SguDataSnapshot {
        val snap = snapshotStore.update { transform(it) }
        if (bannerEn != null && bannerAr != null) setBanner(bannerEn, bannerAr, isBannerError)
        return snap
    }

    fun toggleEventRsvp(eventId: String) {
        if (userSessionStore.state.value.currentUser.role != UserRole.STUDENT) return
        val event = snapshotStore.current().events.firstOrNull { it.id == eventId } ?: return
        val targetRegistered = !event.isRegistered
        executor.launch(
            scope = viewModelScope,
            actionKey = "event_rsvp_$eventId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                if (targetRegistered) {
                    when (val res = syncService!!.registerEvent(eventId)) {
                        is ApiResult.Success -> {
                            if (userSessionStore.currentGeneration() != opGeneration) return@launch
                            val ticketId = res.data.id.orEmpty()
                            updateDataSnapshot(
                                bannerEn = "RSVP confirmed. Digital pass ready.",
                                bannerAr = "تم تأكيد التسجيل والتذكرة الرقمية جاهزة.",
                            ) { data ->
                                data.copy(
                                    events = data.events.map { ev ->
                                        if (ev.id == eventId) {
                                            ev.copy(
                                                isRegistered = true,
                                                attendeesCount = ev.attendeesCount + 1,
                                                ticketCode = ticketId.ifBlank { ev.ticketCode },
                                            )
                                        } else ev
                                    }
                                )
                            }
                        }
                        else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    }
                } else {
                    when (val res = syncService!!.unregisterEvent(eventId)) {
                        is ApiResult.Success -> {
                            if (userSessionStore.currentGeneration() != opGeneration) return@launch
                            updateDataSnapshot(
                                bannerEn = "Registration cancelled.",
                                bannerAr = "تم إلغاء التسجيل.",
                            ) { data ->
                                data.copy(
                                    events = data.events.map { ev ->
                                        if (ev.id == eventId) {
                                            ev.copy(
                                                isRegistered = false,
                                                attendeesCount = (ev.attendeesCount - 1).coerceAtLeast(0),
                                                ticketCode = "",
                                            )
                                        } else ev
                                    }
                                )
                            }
                        }
                        else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun submitEventFeedback(
        eventId: String,
        rating: Int,
        commentEn: String,
        commentAr: String,
        onComplete: (Boolean) -> Unit,
    ) {
        if (userSessionStore.state.value.currentUser.role != UserRole.STUDENT) {
            onComplete(false)
            return
        }
        val user = userSessionStore.state.value.currentUser
        val body = commentEn.trim().ifBlank { commentAr.trim() }
        executor.launch(
            scope = viewModelScope,
            actionKey = "event_feedback_$eventId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.submitEventFeedback(eventId, rating.coerceIn(1, 5), body.takeIf { it.isNotBlank() })) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) {
                            onComplete(false)
                            return@launch
                        }
                        val feedback = EventFeedback(
                            id = "$eventId-${System.currentTimeMillis()}",
                            eventId = eventId,
                            authorNameEn = user.nameEn,
                            authorNameAr = user.nameAr,
                            rating = rating.coerceIn(1, 5),
                            commentEn = body,
                            commentAr = body,
                            timestamp = SguTimeFormatters.formatNowLocalTimestamp(),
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
