package com.sgu.app.features.social

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.addPostComment
import com.sgu.app.core.data.createCommunityPost
import com.sgu.app.core.data.deleteSocialPost
import com.sgu.app.core.data.getPostComments
import com.sgu.app.core.data.togglePostLike
import com.sgu.app.core.data.togglePostSave
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CommunityViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(SocialUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<SocialUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        SocialUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError) }
        userSessionStore.postBanner(en, ar, isError)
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

    fun createSocialPost(content: String, onComplete: (Boolean) -> Unit) {
        val trimmed = content.trim()
        if (trimmed.isBlank()) {
            onComplete(false)
            return
        }
        val service = syncService ?: run {
            onComplete(false)
            return
        }
        viewModelScope.launch {
            when (val res = service.createCommunityPost(trimmed)) {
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
            when (val res = service.togglePostLike(postId)) {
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
            when (val res = service.togglePostSave(postId)) {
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
            when (val res = service.getPostComments(postId, usersById)) {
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
            when (val res = service.addPostComment(postId, trimmed, usersById)) {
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
            when (val res = service.deleteSocialPost(postId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot { data ->
                        data.copy(socialPosts = data.socialPosts.filterNot { it.id == postId })
                    }
                    setBanner("Post deleted.", "تم حذف المنشور.")
                }
                else -> handleBackendFailure(res)
            }
        }
    }
}
