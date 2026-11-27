package com.example.sgumobile.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 4dp baseline spacing tokens for SGU.
 */
@Immutable
data class CampusSpacingTokens(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
    val screenVertical: Dp = 16.dp,
    val sectionGap: Dp = 24.dp,
    val cardPadding: Dp = 16.dp,
    val listItemGap: Dp = 12.dp,
    val minTouchTarget: Dp = 48.dp
)

val CampusSpacing = CampusSpacingTokens()

val LocalCampusSpacing = staticCompositionLocalOf { CampusSpacing }
