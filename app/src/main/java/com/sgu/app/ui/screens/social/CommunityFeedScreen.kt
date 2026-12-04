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
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.cards.CampusFrostedCircleBadge
import com.sgu.app.ui.components.navigation.CampusModalBottomSheet
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.buttons.CampusTextButton
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorStateView
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.components.feedback.SkeletonCardList
import com.sgu.app.ui.theme.CampusGradients
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.launch

@Composable
fun CommunityFeedScreen(
    appState: CampusAppState,
    onCreatePost: () -> Unit,
    onOpenPost: (String) -> Unit,
    onOpenGroup: (String) -> Unit,
    onOpenClub: (String) -> Unit,
    onOpenAllGroups: () -> Unit,
    onOpenAllClubs: () -> Unit,
    onStartChat: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = GlassTheme.colors
    val context = LocalContext.current

    var feedFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var feedQuery by rememberSaveable { mutableStateOf("") }

    var pendingDeletePost by remember { mutableStateOf<SocialPost?>(null) }
    var pendingLeaveGroup by remember { mutableStateOf<StudentGroup?>(null) }
    var pendingLeaveClub by remember { mutableStateOf<UniversityClub?>(null) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }

    val feedFilters = listOf(
        bi("All", "الكل"),
        bi("Saved", "المحفوظ"),
        bi("Mine", "مشاركاتي")
    )

    val filteredPosts = remember(uiState.data.socialPosts, feedFilterIndex, feedQuery, uiState.currentUser.id) {
        val q = feedQuery.trim().lowercase()
        uiState.data.socialPosts.filter { post ->
            val matchesChip = when (feedFilterIndex) {
                1 -> post.isSaved
                2 -> post.authorId == uiState.currentUser.id
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                post.contentEn.lowercase().contains(q) ||
                post.contentAr.lowercase().contains(q) ||
                post.authorNameEn.lowercase().contains(q) ||
                post.authorNameAr.lowercase().contains(q) ||
                post.tags.any { it.lowercase().contains(q) }
            matchesChip && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            val isDarkHeader = MaterialTheme.colorScheme.surface.luminance() < 0.5f
            val chipUnselectedBg = if (isDarkHeader) Color(0xFF182238) else Color(0xFFE8EEF8)
            val chipHairline = if (isDarkHeader) Color(0x2294A3B8) else Color(0x180F172A)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(glass.fallbackFillThick)
                    .statusBarsPadding()
                    .padding(horizontal = CampusSpacing.screenHorizontal, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi("Go back", "رجوع"),
                            tint = glass.textPrimary
                        )
                    }
                }
                Text(
                    text = bi("Posts", "بوستس"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.weight(1f))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    feedFilters.forEachIndexed { index, label ->
                        val isSelected = index == feedFilterIndex
                        Surface(
                            onClick = { feedFilterIndex = index },
                            shape = RectangleShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else chipUnselectedBg,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 34.dp)
                                .then(
                                    if (!isSelected) Modifier.border(0.5.dp, chipHairline, RectangleShape)
                                    else Modifier
                                )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else glass.textPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (!uiState.isLoading && filteredPosts.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onCreatePost,
                    shape = RectangleShape,
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = {
                        Icon(imageVector = Icons.Default.Create, contentDescription = null)
                    },
                    text = {
                        Text(
                            text = bi("New", "جديد"),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            val feedError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            val postsList = uiState.data.socialPosts
            when {
                uiState.isLoading && postsList.isEmpty() -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && postsList.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = CampusSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to publish posts or join groups.",
                                "أنت غير متصل. أعد الاتصال للنشر أو الانضمام للمجموعات."
                            ),
                            modifier = Modifier.padding(top = CampusSpacing.sm)
                        )
                        OfflineStateView(
                            title = bi("Community unavailable offline", "المجتمع غير متاح دون اتصال"),
                            description = bi(
                                "Reconnect to campus Wi-Fi or mobile data to browse discussions.",
                                "أعد الاتصال بشبكة الجامعة أو البيانات لتصفح النقاشات."
                            ),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.refreshCurrentScreen() }
                        )
                    }
                }

                !feedError.isNullOrBlank() && postsList.isEmpty() -> {
                    ErrorStateView(
                        title = bi("Unable to load community", "تعذر تحميل المجتمع الأكاديمي"),
                        description = feedError,
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                postsList.isEmpty() -> {
                    EmptyStateView(
                        title = bi("Nothing shared yet", "لا توجد مشاركات بعد"),
                        description = bi(
                            "Share a research question, study tip, or project update with fellow SGU scholars.",
                            "شارك سؤالاً بحثياً أو نصيحة دراسية أو تحديثاً لمشروعك مع زملائك في الجامعة."
                        ),
                        icon = Icons.Default.Forum,
                        actionLabel = bi("Start sharing", "ابدأ المشاركة"),
                        onAction = onCreatePost,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                else -> {
                    CampusSearchBar(
                        query = feedQuery,
                        onQueryChange = { feedQuery = it },
                        placeholder = bi("Search...", "بحث..."),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.xs,
                                bottom = CampusSpacing.sm
                            )
                    )

                    if (filteredPosts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(CampusSpacing.screenHorizontal),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateView(
                                title = bi("No matching results", "لا توجد نتائج مطابقة"),
                                description = bi(
                                    "Try clearing your filter or start a new discussion.",
                                    "جرّب مسح عامل التصفية أو ابدأ نقاشاً جديداً."
                                ),
                                icon = Icons.Default.Forum,
                                actionLabel = bi("New", "جديد"),
                                onAction = onCreatePost
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = CampusSpacing.screenHorizontal,
                                end = CampusSpacing.screenHorizontal,
                                top = CampusSpacing.xs,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                        ) {
                            items(items = filteredPosts, key = { it.id }) { post ->
                                val canDelete = post.authorId == uiState.currentUser.id ||
                                    uiState.currentUser.role == UserRole.ADMIN
                                AcademicPostCard(
                                    post = post,
                                    isArabic = isArabic,
                                    canDelete = canDelete,
                                    onClick = { onOpenPost(post.id) },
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
                                    onToggleLike = { communicationViewModel.togglePostLike(post.id) },
                                    onToggleSave = { communicationViewModel.togglePostSave(post.id) },
                                    onShare = {
                                        val authorLabel = bi(post.authorNameEn, post.authorNameAr, isArabic)
                                        val bodyLabel = bi(post.contentEn, post.contentAr, isArabic)
                                        val shareText = buildString {
                                            if (authorLabel.isNotBlank()) {
                                                append(authorLabel)
                                                append(":\n")
                                            }
                                            append(bodyLabel)
                                            if (post.id.isNotBlank()) {
                                                append("\n\nsgu://community/posts/${post.id}")
                                            }
                                        }
                                        context.getSystemService(ClipboardManager::class.java)
                                            ?.setPrimaryClip(ClipData.newPlainText("SGU Post", shareText))
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_SUBJECT,
                                                bi("SGU Community", "مجتمع جامعة SGU", isArabic)
                                            )
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                        }
                                        val chooser = Intent.createChooser(
                                            sendIntent,
                                            bi("Share", "مشاركة", isArabic)
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        runCatching { context.startActivity(chooser) }
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                bi(
                                                    "Copied to clipboard.",
                                                    "تم النسخ إلى الحافظة.",
                                                    isArabic
                                                )
                                            )
                                        }
                                    },
                                    onDeleteRequest = { pendingDeletePost = post }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    pendingDeletePost?.let { post ->
        CampusConfirmationDialog(
            title = bi("Delete post?", "حذف المنشور؟"),
            message = bi(
                "This removes your post and all its comments from the academic community.",
                "سيؤدي ذلك إلى حذف منشورك وجميع تعليقاته من المجتمع الأكاديمي."
            ),
            confirmLabel = bi("Delete post", "حذف المنشور"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.deleteSocialPost(post.id)
                pendingDeletePost = null
            },
            onDismiss = { pendingDeletePost = null }
        )
    }

    pendingLeaveGroup?.let { group ->
        CampusConfirmationDialog(
            title = bi("Leave study group?", "مغادرة المجموعة الدراسية؟"),
            message = bi(
                "You can rejoin ${group.nameEn} anytime to participate in discussions.",
                "يمكنك العودة إلى ${group.nameAr} في أي وقت للمشاركة في النقاشات."
            ),
            confirmLabel = bi("Leave group", "مغادرة المجموعة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleJoinGroup(group.id)
                pendingLeaveGroup = null
            },
            onDismiss = { pendingLeaveGroup = null }
        )
    }

    pendingLeaveClub?.let { club ->
        CampusConfirmationDialog(
            title = bi("Leave club?", "مغادرة النادي؟"),
            message = bi(
                "Your membership in ${club.nameEn} will be cancelled.",
                "سيتم إلغاء عضويتك في ${club.nameAr}."
            ),
            confirmLabel = bi("Leave club", "مغادرة النادي"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleJoinClub(club.id)
                pendingLeaveClub = null
            },
            onDismiss = { pendingLeaveClub = null }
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

@Suppress("UNUSED_PARAMETER")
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
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val glass = GlassTheme.colors
    val authorName = bi(post.authorNameEn, post.authorNameAr, isArabic)
    val content = bi(post.contentEn, post.contentAr, isArabic)
    val category = bi(post.categoryEn, post.categoryAr, isArabic)
    val attachment = if (isArabic) post.attachmentLabelAr else post.attachmentLabelEn

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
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
                CampusAvatar(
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
                    CampusTagChip(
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
                    .clip(GlassShapes.pill)
                    .clickable(onClick = onToggleLike)
                    .semantics {
                        contentDescription = likeDesc
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = GlassShapes.pill,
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
                    .clip(GlassShapes.pill)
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
    val glass = GlassTheme.colors
    val sharedCourses = remember(courses, user) {
        courses.filter { it.isEnrolled }.take(3)
    }

    CampusModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Academic profile", "الملف الأكاديمي")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CampusAvatar(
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
                        CampusTagChip(text = user.role.displayName(isArabic))
                        Text(
                            text = user.universityId,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = glass.textSecondary
                        )
                    }
                }
            }

            Surface(
                shape = GlassShapes.control,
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
                            CampusTagChip(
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
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                GlassButton(
                    text = bi("Close", "إغلاق"),
                    onClick = onDismiss,
                    prominent = false,
                    modifier = Modifier.weight(1f)
                )
                if (!isSelf) {
                    GlassButton(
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

@Composable
internal fun StudyGroupSummaryCard(
    group: StudentGroup,
    isArabic: Boolean,
    onOpen: () -> Unit,
    onJoinOrLeave: () -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val extended = CampusTheme.extendedColors
    val glass = GlassTheme.colors
    val meshStyle = when {
        group.categoryEn.contains("Research", true) -> SguMeshStyle.CyanOcean
        !group.courseCode.isNullOrBlank() -> SguMeshStyle.RoyalBlue
        else -> SguMeshStyle.CoralGold
    }

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        onClick = onOpen
    ) {
        GlassHeroBackdropCard(
            modifier = Modifier.fillMaxWidth(),
            meshStyle = meshStyle,
            shape = GlassShapes.control,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusFrostedCircleBadge(
                        icon = Icons.Default.Groups,
                        size = 34.dp,
                        iconSize = 18.dp,
                        tint = Color.White
                    )
                    Text(
                        text = if (!group.courseCode.isNullOrBlank()) {
                            "${group.courseCode} · ${bi(group.categoryEn, group.categoryAr, isArabic)}"
                        } else {
                            bi(group.categoryEn, group.categoryAr, isArabic)
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (group.isJoined) {
                    Surface(
                        shape = GlassShapes.pill,
                        color = extended.successContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = extended.onSuccessContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = bi("Joined", "منضم"),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = extended.onSuccessContainer
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = bi(group.nameEn, group.nameAr, isArabic),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = bi(group.descriptionEn, group.descriptionAr, isArabic),
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = bi(
                    "${group.membersCount} members · ${group.discussions.size} topics",
                    "${group.membersCount} عضو · ${group.discussions.size} مواضيع",
                    isArabic
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = glass.textSecondary,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(CampusSpacing.sm))
            GlassButton(
                text = if (group.isJoined) bi("Leave", "مغادرة") else bi("Join group", "انضمام"),
                onClick = onJoinOrLeave,
                prominent = !group.isJoined
            )
        }
    }
}

@Composable
internal fun UniversityClubSummaryCard(
    club: UniversityClub,
    isArabic: Boolean,
    onOpen: () -> Unit,
    onJoinOrLeave: () -> Unit,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val extended = CampusTheme.extendedColors
    val glass = GlassTheme.colors
    val meshStyle = clubMeshStyleForCategory(club.categoryEn)

    GlassCard(
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        onClick = onOpen
    ) {
        GlassHeroBackdropCard(
            modifier = Modifier.fillMaxWidth(),
            meshStyle = meshStyle,
            shape = GlassShapes.control,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusFrostedCircleBadge(
                        icon = Icons.Default.School,
                        size = 34.dp,
                        iconSize = 18.dp,
                        tint = Color.White
                    )
                    Text(
                        text = bi(club.categoryEn, club.categoryAr, isArabic),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = GlassShapes.pill,
                    color = if (club.isMember) {
                        extended.successContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (club.isMember) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = extended.onSuccessContainer,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (club.isMember) bi("Member", "عضو") else bi("Open", "مفتوح"),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (club.isMember) {
                                extended.onSuccessContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = bi(club.nameEn, club.nameAr, isArabic),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = glass.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = bi(club.descriptionEn, club.descriptionAr, isArabic),
            style = MaterialTheme.typography.bodyMedium,
            color = glass.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        val scheduleLabel = bi(club.meetingScheduleEn, club.meetingScheduleAr, isArabic).trim()
        val locationLabel = bi(club.locationEn, club.locationAr, isArabic).trim()
        val presidentLabel = bi(club.presidentEn, club.presidentAr, isArabic).trim()

        if (scheduleLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = scheduleLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
        if (locationLabel.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = glass.textSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = locationLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (presidentLabel.isNotBlank()) {
                    Text(
                        text = bi("President: $presidentLabel", "الرئيس: $presidentLabel", isArabic),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = glass.textPrimary
                    )
                }
                Text(
                    text = bi("${club.membersCount} members", "${club.membersCount} عضو", isArabic),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = glass.textSecondary
                )
            }
            Spacer(modifier = Modifier.width(CampusSpacing.sm))
            GlassButton(
                text = if (club.isMember) bi("Leave", "مغادرة") else bi("Join club", "انضمام"),
                onClick = onJoinOrLeave,
                prominent = !club.isMember
            )
        }
    }
}

internal fun clubMeshStyleForCategory(categoryEn: String): SguMeshStyle = when {
    categoryEn.contains("Tech", true) || categoryEn.contains("Coding", true) -> SguMeshStyle.RoyalBlue
    categoryEn.contains("Engineer", true) || categoryEn.contains("Robot", true) -> SguMeshStyle.CyanOcean
    else -> SguMeshStyle.CoralGold
}

@Composable
private fun StudentDirectoryRowCard(
    user: User,
    isCurrentUser: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp),
        intensity = GlassIntensity.Regular,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            CampusAvatar(
                initials = user.avatarInitials,
                size = 46.dp,
                isOnline = user.isActive
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = user.displayName(isArabic),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isCurrentUser) {
                        CampusTagChip(
                            text = bi("You", "أنت"),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Text(
                    text = "${user.role.displayName(isArabic)} · ${user.displayDepartment(isArabic)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = user.displayFaculty(isArabic),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = bi(
                    "View ${user.nameEn} profile",
                    "عرض ملف ${user.nameAr}",
                    isArabic
                ),
                tint = glass.textSecondary
            )
        }
    }
}

internal fun resolveUserForAuthor(
    users: List<User>,
    authorId: String,
    authorNameEn: String,
    authorNameAr: String,
    authorRole: UserRole,
    initials: String
): User {
    return users.firstOrNull {
        (authorId.isNotBlank() && it.id == authorId) ||
            it.nameEn.equals(authorNameEn, ignoreCase = true)
    } ?: User(
        id = authorId,
        nameEn = authorNameEn,
        nameAr = authorNameAr,
        email = "",
        role = authorRole,
        universityId = "",
        facultyEn = "",
        facultyAr = "",
        departmentEn = "",
        departmentAr = "",
        avatarInitials = initials,
        bioEn = "",
        bioAr = ""
    )
}
