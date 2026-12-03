package com.sgu.app.ui.screens.social

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.CommunityViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.GroupDiscussion
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.cards.CampusFrostedCircleBadge
import com.sgu.app.ui.components.navigation.CampusModalBottomSheet
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun GroupDetailScreen(
    groupId: String,
    appState: CampusAppState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val extended = CampusTheme.extendedColors
    val glass = GlassTheme.colors

    val group = uiState.data.studentGroups.firstOrNull { it.id == groupId }
    var showNewDiscussionSheet by remember { mutableStateOf(false) }
    var discussionError by remember { mutableStateOf<String?>(null) }
    var showLeaveDialog by remember { mutableStateOf(false) }

    if (group == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Study group", "مجموعة دراسية"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "رجوع")
                )
            }
        ) { innerPadding ->
            EmptyStateView(
                title = bi("Group not found", "المجموعة غير موجودة"),
                description = bi(
                    "This study group is no longer available.",
                    "هذه المجموعة الدراسية لم تعد متاحة."
                ),
                actionLabel = bi("Go back", "رجوع"),
                onAction = onBack,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
        return
    }

    val sortedDiscussions = remember(group.discussions) {
        group.discussions.sortedByDescending { it.isPinned }
    }
    val meshStyle = when {
        group.categoryEn.contains("Research", true) -> SguMeshStyle.CyanOcean
        !group.courseCode.isNullOrBlank() -> SguMeshStyle.RoyalBlue
        else -> SguMeshStyle.CoralGold
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi(group.nameEn, group.nameAr, isArabic),
                subtitle = bi(group.categoryEn, group.categoryAr, isArabic),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewDiscussionSheet = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(imageVector = Icons.Default.Add, contentDescription = null) },
                text = {
                    Text(
                        text = bi("New topic", "موضوع جديد"),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = CampusSpacing.screenHorizontal,
                end = CampusSpacing.screenHorizontal,
                top = CampusSpacing.md,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            if (!discussionError.isNullOrBlank()) {
                item(key = "discussion_error") {
                    ErrorBanner(message = discussionError!!)
                }
            }
            item(key = "group_overview") {
                GlassHeroBackdropCard(
                    modifier = Modifier.fillMaxWidth(),
                    meshStyle = meshStyle,
                    shape = GlassShapes.hero,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CampusFrostedCircleBadge(
                                icon = Icons.Default.Groups,
                                size = 42.dp,
                                iconSize = 22.dp,
                                tint = Color.White
                            )
                            Column {
                                Text(
                                    text = if (!group.courseCode.isNullOrBlank()) {
                                        group.courseCode
                                    } else {
                                        bi("Study circle", "حلقة دراسية")
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Text(
                                    text = bi(group.categoryEn, group.categoryAr, isArabic),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFE2E8F0)
                                )
                            }
                        }

                        Surface(
                            shape = GlassShapes.pill,
                            color = if (group.isJoined) {
                                extended.successContainer
                            } else {
                                Color(0xFFF8FAFC)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (group.isJoined) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = extended.onSuccessContainer,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = if (group.isJoined) bi("Member", "عضو") else bi("Not joined", "غير منضم"),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (group.isJoined) {
                                        extended.onSuccessContainer
                                    } else {
                                        Color(0xFF0F172A)
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = bi(group.nameEn, group.nameAr, isArabic),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(group.descriptionEn, group.descriptionAr, isArabic),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = bi("${group.membersCount} members", "${group.membersCount} عضو"),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = Color.White
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color(0xFFE2E8F0),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = bi("Lead: ${group.adminNameEn}", "المشرف: ${group.adminNameAr}"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    GlassButton(
                        text = if (group.isJoined) {
                            bi("Leave group", "مغادرة المجموعة")
                        } else {
                            bi("Join study group", "الانضمام للمجموعة الدراسية")
                        },
                        onClick = {
                            if (group.isJoined) {
                                showLeaveDialog = true
                            } else {
                                communicationViewModel.toggleJoinGroup(group.id)
                            }
                        },
                        prominent = !group.isJoined,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item(key = "discussions_heading") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(
                            "Group discussions (${sortedDiscussions.size})",
                            "نقاشات المجموعة (${sortedDiscussions.size})"
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                }
            }

            if (sortedDiscussions.isEmpty()) {
                item(key = "empty_discussions") {
                    EmptyStateView(
                        title = bi("No discussion topics yet", "لا توجد مواضيع نقاش بعد"),
                        description = bi(
                            "Start a thread to share notes, ask questions, or coordinate study sessions.",
                            "ابدأ موضوعاً لمشاركة الملاحظات أو طرح الأسئلة أو تنسيق جلسات المذاكرة."
                        ),
                        icon = Icons.Default.Forum,
                        actionLabel = bi("Start discussion", "بدء نقاش"),
                        onAction = { showNewDiscussionSheet = true }
                    )
                }
            } else {
                items(items = sortedDiscussions, key = { it.id }) { discussion ->
                    GroupDiscussionCard(
                        discussion = discussion,
                        isArabic = isArabic
                    )
                }
            }
        }
    }

    if (showNewDiscussionSheet) {
        NewGroupDiscussionSheet(
            isArabic = isArabic,
            onDismiss = { showNewDiscussionSheet = false },
            onSubmit = { _, _ ->
                discussionError = bi(
                    "Creating group discussions is not yet supported by the server.",
                    "إنشاء نقاشات المجموعات غير مدعوم بعد من الخادم.",
                    isArabic
                )
                showNewDiscussionSheet = false
            }
        )
    }

    if (showLeaveDialog) {
        CampusConfirmationDialog(
            title = bi("Leave study group?", "مغادرة المجموعة الدراسية؟"),
            message = bi(
                "You can rejoin ${group.nameEn} anytime.",
                "يمكنك إعادة الانضمام إلى ${group.nameAr} في أي وقت."
            ),
            confirmLabel = bi("Leave group", "مغادرة المجموعة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleJoinGroup(group.id)
                showLeaveDialog = false
            },
            onDismiss = { showLeaveDialog = false }
        )
    }
}

@Composable
private fun GroupDiscussionCard(
    discussion: GroupDiscussion,
    isArabic: Boolean
) {
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = if (discussion.isPinned) GlassIntensity.Hero else GlassIntensity.Regular,
        accentGlow = if (discussion.isPinned) MaterialTheme.colorScheme.primary else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampusAvatar(
                    initials = discussion.authorAvatarInitials,
                    size = 34.dp
                )
                Column {
                    Text(
                        text = bi(discussion.authorNameEn, discussion.authorNameAr, isArabic),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textPrimary
                    )
                    Text(
                        text = discussion.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = glass.textSecondary
                    )
                }
            }

            if (discussion.isPinned) {
                Surface(
                    shape = GlassShapes.pill,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = bi("Pinned", "مثبت"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = bi(discussion.titleEn, discussion.titleAr, isArabic),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = bi(discussion.bodyEn, discussion.bodyAr, isArabic),
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        CampusTagChip(
            text = bi("${discussion.repliesCount} replies", "${discussion.repliesCount} ردود"),
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NewGroupDiscussionSheet(
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit
) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var touched by rememberSaveable { mutableStateOf(false) }

    val titleError = if (touched && title.trim().length < 4) {
        bi("Enter a clear topic title (at least 4 characters).", "أدخل عنواناً واضحاً للموضوع (٤ أحرف على الأقل).", isArabic)
    } else null

    val bodyError = if (touched && body.trim().length < 8) {
        bi("Add details or your question (at least 8 characters).", "أضف تفاصيل الموضوع أو سؤالك (٨ أحرف على الأقل).", isArabic)
    } else null

    val isValid = title.trim().length >= 4 && body.trim().length >= 8

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("New discussion topic", "موضوع نقاش جديد")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
            CampusTextField(
                value = title,
                onValueChange = {
                    title = it
                    touched = true
                },
                label = bi("Topic title", "عنوان الموضوع"),
                placeholder = bi("e.g. Midterm study notes review", "مثال: مراجعة ملخصات منتصف الفصل"),
                errorText = titleError
            )
            CampusTextField(
                value = body,
                onValueChange = {
                    body = it
                    touched = true
                },
                label = bi("Details", "التفاصيل"),
                placeholder = bi("Share your question, tips, or links...", "شارك سؤالك أو نصائحك أو مصادرك..."),
                singleLine = false,
                maxLines = 5,
                errorText = bodyError
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                GlassButton(
                    text = bi("Cancel", "إلغاء"),
                    onClick = onDismiss,
                    prominent = false,
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    text = bi("Post topic", "نشر الموضوع"),
                    prominent = true,
                    enabled = isValid,
                    onClick = {
                        touched = true
                        if (isValid) onSubmit(title.trim(), body.trim())
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
