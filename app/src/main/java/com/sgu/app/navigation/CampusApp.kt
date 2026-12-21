package com.sgu.app.navigation

import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.core.view.WindowCompat
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.notifications.SguNotificationDeepLinkRouter
import com.sgu.app.core.notifications.SguPushTokenManager
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.navigation.SguNavItem
import com.sgu.app.core.designsystem.components.navigation.SguNavigationBar
import com.sgu.app.core.designsystem.components.surfaces.SguScreenBackdrop
import com.sgu.app.core.designsystem.components.feedback.SguPullToRefreshBox
import com.sgu.app.core.designsystem.components.feedback.LoadingStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.PermissionDeniedView
import com.sgu.app.features.academic.CourseDetailScreen
import com.sgu.app.features.academic.CourseGradesDetailScreen
import com.sgu.app.features.academic.CoursesListScreen
import com.sgu.app.features.academic.GradesCategoryDetailScreen
import com.sgu.app.features.academic.GradesOverviewScreen
import com.sgu.app.features.academic.MyCoursesScreen
import com.sgu.app.features.announcements.AnnouncementDetailScreen
import com.sgu.app.features.announcements.AnnouncementEditorScreen
import com.sgu.app.features.announcements.AnnouncementsFeedScreen
import com.sgu.app.features.profile.ProfileScreen
import com.sgu.app.features.auth.RegisterScreen
import com.sgu.app.features.auth.SplashScreen
import com.sgu.app.features.auth.WelcomeLoginScreen
import com.sgu.app.features.events.EventDetailScreen
import com.sgu.app.features.events.EventEditorScreen
import com.sgu.app.features.events.EventsListScreen
import com.sgu.app.features.notifications.NotificationsCenterScreen
import com.sgu.app.features.dashboard.StudentDashboardScreen
import com.sgu.app.features.admin.RoleCrudWorkspaceScreen
import com.sgu.app.features.admin.RoleDashboardScreen
import com.sgu.app.features.schedule.TimetableScreen
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.LocalResponsiveMetrics
import com.sgu.app.core.designsystem.theme.ProvideResponsiveMetrics
import com.sgu.app.core.designsystem.theme.responsiveContainerWidth
import com.sgu.app.core.designsystem.theme.responsiveNavBarWidth
import com.sgu.app.core.designsystem.theme.DarkBackground
import com.sgu.app.core.designsystem.theme.SkyIceBackground
import com.sgu.app.core.designsystem.theme.bi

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
    appState: SguAppState = viewModel(),
    skipSplash: Boolean = false,
    isVisible: Boolean = true
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(skipSplash) {
        if (skipSplash && appState.uiState.value.currentRoute == SguRoute.Splash) {
            appState.finishSplash()
        }
    }

    val activeRoute = when {
        uiState.isRestoringSession -> SguRoute.Splash
        skipSplash && uiState.currentRoute == SguRoute.Splash && !uiState.isAuthenticated ->
            SguRoute.Welcome
        !uiState.isAuthenticated && !SguRbac.isAuthRoute(uiState.currentRoute) ->
            SguRoute.Welcome
        else -> uiState.currentRoute
    }

    SguTheme(
        darkTheme = uiState.isDarkTheme,
        isArabic = uiState.isArabic
    ) {
        // ── System bars & edge-to-edge sync ──────────────────────────────────
        // Only apply window styling once SguApp is visible (after the native splash finishes)
        // so the video canvas stays untouched during launch.
        val view = LocalView.current
        val isDark = uiState.isDarkTheme
        val usesDarkTopHeader = activeRoute == SguRoute.Welcome ||
            activeRoute == SguRoute.Login ||
            activeRoute == SguRoute.Register
        val lightStatusBarIcons = !isDark && !usesDarkTopHeader
        val isPostLoginRoute = !SguRbac.isAuthRoute(activeRoute)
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

        LaunchedEffect(bannerMessage) {
            if (bannerMessage.isNullOrBlank()) return@LaunchedEffect
            val isInlineHandledRoute = activeRoute == SguRoute.RoleManage ||
                activeRoute == SguRoute.AdminUsers ||
                activeRoute == SguRoute.AdminCourses ||
                activeRoute == SguRoute.AdminEnrollments ||
                activeRoute == SguRoute.InstructorCourses ||
                activeRoute == SguRoute.InstructorGrades ||
                activeRoute == SguRoute.Welcome ||
                activeRoute == SguRoute.Login ||
                activeRoute == SguRoute.Register
            // Clear immediately so navigating to another screen never replays an old banner.
            appState.clearBannerMessage()
            if (!isInlineHandledRoute) {
                snackbarHostState.showSnackbar(
                    message = bannerMessage,
                    duration = SnackbarDuration.Short
                )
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
            !SguRbac.isAuthRoute(activeRoute) &&
            selectedTabIndex >= 0

        val bottomBarHeight = if (showBottomBar) 96.dp else 0.dp

        ProvideResponsiveMetrics {
            val responsiveMetrics = LocalResponsiveMetrics.current
            CompositionLocalProvider(
                LocalBottomBarHeight provides bottomBarHeight
            ) {
                SguScreenBackdrop(
                    modifier = Modifier.fillMaxSize()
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

                        val isBlocked = !SguRbac.canAccessRoute(role, activeRoute) ||
                            uiState.permissionDeniedRoute != null
                        val isGlobalLoading = isPostLoginRoute &&
                            uiState.isLoading &&
                            uiState.data.courses.isEmpty() &&
                            uiState.data.announcements.isEmpty() &&
                            uiState.data.users.isEmpty()
                        val isGlobalOffline = isPostLoginRoute &&
                            uiState.isOffline &&
                            uiState.data.courses.isEmpty() &&
                            uiState.data.announcements.isEmpty() &&
                            uiState.data.events.isEmpty() &&
                            uiState.data.analyticsSummary == null &&
                            uiState.data.users.isEmpty()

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
                                                        appState.navigateTo(SguRoute.Welcome)
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .statusBarsPadding()
                                            )
                                        }
                                        isGlobalLoading -> {
                                            LoadingStateView(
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
                                                userScrollEnabled = false,
                                                modifier = Modifier.fillMaxSize()
                                            ) { page ->
                                                val pageRoute = tabs.getOrNull(page)?.route ?: activeRoute
                                                SguPullToRefreshBox(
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
                                            val activityOwner = checkNotNull(LocalViewModelStoreOwner.current)
                                            val navController = rememberNavController()
                                            val routeKey = routeNavKey(activeRoute)
                                            val initialKey = remember { routeKey }
                                            LaunchedEffect(routeKey) {
                                                val target = "screen/$routeKey"
                                                if (navController.currentBackStackEntry?.arguments?.getString("key") != routeKey) {
                                                    navController.navigate(target) {
                                                        popUpTo(navController.graph.startDestinationId) { inclusive = false }
                                                        launchSingleTop = true
                                                    }
                                                }
                                            }
                                            NavHost(
                                                navController = navController,
                                                startDestination = "screen/$initialKey",
                                                modifier = Modifier.fillMaxSize()
                                            ) {
                                                composable("screen/{key}") {
                                                    CompositionLocalProvider(LocalViewModelStoreOwner provides activityOwner) {
                                                        if (isPostLoginRoute) {
                                                            SguPullToRefreshBox(
                                                                isRefreshing = uiState.isManualRefreshing,
                                                                onRefresh = { appState.refreshCurrentScreen() },
                                                                modifier = Modifier.fillMaxSize()
                                                            ) {
                                                                SguRouteContent(
                                                                    route = activeRoute,
                                                                    uiState = uiState,
                                                                    appState = appState
                                                                )
                                                            }
                                                        } else {
                                                            SguRouteContent(
                                                                route = activeRoute,
                                                                uiState = uiState,
                                                                appState = appState
                                                            )
                                                        }
                                                    }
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
                                SguNavigationBar(
                                    items = tabs.map { tab ->
                                        SguNavItem(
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

private fun badgeCountForTab(route: SguRoute, uiState: SguUiState): Int =
    if (route == SguRoute.StudentHome) uiState.unreadNotificationsCount else 0

private fun routeNavKey(route: SguRoute): String = when (route) {
    is SguRoute.CourseDetail -> "course_detail_${route.courseId}"
    is SguRoute.CourseGradesDetail -> "course_grades_${route.courseId}"
    is SguRoute.GradesCategoryDetail -> "grades_category_${route.categoryKey}"
    is SguRoute.AnnouncementDetail -> "announcement_${route.announcementId}"
    is SguRoute.AnnouncementEditor -> "announcement_editor_${route.announcementId ?: "new"}"
    is SguRoute.EventDetail -> "event_${route.eventId}"
    is SguRoute.EventEditor -> "event_editor_${route.eventId ?: "new"}"
    else -> route::class.simpleName ?: "screen"
}

@Composable
private fun SguRouteContent(
    route: SguRoute,
    uiState: SguUiState,
    appState: SguAppState
) {
    val role = uiState.currentUser.role

    when (route) {
        // --------------------------------------------------------------------
        // Module A – Authentication
        // --------------------------------------------------------------------
        SguRoute.Splash -> SplashScreen(appState = appState)
        SguRoute.Welcome,
        SguRoute.Login -> WelcomeLoginScreen(
            appState = appState,
            onNavigateToRegister = { appState.navigateTo(SguRoute.Register) }
        )
        SguRoute.Register -> RegisterScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module B – Role Home Dashboards & Global Entry Points
        // --------------------------------------------------------------------
        SguRoute.StudentHome -> StudentDashboardScreen(uiState = uiState, appState = appState)
        SguRoute.InstructorHome,
        SguRoute.AdminDashboard -> if (role == UserRole.STUDENT) {
            StudentDashboardScreen(uiState = uiState, appState = appState)
        } else {
            RoleDashboardScreen(appState = appState, uiState = uiState)
        }
        SguRoute.RoleManage -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState)
        SguRoute.AdminUsers -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState, fixedSectionTab = 0)
        SguRoute.AdminCourses -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState, fixedSectionTab = 1)
        SguRoute.AdminEnrollments -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState, fixedSectionTab = 2)
        SguRoute.InstructorGrades -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState, fixedSectionTab = 0)
        SguRoute.InstructorCourses -> RoleCrudWorkspaceScreen(appState = appState, uiState = uiState, fixedSectionTab = 1)

        // --------------------------------------------------------------------
        // Module C – Profile, Settings & Security
        // --------------------------------------------------------------------
        SguRoute.Profile -> ProfileScreen(appState = appState)

        // --------------------------------------------------------------------
        // Module D – Courses & Materials
        // --------------------------------------------------------------------
        SguRoute.CoursesList -> CoursesListScreen(uiState = uiState, appState = appState)
        SguRoute.MyCourses -> MyCoursesScreen(uiState = uiState, appState = appState)
        is SguRoute.CourseDetail -> CourseDetailScreen(
            courseId = route.courseId,
            uiState = uiState,
            appState = appState
        )

        // --------------------------------------------------------------------
        // Module E – Grades
        // --------------------------------------------------------------------
        SguRoute.GradesOverview -> GradesOverviewScreen(uiState = uiState, appState = appState)
        is SguRoute.GradesCategoryDetail -> GradesCategoryDetailScreen(
            categoryKey = route.categoryKey,
            uiState = uiState,
            appState = appState
        )
        is SguRoute.CourseGradesDetail -> CourseGradesDetailScreen(
            courseId = route.courseId,
            uiState = uiState,
            appState = appState
        )

        // --------------------------------------------------------------------
        // Module F – Timetable
        // --------------------------------------------------------------------
        SguRoute.Timetable -> TimetableScreen(
            uiState = uiState,
            appState = appState
        )

        // --------------------------------------------------------------------
        // Module G – Announcements & News
        // --------------------------------------------------------------------
        SguRoute.AnnouncementsFeed -> AnnouncementsFeedScreen(appState = appState)
        is SguRoute.AnnouncementDetail -> AnnouncementDetailScreen(
            announcementId = route.announcementId,
            appState = appState
        )
        is SguRoute.AnnouncementEditor -> AnnouncementEditorScreen(
            announcementId = route.announcementId,
            appState = appState
        )

        // --------------------------------------------------------------------
        // Module H – Campus Events
        // --------------------------------------------------------------------
        SguRoute.EventsList -> EventsListScreen(appState = appState)
        is SguRoute.EventDetail -> EventDetailScreen(
            eventId = route.eventId,
            appState = appState
        )
        is SguRoute.EventEditor -> EventEditorScreen(
            eventId = route.eventId,
            appState = appState
        )

        // --------------------------------------------------------------------
        // Module N – Notifications Center
        // --------------------------------------------------------------------
        SguRoute.NotificationsCenter -> NotificationsCenterScreen(
            appState = appState,
            onBack = if (uiState.backStack.size > 1) {
                { appState.navigateBack() }
            } else {
                null
            }
        )
    }
}