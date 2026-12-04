package com.sgu.app.data

import com.sgu.app.data.mapper.MapperUtils
import com.sgu.app.model.*
import com.sgu.app.network.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs
import kotlin.math.roundToInt


fun SguBackendMapper.mapAnnouncement(dto: AnnouncementDto, usersById: Map<String, User> = emptyMap()): Announcement {
    val resolvedId = dto.effectiveId ?: fallbackId("ann", dto.title, dto.created_at)
    val authorUser = dto.author_id?.let { usersById[it] }
    val authorLabel = authorUser?.nameEn ?: dto.author_id?.let { "#$it" }.orEmpty()
    val mappedScope = when (dto.scope?.trim()?.lowercase()) {
        "faculty" -> AnnouncementScope.FACULTY
        "department" -> AnnouncementScope.DEPARTMENT
        "course" -> AnnouncementScope.COURSE
        else -> AnnouncementScope.UNIVERSITY
    }

    return Announcement(
        id = resolvedId,
        titleEn = dto.title,
        titleAr = dto.title_ar?.takeIf { it.isNotBlank() } ?: dto.title,
        bodyEn = dto.body,
        bodyAr = dto.body_ar?.takeIf { it.isNotBlank() } ?: dto.body,
        scope = mappedScope,
        courseCode = dto.course_code?.takeIf { it.isNotBlank() } ?: dto.course_offering_id?.takeIf { it.isNotBlank() },
        authorEn = authorLabel,
        authorAr = authorUser?.nameAr ?: authorLabel,
        authorRole = authorUser?.role ?: UserRole.ADMIN,
        timestamp = formatTimestamp(dto.published_at ?: dto.created_at ?: dto.updated_at),
        isPinned = dto.is_pinned,
        isRead = dto.is_read ?: false,
    )
}

fun SguBackendMapper.mapEvent(dto: EventDto): SguEvent {
    val resolvedId = dto.effectiveId ?: fallbackId("evt", dto.title, dto.starts_at)
    val startDate = extractDate(dto.starts_at)
    val startTime = extractTime(dto.starts_at)
    val endTime = extractTime(dto.ends_at)
    val timeRange = when {
        startTime.isNotBlank() && endTime.isNotBlank() -> "$startTime - $endTime"
        startTime.isNotBlank() -> startTime
        else -> ""
    }
    val location = dto.location?.takeIf { it.isNotBlank() }.orEmpty()

    return SguEvent(
        id = resolvedId,
        titleEn = dto.title,
        titleAr = dto.title,
        descriptionEn = dto.description.orEmpty(),
        descriptionAr = dto.description.orEmpty(),
        date = startDate,
        time = timeRange,
        locationEn = location,
        locationAr = location,
        categoryEn = "",
        categoryAr = "",
        organizerEn = "",
        organizerAr = "",
        attendeesCount = dto.registered_count,
        isRegistered = dto.is_registered,
        capacity = dto.capacity ?: 0,
        isCheckedIn = dto.is_checked_in,
        ticketCode = dto.my_registration_id.orEmpty(),
    )
}

fun SguBackendMapper.mapLibraryBook(
    dto: LibraryBookDto,
    activeLoan: LibraryLoanDto? = null,
    reservation: LibraryReservationDto? = null,
): LibraryBook {
    val authorFromArray = dto.authors.firstNotNullOfOrNull { el ->
        extractJsonLabel(el, "name", "full_name", "title")
    }
    val author = dto.author?.takeIf { it.isNotBlank() } ?: authorFromArray.orEmpty()
    val category = dto.category?.takeIf { it.isNotBlank() }.orEmpty()

    return LibraryBook(
        id = dto.effectiveId,
        titleEn = dto.title,
        titleAr = dto.title,
        authorEn = author,
        authorAr = author,
        isbn = dto.isbn.orEmpty(),
        categoryEn = category,
        categoryAr = category,
        isAvailable = dto.available_copies > 0,
        dueDate = activeLoan?.due_at?.let { extractDate(it) },
        borrowedByMe = activeLoan != null,
        shelfLocation = "",
        copiesAvailable = dto.available_copies,
        totalCopies = dto.total_copies.coerceAtLeast(dto.available_copies),
        isReserved = reservation != null && reservation.status.equals("reserved", ignoreCase = true),
        activeLoanId = activeLoan?.effectiveId,
        reservationId = reservation?.effectiveId,
    )
}

