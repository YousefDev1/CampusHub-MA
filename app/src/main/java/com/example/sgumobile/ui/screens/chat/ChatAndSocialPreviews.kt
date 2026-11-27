package com.example.sgumobile.ui.screens.chat

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.screens.social.ClubDetailScreen
import com.example.sgumobile.ui.screens.social.CommunityFeedScreen
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassBackdropVariant

@Preview(
    name = "Chat Room - Light LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun ChatRoomLightLtrPreview() {
    val appState = remember { CampusAppState() }
    CampusTheme(darkTheme = false, isArabic = false) {
        GradientBackground(
            modifier = Modifier.fillMaxSize(),
            variant = GlassBackdropVariant.Default
        ) {
            ChatRoomScreen(
                conversationId = "conv-1",
                appState = appState,
                onBack = {},
                onOpenSharedMedia = {}
            )
        }
    }
}

@Preview(
    name = "Academic Community - Dark RTL",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun AcademicCommunityDarkRtlPreview() {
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
            CommunityFeedScreen(
                appState = appState,
                onCreatePost = {},
                onOpenPost = {},
                onOpenGroup = {},
                onOpenClub = {},
                onOpenAllGroups = {},
                onOpenAllClubs = {},
                onStartChat = {}
            )
        }
    }
}

@Preview(
    name = "Chat List - Light LTR",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun ChatListLightLtrPreview() {
    val appState = remember { CampusAppState() }
    CampusTheme(darkTheme = false, isArabic = false) {
        GradientBackground(
            modifier = Modifier.fillMaxSize(),
            variant = GlassBackdropVariant.Default
        ) {
            ChatListScreen(
                appState = appState,
                onOpenConversation = {},
                onNewConversation = {}
            )
        }
    }
}

@Preview(
    name = "Club Detail - Dark RTL",
    widthDp = 393,
    heightDp = 852,
    showBackground = true
)
@Composable
private fun ClubDetailDarkRtlPreview() {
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
            ClubDetailScreen(
                clubId = "clb-1",
                appState = appState,
                onBack = {},
                onStartChat = {}
            )
        }
    }
}
