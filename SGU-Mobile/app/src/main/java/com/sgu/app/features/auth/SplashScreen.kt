package com.sgu.app.features.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sgu.app.R
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.state.*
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

    // Prevent triggering navigation more than once
    fun proceedOnce() {
        if (!hasNavigated) {
            hasNavigated = true
            onContinue()
        }
    }

    // Auto-advance to login after a short delay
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
                        contentDescription = "University Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp),
                    )
                }

                Text(
                    text = "Campus Hub",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = "El Saleheya El Gadida University",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

            }

            SguPrimaryButton(
                text = "Continue",
                onClick = { proceedOnce() },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp),
            )
        }
    }
}
