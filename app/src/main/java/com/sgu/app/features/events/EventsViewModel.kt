package com.sgu.app.features.events

import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.SguFeatureViewModel
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.registerEvent
import com.sgu.app.core.data.unregisterEvent
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EventsViewModel @Inject constructor(
    syncService: SguRemoteSyncService?,
    snapshotStore: SguSnapshotStore,
    userSessionStore: UserSessionStore = UserSessionStore(),
) : SguFeatureViewModel<EventsUiState>(
    syncService = syncService,
    snapshotStore = snapshotStore,
    userSessionStore = userSessionStore,
    initialState = EventsUiState(isOffline = userSessionStore.state.value.isOffline),
) {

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
            _uiState.update { it.withMutating(true) }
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
                _uiState.update { it.withMutating(false) }
            }
        }
    }
}
