package com.sgu.app.ui.screens.student

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.screens.academic.GradesOverviewScreen
import com.sgu.app.ui.screens.timetable.TimetableScreen
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassBackdropVariant

@Preview(name = "Student Dashboard – Light LTR", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun StudentDashboardLightLtrPreview() {
    val appState = remember { CampusAppState() }
    val baseState by appState.uiState.collectAsState()
    val uiState = baseState.copy(
        isDarkTheme = false,
        isArabic = false
    )
    CampusTheme(darkTheme = false, isArabic = false) {
        GradientBackground(modifier = Modifier.fillMaxSize(), variant = GlassBackdropVariant.Dashboard) {
            StudentDashboardScreen(uiState = uiState, appState = appState)
        }
    }
}

@Preview(name = "Student Dashboard – Dark RTL", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun StudentDashboardDarkRtlPreview() {
    val appState = remember { CampusAppState() }
    val baseState by appState.uiState.collectAsState()
    val uiState = baseState.copy(
        isDarkTheme = true,
        isArabic = true
    )
    CampusTheme(darkTheme = true, isArabic = true) {
        GradientBackground(modifier = Modifier.fillMaxSize(), variant = GlassBackdropVariant.Dashboard) {
            StudentDashboardScreen(uiState = uiState, appState = appState)
        }
    }
}

@Preview(name = "Grades Overview – Light LTR", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun GradesOverviewLightLtrPreview() {
    val appState = remember { CampusAppState() }
    val baseState by appState.uiState.collectAsState()
    val uiState = baseState.copy(
        isDarkTheme = false,
        isArabic = false
    )
    CampusTheme(darkTheme = false, isArabic = false) {
        GradientBackground(modifier = Modifier.fillMaxSize(), variant = GlassBackdropVariant.Default) {
            GradesOverviewScreen(uiState = uiState, appState = appState)
        }
    }
}

@Preview(name = "Timetable – Dark RTL", widthDp = 393, heightDp = 852, showBackground = true)
@Composable
private fun TimetableDarkRtlPreview() {
    val appState = remember { CampusAppState() }
    val baseState by appState.uiState.collectAsState()
    val uiState = baseState.copy(
        isDarkTheme = true,
        isArabic = true
    )
    CampusTheme(darkTheme = true, isArabic = true) {
        GradientBackground(modifier = Modifier.fillMaxSize(), variant = GlassBackdropVariant.Default) {
            TimetableScreen(uiState = uiState, appState = appState)
        }
    }
}
