package com.example.sgumobile.ui.screens.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.screens.notifications.NotificationPreferencesScreen
import com.example.sgumobile.ui.screens.notifications.NotificationsCenterScreen
import com.example.sgumobile.ui.theme.CampusTheme

@Preview(
    name = "Welcome Login — Light LTR",
    showBackground = true,
    widthDp = 393,
    heightDp = 852
)
@Composable
fun WelcomeLoginLightLtrPreview() {
    val previewState = remember { CampusAppState() }
    CampusTheme(darkTheme = false, isArabic = false) {
        WelcomeLoginScreen(appState = previewState)
    }
}

@Preview(
    name = "Profile — Dark RTL",
    showBackground = true,
    widthDp = 393,
    heightDp = 852
)
@Composable
fun ProfileDarkRtlPreview() {
    val previewState = remember {
        CampusAppState().apply {
            setDarkTheme(true)
            setArabic(true)
        }
    }
    CampusTheme(darkTheme = true, isArabic = true) {
        ProfileScreen(appState = previewState)
    }
}

@Preview(
    name = "Notifications Center — Light LTR",
    showBackground = true,
    widthDp = 393,
    heightDp = 852
)
@Composable
fun NotificationsCenterLightLtrPreview() {
    val previewState = remember { CampusAppState() }
    CampusTheme(darkTheme = false, isArabic = false) {
        NotificationsCenterScreen(appState = previewState)
    }
}

@Preview(
    name = "Notification Preferences — Dark RTL",
    showBackground = true,
    widthDp = 393,
    heightDp = 852
)
@Composable
fun NotificationPreferencesDarkRtlPreview() {
    val previewState = remember {
        CampusAppState().apply {
            setDarkTheme(true)
            setArabic(true)
        }
    }
    CampusTheme(darkTheme = true, isArabic = true) {
        NotificationPreferencesScreen(appState = previewState)
    }
}
