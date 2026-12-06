package com.sgu.app.features.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.data.SguBackendMapper
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.blockUser
import com.sgu.app.core.data.createDirectConversation
import com.sgu.app.core.data.createGroupConversation
import com.sgu.app.core.data.deleteMessage
import com.sgu.app.core.data.editMessage
import com.sgu.app.core.data.getConversationMessages
import com.sgu.app.core.data.markConversationRead
import com.sgu.app.core.data.reportContent
import com.sgu.app.core.data.sendConversationMessage
import com.sgu.app.core.model.SharedMediaItem
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        ChatUiState(isOffline = session.isOffline)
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

    fun loadConversationMessages(conversationId: String, silent: Boolean = false) {
        val service = syncService ?: return
        if (silent && _uiState.value.isOffline) return
        val user = userSessionStore.state.value.currentUser
        val usersById = snapshotStore.current().users.associateBy { it.id }
        viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(loadingConversationIds = it.loadingConversationIds + conversationId) }
            }
            try {
                when (val res = service.getConversationMessages(conversationId, user, usersById)) {
                    is ApiResult.Success -> {
                        val latestMsg = res.data.lastOrNull()
                        if (!silent || latestMsg != null) {
                            service.markConversationRead(conversationId, latestMsg?.id)
                        }
                        val extractedMedia = res.data.mapNotNull { msg ->
                            val att = msg.attachment ?: return@mapNotNull null
                            SharedMediaItem(
                                id = "media_${msg.id}",
                                conversationId = conversationId,
                                titleEn = att.fileName,
                                titleAr = att.fileName,
                                fileName = att.fileName,
                                fileType = att.fileType.ifBlank { "FILE" },
                                fileSize = att.fileSize,
                                senderNameEn = msg.senderNameEn,
                                senderNameAr = msg.senderNameAr,
                                timestamp = msg.timestamp
                            )
                        }
                        updateDataSnapshot { data ->
                            data.copy(
                                conversations = data.conversations.map { conv ->
                                    if (conv.id == conversationId) {
                                        conv.copy(
                                            unreadCount = 0,
                                            lastMessageEn = latestMsg?.textEn?.takeIf { it.isNotBlank() } ?: conv.lastMessageEn,
                                            lastMessageAr = latestMsg?.textAr?.takeIf { it.isNotBlank() } ?: conv.lastMessageAr,
                                            timestamp = latestMsg?.timestamp?.takeIf { it.isNotBlank() } ?: conv.timestamp
                                        )
                                    } else conv
                                },
                                chatMessages = SguBackendMapper.upsertById(data.chatMessages, res.data) { it.id },
                                sharedMediaItems = if (extractedMedia.isNotEmpty()) {
                                    SguBackendMapper.upsertById(data.sharedMediaItems, extractedMedia) { it.id }
                                } else {
                                    data.sharedMediaItems
                                }
                            )
                        }
                    }
                    else -> if (!silent) handleBackendFailure(res)
                }
            } finally {
                if (!silent) {
                    _uiState.update { it.copy(loadingConversationIds = it.loadingConversationIds - conversationId) }
                }
            }
        }
    }

    fun markConversationRead(conversationId: String) {
        val service = syncService ?: return
        val latestMsgId = snapshotStore.current().chatMessages.lastOrNull { it.conversationId == conversationId }?.id
        viewModelScope.launch {
            when (val res = service.markConversationRead(conversationId, latestMsgId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot { data ->
                        data.copy(
                            conversations = data.conversations.map {
                                if (it.id == conversationId) it.copy(unreadCount = 0) else it
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun sendMessage(
        conversationId: String,
        text: String,
        mediaPublicId: String? = null,
        replyToMessageId: String? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && mediaPublicId.isNullOrBlank()) {
            onComplete(false)
            return
        }
        val service = syncService ?: run {
            onComplete(false)
            return
        }
        val user = userSessionStore.state.value.currentUser
        val mediaIds = mediaPublicId?.takeIf { it.isNotBlank() }?.let { listOf(it) }
        val clientMessageId = UUID.randomUUID().toString()
        viewModelScope.launch {
            when (
                val res = service.sendConversationMessage(
                    conversationId = conversationId,
                    body = trimmed.takeIf { it.isNotBlank() },
                    mediaIds = mediaIds,
                    replyToMessageId = replyToMessageId,
                    clientMessageId = clientMessageId,
                    currentUser = user
                )
            ) {
                is ApiResult.Success -> {
                    val confirmed = res.data.copy(isFromMe = true)
                    updateDataSnapshot { data ->
                        data.copy(
                            conversations = data.conversations.map { conv ->
                                if (conv.id == conversationId) {
                                    conv.copy(
                                        lastMessageEn = confirmed.textEn.ifBlank { "Attachment" },
                                        lastMessageAr = confirmed.textAr.ifBlank { "مرفق" },
                                        timestamp = confirmed.timestamp,
                                        unreadCount = 0
                                    )
                                } else conv
                            },
                            chatMessages = SguBackendMapper.upsertById(data.chatMessages, listOf(confirmed)) { it.id }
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

    fun startNewConversation(targetUserId: String, initialMessage: String, onResult: (String?) -> Unit) {
        val existing = snapshotStore.current().conversations.firstOrNull { it.participantId == targetUserId }
        if (existing != null) {
            if (initialMessage.isNotBlank()) {
                sendMessage(existing.id, initialMessage)
            }
            onResult(existing.id)
            return
        }
        val service = syncService ?: run {
            onResult(null)
            return
        }
        val usersById = snapshotStore.current().users.associateBy { it.id }
        viewModelScope.launch {
            when (val res = service.createDirectConversation(targetUserId, usersById, userSessionStore.state.value.currentUser.id)) {
                is ApiResult.Success -> {
                    val created = res.data
                    updateDataSnapshot { data ->
                        data.copy(conversations = listOf(created) + data.conversations)
                    }
                    if (initialMessage.isNotBlank()) {
                        sendMessage(created.id, initialMessage)
                    }
                    onResult(created.id)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun createGroupConversation(title: String, memberIds: List<String>, onResult: (String?) -> Unit) {
        val service = syncService ?: run {
            onResult(null)
            return
        }
        val usersById = snapshotStore.current().users.associateBy { it.id }
        viewModelScope.launch {
            when (val res = service.createGroupConversation(title.trim(), memberIds, usersById, userSessionStore.state.value.currentUser.id)) {
                is ApiResult.Success -> {
                    val created = res.data
                    updateDataSnapshot { data ->
                        data.copy(conversations = listOf(created) + data.conversations)
                    }
                    onResult(created.id)
                }
                else -> {
                    handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    fun editMessage(messageId: String, newBody: String) {
        val trimmed = newBody.trim()
        if (trimmed.isEmpty()) return
        val service = syncService ?: return
        val existing = snapshotStore.current().chatMessages.firstOrNull { it.id == messageId } ?: return
        val user = userSessionStore.state.value.currentUser
        viewModelScope.launch {
            when (val res = service.editMessage(messageId, trimmed, existing.conversationId, user)) {
                is ApiResult.Success -> {
                    val updated = res.data
                    updateDataSnapshot { data ->
                        data.copy(chatMessages = data.chatMessages.map { if (it.id == messageId) updated else it })
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun deleteMessage(messageId: String) {
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.deleteMessage(messageId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot { data ->
                        data.copy(
                            chatMessages = data.chatMessages.map {
                                if (it.id == messageId) it.copy(isDeleted = true, textEn = "", textAr = "") else it
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun blockUser(userId: String) {
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.blockUser(userId)) {
                is ApiResult.Success -> setBanner("User blocked.", "تم حظر المستخدم.")
                else -> handleBackendFailure(res)
            }
        }
    }

    fun reportContent(targetType: String, targetId: String, reason: String, details: String?) {
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.reportContent(targetType, targetId, reason, details)) {
                is ApiResult.Success -> setBanner("Report submitted for moderation review.", "تم إرسال البلاغ للمراجعة.")
                else -> handleBackendFailure(res)
            }
        }
    }
}
