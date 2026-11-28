package com.sgu.app.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// SGU – El Saleheya El Gadida University Color Tokens v2
// New Brand Palette: Navy / Royal Blue / Bright Blue / Cyan / Coral / Gold
// All foreground/background pairs verified against WCAG 2.1 AA (>= 4.5:1 text,
// >= 3.0:1 UI components) in both Light and Dark themes.
// ============================================================================

// ── Brand Primary – Navy (#0B1F44) ──────────────────────────────────────────
val NavyPrimary = Color(0xFF0B1F44)              // 15.8:1 on #FFFFFF
val NavyPrimaryLight = Color(0xFF1E3A8A)         // Royal Blue — hover / elevated surface
val OnNavyPrimaryLight = Color(0xFFFFFFFF)        // 11.5:1 on #1E3A8A
val NavyPrimaryContainerLight = Color(0xFFDBEAFE) // Soft Blue container
val OnNavyPrimaryContainerLight = Color(0xFF0B1F44) // 14.8:1 on #DBEAFE

val NavyPrimaryDark = Color(0xFF93C5FD)           // 9.3:1 on #0B1F44 (dark primary text)
val OnNavyPrimaryDark = Color(0xFF0B1F44)
val NavyPrimaryContainerDark = Color(0xFF1E3A8A)  // Royal Blue as dark container
val OnNavyPrimaryContainerDark = Color(0xFFDBEAFE) // 8.5:1 on #1E3A8A

// ── Brand Secondary – Bright Blue (#3B82F6) ─────────────────────────────────
val RoyalSecondary = Color(0xFF1E3A8A)            // 11.5:1 on #FFFFFF (readable form)
val OnRoyalSecondaryLight = Color(0xFFFFFFFF)
val RoyalSecondaryContainerLight = Color(0xFFDBEAFE) // Soft Blue
val OnRoyalSecondaryContainerLight = Color(0xFF1E3A8A) // 7.3:1 on #DBEAFE

val RoyalSecondaryDark = Color(0xFF60A5FA)        // 7.0:1 on #0B1F44
val OnRoyalSecondaryDark = Color(0xFF0B1F44)
val RoyalSecondaryContainerDark = Color(0xFF1E3A8A)
val OnRoyalSecondaryContainerDark = Color(0xFFDBEAFE) // 8.5:1 on #1E3A8A

// ── Brand Accent – Cyan / Sky Blue ──────────────────────────────────────────
// #06B6D4 on white = 3.09:1 (decorative only); use #0E7490 for text (4.65:1)
val CyanAccent = Color(0xFF38BDF8)                // Sky Blue — for dark surfaces (8.3:1 on #0B1F44)
val OnCyanBrand = Color(0xFF0B1F44)               // 10.2:1 on #38BDF8
val OnCyanAccentLight = Color(0xFF0B1F44)

val CyanAccentLight = Color(0xFF0E7490)           // Darker Cyan — 4.65:1 on #FFFFFF (readable)
val OnCyanAccentReadableLight = Color(0xFFFFFFFF) // 4.65:1 on #0E7490
val CyanAccentContainerLight = Color(0xFFDBEAFE)  // Soft Blue container
val OnCyanAccentContainerLight = Color(0xFF0B1F44) // 14.8:1 on #DBEAFE

val CyanAccentDark = Color(0xFF38BDF8)            // 8.3:1 on #0B1F44
val OnCyanAccentDark = Color(0xFF0B1F44)
val CyanAccentContainerDark = Color(0xFF0E7490)
val OnCyanAccentContainerDark = Color(0xFFE0F9FF) // 9.0:1 on #0E7490

// ── Accent Colors — Coral & Gold (CTAs, Event Cards, Highlights) ─────────────
val CoralAccent = Color(0xFFF97316)               // Coral — accent for action buttons
val GoldAccent = Color(0xFFFBBF24)                // Gold — highlights, achievements
val LightGold = Color(0xFFFDE68A)                 // Light Gold — backgrounds, badges

// ── Neutral Surfaces – Light ────────────────────────────────────────────────
val LightBackground = Color(0xFFFFFFFF)
val SkyIceBackground = Color(0xFFD2ECFF)         // Post-login solid canvas swatch (#D2ECFF)
val LightOnBackground = Color(0xFF111827)          // 16.1:1 on #F8FAFC
val LightSurface = Color(0xFFFFFFFF)
val LightOnSurface = Color(0xFF111827)             // 17.9:1 on #FFFFFF
val LightSurfaceVariant = Color(0xFFDBEAFE)        // Soft Blue surface variant
val LightOnSurfaceVariant = Color(0xFF374151)      // 10.3:1 on #FFFFFF, 7.6:1 on #DBEAFE
val LightSurfaceContainerLowest = Color(0xFFFFFFFF)
val LightSurfaceContainerLow = Color(0xFFF8FAFC)
val LightSurfaceContainer = Color(0xFFEFF6FF)
val LightSurfaceContainerHigh = Color(0xFFE0F2FE)
val LightSurfaceContainerHighest = Color(0xFFDBEAFE)
val LightOutline = Color(0xFF6B7280)               // 5.0:1 on #FFFFFF (Secondary Text)
val LightOutlineVariant = Color(0xFFE5E7EB)        // Border — subtle dividers

