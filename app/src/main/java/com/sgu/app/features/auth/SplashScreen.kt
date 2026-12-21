package com.sgu.app.features.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sgu.app.R
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.state.SguAppState
import com.sgu.app.state.finishSplash
import kotlinx.coroutines.delay

/**
 * Clean, minimal Splash Screen with university logo, progress indicator, and auto-advance.
 */
@Composable
fun SplashScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    autoAdvance: Boolean = true,
    onContinue: () -> Unit = { appState.finishSplash() },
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
            delay(1800L)
            proceedOnce()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(SguSpacing.screenHorizontal),
        ) {
            QuickUtilityControls(
                isArabic = uiState.isArabic,
                isDarkTheme = uiState.isDarkTheme,
                onToggleLanguage = appState::toggleLanguage,
                onToggleTheme = appState::toggleDarkTheme,
                modifier = Modifier.align(Alignment.TopEnd),
            )

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 4.dp,
                    modifier = Modifier.size(96.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.salheya_logo),
                        contentDescription = bi("University Logo", "شعار الجامعة"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                    )
                }

                Text(
                    text = bi("Campus Hub", "بوابة الجامعة"),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = bi("El Saleheya El Gadida University", "جامعة الصالحية الجديدة"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(8.dp))

                LinearProgressIndicator(
                    modifier = Modifier.width(120.dp),
                )
            }

            SguPrimaryButton(
                text = bi("Continue", "المتابعة"),
                onClick = { proceedOnce() },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            )
        }
    }
}
