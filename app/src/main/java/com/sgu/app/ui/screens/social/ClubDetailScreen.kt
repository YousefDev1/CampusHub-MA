package com.sgu.app.ui.screens.social

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.ChatViewModel
import com.sgu.app.feature.communication.CommunityViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.AcademicPulseCard
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.cards.CampusFrostedCircleBadge
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.launch

@Composable
fun ClubDetailScreen(
    clubId: String,
    appState: CampusAppState,
    onBack: () -> Unit,
    onStartChat: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    communicationViewModel: CommunityViewModel = viewModel(),
    chatViewModel: ChatViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val extended = CampusTheme.extendedColors
    val glass = GlassTheme.colors
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val club = uiState.data.universityClubs.firstOrNull { it.id == clubId }
    var showLeaveDialog by remember { mutableStateOf(false) }

    if (club == null) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("University club", "النادي الطلابي"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "رجوع")
                )
            }
        ) { innerPadding ->
            EmptyStateView(
                title = bi("Club unavailable", "النادي غير متاح"),
                description = bi(
                    "This club record could not be found.",
                    "تعذر العثور على بيانات هذا النادي."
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

    val presidentUser = remember(uiState.data.users, club.presidentEn) {
        uiState.data.users.firstOrNull { it.nameEn.equals(club.presidentEn, ignoreCase = true) }
    }
    val presidentInitials = remember(club.presidentEn) {
        club.presidentEn.split(" ")
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .take(2)
            .joinToString("")
            .ifBlank { "PR" }
    }
    val meshStyle = clubMeshStyleForCategory(club.categoryEn)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CampusTopBar(
                title = bi(club.nameEn, club.nameAr, isArabic),
                subtitle = bi(club.categoryEn, club.categoryAr, isArabic),
                onBack = onBack,
                backContentDescription = bi("Go back", "رجوع")
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.card,
                    elevation = GlassElevation.floating
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (club.isMember) {
                            GlassButton(
                                text = bi("Leave club", "مغادرة النادي"),
                                onClick = { showLeaveDialog = true },
                                prominent = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            GlassButton(
                                text = bi("Join club", "الانضمام للنادي"),
                                prominent = true,
                                onClick = {
                                    communicationViewModel.toggleJoinClub(club.id)
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            bi(
                                                "Welcome to ${club.nameEn}!",
                                                "مرحباً بك في ${club.nameAr}!",
                                                isArabic
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(CampusSpacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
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
                            icon = Icons.Default.School,
                            size = 42.dp,
                            iconSize = 22.dp,
                            tint = Color.White
                        )
                        Column {
                            Text(
                                text = bi(club.categoryEn, club.categoryAr, isArabic),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = bi("SGU student society", "نشاط طلابي بجامعة SGU"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFE2E8F0)
                            )
                        }
                    }

                    Surface(
                        shape = GlassShapes.pill,
                        color = if (club.isMember) {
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
                            if (club.isMember) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = extended.onSuccessContainer,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = if (club.isMember) {
                                    bi("Active member", "عضو نشط")
                                } else {
                                    bi("Open", "مفتوح")
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (club.isMember) {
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
                    text = bi(club.nameEn, club.nameAr, isArabic),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = bi(club.descriptionEn, club.descriptionAr, isArabic),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE2E8F0)
                )

                Spacer(modifier = Modifier.height(12.dp))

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
                        text = bi("${club.membersCount} registered members", "${club.membersCount} عضو مسجل"),
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = Color.White
                    )
                }
            }

            val upcoming = if (isArabic) club.upcomingActivityAr else club.upcomingActivityEn
            if (!upcoming.isNullOrBlank()) {
                AcademicPulseCard(
                    badgeText = bi("Upcoming club session", "النشاط القادم للنادي"),
                    title = upcoming,
                    subtitle = "${bi(club.meetingScheduleEn, club.meetingScheduleAr, isArabic)} · ${bi(club.locationEn, club.locationAr, isArabic)}",
                    timeWindow = bi(
                        uiState.data.currentTermLabel.ifBlank { "Scheduled" },
                        uiState.data.currentTermLabel.ifBlank { "مجدول" }
                    )
                )
            }

            val clubSched = bi(club.meetingScheduleEn, club.meetingScheduleAr, isArabic).trim()
            val clubLoc = bi(club.locationEn, club.locationAr, isArabic).trim()
            if (clubSched.isNotBlank() || clubLoc.isNotBlank()) {
            GlassContainer(
                title = bi("Meeting schedule & venue", "مواعيد الاجتماعات والمقر")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Column {
                            Text(
                                text = bi("Weekly schedule", "الموعد الأسبوعي"),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
                            )
                            Text(
                                text = bi(club.meetingScheduleEn, club.meetingScheduleAr, isArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = bi("Campus location", "الموقع داخل الحرم"),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
                            )
                            Text(
                                text = bi(club.locationEn, club.locationAr, isArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                        }
                    }
                }
            }

            }

            val clubPres = bi(club.presidentEn, club.presidentAr, isArabic).trim()
            if (clubPres.isNotBlank()) {
            GlassContainer(
                title = bi("Club leadership", "قيادة النادي")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CampusAvatar(
                        initials = presidentUser?.avatarInitials ?: presidentInitials,
                        size = 44.dp,
                        isOnline = presidentUser?.isActive == true
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(club.presidentEn, club.presidentAr, isArabic),
                            style = MaterialTheme.typography.titleSmall,
                            color = glass.textPrimary
                        )
                        Text(
                            text = bi("Club president", "رئيس النادي"),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                    if (onStartChat != null && presidentUser != null && presidentUser.id != uiState.currentUser.id) {
                        GlassButton(
                            text = bi("Message", "مراسلة"),
                            prominent = false,
                            onClick = {
                                chatViewModel.startNewConversation(presidentUser.id, "") { convId ->
                                    if (!convId.isNullOrBlank()) {
                                        onStartChat(convId)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            }

            Spacer(modifier = Modifier.height(CampusSpacing.md))
        }
    }

    if (showLeaveDialog) {
        CampusConfirmationDialog(
            title = bi("Leave club?", "مغادرة النادي؟"),
            message = bi(
                "Your membership in ${club.nameEn} will end, and you can rejoin anytime.",
                "ستنتهي عضويتك في ${club.nameAr} ويمكنك العودة في أي وقت."
            ),
            confirmLabel = bi("Leave club", "مغادرة النادي"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                communicationViewModel.toggleJoinClub(club.id)
                showLeaveDialog = false
            },
            onDismiss = { showLeaveDialog = false }
        )
    }
}
