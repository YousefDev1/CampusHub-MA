package com.sgu.app.features.announcements

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.GuardedMutationExecutor
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.data.SguBackendMapper
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.createAndPublishAnnouncement
import com.sgu.app.core.data.deleteAnnouncement
import com.sgu.app.core.data.editAnnouncement
import com.sgu.app.core.data.getAnnouncementsPage
import com.sgu.app.core.data.markAnnouncementRead
import com.sgu.app.core.data.togglePinAnnouncement
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AnnouncementsViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()
    private val _uiState = MutableStateFlow(AnnouncementsUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<AnnouncementsUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        AnnouncementsUiState(isOffline = session.isOffline)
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

    fun syncAnnouncementsPagination(hasMore: Boolean) {
        _uiState.update { it.copy(announcementsPage = 1, announcementsHasMore = hasMore) }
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
        crossinline setLoading: (AnnouncementsUiState, Boolean) -> AnnouncementsUiState,
        noinline fetch: suspend (SguRemoteSyncService) -> ApiResult<T>,
        crossinline reduceData: (SguDataSnapshot, T) -> SguDataSnapshot,
        crossinline applySuccess: (AnnouncementsUiState, SguDataSnapshot, T) -> AnnouncementsUiState,
    ) {
        if (isLoading || !hasMore) return
        launchGuardedAction(actionKey = "paginate_announcements", showLoading = false) { service, opGeneration ->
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

    fun createAnnouncement(
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        courseId: String?,
        priority: String,
        onComplete: (Boolean) -> Unit,
    ) {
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
                val res = service.createAndPublishAnnouncement(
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

    fun editAnnouncement(
        announcementId: String,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        onComplete: (Boolean) -> Unit,
    ) {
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
                val res = service.editAnnouncement(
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
            when (val res = service.deleteAnnouncement(announcementId)) {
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
            when (val res = service.markAnnouncementRead(announcementId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot { data ->
                        data.copy(
                            announcements = data.announcements.map {
                                if (it.id == announcementId) it.copy(isRead = true) else it
                            }
                        )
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
            when (val res = service.togglePinAnnouncement(announcementId)) {
                is ApiResult.Success -> {
                    val pinned = res.data.is_pinned
                    updateDataSnapshot(
                        bannerEn = if (pinned) "Announcement pinned." else "Announcement unpinned.",
                        bannerAr = if (pinned) "تم تثبيت الإعلان." else "تم إلغاء تثبيت الإعلان.",
                    ) { data ->
                        data.copy(
                            announcements = data.announcements.map {
                                if (it.id == announcementId) it.copy(isPinned = pinned) else it
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun loadMoreAnnouncements() {
        val state = _uiState.value
        val nextPage = state.announcementsPage + 1
        executePagination(
            isLoading = state.isLoadingMoreAnnouncements,
            hasMore = state.announcementsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreAnnouncements = loading) },
            fetch = { it.getAnnouncementsPage(page = nextPage, perPage = 25) },
            reduceData = { data, (items, _) ->
                data.copy(announcements = SguBackendMapper.upsertById(data.announcements, items) { it.id })
            },
            applySuccess = { s, _, (_, hasMore) ->
                s.copy(announcementsPage = nextPage, announcementsHasMore = hasMore, isLoadingMoreAnnouncements = false)
            },
        )
    }
}
