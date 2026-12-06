package com.sgu.app.features.social

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguModalBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.SocialPost
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AcademicPostCard(
    post: SocialPost,
    isArabic: Boolean,
    canDelete: Boolean,
    onClick: (() -> Unit)?,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: (() -> Unit)? = null,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceColors = SguSurfaceTheme.colors
    val authorName = bi(post.authorNameEn, post.authorNameAr, isArabic)
    val content = bi(post.contentEn, post.contentAr, isArabic)
    val category = bi(post.categoryEn, post.categoryAr, isArabic)
    val attachment = if (isArabic) post.attachmentLabelAr else post.attachmentLabelEn

    SguCard(
        modifier = modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onAuthorClick)
                    .defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SguAvatar(
                    initials = post.authorAvatarInitials,
                    size = 42.dp,
                    avatarRes = post.authorAvatarRes,
                    containerColor = if (post.authorRole != UserRole.STUDENT) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (post.authorRole != UserRole.STUDENT) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = authorName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = surfaceColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (post.authorRole != UserRole.STUDENT) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = bi("Verified faculty or staff", "عضو هيئة تدريس أو موظف موثق"),
                                tint = surfaceColors.iconAccent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = post.authorRole.displayName(isArabic),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "· ${post.timestamp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = surfaceColors.textSecondary
                        )
                        if (category.isNotBlank()) {
                            Text(
                                text = "· $category",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (canDelete) {
                IconButton(
                    onClick = onDeleteRequest,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = bi("Delete", "حذف"),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = content,
            style = MaterialTheme.typography.bodyLarge,
            color = surfaceColors.textPrimary
        )

        if (post.imageRes != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Image(
                painter = painterResource(id = post.imageRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .clip(RectangleShape)
            )
        }

        if (!attachment.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = attachment,
                        style = MaterialTheme.typography.labelMedium,
                        color = surfaceColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (post.tags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                post.tags.forEach { tag ->
                    SguTagChip(
                        text = "#$tag",
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = surfaceColors.borderSubtle)
        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val likeDesc = if (post.isLiked) {
                bi("Unlike post, ${post.likesCount} likes", "إلغاء الإعجاب، ${post.likesCount} إعجاب", isArabic)
            } else {
                bi("Like post, ${post.likesCount} likes", "إعجاب بالمنشور، ${post.likesCount} إعجاب", isArabic)
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(SguSurfaceShapes.pill)
                    .clickable(onClick = onToggleLike)
                    .semantics {
                        contentDescription = likeDesc
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = SguSurfaceShapes.pill,
                    color = if (post.isLiked) MaterialTheme.colorScheme.errorContainer else Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (post.isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = if (post.isLiked) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                surfaceColors.textSecondary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = post.likesCount.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = if (post.isLiked) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                surfaceColors.textSecondary
                            }
                        )
                    }
                }
            }

            val commentsDesc = bi(
                "View ${post.commentsCount} comments",
                "عرض ${post.commentsCount} تعليقات",
                isArabic
            )
            Row(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(SguSurfaceShapes.pill)
                    .clickable(enabled = onClick != null) { onClick?.invoke() }
                    .padding(horizontal = 10.dp)
                    .semantics {
                        contentDescription = commentsDesc
                        role = Role.Button
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = surfaceColors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = post.commentsCount.toString(),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = surfaceColors.textSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudentProfileModalSheet(
    user: User,
    isSelf: Boolean,
    courses: List<Course>,
    isArabic: Boolean,
    onSendMessage: () -> Unit,
    onDismiss: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val sharedCourses = remember(courses, user) {
        courses.filter { it.isEnrolled }.take(3)
    }

    SguModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Academic profile", "الملف الأكاديمي")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SguAvatar(
                    initials = user.avatarInitials,
                    size = 56.dp,
                    isOnline = user.isActive
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName(isArabic),
                        style = MaterialTheme.typography.titleLarge,
                        color = surfaceColors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SguTagChip(text = user.role.displayName(isArabic))
                        Text(
                            text = user.universityId,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = surfaceColors.textSecondary
                        )
                    }
                }
            }

            Surface(
                shape = SguSurfaceShapes.control,
                color = surfaceColors.fillRegular,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = user.displayFaculty(isArabic),
                        style = MaterialTheme.typography.titleSmall,
                        color = surfaceColors.textPrimary
                    )
                    Text(
                        text = buildString {
                            append(user.displayDepartment(isArabic))
                            user.displayAcademicLevel(isArabic)?.let {
                                append(" · ")
                                append(it)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary
                    )
                    val bio = if (isArabic) user.bioAr else user.bioEn
                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = surfaceColors.textPrimary
                        )
                    }
                }
            }

            if (sharedCourses.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Shared courses", "المقررات المشتركة"),
                        style = MaterialTheme.typography.titleSmall,
                        color = surfaceColors.textPrimary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sharedCourses.forEach { course ->
                            SguTagChip(
                                text = "${course.code} · ${bi(course.nameEn, course.nameAr, isArabic)}",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguActionButton(
                    text = bi("Close", "إغلاق"),
                    onClick = onDismiss,
                    prominent = false,
                    modifier = Modifier.weight(1f)
                )
                if (!isSelf) {
                    SguActionButton(
                        text = bi("Send message", "إرسال رسالة"),
                        onClick = onSendMessage,
                        prominent = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
