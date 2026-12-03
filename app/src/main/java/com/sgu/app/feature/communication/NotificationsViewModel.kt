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
class NotificationsViewModel @Inject constructor(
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

// Module N – Notifications Center
// ========================================================================

fun markNotificationRead(notificationId: String) {
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.markNotificationRead(notificationId)) {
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
        when (val res = syncService!!.markAllNotificationsRead()) {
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
        when (val res = syncService!!.deleteNotification(notificationId)) {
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
                data.copy(notifications = BackendMapper.upsertById(data.notifications, pageData.items) { it.id })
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