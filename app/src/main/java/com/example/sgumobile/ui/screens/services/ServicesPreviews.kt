package com.example.sgumobile.ui.screens.services

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.screens.library.LibraryCatalogScreen
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassBackdropVariant

@Preview(
    name = "Services Catalog – Light EN LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewServicesCatalogLightLtr() {
    val appState = remember { CampusAppState() }
    CampusTheme(darkTheme = false, isArabic = false) {
        GradientBackground(
            modifier = Modifier.fillMaxSize(),
            variant = GlassBackdropVariant.Default
        ) {
            ServiceCatalogScreen(appState = appState)
        }
    }
}

@Preview(
    name = "Request Timeline & Info Requested – Light EN LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewRequestTimelineLightLtr() {
    val appState = remember { CampusAppState() }
    CampusTheme(darkTheme = false, isArabic = false) {
        GradientBackground(
            modifier = Modifier.fillMaxSize(),
            variant = GlassBackdropVariant.Default
        ) {
            RequestDetailScreen(
                requestId = "REQ-2055",
                appState = appState
            )
        }
    }
}

@Preview(
    name = "Library Catalog – Dark AR RTL",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun PreviewLibraryDarkRtl() {
    val appState = remember {
        CampusAppState().apply {
            setDarkTheme(true)
            setArabic(true)
        }
    }
    CampusTheme(darkTheme = true, isArabic = true) {
        GradientBackground(
            modifier = Modifier.fillMaxSize(),
            variant = GlassBackdropVariant.Default
        ) {
            LibraryCatalogScreen(appState = appState)
        }
    }
}
