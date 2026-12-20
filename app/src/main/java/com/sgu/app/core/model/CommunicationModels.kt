package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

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
