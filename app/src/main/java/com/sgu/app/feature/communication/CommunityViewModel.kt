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
class CommunityViewModel @Inject constructor(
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

// Module L – Community Feed, Saved Posts, Comments, Groups & Clubs
// ========================================================================

fun createSocialPost(content: String, groupId: String?, mediaPublicId: String?, onComplete: (Boolean) -> Unit) {
    if (content.isBlank()) {
        onComplete(false)
        return
    }
    val service = syncService ?: run {
        onComplete(false)
        return
    }
    val visibility = if (!groupId.isNullOrBlank()) "group" else "public"
    viewModelScope.launch {
        val mediaIds = mediaPublicId?.takeIf { it.isNotBlank() }?.let { listOf(it) }
        when (val res = syncService!!.createCommunityPost(content.trim(), groupId, visibility, mediaIds)) {
            is ApiResult.Success -> {
                val created = res.data
                updateDataSnapshot(
                    bannerEn = "Post shared with campus community.",
                    bannerAr = "تم نشر المنشور في مجتمع الجامعة.",
                ) { data ->
                    data.copy(socialPosts = listOf(created) + data.socialPosts)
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

fun togglePostLike(postId: String) {
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.togglePostLike(postId)) {
            is ApiResult.Success -> {
                updateDataSnapshot { data ->
                    data.copy(
                        socialPosts = data.socialPosts.map { post ->
                            if (post.id == postId) {
                                post.copy(
                                    isLiked = res.data.liked,
                                    likesCount = res.data.likes_count
                                )
                            } else post
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun togglePostSave(postId: String) {
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.togglePostSave(postId)) {
            is ApiResult.Success -> {
                val isSaved = res.data.saved
                updateDataSnapshot(
                    bannerEn = if (isSaved) "Post bookmarked." else "Removed from saved posts.",
                    bannerAr = if (isSaved) "تم حفظ المنشور." else "تمت إزالة المنشور من المحفوظات.",
                ) { data ->
                    val nextSavedIds = if (isSaved) data.savedPostIds + postId else data.savedPostIds - postId
                    data.copy(
                        savedPostIds = nextSavedIds,
                        socialPosts = data.socialPosts.map {
                            if (it.id == postId) it.copy(isSaved = isSaved) else it
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun loadPostComments(postId: String) {
    val service = syncService ?: return
    val usersById = snapshotStore.current().users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = syncService!!.getPostComments(postId, usersById)) {
            is ApiResult.Success -> {
                val comments = res.data
                updateDataSnapshot { data ->
                    data.copy(
                        socialPosts = data.socialPosts.map { post ->
                            if (post.id == postId) post.copy(comments = comments, commentsCount = comments.size) else post
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun addPostComment(postId: String, text: String, onComplete: (Boolean) -> Unit) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) {
        onComplete(false)
        return
    }
    val service = syncService ?: run {
        onComplete(false)
        return
    }
    val usersById = snapshotStore.current().users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = syncService!!.addPostComment(postId, trimmed, usersById)) {
            is ApiResult.Success -> {
                val comment = res.data
                updateDataSnapshot { data ->
                    data.copy(
                        socialPosts = data.socialPosts.map { post ->
                            if (post.id == postId) {
                                post.copy(comments = post.comments + comment, commentsCount = post.commentsCount + 1)
                            } else post
                        }
                    )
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

fun deleteSocialPost(postId: String) {
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.deleteSocialPost(postId)) {
            is ApiResult.Success -> {
                updateDataSnapshot { data ->
                    data.copy(socialPosts = data.socialPosts.filterNot { it.id == postId })
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun toggleJoinGroup(groupId: String) {
    val service = syncService ?: return
    val target = snapshotStore.current().studentGroups.firstOrNull { it.id == groupId }
    val leave = target?.isJoined == true
    viewModelScope.launch {
        val res = if (leave) syncService!!.leaveCommunityGroup(groupId) else syncService!!.joinCommunityGroup(groupId)
        when (res) {
            is ApiResult.Success -> {
                val joined = res.data.joined
                updateDataSnapshot { data ->
                    data.copy(
                        studentGroups = data.studentGroups.map { grp ->
                            if (grp.id == groupId) {
                                grp.copy(
                                    isJoined = joined,
                                    membersCount = if (joined && !grp.isJoined) grp.membersCount + 1
                                    else if (!joined && grp.isJoined) (grp.membersCount - 1).coerceAtLeast(0)
                                    else grp.membersCount
                                )
                            } else grp
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

fun toggleJoinClub(clubId: String) {
    val service = syncService ?: return
    val target = snapshotStore.current().universityClubs.firstOrNull { it.id == clubId }
    val leave = target?.isMember == true
    viewModelScope.launch {
        val res = if (leave) syncService!!.leaveCommunityGroup(clubId) else syncService!!.joinCommunityGroup(clubId)
        when (res) {
            is ApiResult.Success -> {
                val joined = res.data.joined
                updateDataSnapshot { data ->
                    data.copy(
                        universityClubs = data.universityClubs.map { club ->
                            if (club.id == clubId) {
                                club.copy(
                                    isMember = joined,
                                    membersCount = if (joined && !club.isMember) club.membersCount + 1
                                    else if (!joined && club.isMember) (club.membersCount - 1).coerceAtLeast(0)
                                    else club.membersCount
                                )
                            } else club
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

// ========================================================================
}