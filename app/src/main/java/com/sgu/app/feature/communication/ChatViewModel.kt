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
class ChatViewModel @Inject constructor(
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

// Module I – Real-Time Chat Messaging, Reactions, Blocks & Moderation
// ========================================================================


fun loadConversationMessages(conversationId: String, silent: Boolean = false) {
    val service = if (silent) (syncService ?: return) else (syncService ?: return)
    if (silent && _uiState.value.isOffline) return
    val user = userSessionStore.state.value.currentUser
    val usersById = snapshotStore.current().users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = syncService!!.getConversationMessages(conversationId, user, usersById)) {
            is ApiResult.Success -> {
                val latestMsg = res.data.lastOrNull()
                if (!silent || latestMsg != null) {
                    syncService!!.markConversationRead(conversationId, latestMsg?.id)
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
                val snap = updateDataSnapshot { data ->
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
                        chatMessages = BackendMapper.upsertById(data.chatMessages, res.data) { it.id },
                        sharedMediaItems = if (extractedMedia.isNotEmpty()) {
                            BackendMapper.upsertById(data.sharedMediaItems, extractedMedia) { it.id }
                        } else {
                            data.sharedMediaItems
                        }
                    )
                }
            }
            else -> if (!silent) handleBackendFailure(res)
        }
    }
}

fun markConversationRead(conversationId: String) {
    val service = syncService ?: return
    val latestMsgId = snapshotStore.current().chatMessages.lastOrNull { it.conversationId == conversationId }?.id
    viewModelScope.launch {
        when (val res = syncService!!.markConversationRead(conversationId, latestMsgId)) {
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

fun sendMessage(conversationId: String, text: String, mediaPublicId: String? = null, replyToMessageId: String? = null, onComplete: (Boolean) -> Unit = {}) {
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
            val res = syncService!!.sendConversationMessage(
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
                        chatMessages = BackendMapper.upsertById(data.chatMessages, listOf(confirmed)) { it.id }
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
        when (val res = syncService!!.createDirectConversation(targetUserId, usersById, userSessionStore.state.value.currentUser.id)) {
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
        when (val res = syncService!!.createGroupConversation(title.trim(), memberIds, usersById, userSessionStore.state.value.currentUser.id)) {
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

fun toggleMessageReaction(messageId: String, emoji: String) {
    val service = syncService ?: return
    val existingMsg = snapshotStore.current().chatMessages.firstOrNull { it.id == messageId } ?: return
    val hasReaction = emoji in existingMsg.reactions
    viewModelScope.launch {
        val res = if (hasReaction) {
            syncService!!.removeMessageReaction(messageId, emoji)
        } else {
            syncService!!.addMessageReaction(messageId, emoji)
        }
        when (res) {
            is ApiResult.Success -> {
                updateDataSnapshot { data ->
                    data.copy(
                        chatMessages = data.chatMessages.map { msg ->
                            if (msg.id == messageId) {
                                val nextReactions = if (hasReaction) msg.reactions - emoji else (msg.reactions + emoji).distinct()
                                msg.copy(reactions = nextReactions)
                            } else msg
                        }
                    )
                }
            }
            else -> handleBackendFailure(res)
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
        when (val res = syncService!!.editMessage(messageId, trimmed, existing.conversationId, user)) {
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
        when (val res = syncService!!.deleteMessage(messageId)) {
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
        when (val res = syncService!!.blockUser(userId)) {
            is ApiResult.Success -> setBanner("User blocked.", "تم حظر المستخدم.")
            else -> handleBackendFailure(res)
        }
    }
}

fun reportContent(targetType: String, targetId: String, reason: String, details: String?) {
    val service = syncService ?: return
    viewModelScope.launch {
        when (val res = syncService!!.reportContent(targetType, targetId, reason, details)) {
            is ApiResult.Success -> setBanner("Report submitted for moderation review.", "تم إرسال البلاغ للمراجعة.")
            else -> handleBackendFailure(res)
        }
    }
}


// ========================================================================
}