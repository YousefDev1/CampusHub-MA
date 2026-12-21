package com.sgu.app.features.events

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.*
import com.sgu.app.core.data.*
import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class EventsUiState(
    override val isMutating: Boolean = false,
    override val isOffline: Boolean = false,
    override val bannerMessageEn: String? = null,
    override val bannerMessageAr: String? = null,
    override val isBannerError: Boolean = false,
) : SguFeatureUiState<EventsUiState> {
    override fun reset(isOffline: Boolean) = EventsUiState(isOffline = isOffline)
    override fun withOffline(isOffline: Boolean) = copy(isOffline = isOffline)
    override fun withBanner(en: String?, ar: String?, isError: Boolean) =
        copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
    override fun withMutating(isMutating: Boolean) = copy(isMutating = isMutating)
}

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
        val event = snapshotStore.current().events.firstOrNull { it.id == eventId } ?: return
        setEventRsvp(eventId, !event.isRegistered)
    }

    fun setEventRsvp(eventId: String, going: Boolean) {
        val event = snapshotStore.current().events.firstOrNull { it.id == eventId } ?: return
        if (event.isRegistered == going) return
        val targetRegistered = going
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

    // -----------------------------------------------------------------------
    // Authoring (Instructor / Admin)
    // -----------------------------------------------------------------------

    fun createEvent(
        title: String,
        description: String?,
        location: String?,
        startsAt: String,
        endsAt: String?,
        capacity: Int?,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!currentRoleCanManageEvents()) {
            setBanner(
                en = "You do not have permission to create events.",
                ar = "لا تملك صلاحية إنشاء الفعاليات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        launchGuardedAction(actionKey = "create_event") { service, opGeneration ->
            when (
                val res = service.createEvent(
                    title = title,
                    description = description,
                    location = location,
                    startsAt = startsAt,
                    endsAt = endsAt,
                    capacity = capacity,
                )
            ) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot(
                        bannerEn = "Event created.",
                        bannerAr = "تم إنشاء الفعالية.",
                    ) { data ->
                        data.copy(events = MapperUtils.upsertById(data.events, listOf(res.data), prependNew = true) { it.id })
                    }
                    onComplete(true)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun updateEvent(
        eventId: String,
        title: String,
        description: String?,
        location: String?,
        startsAt: String,
        endsAt: String?,
        capacity: Int?,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!currentRoleCanManageEvents()) {
            setBanner(
                en = "You do not have permission to edit events.",
                ar = "لا تملك صلاحية تعديل الفعاليات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        launchGuardedAction(actionKey = "edit_event_$eventId") { service, opGeneration ->
            when (
                val res = service.editEvent(
                    id = eventId,
                    title = title,
                    description = description,
                    location = location,
                    startsAt = startsAt,
                    endsAt = endsAt,
                    capacity = capacity,
                )
            ) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot(
                        bannerEn = "Event updated.",
                        bannerAr = "تم تحديث الفعالية.",
                    ) { data ->
                        data.copy(
                            events = data.events.map { if (it.id == eventId) res.data else it }
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun deleteEvent(eventId: String, onComplete: (Boolean) -> Unit = {}) {
        if (!currentRoleCanManageEvents()) {
            setBanner(
                en = "You do not have permission to delete events.",
                ar = "لا تملك صلاحية حذف الفعاليات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        launchGuardedAction(actionKey = "delete_event_$eventId") { service, opGeneration ->
            when (val res = service.deleteEvent(eventId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot(
                        bannerEn = "Event deleted.",
                        bannerAr = "تم حذف الفعالية.",
                    ) { data ->
                        data.copy(events = data.events.filterNot { it.id == eventId })
                    }
                    onComplete(true)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    private fun currentRoleCanManageEvents(): Boolean =
        userSessionStore.state.value.currentUser.role.canManageEvents
}
