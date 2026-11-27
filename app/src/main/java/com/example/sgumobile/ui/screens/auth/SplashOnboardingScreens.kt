package com.example.sgumobile.ui.screens.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusTextButton
import com.example.sgumobile.ui.components.GlassButton
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.components.LoaderVideoCanvasColor
import com.example.sgumobile.ui.components.SalheyaVideoLoader
import com.example.sgumobile.ui.components.SalheyaWaveProgressBar
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.components.VideoScaleMode
import com.example.sgumobile.ui.components.ambientGlow
import com.example.sgumobile.ui.components.outwardAmbientShadow
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.NavyPrimary
import com.example.sgumobile.ui.theme.RoyalSecondary
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Module A – Screen 1: Splash Screen.
 * Clean authoritative SGU splash experience with no ads, frosted glass accents, and instant CTA.
 */
@Composable
fun SplashScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    autoAdvance: Boolean = true,
    onContinue: () -> Unit = { appState.completeOnboarding() }
) {
    val uiState by appState.uiState.collectAsState()
    var hasNavigated by remember { mutableStateOf(false) }

    fun proceedOnce() {
        if (!hasNavigated) {
            hasNavigated = true
            onContinue()
        }
    }

    LaunchedEffect(autoAdvance) {
        if (autoAdvance) {
            delay(3800L)
            proceedOnce()
        }
    }

    val isDark = uiState.isDarkTheme
    val glass = GlassTheme.colors
    val screenBg = if (isDark) Color.Transparent else LoaderVideoCanvasColor

    val splashBody: @Composable () -> Unit = {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = screenBg
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!isDark) Modifier.background(LoaderVideoCanvasColor) else Modifier)
            ) {
                // 1. Official SGU video loader cleanly framed in dark mode or seamless canvas in light mode
                if (isDark) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 24.dp, vertical = 96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .outwardAmbientShadow(
                                    shape = GlassShapes.hero,
                                    elevation = GlassElevation.floating,
                                    color = glass.ambientShadowColor
                                )
                                .ambientGlow(color = CyanAccent, radiusFraction = 0.85f, alpha = 0.18f)
                                .clip(GlassShapes.hero)
                                .background(LoaderVideoCanvasColor, GlassShapes.hero)
                                .border(BorderStroke(1.5.dp, glass.borderHighlight), GlassShapes.hero)
                        ) {
                            SalheyaVideoLoader(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(GlassShapes.hero),
                                isLooping = !autoAdvance,
                                scaleMode = VideoScaleMode.CENTER_CROP,
                                placeholderBackground = LoaderVideoCanvasColor,
                                onVideoFinished = if (autoAdvance) {
                                    { proceedOnce() }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                } else {
                    SalheyaVideoLoader(
                        modifier = Modifier.fillMaxSize(),
                        isLooping = !autoAdvance,
                        scaleMode = VideoScaleMode.FIT_CENTER,
                        placeholderBackground = LoaderVideoCanvasColor,
                        onVideoFinished = if (autoAdvance) {
                            { proceedOnce() }
                        } else {
                            null
                        }
                    )
                }

                // 2. Top quick controls (language + theme)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = CampusTheme.spacing.xxl, vertical = CampusTheme.spacing.lg)
                ) {
                    QuickUtilityControls(
                        isArabic = uiState.isArabic,
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleLanguage = appState::toggleLanguage,
                        onToggleTheme = appState::toggleDarkTheme,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )

                    // 3. Bottom branding + progress + Continue button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = bi(
                                "SGU · El Saleheya El Gadida University",
                                "SGU · جامعة الصالحية الجديدة"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isDark) glass.textPrimary else NavyPrimary,
                            textAlign = TextAlign.Center
                        )
                        SalheyaWaveProgressBar(
                            modifier = Modifier
                                .width(148.dp)
                                .height(5.dp)
                        )
                        GlassButton(
                            text = bi("Continue", "المتابعة"),
                            onClick = { proceedOnce() },
                            prominent = true,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                        Text(
                            text = bi("Fall 2026 Academic Edition", "الإصدار الأكاديمي — خريف ٢٠٢٦"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) glass.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (isDark) {
        GradientBackground(
            modifier = Modifier.fillMaxSize(),
            variant = GlassBackdropVariant.Auth
        ) {
            splashBody()
        }
    } else {
        splashBody()
    }
}

private data class OnboardingPageModel(
    val eyebrowEn: String,
    val eyebrowAr: String,
    val titleEn: String,
    val titleAr: String,
    val bodyEn: String,
    val bodyAr: String,
    val highlightsEn: List<String>,
    val highlightsAr: List<String>,
    val icon: ImageVector
)

private val onboardingPages = listOf(
    OnboardingPageModel(
        eyebrowEn = "Academics & grades",
        eyebrowAr = "الأكاديميات والدرجات",
        titleEn = "Every course, schedule, and official grade in one place",
        titleAr = "جميع مقرراتك وجدولك ودرجاتك المعتمدة في مكان واحد",
        bodyEn = "Track live lectures, submit assignments, and view verified grades published by Academic Affairs.",
        bodyAr = "تابع محاضراتك المباشرة، سلّم الواجبات، واطلع على الدرجات المنشورة رسمياً من الشؤون الأكاديمية.",
        highlightsEn = listOf(
            "Live daily timetable & exam seat details",
            "Transparent Draft → Approved → Published grade lifecycle"
        ),
        highlightsAr = listOf(
            "جدول يومي مباشر وتفاصيل قاعات ومقاعد الامتحانات",
            "دورة شفافة للدرجات من المسودة وحتى النشر الرسمي"
        ),
        icon = Icons.Default.School
    ),
    OnboardingPageModel(
        eyebrowEn = "Campus services",
        eyebrowAr = "الخدمات الجامعية",
        titleEn = "Request certificates and IT support without waiting in line",
        titleAr = "اطلب الشهادات والدعم الفني دون انتظار في الطوابير",
        bodyEn = "Submit enrollment letters, academic petitions, library loans, and helpdesk tickets with live step-by-step timelines.",
        bodyAr = "قدّم طلبات شهادات القيد والالتماسات واستعارة المكتبة وتذاكر الدعم الفني مع متابعة فورية لكل خطوة.",
        highlightsEn = listOf(
            "Real-time status tracking from submission to pickup",
            "Campus library catalog, room finder & IT helpdesk"
        ),
        highlightsAr = listOf(
            "متابعة فورية لحالة الطلب من التقديم حتى الاستلام",
            "فهرس المكتبة المركزية ودليل القاعات والدعم الفني"
        ),
        icon = Icons.Default.AssignmentTurnedIn
    ),
    OnboardingPageModel(
        eyebrowEn = "Smart community",
        eyebrowAr = "المجتمع الجامعي الذكي",
        titleEn = "Stay connected with instructors, classmates, and campus life",
        titleAr = "ابقَ على تواصل مع المحاضرين والزملاء وفعاليات الجامعة",
        bodyEn = "Receive targeted faculty announcements, join study groups and student clubs, and message instructors directly.",
        bodyAr = "تلقَّ إعلانات الكلية الرسمية، انضم لمجموعات المذاكرة والأندية الطلابية، وتواصل مباشرة مع المحاضرين.",
        highlightsEn = listOf(
            "Digital event passes & instant category notifications",
            "Tailored dashboards for students, TAs, staff & admins"
        ),
        highlightsAr = listOf(
            "تذاكر رقمية للفعاليات وإشعارات مصنفة وفورية",
            "لوحات تحكم مخصصة للطلاب والمعيدين والموظفين والإدارة"
        ),
        icon = Icons.Default.Forum
    )
)

/**
 * Module A – Screen 2: Onboarding Screen.
 * 3 focused pages over the SGU ambient glass backdrop with frosted highlight cards,
 * Skip CTA, animated page indicator, and instant EN/AR & Light/Dark toggles.
 */
@Composable
fun OnboardingScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = { appState.completeOnboarding() }
) {
    val uiState by appState.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == onboardingPages.lastIndex
    val glass = GlassTheme.colors

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickUtilityControls(
                        isArabic = uiState.isArabic,
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleLanguage = appState::toggleLanguage,
                        onToggleTheme = appState::toggleDarkTheme
                    )
                    CampusTextButton(
                        text = bi("Skip", "تخطي"),
                        onClick = onFinished,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    )
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = CampusTheme.spacing.lg, vertical = CampusTheme.spacing.sm),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { pageIndex ->
                    val page = onboardingPages[pageIndex]
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        OnboardingIllustrationCard(
                            pageIndex = pageIndex,
                            icon = page.icon
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        Surface(
                            shape = GlassShapes.pill,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = bi(page.eyebrowEn, page.eyebrowAr),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = bi(page.titleEn, page.titleAr),
                            style = MaterialTheme.typography.headlineMedium,
                            color = glass.textPrimary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = bi(page.bodyEn, page.bodyAr),
                            style = MaterialTheme.typography.bodyLarge,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        val highlights = if (uiState.isArabic) page.highlightsAr else page.highlightsEn
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            highlights.forEach { bullet ->
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    intensity = GlassIntensity.Regular,
                                    shape = GlassShapes.control,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .background(MaterialTheme.colorScheme.secondary, CircleShape)
                                        )
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = glass.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val indicatorDescription = bi(
                        "Page ${pagerState.currentPage + 1} of ${onboardingPages.size}",
                        "الصفحة ${pagerState.currentPage + 1} من ${onboardingPages.size}"
                    )
                    Row(
                        modifier = Modifier.semantics { contentDescription = indicatorDescription },
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(onboardingPages.size) { index ->
                            val active = index == pagerState.currentPage
                            val width by animateDpAsState(
                                targetValue = if (active) 28.dp else 8.dp,
                                label = "dotWidth"
                            )
                            val color by animateColorAsState(
                                targetValue = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                label = "dotColor"
                            )
                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(width)
                                    .background(color = color, shape = CircleShape)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (pagerState.currentPage > 0) {
                            CampusOutlinedButton(
                                text = bi("Previous", "السابق"),
                                onClick = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        GlassButton(
                            text = if (isLastPage) {
                                bi("Get started", "ابدأ الآن")
                            } else {
                                bi("Next", "التالي")
                            },
                            onClick = {
                                if (isLastPage) {
                                    onFinished()
                                } else {
                                    scope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                            },
                            prominent = true,
                            modifier = Modifier.weight(if (pagerState.currentPage > 0) 1.4f else 1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingIllustrationCard(
    pageIndex: Int,
    icon: ImageVector
) {
    val accent = CyanAccent
    val subtleRing = RoyalSecondary.copy(alpha = 0.30f)
    val meshStyle = when (pageIndex) {
        0 -> SguMeshStyle.RoyalBlue
        1 -> SguMeshStyle.CyanOcean
        else -> SguMeshStyle.CoralGold
    }

    GlassHeroBackdropCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(176.dp),
        meshStyle = meshStyle,
        shape = GlassShapes.hero,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                drawCircle(
                    color = subtleRing,
                    radius = h * 0.62f,
                    center = Offset(w * 0.85f, h * 0.20f)
                )
                drawCircle(
                    color = accent.copy(alpha = 0.16f),
                    radius = h * 0.42f,
                    center = Offset(w * 0.14f, h * 0.86f)
                )

                when (pageIndex) {
                    0 -> {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(w * 0.12f, h * 0.24f),
                            size = Size(w * 0.30f, h * 0.16f),
                            cornerRadius = CornerRadius(18f, 18f)
                        )
                        drawRoundRect(
                            color = accent.copy(alpha = 0.34f),
                            topLeft = Offset(w * 0.58f, h * 0.62f),
                            size = Size(w * 0.28f, h * 0.16f),
                            cornerRadius = CornerRadius(18f, 18f)
                        )
                    }
                    1 -> {
                        repeat(3) { step ->
                            drawCircle(
                                color = if (step < 2) accent else Color.White.copy(alpha = 0.48f),
                                radius = 7.dp.toPx(),
                                center = Offset(w * (0.24f + step * 0.26f), h * 0.78f)
                            )
                        }
                    }
                    else -> {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.16f),
                            topLeft = Offset(w * 0.10f, h * 0.60f),
                            size = Size(w * 0.32f, h * 0.20f),
                            cornerRadius = CornerRadius(24f, 24f)
                        )
                        drawRoundRect(
                            color = accent.copy(alpha = 0.28f),
                            topLeft = Offset(w * 0.60f, h * 0.22f),
                            size = Size(w * 0.28f, h * 0.18f),
                            cornerRadius = CornerRadius(24f, 24f)
                        )
                    }
                }
            }

            GlassSurface(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.Center),
                intensity = GlassIntensity.Thick,
                shape = CircleShape,
                elevation = GlassElevation.card
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}
