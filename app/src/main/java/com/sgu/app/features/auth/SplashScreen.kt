package com.sgu.app.features.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sgu.app.core.designsystem.components.feedback.LoaderVideoCanvasColor
import com.sgu.app.core.designsystem.components.feedback.SguVideoLoader
import com.sgu.app.core.designsystem.components.feedback.SguWaveProgressBar
import com.sgu.app.core.designsystem.components.feedback.VideoScaleMode
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguScreenBackdrop
import com.sgu.app.core.designsystem.components.surfaces.outwardAmbientShadow
import com.sgu.app.core.designsystem.theme.NavyPrimary
import com.sgu.app.core.designsystem.theme.SguBackdropVariant
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.state.SguAppState
import com.sgu.app.state.completeOnboarding
import kotlinx.coroutines.delay

/**
 * Module A – Screen 1: Splash Screen.
 * Clean authoritative SGU splash experience with no ads, frosted glass accents, and instant CTA.
 */
@Composable
fun SplashScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    autoAdvance: Boolean = true,
    onContinue: () -> Unit = { appState.completeOnboarding() },
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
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
    val surfaceColors = SguSurfaceTheme.colors
    val screenBg = if (isDark) Color.Transparent else LoaderVideoCanvasColor

    val splashBody: @Composable () -> Unit = {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = screenBg,
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!isDark) Modifier.background(LoaderVideoCanvasColor) else Modifier),
            ) {
                // 1. Official SGU video loader cleanly framed in dark mode or seamless canvas in light mode
                if (isDark) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 24.dp, vertical = 96.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .outwardAmbientShadow(
                                    shape = SguSurfaceShapes.hero,
                                    elevation = SguSurfaceElevation.floating,
                                    color = surfaceColors.ambientShadowColor,
                                )
                                .clip(SguSurfaceShapes.hero)
                                .background(LoaderVideoCanvasColor, SguSurfaceShapes.hero),
                        ) {
                            SguVideoLoader(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(SguSurfaceShapes.hero),
                                isLooping = !autoAdvance,
                                scaleMode = VideoScaleMode.CENTER_CROP,
                                placeholderBackground = LoaderVideoCanvasColor,
                                onVideoFinished = if (autoAdvance) {
                                    { proceedOnce() }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                } else {
                    SguVideoLoader(
                        modifier = Modifier.fillMaxSize(),
                        isLooping = !autoAdvance,
                        scaleMode = VideoScaleMode.FIT_CENTER,
                        placeholderBackground = LoaderVideoCanvasColor,
                        onVideoFinished = if (autoAdvance) {
                            { proceedOnce() }
                        } else {
                            null
                        },
                    )
                }

                // 2. Top quick controls (language + theme)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = SguTheme.spacing.xxl, vertical = SguTheme.spacing.lg),
                ) {
                    QuickUtilityControls(
                        isArabic = uiState.isArabic,
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleLanguage = appState::toggleLanguage,
                        onToggleTheme = appState::toggleDarkTheme,
                        modifier = Modifier.align(Alignment.TopEnd),
                    )

                    // 3. Bottom branding + progress + Continue button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = bi(
                                "SGU · El Saleheya El Gadida University",
                                "SGU · جامعة الصالحية الجديدة",
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isDark) surfaceColors.textPrimary else NavyPrimary,
                            textAlign = TextAlign.Center,
                        )
                        SguWaveProgressBar(
                            modifier = Modifier
                                .width(148.dp)
                                .height(5.dp),
                        )
                        SguActionButton(
                            text = bi("Continue", "المتابعة"),
                            onClick = { proceedOnce() },
                            prominent = true,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        )
                        Text(
                            text = bi("El Saleheya El Gadida University", "جامعة الصالحية الجديدة"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isDark) surfaceColors.textSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (isDark) {
        SguScreenBackdrop(
            modifier = Modifier.fillMaxSize(),
            variant = SguBackdropVariant.Auth,
        ) {
            splashBody()
        }
    } else {
        splashBody()
    }
}
