package com.sgu.app.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import com.sgu.app.R

// ── Light Brand Color Tokens (Dark mode removed) ────────────────────────────
val NavyPrimary = Color(0xFF0B1F44)
val OnNavyPrimaryLight = Color(0xFFFFFFFF)
val NavyPrimaryContainerLight = Color(0xFFDBEAFE)
val OnNavyPrimaryContainerLight = Color(0xFF0B1F44)

val RoyalSecondary = Color(0xFF1E3A8A)
val OnRoyalSecondaryLight = Color(0xFFFFFFFF)
val RoyalSecondaryContainerLight = Color(0xFFDBEAFE)
val OnRoyalSecondaryContainerLight = Color(0xFF1E3A8A)

val CyanAccent = Color(0xFF38BDF8)
val OnCyanBrand = Color(0xFF0B1F44)
val CyanAccentLight = Color(0xFF0E7490)
val OnCyanAccentReadableLight = Color(0xFFFFFFFF)
val CyanAccentContainerLight = Color(0xFFDBEAFE)
val OnCyanAccentContainerLight = Color(0xFF0B1F44)

val CoralAccent = Color(0xFFF97316)
val GoldAccent = Color(0xFFFBBF24)
val LightGold = Color(0xFFFDE68A)

val LightBackground = Color(0xFFFFFFFF)
val SkyIceBackground = Color(0xFFD2ECFF)
val LightOnBackground = Color(0xFF111827)
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF111827)
val LightSurfaceVariant = Color(0xFFDBEAFE)
val LightOnSurfaceVariant = Color(0xFF374151)
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF8FAFC)
val LightSurfaceContainer = Color(0xFFEFF6FF)
val LightSurfaceContainerHigh = Color(0xFFE0F2FE)
val LightSurfaceContainerHighest = Color(0xFFDBEAFE)
val LightOutline = Color(0xFF6B7280)
val LightOutlineVariant = Color(0xFFE5E7EB)

val SuccessLight = Color(0xFF15803D)
val OnSuccessLight = Color(0xFFFFFFFF)
val SuccessContainerLight = Color(0xFFDCFCE7)
val OnSuccessContainerLight = Color(0xFF14532D)

val WarningLight = Color(0xFFA14807)
val OnWarningLight = Color(0xFFFFFFFF)
val WarningContainerLight = Color(0xFFFEF3C7)
val OnWarningContainerLight = Color(0xFF78350F)

val ErrorLight = Color(0xFFDC2626)
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)

val InfoLight = Color(0xFF1D4ED8)
val OnInfoLight = Color(0xFFFFFFFF)
val InfoContainerLight = Color(0xFFDBEAFE)
val OnInfoContainerLight = Color(0xFF1E3A8A)

val NeutralLight = Color(0xFF4B5563)
val OnNeutralLight = Color(0xFFFFFFFF)
val NeutralContainerLight = Color(0xFFF3F4F6)
val OnNeutralContainerLight = Color(0xFF111827)

// ── Spacing & Shapes ────────────────────────────────────────────────────────
@Immutable
data class SguSpacingTokens(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val xxl: Dp = 24.dp,
    val xxxl: Dp = 32.dp,
    val screenHorizontal: Dp = 16.dp,
)

val SguSpacing = SguSpacingTokens()
val LocalSguSpacing = staticCompositionLocalOf { SguSpacing }

val SguShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

// ── Typography ──────────────────────────────────────────────────────────────
val ThmanyahSans = FontFamily(
    Font(R.font.thmanyahsans_light, FontWeight.Light),
    Font(R.font.thmanyahsans_regular, FontWeight.Normal),
    Font(R.font.thmanyahsans_medium, FontWeight.Medium),
    Font(R.font.thmanyahsans_bold, FontWeight.Bold),
    Font(R.font.thmanyahsans_black, FontWeight.Black),
)

val SguTypography = Typography(
    displayLarge = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Black, fontSize = 36.sp, lineHeight = 50.sp),
    displayMedium = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 42.sp),
    displaySmall = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 38.sp),
    headlineLarge = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 36.sp),
    headlineMedium = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = ThmanyahSans, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

// ── Surface Tokens ──────────────────────────────────────────────────────────
enum class SguSurfaceTone { UltraThin, Regular, Thick, Hero }

@Immutable
data class SguSurfaceColors(
    val fillUltraThin: Color = Color(0x80FFFFFF),
    val fillRegular: Color = Color(0xB8FFFFFF),
    val fillThick: Color = Color(0xF0FFFFFF),
    val fallbackFillRegular: Color = Color(0xF0FFFFFF),
    val fallbackFillThick: Color = Color(0xF7FFFFFF),
    val hairlineBorder: Color = Color(0x140F172A),
    val controlBorder: Color = Color(0x1A0F172A),
    val textPrimary: Color = Color(0xFF0F172A),
    val textSecondary: Color = Color(0xFF374151),
    val iconAccent: Color = Color(0xFF2563EB),
)

val LightSguSurfaceColors = SguSurfaceColors()
val LocalSguSurfaceColors = staticCompositionLocalOf { LightSguSurfaceColors }
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

object SguSurfaceShapes {
    val card: RoundedCornerShape = RoundedCornerShape(0.dp)
    val sheet: RoundedCornerShape = RoundedCornerShape(0.dp)
    val dialog: RoundedCornerShape = RoundedCornerShape(0.dp)
    val pill: RoundedCornerShape = RoundedCornerShape(0.dp)
}

object SguSurfaceTheme {
    val colors: SguSurfaceColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSguSurfaceColors.current
}
