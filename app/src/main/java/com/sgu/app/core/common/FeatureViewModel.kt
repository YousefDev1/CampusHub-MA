package com.sgu.app.core.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.network.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Shared UI-state contract for lightweight feature ViewModels that surface
 * offline/banner/mutation state.
 */
interface SguFeatureUiState<S : SguFeatureUiState<S>> {
    val isMutating: Boolean
    val isOffline: Boolean
    val bannerMessageEn: String?
    val bannerMessageAr: String?
    val isBannerError: Boolean

    fun reset(isOffline: Boolean): S
    fun withOffline(isOffline: Boolean): S
    fun withBanner(en: String?, ar: String?, isError: Boolean): S
    fun withMutating(isMutating: Boolean): S
}

/**
 * Base ViewModel for lightweight feature screens: session-generation state reset,
 * offline detection, banner management, guarded mutations, and pagination.
 */
abstract class SguFeatureViewModel<S : SguFeatureUiState<S>>(
    protected val syncService: SguRemoteSyncService?,
    protected val snapshotStore: SguSnapshotStore,
    protected val userSessionStore: UserSessionStore,
    initialState: S,
) : ViewModel() {

    protected val executor = GuardedMutationExecutor()
    protected val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<S> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        current.reset(session.isOffline)
                    } else {
                        current.withOffline(session.isOffline)
                    }
                }
            }
        }
    }

    protected fun isOffline(): Boolean =
        syncService == null || userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    protected fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update { it.withBanner(en, ar, isError) }
        userSessionStore.postBanner(en, ar, isError)
    }

    fun clearBanner() {
        _uiState.update { it.withBanner(null, null, false) }
    }

    protected fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    protected fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    protected fun launchGuardedAction(
        actionKey: String,
        showLoading: Boolean = true,
        onRejected: () -> Unit = {},
        block: suspend (SguRemoteSyncService, Long) -> Unit,
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = actionKey,
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onRejected() },
            onDuplicate = onRejected,
        ) { opGeneration ->
            if (showLoading) _uiState.update { it.withMutating(true) }
            try {
                block(syncService!!, opGeneration)
            } finally {
                if (showLoading) _uiState.update { it.withMutating(false) }
            }
        }
    }

    protected fun updateDataSnapshot(
        bannerEn: String? = null,
        bannerAr: String? = null,
        isBannerError: Boolean = false,
        transform: (SguDataSnapshot) -> SguDataSnapshot,
    ): SguDataSnapshot {
        val snap = snapshotStore.update(transform)
        if (bannerEn != null && bannerAr != null) setBanner(bannerEn, bannerAr, isBannerError)
        return snap
    }

    protected fun <T> executePagination(
        actionKey: String,
        isLoading: Boolean,
        hasMore: Boolean,
        setLoading: (S, Boolean) -> S,
        fetch: suspend (SguRemoteSyncService) -> ApiResult<T>,
        reduceData: (SguDataSnapshot, T) -> SguDataSnapshot,
        applySuccess: (S, T) -> S,
    ) {
        if (isLoading || !hasMore) return
        launchGuardedAction(actionKey = actionKey, showLoading = false) { service, opGeneration ->
            _uiState.update { setLoading(it, true) }
            try {
                when (val res = fetch(service)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                        snapshotStore.update { data -> reduceData(data, res.data) }
                        _uiState.update { applySuccess(it, res.data) }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { setLoading(it, false) }
            }
        }
    }
}
