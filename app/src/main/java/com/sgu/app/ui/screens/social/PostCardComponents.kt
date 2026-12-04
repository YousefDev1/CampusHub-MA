package com.sgu.app.ui.screens.social

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.ChatViewModel
import com.sgu.app.feature.communication.CommunityViewModel

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.model.Course
import com.sgu.app.model.SocialPost
import com.sgu.app.model.StudentGroup
import com.sgu.app.model.UniversityClub
import com.sgu.app.model.User
import com.sgu.app.model.UserRole
import com.sgu.app.state.*
import com.sgu.app.ui.components.cards.SguAvatar
import com.sgu.app.ui.components.feedback.SguConfirmationDialog
import com.sgu.app.ui.components.inputs.SguFilterChipRow
import com.sgu.app.ui.components.cards.SguIconBadge
import com.sgu.app.ui.components.navigation.SguModalBottomSheet
import com.sgu.app.ui.components.inputs.SguSearchBar
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.buttons.SguTextButton
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorStateView
import com.sgu.app.ui.components.surfaces.SguActionButton
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguBannerCard
import com.sgu.app.ui.components.surfaces.SguIconButton
import com.sgu.app.ui.components.surfaces.SguSurface
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.cards.SguBannerStyle
import com.sgu.app.ui.components.feedback.SkeletonCardList
import com.sgu.app.ui.theme.SguGradients
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.SguSurfaceElevation
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.launch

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
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val glass = SguSurfaceTheme.colors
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
                            color = glass.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (post.authorRole != UserRole.STUDENT) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = bi("Verified faculty or staff", "عضو هيئة تدريس أو موظف موثق"),
                                tint = MaterialTheme.colorScheme.secondary,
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
                            color = glass.textSecondary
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
            color = glass.textPrimary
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
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = attachment,
                        style = MaterialTheme.typography.labelMedium,
                        color = glass.textPrimary,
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
        HorizontalDivider(color = glass.borderSubtle)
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
                                glass.textSecondary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = post.likesCount.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = if (post.isLiked) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                glass.textSecondary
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
                    tint = glass.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = post.commentsCount.toString(),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = glass.textSecondary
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
    val glass = SguSurfaceTheme.colors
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
                        color = glass.textPrimary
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
                            color = glass.textSecondary
                        )
                    }
                }
            }

            Surface(
                shape = SguSurfaceShapes.control,
                color = glass.fillRegular,

                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = user.displayFaculty(isArabic),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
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
                        color = glass.textSecondary
                    )
                    val bio = if (isArabic) user.bioAr else user.bioEn
                    if (bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textPrimary
                        )
                    }
                }
            }

            if (sharedCourses.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Shared courses", "المقررات المشتركة"),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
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

