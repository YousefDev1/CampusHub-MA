package com.sgu.app.features.announcements

import com.sgu.app.core.common.SguFeatureViewModel
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.getAnnouncementsPage
import com.sgu.app.core.data.markAnnouncementRead
import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class AnnouncementsViewModel @Inject constructor(
    syncService: SguRemoteSyncService?,
    snapshotStore: SguSnapshotStore,
    userSessionStore: UserSessionStore = UserSessionStore(),
) : SguFeatureViewModel<AnnouncementsUiState>(
    syncService = syncService,
    snapshotStore = snapshotStore,
    userSessionStore = userSessionStore,
    initialState = AnnouncementsUiState(isOffline = userSessionStore.state.value.isOffline),
) {

    fun syncAnnouncementsPagination(hasMore: Boolean) {
        _uiState.update { it.copy(announcementsPage = 1, announcementsHasMore = hasMore) }
    }

    fun markAnnouncementRead(announcementId: String) {
        launchGuardedAction(actionKey = "read_ann_$announcementId", showLoading = false) { service, opGeneration ->
            when (val res = service.markAnnouncementRead(announcementId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot { data ->
                        data.copy(
                            announcements = data.announcements.map {
                                if (it.id == announcementId) it.copy(isRead = true) else it
                            }
                        )
                    }
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun loadMoreAnnouncements() {
        val state = _uiState.value
        val nextPage = state.announcementsPage + 1
        executePagination(
            actionKey = "paginate_announcements",
            isLoading = state.isLoadingMoreAnnouncements,
            hasMore = state.announcementsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreAnnouncements = loading) },
            fetch = { it.getAnnouncementsPage(page = nextPage, perPage = 25) },
            reduceData = { data, (items, _) ->
                data.copy(announcements = MapperUtils.upsertById(data.announcements, items) { it.id })
            },
            applySuccess = { s, (_, hasMore) ->
                s.copy(announcementsPage = nextPage, announcementsHasMore = hasMore, isLoadingMoreAnnouncements = false)
            },
        )
    }
}
