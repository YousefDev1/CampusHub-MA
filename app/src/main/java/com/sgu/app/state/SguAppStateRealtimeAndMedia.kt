package com.sgu.app.state

import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.SguTimeFormatters
import com.sgu.app.core.data.*
import com.sgu.app.core.model.ActiveSession
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.MediaConfirmResponse
import com.sgu.app.navigation.SguRoute
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun SguAppState.resolveMediaUrl(mediaId: String, onResult: (String?) -> Unit) {
    val service = syncService ?: run { onResult(null); return }
    if (mediaId.isBlank()) { onResult(null); return }
    viewModelScope.launch {
        val url = (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
        onResult(url?.takeIf { it.isNotBlank() })
    }
}

fun SguAppState.uploadMedia(
    bytes: ByteArray,
    filename: String,
    mimeType: String,
    category: String,
    onResult: (ApiResult<MediaConfirmResponse>) -> Unit
) {
    val service = requireBackendService() ?: run {
        onResult(ApiResult.NetworkError(IllegalStateException("Backend connection is not configured.")))
        return
    }
    if (isCurrentlyOffline()) {
        setBanner(
            en = "No internet connection. Check your network and try again.",
            ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
        _uiState.update { it.copy(isOffline = true) }
        onResult(ApiResult.NetworkError(java.io.IOException("No internet connection.")))
        return
    }
    viewModelScope.launch {
        val result = service.uploadMediaToR2(filename, mimeType, bytes, category)
        if (result !is ApiResult.Success) {
            handleBackendFailure(result)
        }
        onResult(result)
    }
}

internal fun SguAppState.roleToBackendSlug(role: UserRole): String = role.backendSlug


// Compatibility bridges for legacy integration tests (UI callers migrated to ProfileViewModel)
// Domain Action Delegates (SRP coordinators in state/*Actions.kt)

fun SguAppState.subscribeConversationRealtime(conversationId: String) {
    val token = syncService?.currentAccessToken() ?: return
    val opGeneration = authSessionGeneration.get()
    val currentUser = _uiState.value.currentUser
    val currentUserId = currentUser.id
    val currentStudentNumId = currentUser.studentNumericId
    pusherChatClient.subscribe(conversationId, token) { incoming ->
        if (authSessionGeneration.get() != opGeneration) return@subscribe
        val msgId = incoming.id.ifBlank { return@subscribe }
        val text = incoming.body.orEmpty()
        val isFromMe = incoming.sender_id.isNotBlank() && (
            incoming.sender_id.equals(currentUserId, ignoreCase = true) ||
                (currentStudentNumId.isNotBlank() && incoming.sender_id == currentStudentNumId)
            )
        val localTimestamp = formatIsoToLocalTimestamp(incoming.created_at).ifBlank { formatNowLocalTimestamp() }
        val mapped = ChatMessage(
            id = msgId,
            conversationId = incoming.conversation_id.ifBlank { conversationId },
            senderId = incoming.sender_id,
            senderNameEn = incoming.sender_name.orEmpty(),
            senderNameAr = incoming.sender_name.orEmpty(),
            textEn = text,
            textAr = text,
            timestamp = localTimestamp,
            isFromMe = isFromMe,
            isRead = false,
        )
        viewModelScope.launch {
            if (authSessionGeneration.get() != opGeneration) return@launch
            val isViewingThisChat = _uiState.value.currentRoute == SguRoute.ChatRoom(mapped.conversationId)
            if (!isFromMe && isViewingThisChat) {
                runCatching { syncService.markConversationRead(conversationId, msgId) }
            }
            updateDataSnapshot { data ->
                val alreadyExists = data.chatMessages.any { it.id == mapped.id }
                val updatedMsgs = if (alreadyExists) data.chatMessages else data.chatMessages + mapped
                val updatedConvs = data.conversations.map { conv ->
                    if (conv.id == mapped.conversationId) {
                        val nextUnread = when {
                            isFromMe || isViewingThisChat -> 0
                            !alreadyExists -> conv.unreadCount.coerceAtLeast(0) + 1
                            else -> conv.unreadCount.coerceAtLeast(0)
                        }
                        conv.copy(
                            lastMessageEn = text.ifBlank { conv.lastMessageEn },
                            lastMessageAr = text.ifBlank { conv.lastMessageAr },
                            timestamp = mapped.timestamp.ifBlank { conv.timestamp },
                            unreadCount = nextUnread,
                        )
                    } else conv
                }
                data.copy(chatMessages = updatedMsgs, conversations = updatedConvs)
            }
            // Fetch full message payload when non-text (media/attachments) so attachments appear immediately.
            if (!incoming.message_type.equals("text", ignoreCase = true) || text.isBlank()) {
                val service = syncService
                val user = _uiState.value.currentUser
                val usersById = _uiState.value.data.users.associateBy { it.id }
                val res = service?.getConversationMessages(mapped.conversationId, user, usersById)
                if (res is ApiResult.Success && authSessionGeneration.get() == opGeneration) {
                    updateDataSnapshot { d ->
                        d.copy(chatMessages = d.chatMessages.filterNot { it.conversationId == mapped.conversationId } + res.data)
                    }
                }
            }
        }
    }
}

fun SguAppState.unsubscribeConversationRealtime(conversationId: String? = null) {
    if (!conversationId.isNullOrBlank()) {
        pusherChatClient.unsubscribe(conversationId)
    } else {
        pusherChatClient.disconnect()
    }
}

fun SguAppState.registerPushToken(pushToken: String, deviceUuid: String = sessionDeviceId, deviceName: String = "SGU Android") {
    if (deviceUuid.isNotBlank()) {
        sessionDeviceId = deviceUuid
    }
    val service = syncService ?: return
    if (!_uiState.value.isAuthenticated || pushToken.isBlank()) return
    val resolvedUuid = deviceUuid.ifBlank { sessionDeviceId }
    viewModelScope.launch {
        var res = runCatching {
            service.registerPushDevice(
                deviceUuid = resolvedUuid,
                deviceName = deviceName,
                pushToken = pushToken,
            )
        }.getOrNull()
        if (res !is ApiResult.Success) {
            kotlinx.coroutines.delay(2000L)
            res = runCatching {
                service.registerPushDevice(
                    deviceUuid = resolvedUuid,
                    deviceName = deviceName,
                    pushToken = pushToken,
                )
            }.getOrNull()
        }
        when (res) {
            is ApiResult.Success -> {
                val mappedCurrent = SguBackendMapper.mapDeviceToSession(res.data, resolvedUuid)
                updateDataSnapshot(
                    updateUi = { ui, merged -> ui.copy(data = merged) }
                ) { data ->
                    val updated = SguBackendMapper.upsertById(
                        existing = data.activeSessions,
                        incoming = listOf(mappedCurrent),
                        prependNew = true,
                    ) { it.id }.sortedWith(compareByDescending<ActiveSession> { it.isCurrent })
                    data.copy(activeSessions = updated)
                }
                android.util.Log.d("SGU_FCM", "Registered FCM device on /devices: ${res.data.public_id ?: res.data.id}")
            }
            is ApiResult.HttpError -> android.util.Log.w("SGU_FCM", "POST /devices failed (${res.statusCode}): ${res.message}")
            is ApiResult.NetworkError -> android.util.Log.w("SGU_FCM", "POST /devices network error: ${res.message}")
            null -> Unit
        }
    }
}

internal inline fun <T> SguAppState.executePagination(
    isLoading: Boolean,
    hasMore: Boolean,
    crossinline setLoading: (SguUiState, Boolean) -> SguUiState,
    crossinline fetch: suspend (SguRemoteSyncService) -> ApiResult<T>,
    crossinline reduceData: (SguDataSnapshot, T) -> SguDataSnapshot,
    crossinline applySuccess: (SguUiState, SguDataSnapshot, T) -> SguUiState,
) {
    if (isLoading || !hasMore) return
    val service = requireBackendService() ?: return
    if (isCurrentlyOffline()) {
        setBanner(
            en = "No internet connection. Check your network and try again.",
            ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
        _uiState.update { it.copy(isOffline = true) }
        return
    }
    val opGeneration = authSessionGeneration.get()
    _uiState.update { setLoading(it, true) }
    viewModelScope.launch {
        when (val res = fetch(service)) {
            is ApiResult.Success -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                updateDataSnapshot(
                    updateUi = { s, snap -> applySuccess(s, snap, res.data) }
                ) { data -> reduceData(data, res.data) }
            }
            else -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                _uiState.update { setLoading(it, false) }
                handleBackendFailure(res)
            }
        }
    }
}


internal fun SguAppState.formatIsoToLocalTimestamp(raw: String?): String =
    SguTimeFormatters.formatIsoToLocalTimestamp(raw)

internal fun SguAppState.formatNowLocalTimestamp(): String =
    SguTimeFormatters.formatNowLocalTimestamp()
