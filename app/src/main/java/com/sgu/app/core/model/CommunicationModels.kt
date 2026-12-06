package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

data class ChatAttachment(
    val id: String,
    val fileName: String,
    val fileType: String,
    val fileSize: String,
    val mimeType: String = "application/pdf",
    val previewUrl: String? = null
)

data class SharedMediaItem(
    val id: String,
    val conversationId: String,
    val titleEn: String,
    val titleAr: String,
    val fileName: String,
    val fileType: String,
    val fileSize: String,
    val senderNameEn: String,
    val senderNameAr: String,
    val timestamp: String
)

@Immutable
data class ChatConversation(
    val id: String,
    val participantNameEn: String,
    val participantNameAr: String,
    val participantRole: UserRole,
    val lastMessageEn: String,
    val lastMessageAr: String,
    val timestamp: String,
    val unreadCount: Int,
    val isOnline: Boolean,
    val avatarInitials: String,
    val participantId: String = "",
    val isGroup: Boolean = false,
    val isTyping: Boolean = false,
    val courseCode: String? = null
)

@Immutable
data class ChatMessage(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderNameEn: String,
    val senderNameAr: String,
    val textEn: String,
    val textAr: String,
    val timestamp: String,
    val isFromMe: Boolean,
    val isRead: Boolean = true,
    val replyToMessageId: String? = null,
    val replyPreviewEn: String? = null,
    val replyPreviewAr: String? = null,
    val reactions: List<String> = emptyList(),
    val attachment: ChatAttachment? = null,
    val isDeleted: Boolean = false
)

@Immutable
data class NotificationItem(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val bodyEn: String,
    val bodyAr: String,
    val timestamp: String,
    val category: String,
    val isRead: Boolean,
    val actionRoute: String? = null,
    val categoryAr: String = category,
    val priority: String = "NORMAL"
)
