package com.sgu.app.features.notifications

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.*
import com.sgu.app.core.data.*
import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class NotificationsUiState(
    override val isMutating: Boolean = false,
    override val isOffline: Boolean = false,
    val notificationsPage: Int = 1,
    val notificationsHasMore: Boolean = true,
    val isLoadingMoreNotifications: Boolean = false,
    override val bannerMessageEn: String? = null,
    override val bannerMessageAr: String? = null,
    override val isBannerError: Boolean = false,
) : SguFeatureUiState<NotificationsUiState> {
    override fun reset(isOffline: Boolean) = NotificationsUiState(isOffline = isOffline)
    override fun withOffline(isOffline: Boolean) = copy(isOffline = isOffline)
    override fun withBanner(en: String?, ar: String?, isError: Boolean) =
        copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
    override fun withMutating(isMutating: Boolean) = copy(isMutating = isMutating)
}

private const val NOTIFICATIONS_PAGE_SIZE = 50

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    syncService: SguRemoteSyncService?,
    snapshotStore: SguSnapshotStore,
    userSessionStore: UserSessionStore = UserSessionStore(),
) : SguFeatureViewModel<NotificationsUiState>(
    syncService = syncService,
    snapshotStore = snapshotStore,
    userSessionStore = userSessionStore,
    initialState = NotificationsUiState(isOffline = userSessionStore.state.value.isOffline),
) {

    fun markNotificationRead(notificationId: String) {
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.markNotificationRead(notificationId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot { data ->
                        data.copy(
                            notifications = data.notifications.map {
                                if (it.id == notificationId) it.copy(isRead = true) else it
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun markAllNotificationsRead() {
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.markAllNotificationsRead()) {
                is ApiResult.Success -> {
                    updateDataSnapshot(
                        bannerEn = "All notifications marked as read.",
                        bannerAr = "تم تحديد جميع الإشعارات كمقروءة.",
                    ) { data ->
                        data.copy(notifications = data.notifications.map { it.copy(isRead = true) })
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun deleteNotification(notificationId: String) {
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.deleteNotification(notificationId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot(
                        bannerEn = "Notification deleted.",
                        bannerAr = "تم حذف الإشعار.",
                    ) { snap ->
                        snap.copy(notifications = snap.notifications.filterNot { it.id == notificationId })
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun loadMoreNotifications() {
        val state = _uiState.value
        val nextPage = state.notificationsPage + 1
        executePagination(
            actionKey = "paginate_notifications",
            isLoading = state.isLoadingMoreNotifications,
            hasMore = state.notificationsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreNotifications = loading) },
            fetch = { it.getNotificationsPage(page = nextPage, perPage = NOTIFICATIONS_PAGE_SIZE) },
            reduceData = { data, pageData ->
                data.copy(notifications = MapperUtils.upsertById(data.notifications, pageData.items) { it.id })
            },
            applySuccess = { s, pageData ->
                s.copy(
                    notificationsPage = pageData.currentPage,
                    notificationsHasMore = pageData.hasMore && pageData.items.isNotEmpty(),
                    isLoadingMoreNotifications = false,
                )
            }
        )
    }
}