fun SguBackendMapper.mapLibraryLoanHistory(
    dto: LibraryLoanDto,
    booksById: Map<String, LibraryBookDto> = emptyMap(),
): LibraryLoanHistoryItem {
    val book = dto.book ?: dto.book_id?.let { booksById[it] }
    val title = dto.book_title?.takeIf { it.isNotBlank() } ?: book?.title.orEmpty()
    val author = book?.author ?: book?.authors?.firstNotNullOfOrNull {
        extractJsonLabel(it, "name", "full_name")
    }.orEmpty()
    val statusRaw = dto.status?.trim()?.lowercase().orEmpty()
    val (statusEn, statusAr) = when (statusRaw) {
        "returned" -> "Returned" to "تم الإرجاع"
        "overdue" -> "Overdue" to "متأخر"
        else -> "Borrowed" to "مستعار"
    }
    return LibraryLoanHistoryItem(
        id = dto.effectiveId ?: fallbackId("loan", dto.book_copy_id, dto.borrowed_at),
        bookCopyId = dto.book_copy_id.orEmpty(),
        titleEn = title,
        titleAr = title,
        authorEn = author,
        authorAr = author,
        borrowedDate = extractDate(dto.borrowed_at ?: dto.created_at),
        returnedDate = extractDate(dto.returned_at),
        dueDate = extractDate(dto.due_at),
        statusEn = statusEn,
        statusAr = statusAr,
    )
}

fun SguBackendMapper.mapCommunityPost(
    dto: CommunityPostDto,
    usersById: Map<String, User> = emptyMap(),
    savedPostIds: Set<String> = emptySet(),
): SocialPost {
    val postId = dto.effectiveId
    val authorUser = dto.author_id?.let { usersById[it] }
    val authorLabel = dto.author?.name?.takeIf { it.isNotBlank() }
        ?: authorUser?.nameEn
        ?: dto.author_id?.let { "#$it" }.orEmpty()
    val authorLabelAr = dto.author?.name_ar?.takeIf { it.isNotBlank() }
        ?: authorUser?.nameAr
        ?: authorLabel
    val authorRole = dto.author?.role?.let { mapRoleSlug(it) }
        ?: authorUser?.role
        ?: UserRole.STUDENT
    val text = dto.content?.takeIf { it.isNotBlank() } ?: dto.body.orEmpty()
    val tags = extractHashtags(text)
    val (categoryEn, categoryAr) = inferCommunityCategory(tags)
    return SocialPost(
        id = postId,
        authorNameEn = authorLabel,
        authorNameAr = authorLabelAr,
        authorRole = authorRole,
        authorAvatarInitials = initialsFromName(authorLabel),
        contentEn = text,
        contentAr = text,
        timestamp = formatTimestamp(dto.created_at),
        likesCount = dto.likes_count,
        commentsCount = dto.comments_count,
        isLiked = dto.is_liked,
        tags = tags,
        authorId = dto.author?.id ?: dto.author_id.orEmpty(),
        categoryEn = categoryEn,
        categoryAr = categoryAr,
        isSaved = dto.is_saved || (postId in savedPostIds),
    )
}

