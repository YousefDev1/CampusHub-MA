package com.sgu.app.core.model

data class PostComment(
    val id: String,
    val postId: String,
    val authorNameEn: String,
    val authorNameAr: String,
    val authorRole: UserRole,
    val authorAvatarInitials: String,
    val textEn: String,
    val textAr: String,
    val timestamp: String,
    val likesCount: Int = 0
)

data class SocialPost(
    val id: String,
    val authorNameEn: String,
    val authorNameAr: String,
    val authorRole: UserRole,
    val authorAvatarInitials: String,
    val contentEn: String,
    val contentAr: String,
    val timestamp: String,
    val likesCount: Int,
    val commentsCount: Int,
    val isLiked: Boolean,
    val tags: List<String> = emptyList(),
    val authorId: String = "",
    val categoryEn: String = "",
    val categoryAr: String = "",
    val isSaved: Boolean = false,
    val attachmentLabelEn: String? = null,
    val attachmentLabelAr: String? = null,
    val comments: List<PostComment> = emptyList(),
    val authorAvatarRes: Int? = null,
    val imageRes: Int? = null
)
