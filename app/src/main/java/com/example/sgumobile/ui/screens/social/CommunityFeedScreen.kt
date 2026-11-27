package com.example.sgumobile.ui.screens.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bookmark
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
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Share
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.Course
import com.example.sgumobile.model.SocialPost
import com.example.sgumobile.model.StudentGroup
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UniversityClub
import com.example.sgumobile.model.User
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusFrostedCircleBadge
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextButton
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassButton
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusGradients
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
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
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val glass = GlassTheme.colors

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var feedTopicIndex by rememberSaveable { mutableIntStateOf(0) }
    var savedOnly by rememberSaveable { mutableStateOf(false) }
    var peopleQuery by rememberSaveable { mutableStateOf("") }
    var peopleFilterIndex by rememberSaveable { mutableIntStateOf(0) }
    var groupsQuery by rememberSaveable { mutableStateOf("") }
    var clubsQuery by rememberSaveable { mutableStateOf("") }

    var pendingDeletePost by remember { mutableStateOf<SocialPost?>(null) }
    var pendingLeaveGroup by remember { mutableStateOf<StudentGroup?>(null) }
    var pendingLeaveClub by remember { mutableStateOf<UniversityClub?>(null) }
    var inspectedUser by remember { mutableStateOf<User?>(null) }

    val topTabs = listOf(
        bi("Feed", "المنشورات"),
        bi("Groups", "المجموعات"),
        bi("Clubs", "الأندية"),
        bi("People", "الطلاب")
    )

    val feedTopics = listOf(
        bi("All", "الكل"),
        bi("Research", "الأبحاث"),
        bi("Study tips", "نصائح الدراسة"),
        bi("Projects", "المشاريع"),
        bi("Campus life", "الحياة الجامعية")
    )

    val filteredPosts = remember(uiState.data.socialPosts, feedTopicIndex, savedOnly) {
        uiState.data.socialPosts.filter { post ->
            if (savedOnly && !post.isSaved) return@filter false
            when (feedTopicIndex) {
                0 -> true
                1 -> post.categoryEn.contains("Research", true) ||
                    post.categoryEn.contains("Academic", true) ||
                    post.tags.any { it.contains("AI", true) || it.contains("Research", true) }
                2 -> post.categoryEn.contains("Study", true) ||
                    post.categoryEn.contains("Academic", true) ||
                    post.tags.any { it.contains("Study", true) || it.contains("OfficeHours", true) }
                3 -> post.categoryEn.contains("Project", true) ||
                    post.tags.any { it.contains("CS", true) || it.contains("Android", true) || it.contains("Kotlin", true) }
                else -> post.categoryEn.contains("Campus", true) ||
                    post.categoryEn.contains("Club", true) ||
                    post.categoryEn.contains("Event", true)
            }
        }
    }

    val filteredGroups = remember(uiState.data.studentGroups, groupsQuery) {
        val q = groupsQuery.trim().lowercase()
        if (q.isEmpty()) uiState.data.studentGroups else uiState.data.studentGroups.filter { grp ->
            grp.nameEn.lowercase().contains(q) ||
                grp.nameAr.lowercase().contains(q) ||
                grp.descriptionEn.lowercase().contains(q) ||
                grp.descriptionAr.lowercase().contains(q) ||
                (grp.courseCode?.lowercase()?.contains(q) == true)
        }
    }

    val filteredClubs = remember(uiState.data.universityClubs, clubsQuery) {
        val q = clubsQuery.trim().lowercase()
        if (q.isEmpty()) uiState.data.universityClubs else uiState.data.universityClubs.filter { club ->
            club.nameEn.lowercase().contains(q) ||
                club.nameAr.lowercase().contains(q) ||
                club.categoryEn.lowercase().contains(q) ||
                club.categoryAr.lowercase().contains(q) ||
                club.presidentEn.lowercase().contains(q) ||
                club.presidentAr.lowercase().contains(q)
        }
    }

    val peopleFilters = listOf(
        bi("All", "الكل"),
        bi("Students", "الطلاب"),
        bi("CS & AI", "الحاسبات والذكاء"),
        bi("Instructors", "هيئة التدريس")
    )

    val filteredPeople = remember(uiState.data.users, peopleQuery, peopleFilterIndex) {
        val q = peopleQuery.trim().lowercase()
        uiState.data.users.filter { user ->
            val matchesRole = when (peopleFilterIndex) {
                1 -> user.role == UserRole.STUDENT
                2 -> user.facultyEn.contains("Computer Science", true) || user.departmentEn.contains("AI", true)
                3 -> user.role == UserRole.TEACHING_ASSISTANT || user.role == UserRole.STAFF_DEPT_HEAD
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                user.nameEn.lowercase().contains(q) ||
                user.nameAr.lowercase().contains(q) ||
                user.departmentEn.lowercase().contains(q) ||
                user.departmentAr.lowercase().contains(q) ||
                user.facultyEn.lowercase().contains(q) ||
                user.facultyAr.lowercase().contains(q) ||
                user.universityId.lowercase().contains(q)
            matchesRole && matchesQuery
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CampusTopBar(
                title = bi("Academic community", "المجتمع الأكاديمي"),
                subtitle = bi(
                    "Scholarly discussions, study groups & campus clubs",
                    "النقاشات الأكاديمية ومجموعات الدراسة والأندية"
                ),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع"),
                actions = {
                    if (selectedTab == 0) {
                        GlassIconButton(
                            onClick = { savedOnly = !savedOnly },
                            icon = if (savedOnly) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (savedOnly) {
                                bi("Show all posts", "عرض جميع المنشورات")
                            } else {
                                bi("Show saved posts", "عرض المنشورات المحفوظة")
                            },
                            tint = if (savedOnly) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                glass.textPrimary
                            }
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedTab == 0 && uiState.simulationMode == UiSimulationMode.NORMAL) {
                ExtendedFloatingActionButton(
                    onClick = onCreatePost,
                    modifier = Modifier.padding(bottom = LocalBottomBarHeight.current),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    icon = {
                        Icon(imageVector = Icons.Default.Create, contentDescription = null)
                    },
                    text = {
                        Text(
                            text = bi("New post", "منشور جديد"),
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
            SocialFrostedTabRow(
                tabs = topTabs,
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.sm
                )
            )

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> {
                    SkeletonCardList(
                        count = 4,
                        modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.EMPTY -> {
                    EmptyStateView(
                        title = bi("Community feed is quiet", "لا توجد منشورات بعد"),
                        description = bi(
                            "Share a research question, study tip, or project update with fellow SGU scholars.",
                            "شارك سؤالاً بحثياً أو نصيحة دراسية أو تحديثاً لمشروعك مع زملائك في الجامعة."
                        ),
                        icon = Icons.Default.Forum,
                        actionLabel = bi("Create first post", "إنشاء أول منشور"),
                        onAction = {
                            appState.setSimulationMode(UiSimulationMode.NORMAL)
                            onCreatePost()
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load community", "تعذر تحميل المجتمع الأكاديمي"),
                        description = bi(
                            "Check your network connection and try again.",
                            "تحقق من اتصالك بالإنترنت ثم أعد المحاولة."
                        ),
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(CampusSpacing.screenHorizontal)
                    )
                }

                UiSimulationMode.OFFLINE -> {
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
                            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
                        )
                    }
                }

                UiSimulationMode.NORMAL -> {
                    when (selectedTab) {
                        0 -> {
                            GlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = CampusSpacing.screenHorizontal,
                                        end = CampusSpacing.screenHorizontal,
                                        bottom = CampusSpacing.sm
                                    ),
                                intensity = GlassIntensity.UltraThin,
                                shape = GlassShapes.control,
                                elevation = GlassElevation.subtle
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    CampusFilterChipRow(
                                        options = feedTopics,
                                        selectedIndex = feedTopicIndex,
                                        onSelected = { feedTopicIndex = it }
                                    )
                                    if (savedOnly) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = bi("Showing saved posts only", "عرض المنشورات المحفوظة فقط"),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            CampusTextButton(
                                                text = bi("Show all", "عرض الكل"),
                                                onClick = { savedOnly = false }
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredPosts.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(CampusSpacing.screenHorizontal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    EmptyStateView(
                                        title = if (savedOnly) {
                                            bi("No saved posts yet", "لا توجد منشورات محفوظة بعد")
                                        } else {
                                            bi("No posts in this topic", "لا توجد منشورات في هذا التصنيف")
                                        },
                                        description = if (savedOnly) {
                                            bi(
                                                "Bookmark helpful study notes or research posts to revisit them quickly.",
                                                "احفظ الملخصات والمنشورات البحثية المفيدة للرجوع إليها سريعاً."
                                            )
                                        } else {
                                            bi(
                                                "Be the first to start a discussion in this academic topic.",
                                                "كن أول من يبدأ نقاشاً في هذا الموضوع الأكاديمي."
                                            )
                                        },
                                        icon = Icons.Default.Forum,
                                        actionLabel = if (savedOnly) {
                                            bi("Browse all posts", "تصفح جميع المنشورات")
                                        } else {
                                            bi("Write a post", "كتابة منشور")
                                        },
                                        onAction = {
                                            if (savedOnly) {
                                                savedOnly = false
                                            } else {
                                                onCreatePost()
                                            }
                                        }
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
                                            onToggleLike = { appState.togglePostLike(post.id) },
                                            onToggleSave = { appState.togglePostSave(post.id) },
                                            onShare = {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar(
                                                        bi(
                                                            "Post link copied for sharing.",
                                                            "تم نسخ رابط المنشور للمشاركة.",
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

                        1 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    horizontal = CampusSpacing.screenHorizontal,
                                    vertical = CampusSpacing.xs
                                ),
                                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                            ) {
                                item(key = "groups_header") {
                                    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                        CampusSearchBar(
                                            query = groupsQuery,
                                            onQueryChange = { groupsQuery = it },
                                            placeholder = bi(
                                                "Search study groups or courses...",
                                                "ابحث عن مجموعة دراسية أو مقرر..."
                                            )
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = bi("Academic study groups", "مجموعات الدراسة الأكاديمية"),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = glass.textPrimary
                                            )
                                            CampusTextButton(
                                                text = bi("View all", "عرض الكل"),
                                                onClick = onOpenAllGroups
                                            )
                                        }
                                    }
                                }

                                if (filteredGroups.isEmpty()) {
                                    item(key = "groups_empty") {
                                        EmptyStateView(
                                            title = bi("No groups found", "لم يتم العثور على مجموعات"),
                                            description = bi(
                                                "Try searching for another course code or keyword.",
                                                "جرّب البحث بكود مقرر أو كلمة مفتاحية أخرى."
                                            ),
                                            icon = Icons.Default.Groups,
                                            actionLabel = bi("Clear search", "مسح البحث"),
                                            onAction = { groupsQuery = "" }
                                        )
                                    }
                                } else {
                                    items(items = filteredGroups, key = { it.id }) { group ->
                                        StudyGroupSummaryCard(
                                            group = group,
                                            isArabic = isArabic,
                                            onOpen = { onOpenGroup(group.id) },
                                            onJoinOrLeave = {
                                                if (group.isJoined) {
                                                    pendingLeaveGroup = group
                                                } else {
                                                    appState.toggleJoinGroup(group.id)
                                                }
                                            }
                                        )
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(CampusSpacing.lg + LocalBottomBarHeight.current)) }
                            }
                        }

                        2 -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    horizontal = CampusSpacing.screenHorizontal,
                                    vertical = CampusSpacing.xs
                                ),
                                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                            ) {
                                item(key = "clubs_header") {
                                    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                        CampusSearchBar(
                                            query = clubsQuery,
                                            onQueryChange = { clubsQuery = it },
                                            placeholder = bi(
                                                "Search student clubs or activities...",
                                                "ابحث عن الأندية أو الأنشطة الطلابية..."
                                            )
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = bi("Student clubs & societies", "الأندية والجمعيات الطلابية"),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = glass.textPrimary
                                            )
                                            CampusTextButton(
                                                text = bi("View all", "عرض الكل"),
                                                onClick = onOpenAllClubs
                                            )
                                        }
                                    }
                                }

                                if (filteredClubs.isEmpty()) {
                                    item(key = "clubs_empty") {
                                        EmptyStateView(
                                            title = bi("No clubs match your search", "لا توجد أندية مطابقة لبحثك"),
                                            description = bi(
                                                "Try searching by club name, category, or president.",
                                                "جرّب البحث باسم النادي أو التصنيف أو الرئيس."
                                            ),
                                            icon = Icons.Default.School,
                                            actionLabel = bi("Clear search", "مسح البحث"),
                                            onAction = { clubsQuery = "" }
                                        )
                                    }
                                } else {
                                    items(items = filteredClubs, key = { it.id }) { club ->
                                        UniversityClubSummaryCard(
                                            club = club,
                                            isArabic = isArabic,
                                            onOpen = { onOpenClub(club.id) },
                                            onJoinOrLeave = {
                                                if (club.isMember) {
                                                    pendingLeaveClub = club
                                                } else {
                                                    appState.toggleJoinClub(club.id)
                                                }
                                            }
                                        )
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(CampusSpacing.lg + LocalBottomBarHeight.current)) }
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    horizontal = CampusSpacing.screenHorizontal,
                                    vertical = CampusSpacing.xs
                                ),
                                verticalArrangement = Arrangement.spacedBy(CampusSpacing.listItemGap)
                            ) {
                                item(key = "people_controls") {
                                    GlassSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        intensity = GlassIntensity.UltraThin,
                                        shape = GlassShapes.card,
                                        elevation = GlassElevation.subtle
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                        ) {
                                            CampusSearchBar(
                                                query = peopleQuery,
                                                onQueryChange = { peopleQuery = it },
                                                placeholder = bi(
                                                    "Search students by name, major, or ID...",
                                                    "ابحث عن طالب بالاسم أو التخصص أو الرقم الجامعي..."
                                                )
                                            )
                                            CampusFilterChipRow(
                                                options = peopleFilters,
                                                selectedIndex = peopleFilterIndex,
                                                onSelected = { peopleFilterIndex = it }
                                            )
                                        }
                                    }
                                }

                                if (filteredPeople.isEmpty()) {
                                    item(key = "people_empty") {
                                        EmptyStateView(
                                            title = bi(
                                                "No students match \"$peopleQuery\"",
                                                "لا يوجد طلاب مطابقون لـ \"$peopleQuery\""
                                            ),
                                            description = bi(
                                                "Try another name, major, or clear filters.",
                                                "جرّب اسماً أو تخصصاً آخر أو امسح الفلاتر."
                                            ),
                                            icon = Icons.Default.PersonSearch,
                                            actionLabel = bi("Clear search", "مسح البحث"),
                                            onAction = {
                                                peopleQuery = ""
                                                peopleFilterIndex = 0
                                            }
                                        )
                                    }
                                } else {
                                    items(items = filteredPeople, key = { it.id }) { person ->
                                        StudentDirectoryRowCard(
                                            user = person,
                                            isCurrentUser = person.id == uiState.currentUser.id,
                                            isArabic = isArabic,
                                            onClick = { inspectedUser = person }
                                        )
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(CampusSpacing.lg + LocalBottomBarHeight.current)) }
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
                appState.deleteSocialPost(post.id)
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
                appState.toggleJoinGroup(group.id)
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
                appState.toggleJoinClub(club.id)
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
                val convId = appState.startNewConversation(profileUser.id, "")
                onStartChat(convId)
            },
            onDismiss = { inspectedUser = null }
        )
    }
}

@Composable
private fun SocialFrostedTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = GlassTheme.colors
    val itemShape = RoundedCornerShape(12.dp)
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        shape = GlassShapes.control,
        elevation = GlassElevation.subtle
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(itemShape)
                        .then(
                            if (isSelected) {
                                Modifier.background(CampusGradients.primary, itemShape)
                            } else {
                                Modifier
                            }
                        )
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable { onTabSelected(index) }
                        .padding(horizontal = 6.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) Color.White else glass.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AcademicPostCard(
    post: SocialPost,
    isArabic: Boolean,
    canDelete: Boolean,
    onClick: (() -> Unit)?,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onDeleteRequest: () -> Unit,
    modifier: Modifier = Modifier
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
                        contentDescription = bi("Delete post", "حذف المنشور"),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusTagChip(
                text = category,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            )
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
                    .clip(RoundedCornerShape(16.dp))
            )
        }

        if (!attachment.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, glass.borderSubtle),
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
            horizontalArrangement = Arrangement.SpaceBetween,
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

            val saveDesc = if (post.isSaved) {
                bi("Remove bookmark", "إزالة من المحفوظات", isArabic)
            } else {
                bi("Save post", "حفظ المنشور", isArabic)
            }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(GlassShapes.pill)
                    .clickable(onClick = onToggleSave)
                    .semantics {
                        contentDescription = saveDesc
                        role = Role.Button
                    },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = GlassShapes.pill,
                    color = if (post.isSaved) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                        Icon(
                            imageVector = if (post.isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = null,
                            tint = if (post.isSaved) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                glass.textSecondary
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onShare,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = bi("Share post", "مشاركة المنشور"),
                    tint = glass.textSecondary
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
                border = BorderStroke(1.dp, glass.borderSubtle),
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
    modifier: Modifier = Modifier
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
            horizontalArrangement = Arrangement.SpaceBetween,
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
    modifier: Modifier = Modifier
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

        Spacer(modifier = Modifier.height(10.dp))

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
                text = bi(club.meetingScheduleEn, club.meetingScheduleAr, isArabic),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.secondary
            )
        }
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
                text = bi(club.locationEn, club.locationAr, isArabic),
                style = MaterialTheme.typography.labelSmall,
                color = glass.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi("President: ${club.presidentEn}", "الرئيس: ${club.presidentAr}", isArabic),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = glass.textPrimary
                )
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
        id = authorId.ifBlank { "u-guest" },
        nameEn = authorNameEn,
        nameAr = authorNameAr,
        email = "community@sgu.edu.eg",
        role = authorRole,
        universityId = "SGU-CLUB",
        facultyEn = "El Saleheya El Gadida University",
        facultyAr = "جامعة الصالحية الجديدة",
        departmentEn = "Campus Community",
        departmentAr = "المجتمع الجامعي",
        avatarInitials = initials,
        bioEn = "Official campus community contributor.",
        bioAr = "مساهم رسمي في مجتمع الجامعة."
    )
}
