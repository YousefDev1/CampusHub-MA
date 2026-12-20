package com.sgu.app.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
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
