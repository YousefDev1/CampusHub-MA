package com.sgu.app.features.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguGradients
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.PostComment
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.features.chat.ChatViewModel
import com.sgu.app.state.SguAppState
import kotlinx.coroutines.launch

@Composable
fun PostDetailScreen(
    postId: String,
    appState: SguAppState,
    onBack: () -> Unit,
    onStartChat: (String) -> Unit,
    modifier: Modifier = Modifier,
    communityViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val surfaceColors = SguSurfaceTheme.colors

    val post = uiState.data.socialPosts.firstOrNull { it.id == postId }
    var commentDraft by rememberSaveable { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }

    LaunchedEffect(postId) {
        communityViewModel.loadPostComments(postId)
    }

    if (post == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Discussion", "المنشور"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "رجوع")
                )
            }
        ) { innerPadding ->
            if (uiState.isInitialOrRouteLoading) {
                SguDetailSkeleton(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            } else {
                EmptyStateView(
                    title = bi("Post unavailable", "المنشور غير متاح"),
                    description = bi(
                        "This post may have been deleted by its author.",
                        "ربما تم حذف هذا المنشور من قِبل كاتبه."
                    ),
                    actionLabel = bi("Back to community", "العودة للمجتمع"),
                    onAction = onBack,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
        return
    }

    val canDelete = post.authorId == uiState.currentUser.id || uiState.currentUser.role == UserRole.ADMIN
    val sendCommentDesc = bi("Post comment", "إرسال التعليق", isArabic)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            SguTopBar(
                title = bi("Discussion", "تفاصيل المنشور"),
                subtitle = bi(post.categoryEn, post.categoryAr, isArabic),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                SguSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                    shape = SguSurfaceShapes.card,
                    elevation = SguSurfaceElevation.floating
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text(
                                    text = bi("Add an academic comment...", "أضف تعليقاً أكاديمياً..."),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = surfaceColors.textSecondary
                                )
                            },
                            maxLines = 4,
                            shape = SguSurfaceShapes.control,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = surfaceColors.textPrimary,
                                unfocusedTextColor = surfaceColors.textPrimary,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent,
                                errorBorderColor = Color.Transparent,
                                focusedContainerColor = surfaceColors.inputFill,
                                unfocusedContainerColor = surfaceColors.inputFill
                            )
                        )
                        val canSend = commentDraft.isNotBlank()
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(RectangleShape)
                                .then(
                                    if (canSend) {
                                        Modifier.background(SguGradients.primary, RectangleShape)
                                    } else {
                                        Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RectangleShape)
                                    }
                                )
                                .semantics {
                                    contentDescription = sendCommentDesc
                                    role = Role.Button
                                }
                                .clickable(enabled = canSend) {
                                    if (commentDraft.isNotBlank()) {
                                        communityViewModel.addPostComment(post.id, commentDraft.trim()) { ok ->
                                            if (ok) commentDraft = ""
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = SguSpacing.screenHorizontal,
                vertical = SguSpacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            item(key = "post_card") {
                AcademicPostCard(
                    post = post,
                    isArabic = isArabic,
                    canDelete = canDelete,
                    onClick = null,
                    onAuthorClick = {
                        inspectedUser = resolveUserForAuthor(
                            users = uiState.data.users,
                            authorId = post.authorId,
                            authorNameEn = post.authorNameEn,
                            authorNameAr = post.authorNameAr,
                            authorRole = post.authorRole,
                            initials = post.authorAvatarInitials
                        )
                    },
                    onToggleLike = { communityViewModel.togglePostLike(post.id) },
                    onToggleSave = { communityViewModel.togglePostSave(post.id) },
                    onShare = {
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                bi("Post link copied for sharing.", "تم نسخ رابط المنشور للمشاركة.", isArabic)
                            )
                        }
                    },
                    onDeleteRequest = { showDeleteDialog = true }
                )
            }

            item(key = "comments_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(
                            "Comments (${post.comments.size})",
                            "التعليقات (${post.comments.size})"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = surfaceColors.textPrimary
                    )
                    Text(
                        text = bi("Tap any author to view profile", "اضغط على أي كاتب لعرض ملفه"),
                        style = MaterialTheme.typography.labelSmall,
                        color = surfaceColors.textSecondary
                    )
                }
            }

            if (post.comments.isEmpty() && uiState.isInitialOrRouteLoading) {
                item(key = "comments_loading") {
                    SkeletonCardList(count = 2)
                }
            } else if (post.comments.isEmpty()) {
                item(key = "no_comments") {
                    EmptyStateView(
                        title = bi("No comments yet", "لا توجد تعليقات بعد"),
                        description = bi(
                            "Start the discussion by adding a helpful comment below.",
                            "ابدأ النقاش بإضافة تعليق مفيد في الأسفل."
                        ),
                        icon = Icons.Default.ChatBubbleOutline
                    )
                }
            } else {
                items(items = post.comments, key = { it.id }) { comment ->
                    CommentCard(
                        comment = comment,
                        isArabic = isArabic,
                        onAuthorClick = {
                            inspectedUser = resolveUserForAuthor(
                                users = uiState.data.users,
                                authorId = "",
                                authorNameEn = comment.authorNameEn,
                                authorNameAr = comment.authorNameAr,
                                authorRole = comment.authorRole,
                                initials = comment.authorAvatarInitials
                            )
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(SguSpacing.md)) }
        }
    }

    if (showDeleteDialog) {
        SguConfirmationDialog(
            title = bi("Delete post?", "حذف المنشور؟"),
            message = bi(
                "This permanently removes this post and all its comments.",
                "سيؤدي ذلك إلى حذف هذا المنشور وجميع تعليقاته نهائياً."
            ),
            confirmLabel = bi("Delete post", "حذف المنشور"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                showDeleteDialog = false
                communityViewModel.deleteSocialPost(post.id)
                onBack()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    inspectedUser?.let { profileUser ->
        StudentProfileModalSheet(
            user = profileUser,
            isSelf = profileUser.id == uiState.currentUser.id,
            courses = uiState.data.courses,
            isArabic = isArabic,
            onSendMessage = {
                inspectedUser = null
                chatViewModel.startNewConversation(profileUser.id, "") { convId ->
                    if (!convId.isNullOrBlank()) {
                        onStartChat(convId)
                    }
                }
            },
            onDismiss = { inspectedUser = null }
        )
    }
}

@Composable
private fun CommentCard(
    comment: PostComment,
    isArabic: Boolean,
    onAuthorClick: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAuthorClick)
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SguAvatar(
                initials = comment.authorAvatarInitials,
                size = 36.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(comment.authorNameEn, comment.authorNameAr, isArabic),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SguTagChip(text = comment.authorRole.displayName(isArabic))
                    Text(
                        text = comment.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = surfaceColors.textSecondary
                    )
                }
            }
            if (comment.likesCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ThumbUp,
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = comment.likesCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = bi(comment.textEn, comment.textAr, isArabic),
            style = MaterialTheme.typography.bodyMedium,
            color = surfaceColors.textPrimary
        )
    }
}
