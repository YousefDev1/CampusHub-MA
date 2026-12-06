package com.sgu.app.features.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.data.SguBackendMapper
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.deleteNotification
import com.sgu.app.core.data.getNotificationsPage
import com.sgu.app.core.data.markAllNotificationsRead
import com.sgu.app.core.data.markNotificationRead
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val NOTIFICATIONS_PAGE_SIZE = 50

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()
    private val _uiState = MutableStateFlow(NotificationsUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<NotificationsUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        NotificationsUiState(isOffline = session.isOffline)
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

    private inline fun launchGuardedAction(
        actionKey: String,
        showLoading: Boolean = true,
        crossinline onRejected: () -> Unit = {},
        crossinline block: suspend (SguRemoteSyncService, Long) -> Unit,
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

    private inline fun <T> executePagination(
        isLoading: Boolean,
        hasMore: Boolean,
        crossinline setLoading: (NotificationsUiState, Boolean) -> NotificationsUiState,
        noinline fetch: suspend (SguRemoteSyncService) -> ApiResult<T>,
        crossinline reduceData: (SguDataSnapshot, T) -> SguDataSnapshot,
        crossinline applySuccess: (NotificationsUiState, SguDataSnapshot, T) -> NotificationsUiState,
    ) {
        if (isLoading || !hasMore) return
        launchGuardedAction(actionKey = "paginate_notifications", showLoading = false) { service, opGeneration ->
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
            isLoading = state.isLoadingMoreNotifications,
            hasMore = state.notificationsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreNotifications = loading) },
            fetch = { it.getNotificationsPage(page = nextPage, perPage = NOTIFICATIONS_PAGE_SIZE) },
            reduceData = { data, pageData ->
                data.copy(notifications = SguBackendMapper.upsertById(data.notifications, pageData.items) { it.id })
            },
            applySuccess = { s, _, pageData ->
                s.copy(
                    notificationsPage = pageData.currentPage,
                    notificationsHasMore = pageData.hasMore && pageData.items.isNotEmpty(),
                    isLoadingMoreNotifications = false,
                )
            }
        )
    }
}
