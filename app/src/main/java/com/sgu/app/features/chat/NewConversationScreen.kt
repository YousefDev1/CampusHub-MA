package com.sgu.app.features.chat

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguGradients
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.DepartmentContact
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.state.SguAppState

@Composable
fun NewConversationScreen(
    appState: SguAppState,
    onBack: () -> Unit,
    onConversationStarted: (String) -> Unit,
    modifier: Modifier = Modifier,
    chatViewModel: ChatViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val tabs = listOf(
        bi("Contacts", "جهات الاتصال"),
        bi("Instructors", "هيئة التدريس"),
        bi("Departments", "الأقسام")
    )

    val allContacts = remember(uiState.data.users, uiState.currentUser.id) {
        uiState.data.users.filter { it.id != uiState.currentUser.id }
    }

    val filteredContacts = remember(allContacts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allContacts else allContacts.filter { user ->
            user.nameEn.lowercase().contains(q) ||
                user.nameAr.lowercase().contains(q) ||
                user.email.lowercase().contains(q) ||
                user.departmentEn.lowercase().contains(q) ||
                user.departmentAr.lowercase().contains(q) ||
                user.facultyEn.lowercase().contains(q) ||
                user.facultyAr.lowercase().contains(q) ||
                user.role.displayNameEn.lowercase().contains(q) ||
                user.role.displayNameAr.lowercase().contains(q)
        }
    }

    val filteredInstructors = remember(allContacts, searchQuery) {
        val instructors = allContacts.filter {
            it.role == UserRole.TEACHING_ASSISTANT ||
                it.role == UserRole.STAFF_DEPT_HEAD ||
                !it.officeHoursEn.isNullOrBlank()
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) instructors else instructors.filter { user ->
            user.nameEn.lowercase().contains(q) ||
                user.nameAr.lowercase().contains(q) ||
                user.departmentEn.lowercase().contains(q) ||
                user.departmentAr.lowercase().contains(q) ||
                user.facultyEn.lowercase().contains(q) ||
                user.facultyAr.lowercase().contains(q) ||
                (user.officeHoursEn?.lowercase()?.contains(q) == true)
        }
    }

    val filteredDepartments = remember(uiState.data.departmentContacts, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) uiState.data.departmentContacts else uiState.data.departmentContacts.filter { dept ->
            dept.departmentEn.lowercase().contains(q) ||
                dept.departmentAr.lowercase().contains(q) ||
                dept.headNameEn.lowercase().contains(q) ||
                dept.headNameAr.lowercase().contains(q) ||
                dept.facultyEn.lowercase().contains(q) ||
                dept.facultyAr.lowercase().contains(q) ||
                dept.email.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("New conversation", "محادثة جديدة"),
                subtitle = bi(
                    "Choose a contact, instructor, or campus office",
                    "اختر جهة اتصال أو محاضراً أو مكتباً جامعياً"
                ),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ChatFrostedTabRow(
                tabs = tabs,
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.sm
                )
            )

            SguSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = when (selectedTab) {
                    1 -> bi("Search instructors, faculty, or office hours...", "ابحث عن محاضر أو كلية أو ساعات مكتبية...")
                    2 -> bi("Search university departments or offices...", "ابحث عن الأقسام أو الإدارات الجامعية...")
                    else -> bi("Search people by name, role, or email...", "ابحث بالاسم أو الدور أو البريد الجامعي...")
                },
                modifier = Modifier.padding(
                    start = SguSpacing.screenHorizontal,
                    end = SguSpacing.screenHorizontal,
                    bottom = SguSpacing.sm
                )
            )

            val activeError = errorMessage ?: if (uiState.isBannerError) {
                if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
            } else null
            if (!activeError.isNullOrBlank()) {
                ErrorBanner(
                    message = activeError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.xs
                    )
                )
            }

            when (selectedTab) {
                0 -> {
                    if (uiState.data.users.isEmpty() && uiState.isInitialOrRouteLoading) {
                        SkeletonCardList(
                            count = 4,
                            modifier = Modifier.padding(SguSpacing.screenHorizontal)
                        )
                    } else if (filteredContacts.isEmpty()) {
                        DirectoryNoResults(query = searchQuery, onClear = { searchQuery = "" })
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.xs
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.listItemGap)
                        ) {
                            items(items = filteredContacts, key = { it.id }) { user ->
                                ContactDirectoryCard(
                                    user = user,
                                    isArabic = isArabic,
                                    showOfficeDetails = false,
                                    onClick = {
                                        errorMessage = null
                                        chatViewModel.startNewConversation(user.id, "") { convId ->
                                            if (!convId.isNullOrBlank()) {
                                                onConversationStarted(convId)
                                            }
                                        }
                                    }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(SguSpacing.lg)) }
                        }
                    }
                }

                1 -> {
                    if (uiState.data.users.isEmpty() && uiState.isInitialOrRouteLoading) {
                        SkeletonCardList(
                            count = 4,
                            modifier = Modifier.padding(SguSpacing.screenHorizontal)
                        )
                    } else if (filteredInstructors.isEmpty()) {
                        DirectoryNoResults(query = searchQuery, onClear = { searchQuery = "" })
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.xs
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.listItemGap)
                        ) {
                            items(items = filteredInstructors, key = { it.id }) { instructor ->
                                ContactDirectoryCard(
                                    user = instructor,
                                    isArabic = isArabic,
                                    showOfficeDetails = true,
                                    onClick = {
                                        errorMessage = null
                                        chatViewModel.startNewConversation(instructor.id, "") { convId ->
                                            if (!convId.isNullOrBlank()) {
                                                onConversationStarted(convId)
                                            }
                                        }
                                    }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(SguSpacing.lg)) }
                        }
                    }
                }

                else -> {
                    if (uiState.data.departmentContacts.isEmpty() && uiState.isInitialOrRouteLoading) {
                        SkeletonCardList(
                            count = 4,
                            modifier = Modifier.padding(SguSpacing.screenHorizontal)
                        )
                    } else if (filteredDepartments.isEmpty()) {
                        DirectoryNoResults(query = searchQuery, onClear = { searchQuery = "" })
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = SguSpacing.screenHorizontal,
                                vertical = SguSpacing.xs
                            ),
                            verticalArrangement = Arrangement.spacedBy(SguSpacing.listItemGap)
                        ) {
                            items(items = filteredDepartments, key = { it.id }) { dept ->
                                DepartmentDirectoryChatCard(
                                    department = dept,
                                    isArabic = isArabic,
                                    onStartChat = {
                                        val matchedUser = uiState.data.users.firstOrNull {
                                            it.nameEn.equals(dept.headNameEn, ignoreCase = true) ||
                                                (dept.email.isNotBlank() && it.email.equals(dept.email, ignoreCase = true))
                                        }
                                        if (matchedUser == null) {
                                            errorMessage = bi(
                                                "No direct messaging account is linked to this department.",
                                                "لا يوجد حساب مراسلة مباشر مرتبط بهذا القسم حالياً.",
                                                isArabic
                                            )
                                        } else {
                                            errorMessage = null
                                            chatViewModel.startNewConversation(matchedUser.id, "") { convId ->
                                                if (!convId.isNullOrBlank()) {
                                                    onConversationStarted(convId)
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                            item { Spacer(modifier = Modifier.height(SguSpacing.lg)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatFrostedTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaceColors = SguSurfaceTheme.colors
    val itemShape = RectangleShape
    SguSurface(
        modifier = modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        shape = SguSurfaceShapes.control,
        elevation = SguSurfaceElevation.subtle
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
                                Modifier.background(SguGradients.primary, itemShape)
                            } else {
                                Modifier
                            }
                        )
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable { onTabSelected(index) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) Color.White else surfaceColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ContactDirectoryCard(
    user: User,
    isArabic: Boolean,
    showOfficeDetails: Boolean,
    onClick: () -> Unit
) {
    SguSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
        ) {
            SguAvatar(
                initials = user.avatarInitials,
                size = 46.dp,
                isOnline = false
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = user.displayName(isArabic),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SguTagChip(text = user.role.displayName(isArabic))
                    Text(
                        text = user.displayDepartment(isArabic),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = user.displayFaculty(isArabic),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (showOfficeDetails) {
                    val officeHours = if (isArabic) user.officeHoursAr else user.officeHoursEn
                    val officeLocation = if (isArabic) user.officeLocationAr else user.officeLocationEn
                    if (!officeHours.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = SguSurfaceTheme.colors.iconAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = officeHours,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (!officeLocation.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = officeLocation,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = bi(
                    "Message ${user.nameEn}",
                    "مراسلة ${user.nameAr}",
                    isArabic
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DepartmentDirectoryChatCard(
    department: DepartmentContact,
    isArabic: Boolean,
    onStartChat: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalance,
                    contentDescription = null,
                    tint = surfaceColors.iconAccent
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = bi(department.departmentEn, department.departmentAr, isArabic),
                        style = MaterialTheme.typography.titleMedium,
                        color = surfaceColors.textPrimary
                    )
                    Text(
                        text = bi(department.facultyEn, department.facultyAr, isArabic),
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary
                    )
                }
            }

            SguTagChip(
                text = bi(
                    "Contact: ${department.headNameEn}",
                    "المسؤول: ${department.headNameAr}",
                    isArabic
                )
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = surfaceColors.iconAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = bi(department.officeHoursEn, department.officeHoursAr, isArabic),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = surfaceColors.iconAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = bi(department.officeLocationEn, department.officeLocationAr, isArabic),
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Email,
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = department.email,
                        style = MaterialTheme.typography.labelSmall,
                        color = surfaceColors.textSecondary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = department.phone,
                        style = MaterialTheme.typography.labelSmall,
                        color = surfaceColors.textSecondary
                    )
                }
            }

            SguActionButton(
                text = bi("Message office", "مراسلة القسم"),
                onClick = onStartChat,
                prominent = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DirectoryNoResults(
    query: String,
    onClear: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(SguSpacing.screenHorizontal),
        contentAlignment = Alignment.Center
    ) {
        EmptyStateView(
            title = if (query.isNotBlank()) {
                bi("No matches for \"$query\"", "لا توجد نتائج لـ \"$query\"")
            } else {
                bi("No directory entries", "لا توجد جهات اتصال")
            },
            description = bi(
                "Try another name, department, or switch directory tabs.",
                "جرّب اسماً أو قسماً آخر أو انتقل إلى تبويب آخر."
            ),
            icon = Icons.Default.PersonSearch,
            actionLabel = if (query.isNotBlank()) bi("Clear search", "مسح البحث") else null,
            onAction = if (query.isNotBlank()) onClear else null
        )
    }
}
