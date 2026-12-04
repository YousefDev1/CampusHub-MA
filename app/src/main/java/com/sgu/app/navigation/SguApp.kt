package com.sgu.app.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.ChatViewModel

import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.RequestStatus
import com.sgu.app.model.TicketStatus
import com.sgu.app.model.UserRole
import com.sgu.app.notifications.SguNotificationDeepLinkRouter
import com.sgu.app.notifications.SguPushTokenManager
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.navigation.CampusNavItem
import com.sgu.app.ui.components.glass.GlassNavigationBar
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.components.feedback.CampusPullToRefreshBox
import com.sgu.app.ui.components.feedback.LoadingStateView
import com.sgu.app.ui.components.feedback.OfflineStateView
import com.sgu.app.ui.components.feedback.PermissionDeniedView
import com.sgu.app.ui.screens.academic.AssignmentDetailScreen
import com.sgu.app.ui.screens.academic.CourseAssignmentsScreen
import com.sgu.app.ui.screens.academic.CourseDetailScreen
import com.sgu.app.ui.screens.academic.CourseGradesDetailScreen
import com.sgu.app.ui.screens.academic.CourseMaterialsScreen
import com.sgu.app.ui.screens.academic.CourseRegistrationScreen
import com.sgu.app.ui.screens.academic.CoursesListScreen
import com.sgu.app.ui.screens.academic.GpaCalculatorScreen
import com.sgu.app.ui.screens.academic.GradesOverviewScreen
import com.sgu.app.ui.screens.academic.InstructorFeedbackScreen
import com.sgu.app.ui.screens.announcements.AnnouncementDetailScreen
import com.sgu.app.ui.screens.announcements.AnnouncementsFeedScreen
import com.sgu.app.ui.screens.announcements.CreateEditAnnouncementScreen
import com.sgu.app.ui.screens.auth.AcademicProfileScreen
import com.sgu.app.ui.screens.auth.PersonalDossierScreen
import com.sgu.app.ui.screens.auth.AccountPendingScreen
import com.sgu.app.ui.screens.auth.AccountSettingsScreen
import com.sgu.app.ui.screens.auth.ActiveSessionsScreen
import com.sgu.app.ui.screens.auth.EditProfileScreen
import com.sgu.app.ui.screens.auth.ForgotPasswordScreen
import com.sgu.app.ui.screens.auth.HelpAboutScreen
import com.sgu.app.ui.screens.auth.LanguageAppearanceScreen
import com.sgu.app.ui.screens.auth.OtpVerificationScreen
import com.sgu.app.ui.screens.auth.PrivacySettingsScreen
import com.sgu.app.ui.screens.auth.ProfileScreen
import com.sgu.app.ui.screens.auth.RegisterScreen
import com.sgu.app.ui.screens.auth.ResetPasswordScreen
import com.sgu.app.ui.screens.auth.RoleSelectionScreen
import com.sgu.app.ui.screens.auth.SecuritySettingsScreen
import com.sgu.app.ui.screens.auth.SplashScreen
import com.sgu.app.ui.screens.auth.WelcomeLoginScreen
import com.sgu.app.ui.screens.chat.ChatListScreen
import com.sgu.app.ui.screens.chat.ChatRoomScreen
import com.sgu.app.ui.screens.chat.NewConversationScreen
import com.sgu.app.ui.screens.chat.SharedMediaScreen
import com.sgu.app.ui.screens.events.EventCheckInScreen
import com.sgu.app.ui.screens.events.EventDetailScreen
import com.sgu.app.ui.screens.events.EventFeedbackScreen
import com.sgu.app.ui.screens.events.EventTicketScreen
import com.sgu.app.ui.screens.events.EventsListScreen
import com.sgu.app.ui.screens.library.BookDetailScreen
import com.sgu.app.ui.screens.library.LibraryCatalogScreen
import com.sgu.app.ui.screens.library.MyBorrowedBooksScreen
import com.sgu.app.ui.screens.notifications.NotificationPreferencesScreen
import com.sgu.app.ui.screens.notifications.NotificationsCenterScreen
import com.sgu.app.ui.screens.services.ComplaintsListScreen
import com.sgu.app.ui.screens.services.DepartmentDirectoryScreen
import com.sgu.app.ui.screens.services.MyRequestsScreen
import com.sgu.app.ui.screens.services.RequestDetailScreen
import com.sgu.app.ui.screens.services.ServiceCatalogScreen
import com.sgu.app.ui.screens.services.ServiceDetailScreen
import com.sgu.app.ui.screens.services.StaffRequestReviewScreen
import com.sgu.app.ui.screens.services.SubmitComplaintScreen
import com.sgu.app.ui.screens.services.SubmitServiceRequestScreen
import com.sgu.app.ui.screens.social.CommunityFeedScreen
import com.sgu.app.ui.screens.social.CreatePostScreen
import com.sgu.app.ui.screens.social.PostDetailScreen
import com.sgu.app.ui.screens.student.GlobalSearchScreen
import com.sgu.app.ui.screens.student.ServicesHubScreen
import com.sgu.app.ui.screens.roles.RoleCrudWorkspaceScreen
import com.sgu.app.ui.screens.roles.RoleDashboardScreen
import com.sgu.app.ui.screens.student.StudentDashboardScreen
import com.sgu.app.ui.screens.support.CreateTicketScreen
import com.sgu.app.ui.screens.support.FaqListScreen
import com.sgu.app.ui.screens.support.SupportHomeScreen
import com.sgu.app.ui.screens.support.SupportTicketsScreen
import com.sgu.app.ui.screens.support.TicketDetailScreen
import com.sgu.app.ui.screens.timetable.AttendanceOverviewScreen
import com.sgu.app.ui.screens.timetable.ExamDetailScreen
import com.sgu.app.ui.screens.timetable.ExamNotificationsScreen
import com.sgu.app.ui.screens.timetable.RoomDetailScreen
import com.sgu.app.ui.screens.timetable.RoomDirectoryScreen
import com.sgu.app.ui.screens.timetable.ScheduleTab
import com.sgu.app.ui.screens.timetable.TimetableScreen
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.LocalChromeAny
import com.sgu.app.ui.theme.LocalResponsiveMetrics
import com.sgu.app.ui.theme.ProvideResponsiveMetrics
import com.sgu.app.ui.theme.responsiveContainerWidth
import com.sgu.app.ui.theme.responsiveNavBarWidth
import com.sgu.app.ui.theme.DarkBackground
import com.sgu.app.ui.theme.SkyIceBackground
import com.sgu.app.ui.theme.bi

