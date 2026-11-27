package com.example.sgumobile.ui.screens.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.PostComment
import com.example.sgumobile.model.User
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.theme.CampusGradients
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.launch

@Composable
fun PostDetailScreen(
    postId: String,
    appState: CampusAppState,
    onBack: () -> Unit,
    onStartChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = GlassTheme.colors

    val post = uiState.data.socialPosts.firstOrNull { it.id == postId }
    var commentDraft by rememberSaveable { mutableStateOf("") }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }

    if (post == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Discussion", "المنشور"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "رجوع")
                )
            }
        ) { innerPadding ->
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
        return
    }

    val canDelete = post.authorId == uiState.currentUser.id || uiState.currentUser.role == UserRole.ADMIN
    val sendCommentDesc = bi("Post comment", "إرسال التعليق", isArabic)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CampusTopBar(
                title = bi("Discussion", "تفاصيل المنشور"),
                subtitle = bi(post.categoryEn, post.categoryAr, isArabic),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع"),
                actions = {
                    GlassIconButton(
                        onClick = { appState.togglePostSave(post.id) },
                        icon = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = if (post.isSaved) {
                            bi("Remove bookmark", "إزالة من المحفوظات")
                        } else {
                            bi("Save post", "حفظ المنشور")
                        },
                        tint = if (post.isSaved) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            glass.textPrimary
                        }
                    )
                }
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
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.card,
                    elevation = GlassElevation.floating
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
                                    color = glass.textSecondary
                                )
                            },
                            maxLines = 4,
                            shape = GlassShapes.control,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = glass.textPrimary,
                                unfocusedTextColor = glass.textPrimary,
                                focusedBorderColor = glass.inputBorderFocused,
                                unfocusedBorderColor = glass.inputBorder,
                                focusedContainerColor = glass.inputFill,
                                unfocusedContainerColor = glass.inputFill
                            )
                        )
                        val canSend = commentDraft.isNotBlank()
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(CircleShape)
                                .then(
                                    if (canSend) {
                                        Modifier
                                            .background(CampusGradients.primary, CircleShape)
                                            .border(BorderStroke(1.dp, glass.borderHighlight), CircleShape)
                                    } else {
                                        Modifier.background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                    }
                                )
                                .semantics {
                                    contentDescription = sendCommentDesc
                                    role = Role.Button
                                }
                                .clickable(enabled = canSend) {
                                    if (commentDraft.isNotBlank()) {
                                        appState.addPostComment(post.id, commentDraft.trim(), commentDraft.trim())
                                        commentDraft = ""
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
                horizontal = CampusSpacing.screenHorizontal,
                vertical = CampusSpacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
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
                    onToggleLike = { appState.togglePostLike(post.id) },
                    onToggleSave = { appState.togglePostSave(post.id) },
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
                        color = glass.textPrimary
                    )
                    Text(
                        text = bi("Tap any author to view profile", "اضغط على أي كاتب لعرض ملفه"),
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }

            if (post.comments.isEmpty()) {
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

            item { Spacer(modifier = Modifier.height(CampusSpacing.md)) }
        }
    }

    if (showDeleteDialog) {
        CampusConfirmationDialog(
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
                appState.deleteSocialPost(post.id)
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
                val convId = appState.startNewConversation(profileUser.id, "")
                onStartChat(convId)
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
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onAuthorClick)
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusAvatar(
                initials = comment.authorAvatarInitials,
                size = 36.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(comment.authorNameEn, comment.authorNameAr, isArabic),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTagChip(text = comment.authorRole.displayName(isArabic))
                    Text(
                        text = comment.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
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
                        tint = MaterialTheme.colorScheme.secondary,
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
            color = glass.textPrimary
        )
    }
}
