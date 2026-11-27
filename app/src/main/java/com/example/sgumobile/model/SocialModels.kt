package com.example.sgumobile.model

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
    val categoryEn: String = "Campus Life",
    val categoryAr: String = "الحياة الجامعية",
    val isSaved: Boolean = false,
    val attachmentLabelEn: String? = null,
    val attachmentLabelAr: String? = null,
    val comments: List<PostComment> = emptyList(),
    val authorAvatarRes: Int? = null,
    val imageRes: Int? = null
)

data class GroupDiscussion(
    val id: String,
    val groupId: String,
    val authorNameEn: String,
    val authorNameAr: String,
    val authorAvatarInitials: String,
    val titleEn: String,
    val titleAr: String,
    val bodyEn: String,
    val bodyAr: String,
    val timestamp: String,
    val repliesCount: Int = 0,
    val isPinned: Boolean = false
)

data class StudentGroup(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val courseCode: String? = null,
    val membersCount: Int,
    val isJoined: Boolean,
    val categoryEn: String,
    val categoryAr: String,
    val adminNameEn: String = "Yousef Mansour",
    val adminNameAr: String = "يوسف منصور",
    val discussions: List<GroupDiscussion> = emptyList()
)

data class UniversityClub(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val presidentEn: String,
    val presidentAr: String,
    val membersCount: Int,
    val isMember: Boolean,
    val categoryEn: String,
    val categoryAr: String,
    val meetingScheduleEn: String,
    val meetingScheduleAr: String,
    val upcomingActivityEn: String? = null,
    val upcomingActivityAr: String? = null,
    val locationEn: String = "Student Activities Center",
    val locationAr: String = "مركز الأنشطة الطلابية"
)