fun SguBackendMapper.mapPostComment(dto: SocialCommentDto, usersById: Map<String, User> = emptyMap()): PostComment {
    val author = dto.author_id?.let { usersById[it] }
    val nameEn = dto.author?.name?.takeIf { it.isNotBlank() }
        ?: author?.nameEn
        ?: dto.author_id?.let { "#$it" }.orEmpty()
    val nameAr = dto.author?.name_ar?.takeIf { it.isNotBlank() }
        ?: author?.nameAr
        ?: nameEn
    val role = dto.author?.role?.let { mapRoleSlug(it) }
        ?: author?.role
        ?: UserRole.STUDENT
    return PostComment(
        id = dto.id,
        postId = dto.post_id.orEmpty(),
        authorNameEn = nameEn,
        authorNameAr = nameAr,
        authorRole = role,
        authorAvatarInitials = initialsFromName(nameEn),
        textEn = dto.body,
        textAr = dto.body,
        timestamp = formatTimestamp(dto.created_at),
    )
}

fun SguBackendMapper.mapStudentGroup(dto: SocialGroupDto, joinedIds: Set<String> = emptySet()): StudentGroup {
    return StudentGroup(
        id = dto.id,
        nameEn = dto.name,
        nameAr = dto.name,
        descriptionEn = "",
        descriptionAr = "",
        membersCount = 0,
        isJoined = dto.id in joinedIds,
        categoryEn = if (dto.is_private) "Private" else "Public",
        categoryAr = if (dto.is_private) "خاصة" else "عامة",
        slug = dto.slug.orEmpty(),
    )
}

fun SguBackendMapper.mapUniversityClub(dto: SocialGroupDto, joinedIds: Set<String> = emptySet()): UniversityClub {
    return UniversityClub(
        id = dto.id,
        nameEn = dto.name,
        nameAr = dto.name,
        descriptionEn = "",
        descriptionAr = "",
        presidentEn = "",
        presidentAr = "",
        membersCount = 0,
        isMember = dto.id in joinedIds,
        categoryEn = if (dto.is_private) "Private Club" else "Campus Club",
        categoryAr = if (dto.is_private) "نادي خاص" else "نادي طلابي",
        meetingScheduleEn = "",
        meetingScheduleAr = "",
    )
}

fun SguBackendMapper.mapChatMessage(
    dto: ChatMessageDto,
    conversationId: String,
    currentUser: User? = null,
    usersById: Map<String, User> = emptyMap(),
): ChatMessage {
    val senderId = dto.sender_id?.takeIf { it.isNotBlank() } ?: dto.sender?.id.orEmpty()
    val sender = usersById[senderId]
    val text = if (dto.is_deleted) "" else dto.body?.takeIf { it.isNotBlank() } ?: dto.content.orEmpty()
    val isFromMe = currentUser != null && (
        (senderId.isNotBlank() && senderId.equals(currentUser.id, ignoreCase = true)) ||
        (!dto.sender?.email.isNullOrBlank() && dto.sender.email.equals(currentUser.email, ignoreCase = true))
    )
    val senderName = dto.sender?.name?.takeIf { it.isNotBlank() }
        ?: sender?.nameEn
        ?: if (isFromMe) currentUser.nameEn else ""
    val senderNameAr = sender?.nameAr
        ?: dto.sender?.name?.takeIf { it.isNotBlank() }
        ?: if (isFromMe) currentUser.nameAr else ""
    val firstAttachment = dto.attachments.firstOrNull()?.let { att ->
        ChatAttachment(
            id = att.effectiveMediaId,
            fileName = att.original_name ?: "attachment",
            fileType = att.mime_type?.substringAfter('/')?.uppercase() ?: "FILE",
            fileSize = att.size_bytes?.let { "${(it / 1024).coerceAtLeast(1)} KB" }.orEmpty(),
            mimeType = att.mime_type ?: "application/octet-stream",
            previewUrl = att.download_url?.takeIf { it.isNotBlank() } ?: att.url?.takeIf { it.isNotBlank() },
        )
    }
    val replyPreview = dto.reply_to?.body?.takeIf { it.isNotBlank() }
    return ChatMessage(
        id = dto.public_id ?: dto.id ?: fallbackId("msg", text, dto.sent_at ?: dto.created_at),
        conversationId = dto.conversation_id ?: conversationId,
        senderId = senderId,
        senderNameEn = senderName,
        senderNameAr = senderNameAr,
        textEn = text,
        textAr = text,
        timestamp = formatTimestamp(dto.sent_at ?: dto.created_at),
        isFromMe = isFromMe,
        isRead = !dto.read_at.isNullOrBlank() || dto.is_read == true,
        replyToMessageId = dto.reply_to_message_id ?: dto.reply_to?.id,
        replyPreviewEn = replyPreview,
        replyPreviewAr = replyPreview,
        reactions = dto.reactions.map { it.emoji }.filter { it.isNotBlank() }.distinct(),
        attachment = firstAttachment,
        isDeleted = dto.is_deleted,
    )
}