private tailrec fun Context.findComponentActivity(): ComponentActivity? = when (this) {
    is ComponentActivity -> this
    is ContextWrapper -> baseContext.findComponentActivity()
    else -> null
}

/**
 * Root interactive SGU application shell wiring Modules A–P,
 * role-based bottom navigation, system Back handling, RBAC guards, and snackbar feedback.
 */
@Composable
fun SguApp(
    appState: CampusAppState = viewModel(),
    skipSplash: Boolean = false,
    isVisible: Boolean = true
) {
    val uiState by appState.uiState.collectAsState()
    val communicationViewModel: ChatViewModel = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(skipSplash) {
        if (skipSplash && appState.uiState.value.currentRoute == CampusRoute.Splash) {
            appState.completeOnboarding()
        }
    }

    val activeRoute = when {
        uiState.isRestoringSession -> CampusRoute.Splash
        skipSplash && uiState.currentRoute == CampusRoute.Splash && !uiState.isAuthenticated ->
            CampusRoute.Welcome
        !uiState.isAuthenticated && !CampusRbac.isAuthRoute(uiState.currentRoute) ->
            CampusRoute.Welcome
        else -> uiState.currentRoute
    }

    CampusTheme(
        darkTheme = uiState.isDarkTheme,
        isArabic = uiState.isArabic
    ) {
        // ── System bars & edge-to-edge sync ──────────────────────────────────
        // Only apply window styling once SguApp is visible (after the native splash finishes)
        // so the video canvas stays untouched during launch.
        val view = LocalView.current
        val isDark = uiState.isDarkTheme
        val usesDarkTopHeader = activeRoute == CampusRoute.Welcome ||
            activeRoute == CampusRoute.Login ||
            activeRoute == CampusRoute.UniversityIdLogin
        val lightStatusBarIcons = !isDark && !usesDarkTopHeader
        val isPostLoginRoute = !CampusRbac.isAuthRoute(activeRoute)
        val backgroundArgb = (
            if (isDark) DarkBackground else if (isPostLoginRoute) SkyIceBackground else MaterialTheme.colorScheme.background
        ).toArgb()
        if (!view.isInEditMode && isVisible) {
            DisposableEffect(isDark, lightStatusBarIcons, backgroundArgb) {
                val activity = view.context.findComponentActivity()
                val window = activity?.window
                if (activity != null && window != null) {
                    val transparent = android.graphics.Color.TRANSPARENT
                    val statusStyle = if (lightStatusBarIcons) {
                        SystemBarStyle.light(transparent, transparent)
                    } else {
                        SystemBarStyle.dark(transparent)
                    }
                    val navStyle = if (isDark) {
                        SystemBarStyle.dark(transparent)
                    } else {
                        SystemBarStyle.light(transparent, transparent)
                    }
                    activity.enableEdgeToEdge(
                        statusBarStyle = statusStyle,
                        navigationBarStyle = navStyle
                    )
                    window.setBackgroundDrawable(ColorDrawable(backgroundArgb))
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = lightStatusBarIcons
                        isAppearanceLightNavigationBars = !isDark
                    }
                }
                onDispose {}
            }
        }

        val bannerMessage = if (uiState.isArabic) {
            uiState.lastBannerMessageAr ?: uiState.lastBannerMessageEn
        } else {
            uiState.lastBannerMessageEn ?: uiState.lastBannerMessageAr
        }

        val pendingDeepLink by SguNotificationDeepLinkRouter.pendingRoute.collectAsState()
        LaunchedEffect(pendingDeepLink, uiState.isAuthenticated) {
            if (uiState.isAuthenticated && pendingDeepLink != null) {
                val target = SguNotificationDeepLinkRouter.consumePendingRoute() ?: return@LaunchedEffect
                appState.navigateTo(target)
                if (target is CampusRoute.ChatRoom) {
                    communicationViewModel.loadConversationMessages(target.conversationId)
                }
            }
        }

        val appContext = androidx.compose.ui.platform.LocalContext.current
        LaunchedEffect(uiState.isAuthenticated, uiState.currentUser.id) {
            if (uiState.isAuthenticated) {
                SguPushTokenManager.fetchFcmToken(appContext) { token, deviceUuid, deviceName ->
                    appState.registerPushToken(token, deviceUuid, deviceName)
                }
            }
        }

        LaunchedEffect(bannerMessage, activeRoute) {
            if (!bannerMessage.isNullOrBlank() && activeRoute != CampusRoute.Welcome) {
                snackbarHostState.showSnackbar(
                    message = bannerMessage,
                    duration = SnackbarDuration.Short
                )
                appState.clearBannerMessage()
            }
        }

        BackHandler(
            enabled = uiState.permissionDeniedRoute != null || uiState.backStack.size > 1
        ) {
            if (uiState.permissionDeniedRoute != null) {
                appState.clearPermissionDenied()
            } else {
                appState.navigateBack()
            }
        }

        val role = uiState.currentUser.role
        val tabs = remember(role) { bottomNavTabsForRole(role) }
        val selectedTabIndex = remember(tabs, activeRoute) {
            tabs.indexOfFirst { it.route == activeRoute }
        }
        val showBottomBar = uiState.isAuthenticated &&
            uiState.permissionDeniedRoute == null &&
            !CampusRbac.isAuthRoute(activeRoute) &&
            selectedTabIndex >= 0

        val backdropVariant = when {
            CampusRbac.isAuthRoute(activeRoute) -> GlassBackdropVariant.Auth
            activeRoute == CampusRoute.Profile ||
                activeRoute == CampusRoute.EditProfile ||
                activeRoute == CampusRoute.AcademicProfile ||
                activeRoute == CampusRoute.PersonalDossier ||
                activeRoute == CampusRoute.AccountSettings ||
                activeRoute == CampusRoute.SecuritySettings ||
                activeRoute == CampusRoute.LanguageAppearance ||
                activeRoute == CampusRoute.PrivacySettings ||
                activeRoute == CampusRoute.ActiveSessions ||
                activeRoute == CampusRoute.HelpAbout -> GlassBackdropVariant.Profile
            activeRoute == CampusRoute.StudentHome ||
                activeRoute == CampusRoute.InstructorHome ||
                activeRoute == CampusRoute.AdminHome ||
                activeRoute == CampusRoute.AdminDashboard ||
                activeRoute == CampusRoute.StaffHome -> GlassBackdropVariant.Dashboard
            else -> GlassBackdropVariant.Default
        }

        val chromeAny = remember { Any() }
        val bottomBarHeight = if (showBottomBar) 96.dp else 0.dp

        ProvideResponsiveMetrics {
            val responsiveMetrics = LocalResponsiveMetrics.current
            CompositionLocalProvider(
                LocalChromeAny provides chromeAny,
                LocalBottomBarHeight provides bottomBarHeight
            ) {
                GradientBackground(
                    modifier = Modifier.fillMaxSize(),
                    variant = backdropVariant
                ) {
                    val haptic = LocalHapticFeedback.current
                    val density = LocalDensity.current
                    val coroutineScope = rememberCoroutineScope()
                    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
                    val safeTabIndex = selectedTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                    val tabScrollSpec = remember {
                        spring<Float>(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = 750f
                        )
                    }

                    key(role, tabs.size) {
                        val pagerState = rememberPagerState(
                            initialPage = safeTabIndex,
                            pageCount = { tabs.size.coerceAtLeast(1) }
                        )
                        val latestActiveRoute by rememberUpdatedState(activeRoute)
                        val latestShowBottomBar by rememberUpdatedState(showBottomBar)

                        LaunchedEffect(selectedTabIndex, showBottomBar) {
                            if (showBottomBar &&
                                selectedTabIndex in tabs.indices &&
                                pagerState.targetPage != selectedTabIndex &&
                                !pagerState.isScrollInProgress
                            ) {
                                pagerState.animateScrollToPage(selectedTabIndex, animationSpec = tabScrollSpec)
                            }
                        }

                        LaunchedEffect(pagerState, tabs) {
                            snapshotFlow { pagerState.settledPage }
                                .distinctUntilChanged()
                                .collect { page ->
                                    if (!latestShowBottomBar) return@collect
                                    val target = tabs.getOrNull(page)?.route ?: return@collect
                                    if (target != latestActiveRoute) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        appState.selectBottomTab(target)
                                    }
                                }
                        }

                        val isBlocked = !CampusRbac.canAccessRoute(role, activeRoute) ||
                            uiState.permissionDeniedRoute != null
                        val isGlobalLoading = isPostLoginRoute &&
                            uiState.isLoading &&
                            uiState.data.courses.isEmpty() &&
                            uiState.data.announcements.isEmpty() &&
                            uiState.data.conversations.isEmpty() &&
                            uiState.data.users.isEmpty()
                        val isGlobalOffline = isPostLoginRoute &&
                            uiState.isOffline &&
                            uiState.data.courses.isEmpty() &&
                            uiState.data.announcements.isEmpty() &&
                            uiState.data.campusEvents.isEmpty() &&
                            uiState.data.analyticsSummary == null &&
                            uiState.data.users.isEmpty() &&
                            uiState.data.adminRequests.isEmpty() &&
                            uiState.data.supportTickets.isEmpty()

                        val edgeSwipeBackEnabled = !showBottomBar &&
                            isPostLoginRoute &&
                            uiState.backStack.size > 1 &&
                            !isBlocked
                        val edgeSwipeModifier = if (edgeSwipeBackEnabled) {
                            Modifier.pointerInput(activeRoute, isRtl) {
                                val edgeWidthPx = with(density) { 48.dp.toPx() }
                                val triggerDistancePx = with(density) { 84.dp.toPx() }
                                var armed = false
                                var totalDx = 0f
                                var totalDy = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        armed = if (isRtl) {
                                            offset.x >= size.width - edgeWidthPx
                                        } else {
                                            offset.x <= edgeWidthPx
                                        }
                                        totalDx = 0f
                                        totalDy = 0f
                                    },
                                    onDragEnd = {
                                        if (armed) {
                                            val validDirection = if (isRtl) {
                                                totalDx < -triggerDistancePx
                                            } else {
                                                totalDx > triggerDistancePx
                                            }
                                            if (validDirection && abs(totalDx) > abs(totalDy) * 1.4f) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                appState.navigateBack()
                                            }
                                        }
                                        armed = false
                                    },
                                    onDragCancel = { armed = false },
                                    onHorizontalDrag = { change, dragAmount ->
                                        if (armed) {
                                            totalDx += dragAmount
                                            totalDy += (change.position.y - change.previousPosition.y)
                                        }
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            // Full-screen content flows smoothly behind the floating glass bottom bar;
                            // centered adaptive max-width on Medium/Expanded tablets, 100% native full-bleed on phones.
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .responsiveContainerWidth(responsiveMetrics, isAuth = !isPostLoginRoute)
                                        .then(edgeSwipeModifier)
                                ) {
                                    when {
                                        isBlocked -> {
                                            PermissionDeniedView(
                                                title = bi("Access restricted", "الوصول مقيد"),
                                                description = bi(
                                                    "Your current role (${role.displayNameEn}) does not have permission to open this area.",
                                                    "دورك الحالي (${role.displayNameAr}) لا يملك صلاحية فتح هذا القسم."
                                                ),
                                                actionLabel = bi("Return to dashboard", "العودة للوحة الرئيسية"),
                                                onAction = {
                                                    appState.clearPermissionDenied()
                                                    if (uiState.isAuthenticated) {
                                                        appState.selectBottomTab(homeRouteForRole(role))
                                                    } else {
                                                        appState.navigateTo(CampusRoute.Welcome)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .statusBarsPadding()
                                            )
                                        }
                                        isGlobalLoading -> {
                                            LoadingStateView(
                                                message = bi("Loading your SGU workspace...", "جارٍ تحميل بيانات حسابك..."),
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .statusBarsPadding()
                                            )
                                        }
                                        isGlobalOffline -> {
                                            OfflineStateView(
                                                onRetry = { appState.refreshCurrentScreen() },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .statusBarsPadding()
                                            )
                                        }
                                        showBottomBar && tabs.isNotEmpty() -> {
                                            HorizontalPager(
                                                state = pagerState,
                                                beyondViewportPageCount = (tabs.size - 1).coerceIn(1, 4),
                                                modifier = Modifier.fillMaxSize()
                                            ) { page ->
                                                val pageRoute = tabs.getOrNull(page)?.route ?: activeRoute
                                                CampusPullToRefreshBox(
                                                    isRefreshing = uiState.isManualRefreshing,
                                                    onRefresh = { appState.refreshCurrentScreen() },
                                                    modifier = Modifier.fillMaxSize()
                                                ) {
                                                    SguRouteContent(
                                                        route = pageRoute,
                                                        uiState = uiState,
                                                        appState = appState
                                                    )
                                                }
                                            }
                                        }
                                        else -> {
                                            Crossfade(
                                                targetState = activeRoute,
                                                animationSpec = tween(durationMillis = 110),
                                                label = "sguRouteCrossfade"
                                            ) { targetRoute ->
                                                if (isPostLoginRoute && targetRoute !is CampusRoute.ChatRoom) {
                                                    CampusPullToRefreshBox(
                                                        isRefreshing = uiState.isManualRefreshing,
                                                        onRefresh = { appState.refreshCurrentScreen() },
                                                        modifier = Modifier.fillMaxSize()
                                                    ) {
                                                        SguRouteContent(
                                                            route = targetRoute,
                                                            uiState = uiState,
                                                            appState = appState
                                                        )
                                                    }
                                                } else {
                                                    SguRouteContent(
                                                        route = targetRoute,
                                                        uiState = uiState,
                                                        appState = appState
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }


                            AnimatedVisibility(
                                visible = uiState.isOffline,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                                    .padding(top = 8.dp)
                            ) {
                                Surface(
                                    shape = RectangleShape,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    shadowElevation = 4.dp
                                ) {
                                    Text(
                                        text = bi("Offline mode • Showing cached data", "وضع عدم الاتصال • عرض البيانات المحفوظة"),
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(bottom = if (showBottomBar) 98.dp else 8.dp)
                            ) { data ->
                                val container = if (uiState.isBannerError) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseSurface
                                }
                                val contentColor = if (uiState.isBannerError) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.inverseOnSurface
                                }
                                Snackbar(
                                    snackbarData = data,
                                    containerColor = container,
                                    contentColor = contentColor
                                )
                            }

                            if (showBottomBar) {
                                val maxPageIndex = (tabs.size - 1).coerceAtLeast(0).toFloat()
                                val continuousOffset = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                    .coerceIn(0f, maxPageIndex)
                                GlassNavigationBar(
                                    items = tabs.map { tab ->
                                        CampusNavItem(
                                            label = tab.label(uiState.isArabic),
                                            icon = tab.unselectedIcon,
                                            selectedIcon = tab.selectedIcon,
                                            badgeCount = if (tab.showBadge) {
                                                badgeCountForTab(tab.route, uiState)
                                            } else {
                                                0
                                            }
                                        )
                                    },
                                    selectedIndex = if (pagerState.isScrollInProgress) {
                                        pagerState.targetPage.coerceIn(0, tabs.lastIndex)
                                    } else {
                                        selectedTabIndex
                                    },
                                    pagerOffset = continuousOffset,
                                    onItemSelected = { index ->
                                        tabs.getOrNull(index)?.let { tab ->
                                            appState.selectBottomTab(tab.route)
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(index, animationSpec = tabScrollSpec)
                                            }
                                        }
                                    },
                                    modifier = Modifier.align(Alignment.BottomCenter).responsiveNavBarWidth(responsiveMetrics)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun badgeCountForTab(route: CampusRoute, uiState: CampusUiState): Int = when (route) {
    CampusRoute.NotificationsCenter -> uiState.unreadNotificationsCount
    CampusRoute.ChatList -> uiState.unreadMessagesCount
    CampusRoute.MyRequests -> uiState.data.adminRequests.count {
        it.status == RequestStatus.PENDING ||
            it.status == RequestStatus.IN_REVIEW ||
            it.status == RequestStatus.INFO_REQUESTED
    }
    CampusRoute.SupportTickets -> uiState.data.supportTickets.count {
        it.status == TicketStatus.OPEN || it.status == TicketStatus.IN_PROGRESS
    }
    else -> 0
}

@Composable
private fun SguRouteContent(
    route: CampusRoute,
    uiState: CampusUiState,
    appState: CampusAppState
) {
    val communicationViewModel: ChatViewModel = viewModel()
    val role = uiState.currentUser.role

    when (route) {
        // --------------------------------------------------------------------
        // Module A – Onboarding & Authentication
        // --------------------------------------------------------------------
        CampusRoute.Splash -> SplashScreen(appState = appState)
        CampusRoute.Onboarding,
        CampusRoute.Welcome,
        CampusRoute.Login -> WelcomeLoginScreen(
            appState = appState,
            initialUseUniversityId = false,
            onNavigateToRegister = { appState.navigateTo(CampusRoute.Register) },
            onNavigateToForgotPassword = { appState.navigateTo(CampusRoute.ForgotPassword) },
            onNavigateToRoleSelection = { appState.navigateTo(CampusRoute.RoleSelection) },
            onNavigateToAccountPending = { appState.navigateTo(CampusRoute.AccountPending) }
        )
        CampusRoute.UniversityIdLogin -> WelcomeLoginScreen(
            appState = appState,
            initialUseUniversityId = true,
            onNavigateToRegister = { appState.navigateTo(CampusRoute.Register) },
            onNavigateToForgotPassword = { appState.navigateTo(CampusRoute.ForgotPassword) },
            onNavigateToRoleSelection = { appState.navigateTo(CampusRoute.RoleSelection) },
            onNavigateToAccountPending = { appState.navigateTo(CampusRoute.AccountPending) }
        )
        CampusRoute.Register -> RegisterScreen(appState = appState)
        CampusRoute.ForgotPassword -> ForgotPasswordScreen(appState = appState)
        CampusRoute.OtpVerification -> OtpVerificationScreen(appState = appState)
        CampusRoute.ResetPassword -> ResetPasswordScreen(appState = appState)
        CampusRoute.RoleSelection -> RoleSelectionScreen(appState = appState)
        CampusRoute.AccountPending -> AccountPendingScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module B – Role Home Dashboards & Global Entry Points
        // --------------------------------------------------------------------
        CampusRoute.StudentHome -> StudentDashboardScreen(uiState = uiState, appState = appState)
        CampusRoute.InstructorHome,
        CampusRoute.AdminHome,
        CampusRoute.AdminDashboard,
        CampusRoute.StaffHome -> if (role == UserRole.STUDENT) {
            StudentDashboardScreen(uiState = uiState, appState = appState)
        } else {
            RoleDashboardScreen(appState = appState, uiState = uiState)
        }
        CampusRoute.RoleManage -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState)
        CampusRoute.GlobalSearch -> GlobalSearchScreen(uiState = uiState, appState = appState)
        CampusRoute.ServicesHub -> ServicesHubScreen(uiState = uiState, appState = appState)

        // --------------------------------------------------------------------
        // Module C – Profile, Settings & Security
        // --------------------------------------------------------------------
        CampusRoute.Profile -> ProfileScreen(appState = appState)
        CampusRoute.EditProfile -> EditProfileScreen(appState = appState)
        CampusRoute.AcademicProfile -> AcademicProfileScreen(appState = appState)
        CampusRoute.PersonalDossier -> PersonalDossierScreen(appState = appState)
        CampusRoute.AccountSettings -> AccountSettingsScreen(appState = appState)
        CampusRoute.NotificationSettings -> NotificationPreferencesScreen(appState = appState)
        CampusRoute.PrivacySettings -> PrivacySettingsScreen(appState = appState)
        CampusRoute.SecuritySettings -> SecuritySettingsScreen(appState = appState)
        CampusRoute.ActiveSessions -> ActiveSessionsScreen(appState = appState)
        CampusRoute.LanguageAppearance -> LanguageAppearanceScreen(appState = appState)
        CampusRoute.HelpAbout -> HelpAboutScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module D – Courses, Assignments & Attendance
        // --------------------------------------------------------------------
        CampusRoute.CoursesList -> CoursesListScreen(uiState = uiState, appState = appState)
        is CampusRoute.CourseDetail -> CourseDetailScreen(
            courseId = route.courseId,
            uiState = uiState,
            appState = appState
        )
        is CampusRoute.CourseMaterials -> CourseMaterialsScreen(
            courseId = route.courseId,
            uiState = uiState,
            appState = appState
        )
        is CampusRoute.CourseAssignments -> CourseAssignmentsScreen(
            courseId = route.courseId,
            uiState = uiState,
            appState = appState
        )
        is CampusRoute.AssignmentDetail -> AssignmentDetailScreen(
            assignmentId = route.assignmentId,
            uiState = uiState,
            appState = appState
        )
        CampusRoute.CourseRegistration -> CourseRegistrationScreen(uiState = uiState, appState = appState)
        CampusRoute.AttendanceOverview -> AttendanceOverviewScreen(uiState = uiState, appState = appState)

        // --------------------------------------------------------------------
        // Module E – Grades, GPA & Approval Workflow
        // --------------------------------------------------------------------
        CampusRoute.GradesOverview -> GradesOverviewScreen(uiState = uiState, appState = appState)
        is CampusRoute.CourseGradesDetail -> CourseGradesDetailScreen(
            courseId = route.courseId,
            uiState = uiState,
            appState = appState
        )
        CampusRoute.TranscriptView -> GradesOverviewScreen(uiState = uiState, appState = appState)
        CampusRoute.GpaCalculator -> GpaCalculatorScreen(uiState = uiState, appState = appState)
        CampusRoute.InstructorFeedbackList -> InstructorFeedbackScreen(uiState = uiState, appState = appState)

        // --------------------------------------------------------------------
        // Module F – Timetable, Campus Directory & Exams
        // --------------------------------------------------------------------
        CampusRoute.Timetable -> TimetableScreen(
            uiState = uiState,
            appState = appState,
            initialTab = ScheduleTab.TIMETABLE
        )
        CampusRoute.RoomDirectory -> RoomDirectoryScreen(uiState = uiState, appState = appState)
        is CampusRoute.RoomDetail -> RoomDetailScreen(
            roomId = route.roomId,
            uiState = uiState,
            appState = appState
        )
        CampusRoute.ExamsSchedule -> TimetableScreen(
            uiState = uiState,
            appState = appState,
            initialTab = ScheduleTab.EXAMS
        )
        is CampusRoute.ExamDetail -> ExamDetailScreen(
            examId = route.examId,
            uiState = uiState,
            appState = appState
        )
        CampusRoute.ExamNotifications -> ExamNotificationsScreen(uiState = uiState, appState = appState)

        // --------------------------------------------------------------------
        // Module G – Announcements & News
        // --------------------------------------------------------------------
        CampusRoute.AnnouncementsFeed -> AnnouncementsFeedScreen(appState = appState)
        is CampusRoute.AnnouncementDetail -> AnnouncementDetailScreen(
            announcementId = route.announcementId,
            appState = appState
        )
        is CampusRoute.CreateAnnouncement -> CreateEditAnnouncementScreen(
            appState = appState,
            editAnnouncementId = route.editAnnouncementId
        )

        // --------------------------------------------------------------------
        // Module H – Campus Events
        // --------------------------------------------------------------------
        CampusRoute.EventsList -> EventsListScreen(appState = appState)
        is CampusRoute.EventDetail -> EventDetailScreen(
            eventId = route.eventId,
            appState = appState
        )
        is CampusRoute.EventTicket -> EventTicketScreen(
            eventId = route.eventId,
            appState = appState
        )
        is CampusRoute.EventCheckIn -> EventCheckInScreen(
            eventId = route.eventId,
            appState = appState
        )
        is CampusRoute.EventFeedbackScreen -> EventFeedbackScreen(
            eventId = route.eventId,
            appState = appState
        )

        // --------------------------------------------------------------------
        // Module I – Messaging & Direct Chat
        // --------------------------------------------------------------------
        CampusRoute.ChatList -> ChatListScreen(
            appState = appState,
            onOpenConversation = { id -> appState.navigateTo(CampusRoute.ChatRoom(id)) },
            onNewConversation = { appState.navigateTo(CampusRoute.NewConversation) },
            onBack = if (uiState.backStack.size > 1) {
                { appState.navigateBack() }
            } else {
                null
            }
        )
        is CampusRoute.ChatRoom -> ChatRoomScreen(
            conversationId = route.conversationId,
            appState = appState,
            onBack = { appState.navigateBack() },
            onOpenSharedMedia = { id -> appState.navigateTo(CampusRoute.SharedMedia(id)) }
        )
        CampusRoute.NewConversation -> NewConversationScreen(
            appState = appState,
            onBack = { appState.navigateBack() },
            onConversationStarted = { convId ->
                appState.navigateBack()
                appState.navigateTo(CampusRoute.ChatRoom(convId))
            }
        )
        is CampusRoute.SharedMedia -> SharedMediaScreen(
            conversationId = route.conversationId,
            appState = appState,
            onBack = { appState.navigateBack() }
        )

        // --------------------------------------------------------------------
        // Module J – University Services & Administrative Requests
        // --------------------------------------------------------------------
        CampusRoute.ServiceCatalog -> ServiceCatalogScreen(appState = appState)
        is CampusRoute.ServiceDetail -> ServiceDetailScreen(
            serviceId = route.serviceId,
            appState = appState
        )
        is CampusRoute.SubmitServiceRequest -> SubmitServiceRequestScreen(
            appState = appState,
            serviceId = route.serviceId
        )
        CampusRoute.MyRequests -> MyRequestsScreen(appState = appState)
        is CampusRoute.RequestDetail -> RequestDetailScreen(
            requestId = route.requestId,
            appState = appState
        )
        CampusRoute.DepartmentDirectory -> DepartmentDirectoryScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module K – Complaints & Campus IT Support
        // --------------------------------------------------------------------
        CampusRoute.SupportHome -> SupportHomeScreen(appState = appState)
        CampusRoute.FaqList -> FaqListScreen(appState = appState)
        CampusRoute.SupportTickets -> SupportTicketsScreen(appState = appState)
        is CampusRoute.TicketDetail -> TicketDetailScreen(
            ticketId = route.ticketId,
            appState = appState
        )
        CampusRoute.CreateTicket -> CreateTicketScreen(appState = appState)
        CampusRoute.ComplaintsList -> ComplaintsListScreen(appState = appState)
        CampusRoute.SubmitComplaint -> SubmitComplaintScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module L – Student Community, Groups & Clubs
        // --------------------------------------------------------------------
        CampusRoute.CommunityFeed -> CommunityFeedScreen(
            appState = appState,
            onCreatePost = { appState.navigateTo(CampusRoute.CreatePost) },
            onOpenPost = { id -> appState.navigateTo(CampusRoute.PostDetail(id)) },
            onOpenGroup = { id -> appState.navigateTo(CampusRoute.GroupDetail(id)) },
            onOpenClub = { id -> appState.navigateTo(CampusRoute.ClubDetail(id)) },
            onOpenAllGroups = { appState.navigateTo(CampusRoute.StudentGroups) },
            onOpenAllClubs = { appState.navigateTo(CampusRoute.UniversityClubs) },
            onStartChat = { userId ->
                communicationViewModel.startNewConversation(userId, "") { convId ->
                    if (!convId.isNullOrBlank()) {
                        appState.navigateTo(CampusRoute.ChatRoom(convId))
                    }
                }
            },
            onBack = if (uiState.backStack.size > 1) {
                { appState.navigateBack() }
            } else {
                null
            }
        )
        CampusRoute.CreatePost -> CreatePostScreen(
            appState = appState,
            onBack = { appState.navigateBack() },
            onPostCreated = { appState.navigateBack() }
        )
        is CampusRoute.PostDetail -> PostDetailScreen(
            postId = route.postId,
            appState = appState,
            onBack = { appState.navigateBack() },
            onStartChat = { userId ->
                communicationViewModel.startNewConversation(userId, "") { convId ->
                    if (!convId.isNullOrBlank()) {
                        appState.navigateTo(CampusRoute.ChatRoom(convId))
                    }
                }
            }
        )
        CampusRoute.StudentGroups, is CampusRoute.GroupDetail, CampusRoute.UniversityClubs, is CampusRoute.ClubDetail -> CommunityFeedScreen(
            appState = appState,
            onOpenPost = { id -> appState.navigateTo(CampusRoute.PostDetail(id)) },
            onCreatePost = { appState.navigateTo(CampusRoute.CreatePost) },
            onOpenGroup = {},
            onOpenClub = {},
            onOpenAllGroups = {},
            onOpenAllClubs = {},
            onStartChat = {}
        )

        // --------------------------------------------------------------------
        // Module M – Campus Library
        // --------------------------------------------------------------------
        CampusRoute.LibraryCatalog -> LibraryCatalogScreen(appState = appState)
        is CampusRoute.BookDetail -> BookDetailScreen(
            bookId = route.bookId,
            appState = appState
        )
        CampusRoute.MyBorrowedBooks -> MyBorrowedBooksScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module N – Notifications Center
        // --------------------------------------------------------------------
        CampusRoute.NotificationsCenter -> NotificationsCenterScreen(
            appState = appState,
            onBack = if (uiState.backStack.size > 1) {
                { appState.navigateBack() }
            } else {
                null
            }
        )

        // --------------------------------------------------------------------
        // Module O – Staff Operational Desks
        // --------------------------------------------------------------------
        is CampusRoute.StaffRequestReview -> StaffRequestReviewScreen(
            requestId = route.requestId,
            appState = appState
        )

    }
}