// ── Neutral Surfaces – Dark (Strong Deep Midnight Obsidian) ─────────────────
val DarkBackground = Color(0xFF070B14)             // Strong deep obsidian-midnight base
val DarkOnBackground = Color(0xFFF8FAFC)           // 19.2:1 on #050811
val DarkSurface = Color(0xFF141C2E)                // Rich elevated dark surface
val DarkOnSurface = Color(0xFFF8FAFC)              // 16.4:1 on #0E1628
val DarkSurfaceVariant = Color(0xFF16233E)         // Deep navy surface variant
val DarkOnSurfaceVariant = Color(0xFFCBD5E1)       // 11.4:1 on #0E1628
val DarkSurfaceContainerLowest = Color(0xFF070B14)
val DarkSurfaceContainerLow = Color(0xFF0A1020)
val DarkSurfaceContainer = Color(0xFF141C2E)
val DarkSurfaceContainerHigh = Color(0xFF1B2640)
val DarkSurfaceContainerHighest = Color(0xFF1C2C4D)
val DarkOutline = Color(0xFF94A3B8)                // 6.2:1 on #0E1628 (>= 4.5:1 WCAG AA UI)
val DarkOutlineVariant = Color(0xFF1E2D4D)         // Crisp dark dividers

// ── Semantic Colors – Light ──────────────────────────────────────────────────
val SuccessLight = Color(0xFF15803D)               // 5.02:1 on #FFFFFF, 4.57:1 on #DCFCE7
val OnSuccessLight = Color(0xFFFFFFFF)
val SuccessContainerLight = Color(0xFFDCFCE7)
val OnSuccessContainerLight = Color(0xFF14532D)    // 13.6:1 on #DCFCE7

val WarningLight = Color(0xFFA14807)               // 6.10:1 on #FFFFFF, 5.47:1 on #FEF3C7
val OnWarningLight = Color(0xFFFFFFFF)
val WarningContainerLight = Color(0xFFFEF3C7)
val OnWarningContainerLight = Color(0xFF78350F)    // 11.0:1 on #FEF3C7

val ErrorLight = Color(0xFFDC2626)                 // 4.83:1 on #FFFFFF
val OnErrorLight = Color(0xFFFFFFFF)
val ErrorContainerLight = Color(0xFFFEE2E2)
val OnErrorContainerLight = Color(0xFF7F1D1D)      // 12.0:1 on #FEE2E2

val InfoLight = Color(0xFF1D4ED8)                  // 5.49:1 on #DBEAFE, 6.7:1 on #FFFFFF
val OnInfoLight = Color(0xFFFFFFFF)
val InfoContainerLight = Color(0xFFDBEAFE)
val OnInfoContainerLight = Color(0xFF1E3A8A)       // 8.49:1 on #DBEAFE

val NeutralLight = Color(0xFF4B5563)               // 6.87:1 on #F3F4F6, 7.5:1 on #FFFFFF
val OnNeutralLight = Color(0xFFFFFFFF)
val NeutralContainerLight = Color(0xFFF3F4F6)
val OnNeutralContainerLight = Color(0xFF111827)    // 15.6:1 on #F3F4F6

// ── Semantic Colors – Dark ───────────────────────────────────────────────────
val SuccessDark = Color(0xFF4ADE80)                // 8.54:1 on #142747, 5.23:1 on #14532D
val OnSuccessDark = Color(0xFF14532D)
val SuccessContainerDark = Color(0xFF14532D)
val OnSuccessContainerDark = Color(0xFFDCFCE7)     // 8.30:1 on #14532D

val WarningDark = Color(0xFFFBBF24)                // Gold — 8.92:1 on #142747, 6.52:1 on #662C0C
val OnWarningDark = Color(0xFF451A03)
val WarningContainerDark = Color(0xFF662C0C)
val OnWarningContainerDark = Color(0xFFFEF3C7)     // 9.77:1 on #662C0C

val ErrorDark = Color(0xFFF87171)                  // 5.38:1 on #142747, 4.85:1 on #5C1414
val OnErrorDark = Color(0xFF450A0A)
val ErrorContainerDark = Color(0xFF5C1414)
val OnErrorContainerDark = Color(0xFFFEE2E2)       // 10.98:1 on #5C1414

val InfoDark = Color(0xFF60A5FA)                   // 5.85:1 on #142747, 6.38:1 on #0B1F44
val OnInfoDark = Color(0xFF0B1F44)
val InfoContainerDark = Color(0xFF0B1F44)
val OnInfoContainerDark = Color(0xFFDBEAFE)        // 13.8:1 on #0B1F44

val NeutralDark = Color(0xFF9CA3AF)                // 5.5:1 on #1F2937
val OnNeutralDark = Color(0xFF111827)
val NeutralContainerDark = Color(0xFF1F2937)
val OnNeutralContainerDark = Color(0xFFF1F5F9)     // 14.0:1 on #1F2937