fun SguBackendMapper.mapConversation(
    dto: ConversationDto,
    usersById: Map<String, User> = emptyMap(),
    currentUserId: String? = null,
): ChatConversation {
    val otherMember = dto.members.firstOrNull { member ->
        !currentUserId.isNullOrBlank() &&
            member.user_id != currentUserId &&
            member.id != currentUserId
    } ?: dto.members.firstOrNull()
    val participantKey = dto.participant_id ?: otherMember?.user_id
    val participant = participantKey?.let { usersById[it] }
    val isGroup = dto.is_group || dto.type.equals("group", ignoreCase = true)
    val name = if (isGroup) {
        dto.title?.takeIf { it.isNotBlank() }
            ?: dto.participant_name?.takeIf { it.isNotBlank() }
            ?: otherMember?.name.orEmpty()
    } else {
        dto.participant_name?.takeIf { it.isNotBlank() }
            ?: otherMember?.name?.takeIf { it.isNotBlank() }
            ?: participant?.nameEn?.takeIf { it.isNotBlank() }
            ?: dto.title.orEmpty()
    }
    val lastMessageText = extractJsonLabel(dto.last_message, "body", "content", "text").orEmpty()

    return ChatConversation(
        id = dto.effectiveId,
        participantNameEn = name,
        participantNameAr = participant?.nameAr ?: name,
        participantRole = dto.participant_role?.let { mapRoleSlug(it) } ?: participant?.role ?: UserRole.STUDENT,
        lastMessageEn = lastMessageText,
        lastMessageAr = lastMessageText,
        timestamp = formatTimestamp(dto.updated_at),
        unreadCount = dto.unread_count.coerceAtLeast(0),
        isOnline = false,
        avatarInitials = initialsFromName(name),
        isGroup = isGroup,
        participantId = participantKey ?: dto.effectiveId,
    )
}


fun SguBackendMapper.mapNotification(dto: NotificationDto): NotificationItem {
    val resolvedId = dto.effectiveId ?: fallbackId("notif", dto.title, dto.created_at)
    val category = dto.type?.takeIf { it.isNotBlank() }.orEmpty()

    return NotificationItem(
        id = resolvedId,
        titleEn = dto.title,
        titleAr = dto.title,
        bodyEn = dto.body,
        bodyAr = dto.body,
        timestamp = formatTimestamp(dto.created_at),
        category = category,
        isRead = !dto.read_at.isNullOrBlank(),
        categoryAr = category,
    )
}


fun SguBackendMapper.mapBlockedUser(dto: UserBlockDto): BlockedUserItem {
    return BlockedUserItem(
        userId = dto.user_id ?: dto.id.orEmpty(),
        name = dto.name,
        email = dto.email.orEmpty(),
        blockedAt = formatTimestamp(dto.blocked_at),
    )
}

fun SguBackendMapper.mapPaymentTransaction(dto: PaymentTransactionDto): PaymentTransactionItem {
    val amt = dto.amount ?: ((dto.amount_cents ?: 0L) / 100.0)
    return PaymentTransactionItem(
        id = dto.public_id ?: dto.id,
        assessmentId = (dto.assessment_id ?: dto.student_fee_assessment_id).orEmpty(),
        amount = amt,
        currency = dto.currency ?: "EGP",
        status = dto.status.orEmpty(),
        provider = dto.provider.orEmpty(),
        createdAt = formatTimestamp(dto.created_at),
    )
}

// -----------------------------------------------------------------------
