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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
fun CommunityFeedScreen(
    appState: SguAppState,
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
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = SguSurfaceTheme.colors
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
                    .padding(horizontal = SguSpacing.screenHorizontal, vertical = 10.dp),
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
                        modifier = Modifier.padding(SguSpacing.screenHorizontal)
                    )
                }

                uiState.isOffline && postsList.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = SguSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                    ) {
                        OfflineBanner(
                            message = bi(
                                "You are offline. Reconnect to publish posts or join groups.",
                                "أنت غير متصل. أعد الاتصال للنشر أو الانضمام للمجموعات."
                            ),
                            modifier = Modifier.padding(top = SguSpacing.sm)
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
                            .padding(SguSpacing.screenHorizontal)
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
                            .padding(SguSpacing.screenHorizontal)
                    )
                }

                else -> {
                    SguSearchBar(
                        query = feedQuery,
                        onQueryChange = { feedQuery = it },
                        placeholder = bi("Search...", "بحث..."),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = SguSpacing.screenHorizontal,
                                end = SguSpacing.screenHorizontal,
                                top = SguSpacing.xs,
                                bottom = SguSpacing.sm
                            )
                    )

                    if (filteredPosts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(SguSpacing.screenHorizontal),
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
                                start = SguSpacing.screenHorizontal,
                                end = SguSpacing.screenHorizontal,
                                top = SguSpacing.xs,
                                bottom = 84.dp + LocalBottomBarHeight.current
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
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
        SguConfirmationDialog(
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
        SguConfirmationDialog(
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
        SguConfirmationDialog(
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
