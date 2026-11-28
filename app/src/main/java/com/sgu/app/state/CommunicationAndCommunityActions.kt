package com.sgu.app.state

import com.sgu.app.navigation.CampusPermission

import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusRepository
import com.sgu.app.model.*
import com.sgu.app.network.ApiResult
import com.sgu.app.network.AttendanceSessionRecordInput
import com.sgu.app.network.PaymentIntentDto
import com.sgu.app.network.TwoFactorSetupDto
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID

// ========================================================================
// Module G – Announcements (Create, Publish, Edit, Delete, Pin, Read)
// ========================================================================

internal fun CampusAppState.execCreateAnnouncement(titleEn: String, titleAr: String, bodyEn: String, bodyAr: String, scope: AnnouncementScope, courseId: String?, priority: String, onComplete: (Boolean) -> Unit) {
    val actor = _uiState.value.currentUser
    if (!actor.role.canPostOfficialAnnouncements) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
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
                val created = res.data.copy(scope = scope)
                val snap = repository.update { data ->
                    data.copy(announcements = listOf(created) + data.announcements)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Announcement published.",
                        lastBannerMessageAr = "تم نشر الإعلان.",
                        isBannerError = false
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

internal fun CampusAppState.execEditAnnouncement(announcementId: String, titleEn: String, titleAr: String, bodyEn: String, bodyAr: String, scope: AnnouncementScope, onComplete: (Boolean) -> Unit) {
    if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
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
                val updated = res.data.copy(scope = scope)
                val snap = repository.update { data ->
                    data.copy(announcements = data.announcements.map { if (it.id == announcementId) updated else it })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Announcement updated.",
                        lastBannerMessageAr = "تم تحديث الإعلان.",
                        isBannerError = false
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

internal fun CampusAppState.execDeleteAnnouncement(announcementId: String) {
    if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteAnnouncement(announcementId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(announcements = data.announcements.filterNot { it.id == announcementId })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Announcement deleted.",
                        lastBannerMessageAr = "تم حذف الإعلان.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execMarkAnnouncementRead(announcementId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.markAnnouncementRead(announcementId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(announcements = data.announcements.map { if (it.id == announcementId) it.copy(isRead = true) else it })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execTogglePinAnnouncement(announcementId: String) {
    if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.togglePinAnnouncement(announcementId)) {
            is ApiResult.Success -> {
                val pinned = res.data.is_pinned
                val snap = repository.update { data ->
                    data.copy(announcements = data.announcements.map { if (it.id == announcementId) it.copy(isPinned = pinned) else it })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = if (pinned) "Announcement pinned." else "Announcement unpinned.",
                        lastBannerMessageAr = if (pinned) "تم تثبيت الإعلان." else "تم إلغاء تثبيت الإعلان.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

// ========================================================================
// Module H – Campus Events (RSVP, Check-In, Feedback)
// ========================================================================

internal fun CampusAppState.execToggleEventRsvp(eventId: String) {
    val service = requireBackendService() ?: return
    val event = _uiState.value.data.campusEvents.firstOrNull { it.id == eventId } ?: return
    val targetRegistered = !event.isRegistered
    viewModelScope.launch {
        if (targetRegistered) {
            when (val res = service.registerEvent(eventId)) {
                is ApiResult.Success -> {
                    val ticketId = res.data.id.orEmpty()
                    val snap = repository.update { data ->
                        data.copy(
                            campusEvents = data.campusEvents.map { ev ->
                                if (ev.id == eventId) {
                                    ev.copy(
                                        isRegistered = true,
                                        attendeesCount = ev.attendeesCount + 1,
                                        ticketCode = ticketId.ifBlank { ev.ticketCode }
                                    )
                                } else ev
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "RSVP confirmed. Digital pass ready.",
                            lastBannerMessageAr = "تم تأكيد التسجيل والتذكرة الرقمية جاهزة.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        } else {
            when (val res = service.unregisterEvent(eventId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            campusEvents = data.campusEvents.map { ev ->
                                if (ev.id == eventId) {
                                    ev.copy(
                                        isRegistered = false,
                                        attendeesCount = (ev.attendeesCount - 1).coerceAtLeast(0),
                                        ticketCode = ""
                                    )
                                } else ev
                            }
                        )
                    }
                    _uiState.update {
                        it.copy(
                            data = snap,
                            lastBannerMessageEn = "Registration cancelled.",
                            lastBannerMessageAr = "تم إلغاء التسجيل.",
                            isBannerError = false
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }
}

internal fun CampusAppState.execCheckInEvent(eventId: String, registrationOrQrCode: String?) {
    if (!requirePermission(CampusPermission.CHECK_IN_EVENTS)) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        val cleanCode = registrationOrQrCode?.trim()?.takeIf { it.isNotBlank() }
        when (val res = service.checkInEvent(eventId, registrationId = cleanCode, qrCode = cleanCode)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        campusEvents = data.campusEvents.map {
                            if (it.id == eventId) it.copy(isRegistered = true, isCheckedIn = true) else it
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Checked in to event.",
                        lastBannerMessageAr = "تم تسجيل الحضور للفعالية.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execSubmitEventFeedback(eventId: String, rating: Int, commentEn: String, commentAr: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val user = _uiState.value.currentUser
    val body = commentEn.trim().ifBlank { commentAr.trim() }
    viewModelScope.launch {
        when (val res = service.submitEventFeedback(eventId, rating.coerceIn(1, 5), body.takeIf { it.isNotBlank() })) {
            is ApiResult.Success -> {
                val feedback = EventFeedback(
                    id = "${eventId}-${System.currentTimeMillis()}",
                    eventId = eventId,
                    authorNameEn = user.nameEn,
                    authorNameAr = user.nameAr,
                    rating = rating.coerceIn(1, 5),
                    commentEn = body,
                    commentAr = body,
                    timestamp = "Just now"
                )
                val snap = repository.update { data ->
                    data.copy(eventFeedbacks = listOf(feedback) + data.eventFeedbacks)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Thank you for your event feedback.",
                        lastBannerMessageAr = "شكراً لمشاركة تقييمك للفعالية.",
                        isBannerError = false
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

// ========================================================================
// Module I – Real-Time Chat Messaging, Reactions, Blocks & Moderation
// ========================================================================

internal fun CampusAppState.execRefreshConversations(silent: Boolean = true) {
    val service = syncService ?: return
    if (_uiState.value.isOffline) return
    val user = _uiState.value.currentUser
    val usersById = _uiState.value.data.users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = service.getConversations(user, usersById)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(conversations = res.data)
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> if (!silent) handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execLoadConversationMessages(conversationId: String, silent: Boolean = false) {
    val service = if (silent) (syncService ?: return) else (requireBackendService() ?: return)
    if (silent && _uiState.value.isOffline) return
    val user = _uiState.value.currentUser
    val usersById = _uiState.value.data.users.associateBy { it.id }
    viewModelScope.launch {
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
                val snap = repository.update { data ->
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
                _uiState.update { it.copy(data = snap) }
            }
            else -> if (!silent) handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execMarkConversationRead(conversationId: String) {
    val service = requireBackendService() ?: return
    val latestMsgId = _uiState.value.data.chatMessages.lastOrNull { it.conversationId == conversationId }?.id
    viewModelScope.launch {
        when (val res = service.markConversationRead(conversationId, latestMsgId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        conversations = data.conversations.map {
                            if (it.id == conversationId) it.copy(unreadCount = 0) else it
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execSendMessage(conversationId: String, text: String, mediaPublicId: String?, replyToMessageId: String?, onComplete: (Boolean) -> Unit) {
    val trimmed = text.trim()
    if (trimmed.isEmpty() && mediaPublicId.isNullOrBlank()) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val user = _uiState.value.currentUser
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
                val snap = repository.update { data ->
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
                _uiState.update { it.copy(data = snap) }
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execStartNewConversation(targetUserId: String, initialMessage: String, onResult: (String?) -> Unit) {
    val existing = repository.current().conversations.firstOrNull { it.participantId == targetUserId }
    if (existing != null) {
        if (initialMessage.isNotBlank()) {
            sendMessage(existing.id, initialMessage)
        }
        onResult(existing.id)
        return
    }
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val usersById = _uiState.value.data.users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = service.createDirectConversation(targetUserId, usersById, _uiState.value.currentUser.id)) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(conversations = listOf(created) + data.conversations)
                }
                _uiState.update { it.copy(data = snap) }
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

internal fun CampusAppState.execCreateGroupConversation(title: String, memberIds: List<String>, onResult: (String?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    val usersById = _uiState.value.data.users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = service.createGroupConversation(title.trim(), memberIds, usersById, _uiState.value.currentUser.id)) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(conversations = listOf(created) + data.conversations)
                }
                _uiState.update { it.copy(data = snap) }
                onResult(created.id)
            }
            else -> {
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}

internal fun CampusAppState.execToggleMessageReaction(messageId: String, emoji: String) {
    val service = requireBackendService() ?: return
    val existingMsg = repository.current().chatMessages.firstOrNull { it.id == messageId } ?: return
    val hasReaction = emoji in existingMsg.reactions
    viewModelScope.launch {
        val res = if (hasReaction) {
            service.removeMessageReaction(messageId, emoji)
        } else {
            service.addMessageReaction(messageId, emoji)
        }
        when (res) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        chatMessages = data.chatMessages.map { msg ->
                            if (msg.id == messageId) {
                                val nextReactions = if (hasReaction) msg.reactions - emoji else (msg.reactions + emoji).distinct()
                                msg.copy(reactions = nextReactions)
                            } else msg
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execEditMessage(messageId: String, newBody: String) {
    val trimmed = newBody.trim()
    if (trimmed.isEmpty()) return
    val service = requireBackendService() ?: return
    val existing = repository.current().chatMessages.firstOrNull { it.id == messageId } ?: return
    val user = _uiState.value.currentUser
    viewModelScope.launch {
        when (val res = service.editMessage(messageId, trimmed, existing.conversationId, user)) {
            is ApiResult.Success -> {
                val updated = res.data
                val snap = repository.update { data ->
                    data.copy(chatMessages = data.chatMessages.map { if (it.id == messageId) updated else it })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execDeleteMessage(messageId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteMessage(messageId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        chatMessages = data.chatMessages.map {
                            if (it.id == messageId) it.copy(isDeleted = true, textEn = "", textAr = "") else it
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execBlockUser(userId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.blockUser(userId)) {
            is ApiResult.Success -> setBanner("User blocked.", "تم حظر المستخدم.")
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execReportContent(targetType: String, targetId: String, reason: String, details: String?) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.reportContent(targetType, targetId, reason, details)) {
            is ApiResult.Success -> setBanner("Report submitted for moderation review.", "تم إرسال البلاغ للمراجعة.")
            else -> handleBackendFailure(res)
        }
    }
}


// ========================================================================
// Module L – Community Feed, Saved Posts, Comments, Groups & Clubs
// ========================================================================

internal fun CampusAppState.execCreateSocialPost(content: String, groupId: String?, mediaPublicId: String?, onComplete: (Boolean) -> Unit) {
    if (content.isBlank()) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val visibility = if (!groupId.isNullOrBlank()) "group" else "public"
    viewModelScope.launch {
        val mediaIds = mediaPublicId?.takeIf { it.isNotBlank() }?.let { listOf(it) }
        when (val res = service.createCommunityPost(content.trim(), groupId, visibility, mediaIds)) {
            is ApiResult.Success -> {
                val created = res.data
                val snap = repository.update { data ->
                    data.copy(socialPosts = listOf(created) + data.socialPosts)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Post shared with campus community.",
                        lastBannerMessageAr = "تم نشر المنشور في مجتمع الجامعة.",
                        isBannerError = false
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

internal fun CampusAppState.execTogglePostLike(postId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.togglePostLike(postId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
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
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execTogglePostSave(postId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.togglePostSave(postId)) {
            is ApiResult.Success -> {
                val isSaved = res.data.saved
                val snap = repository.update { data ->
                    val nextSavedIds = if (isSaved) data.savedPostIds + postId else data.savedPostIds - postId
                    data.copy(
                        savedPostIds = nextSavedIds,
                        socialPosts = data.socialPosts.map {
                            if (it.id == postId) it.copy(isSaved = isSaved) else it
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = if (isSaved) "Post bookmarked." else "Removed from saved posts.",
                        lastBannerMessageAr = if (isSaved) "تم حفظ المنشور." else "تمت إزالة المنشور من المحفوظات.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execLoadPostComments(postId: String) {
    val service = requireBackendService() ?: return
    val usersById = _uiState.value.data.users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = service.getPostComments(postId, usersById)) {
            is ApiResult.Success -> {
                val comments = res.data
                val snap = repository.update { data ->
                    data.copy(
                        socialPosts = data.socialPosts.map { post ->
                            if (post.id == postId) post.copy(comments = comments, commentsCount = comments.size) else post
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execAddPostComment(postId: String, text: String, onComplete: (Boolean) -> Unit) {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) {
        onComplete(false)
        return
    }
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val usersById = _uiState.value.data.users.associateBy { it.id }
    viewModelScope.launch {
        when (val res = service.addPostComment(postId, trimmed, usersById)) {
            is ApiResult.Success -> {
                val comment = res.data
                val snap = repository.update { data ->
                    data.copy(
                        socialPosts = data.socialPosts.map { post ->
                            if (post.id == postId) {
                                post.copy(comments = post.comments + comment, commentsCount = post.commentsCount + 1)
                            } else post
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execDeleteSocialPost(postId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteSocialPost(postId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(socialPosts = data.socialPosts.filterNot { it.id == postId })
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execToggleJoinGroup(groupId: String) {
    val service = requireBackendService() ?: return
    val target = repository.current().studentGroups.firstOrNull { it.id == groupId }
    val leave = target?.isJoined == true
    viewModelScope.launch {
        val res = if (leave) service.leaveCommunityGroup(groupId) else service.joinCommunityGroup(groupId)
        when (res) {
            is ApiResult.Success -> {
                val joined = res.data.joined
                val snap = repository.update { data ->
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
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execToggleJoinClub(clubId: String) {
    val service = requireBackendService() ?: return
    val target = repository.current().universityClubs.firstOrNull { it.id == clubId }
    val leave = target?.isMember == true
    viewModelScope.launch {
        val res = if (leave) service.leaveCommunityGroup(clubId) else service.joinCommunityGroup(clubId)
        when (res) {
            is ApiResult.Success -> {
                val joined = res.data.joined
                val snap = repository.update { data ->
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
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

// ========================================================================
// Module M – Campus Library
// ========================================================================

internal fun CampusAppState.execBorrowBook(bookId: String) {
    val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
    if (!book.isAvailable || book.borrowedByMe) return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.borrowBook(bookId)) {
            is ApiResult.Success -> {
                val loan = res.data
                val snap = repository.update { data ->
                    data.copy(
                        libraryBooks = data.libraryBooks.map {
                            if (it.id == bookId) {
                                val remaining = (it.copiesAvailable - 1).coerceAtLeast(0)
                                it.copy(
                                    borrowedByMe = true,
                                    copiesAvailable = remaining,
                                    isAvailable = remaining > 0,
                                    dueDate = loan.due_at?.let { d -> BackendMapper.extractDate(d) },
                                    activeLoanId = loan.effectiveId
                                )
                            } else it
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Borrowed \"${book.titleEn}\".",
                        lastBannerMessageAr = "تمت استعارة \"${book.titleAr}\".",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execReturnBook(bookId: String) {
    val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
    if (!book.borrowedByMe) return
    val service = requireBackendService() ?: return
    val loanId = book.activeLoanId ?: bookId
    viewModelScope.launch {
        when (val res = service.returnBook(loanId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        libraryBooks = data.libraryBooks.map {
                            if (it.id == bookId) {
                                it.copy(
                                    borrowedByMe = false,
                                    copiesAvailable = (it.copiesAvailable + 1).coerceAtMost(it.totalCopies),
                                    isAvailable = true,
                                    dueDate = null,
                                    activeLoanId = null
                                )
                            } else it
                        }
                    )
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Returned \"${book.titleEn}\".",
                        lastBannerMessageAr = "تم إرجاع \"${book.titleAr}\".",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execReserveBook(bookId: String) {
    val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        if (book.isReserved && !book.reservationId.isNullOrBlank()) {
            when (val res = service.cancelReservation(book.reservationId)) {
                is ApiResult.Success -> {
                    val snap = repository.update { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) it.copy(isReserved = false, reservationId = null) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        } else {
            when (val res = service.reserveBook(bookId)) {
                is ApiResult.Success -> {
                    val resId = res.data.effectiveId
                    val snap = repository.update { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) it.copy(isReserved = true, reservationId = resId) else it
                            }
                        )
                    }
                    _uiState.update { it.copy(data = snap) }
                }
                else -> handleBackendFailure(res)
            }
        }
    }
}

// ========================================================================
// Module N – Notifications Center
// ========================================================================

internal fun CampusAppState.execMarkNotificationRead(notificationId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.markNotificationRead(notificationId)) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(
                        notifications = data.notifications.map {
                            if (it.id == notificationId) it.copy(isRead = true) else it
                        }
                    )
                }
                _uiState.update { it.copy(data = snap) }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execMarkAllNotificationsRead() {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.markAllNotificationsRead()) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(notifications = data.notifications.map { it.copy(isRead = true) })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "All notifications marked as read.",
                        lastBannerMessageAr = "تم تحديد جميع الإشعارات كمقروءة.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execDeleteNotification(notificationId: String) {
    val service = requireBackendService() ?: return
    viewModelScope.launch {
        when (val res = service.deleteNotification(notificationId)) {
            is ApiResult.Success -> {
                repository.update { snap ->
                    snap.copy(notifications = snap.notifications.filterNot { it.id == notificationId })
                }
                setBanner(en = "Notification deleted.", ar = "تم حذف الإشعار.")
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execLoadMoreNotifications() {
    val state = _uiState.value
    if (state.isLoadingMoreNotifications || !state.notificationsHasMore) return
    val service = requireBackendService() ?: return
    val nextPage = state.notificationsPage + 1
    _uiState.update { it.copy(isLoadingMoreNotifications = true) }
    viewModelScope.launch {
        when (val res = service.getNotificationsPage(page = nextPage, perPage = 20)) {
            is ApiResult.Success -> {
                val pageData = res.data
                val snap = repository.update { data ->
                    val existingIds = data.notifications.map { it.id }.toSet()
                    val fresh = pageData.items.filterNot { it.id in existingIds }
                    data.copy(notifications = data.notifications + fresh)
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        notificationsPage = pageData.currentPage,
                        notificationsHasMore = pageData.hasMore && pageData.items.isNotEmpty(),
                        isLoadingMoreNotifications = false,
                    )
                }
            }
            else -> {
                _uiState.update { it.copy(isLoadingMoreNotifications = false) }
                handleBackendFailure(res)
            }
        }
    }
}
