package com.sgu.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.data.CampusDataSnapshot
import com.sgu.app.data.CampusRepository
import com.sgu.app.data.RemoteCampusSyncService
import com.sgu.app.model.*
import com.sgu.app.navigation.CampusRbac
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.navigation.bottomNavTabsForRole
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.network.CampusApiClient
import com.sgu.app.network.InMemoryTokenStorage
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import kotlin.math.pow

/**
 * Automated Wave 1 QA & Apple Design Skill Verification Suite for SGU (El Saleheya El Gadida University).
 *
 * Verifies:
 * 1. Exact WCAG 2.1 contrast ratios for EVERY Light & Dark color pair in ui/theme/Color.kt & Theme.kt.
 * 2. Typography scale floors (>= 11sp minimum, >= 14sp body, no Thin/Light weights, tabular numerals) & 48dp touch targets.
 * 3. Strict RBAC isolation across all 7 UserRoles (routes, bottom nav tabs, and fail-closed unauthenticated guards).
 * 4. Complete Grade Governance lifecycle (Draft -> Submitted -> Approved -> Published) & student visibility isolation.
 * 5. Bilingual EN/AR completeness & zero Lorem Ipsum across domain enums and bi() helpers.
 * 6. Fail-closed CampusAppState & live RemoteCampusSyncService HTTP integration.
 */
class FoundationAndDesignAuditTest {

    // ========================================================================
    // WCAG 2.1 Relative Luminance & Contrast Math
    // ========================================================================

    private fun linearizeChannel(channel: Float): Double {
        val c = channel.toDouble().coerceIn(0.0, 1.0)
        return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    }

    private fun relativeLuminance(color: Color): Double {
        val r = linearizeChannel(color.red)
        val g = linearizeChannel(color.green)
        val b = linearizeChannel(color.blue)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun contrastRatio(foreground: Color, background: Color): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = maxOf(l1, l2)
        val darker = minOf(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertContrastAtLeast(
        pairName: String,
        fg: Color,
        bg: Color,
        minRatio: Double
    ) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "WCAG contrast failure for [$pairName]: got ${"%.2f".format(ratio)}:1, required >= ${"%.1f".format(minRatio)}:1",
            ratio >= minRatio
        )
    }

    // ========================================================================
    // 1. WCAG 2.1 Color Contrast Audit — Light & Dark Themes
    // ========================================================================

    @Test
    fun lightTheme_allTextAndContainerPairs_meetWcagAA() {
        val pairs = listOf(
            "Light primary on surface" to (LightColorScheme.primary to LightColorScheme.surface),
            "Light primary on background" to (LightColorScheme.primary to LightColorScheme.background),
            "Light onPrimary on primary" to (LightColorScheme.onPrimary to LightColorScheme.primary),
            "Light onPrimaryContainer on primaryContainer" to (LightColorScheme.onPrimaryContainer to LightColorScheme.primaryContainer),
            "Light secondary on surface" to (LightColorScheme.secondary to LightColorScheme.surface),
            "Light secondary on background" to (LightColorScheme.secondary to LightColorScheme.background),
            "Light onSecondary on secondary" to (LightColorScheme.onSecondary to LightColorScheme.secondary),
            "Light onSecondaryContainer on secondaryContainer" to (LightColorScheme.onSecondaryContainer to LightColorScheme.secondaryContainer),
            "Light tertiary on surface" to (LightColorScheme.tertiary to LightColorScheme.surface),
            "Light tertiary on background" to (LightColorScheme.tertiary to LightColorScheme.background),
            "Light onTertiary on tertiary" to (LightColorScheme.onTertiary to LightColorScheme.tertiary),
            "Light onTertiaryContainer on tertiaryContainer" to (LightColorScheme.onTertiaryContainer to LightColorScheme.tertiaryContainer),
            "Brand OnCyanBrand on CyanAccent" to (OnCyanBrand to CyanAccent),
            "Brand CyanAccent on NavyPrimary (AcademicPulse)" to (CyanAccent to NavyPrimary),
            "Light onBackground on background" to (LightColorScheme.onBackground to LightColorScheme.background),
            "Light onSurface on surface" to (LightColorScheme.onSurface to LightColorScheme.surface),
            "Light onSurface on surfaceVariant" to (LightColorScheme.onSurface to LightColorScheme.surfaceVariant),
            "Light onSurface on surfaceContainerHigh" to (LightColorScheme.onSurface to LightColorScheme.surfaceContainerHigh),
            "Light onSurfaceVariant on surface" to (LightColorScheme.onSurfaceVariant to LightColorScheme.surface),
            "Light onSurfaceVariant on background" to (LightColorScheme.onSurfaceVariant to LightColorScheme.background),
            "Light onSurfaceVariant on surfaceVariant" to (LightColorScheme.onSurfaceVariant to LightColorScheme.surfaceVariant),
            "Light error on surface" to (LightColorScheme.error to LightColorScheme.surface),
            "Light onError on error" to (LightColorScheme.onError to LightColorScheme.error),
            "Light onErrorContainer on errorContainer" to (LightColorScheme.onErrorContainer to LightColorScheme.errorContainer),
            // Extended semantic tokens
            "Light success on surface" to (LightExtendedColors.success to LightColorScheme.surface),
            "Light success on successContainer" to (LightExtendedColors.success to LightExtendedColors.successContainer),
            "Light onSuccess on success" to (LightExtendedColors.onSuccess to LightExtendedColors.success),
            "Light onSuccessContainer on successContainer" to (LightExtendedColors.onSuccessContainer to LightExtendedColors.successContainer),
            "Light warning on surface" to (LightExtendedColors.warning to LightColorScheme.surface),
            "Light warning on warningContainer" to (LightExtendedColors.warning to LightExtendedColors.warningContainer),
            "Light onWarning on warning" to (LightExtendedColors.onWarning to LightExtendedColors.warning),
            "Light onWarningContainer on warningContainer" to (LightExtendedColors.onWarningContainer to LightExtendedColors.warningContainer),
            "Light info on surface" to (LightExtendedColors.info to LightColorScheme.surface),
            "Light info on infoContainer" to (LightExtendedColors.info to LightExtendedColors.infoContainer),
            "Light onInfo on info" to (LightExtendedColors.onInfo to LightExtendedColors.info),
            "Light onInfoContainer on infoContainer" to (LightExtendedColors.onInfoContainer to LightExtendedColors.infoContainer),
            "Light neutral on neutralContainer" to (LightExtendedColors.neutral to LightExtendedColors.neutralContainer),
            "Light onNeutral on neutral" to (LightExtendedColors.onNeutral to LightExtendedColors.neutral),
            "Light onNeutralContainer on neutralContainer" to (LightExtendedColors.onNeutralContainer to LightExtendedColors.neutralContainer),
            "Light cyanAccent on surface" to (LightExtendedColors.cyanAccent to LightColorScheme.surface),
            "Light onCyanAccent on cyanAccent" to (LightExtendedColors.onCyanAccent to LightExtendedColors.cyanAccent)
        )

        pairs.forEach { (name, pair) ->
            assertContrastAtLeast(name, pair.first, pair.second, 4.5)
        }

        // UI component border contrast >= 3.0:1 (WCAG 1.4.11 Non-text Contrast)
        assertContrastAtLeast("Light outline on surface", LightColorScheme.outline, LightColorScheme.surface, 3.0)
        assertContrastAtLeast("Light outline on background", LightColorScheme.outline, LightColorScheme.background, 3.0)
    }

    @Test
    fun darkTheme_allTextAndContainerPairs_meetWcagAA() {
        val pairs = listOf(
            "Dark primary on background" to (DarkColorScheme.primary to DarkColorScheme.background),
            "Dark primary on surface" to (DarkColorScheme.primary to DarkColorScheme.surface),
            "Dark onPrimary on primary" to (DarkColorScheme.onPrimary to DarkColorScheme.primary),
            "Dark onPrimaryContainer on primaryContainer" to (DarkColorScheme.onPrimaryContainer to DarkColorScheme.primaryContainer),
            "Dark secondary on background" to (DarkColorScheme.secondary to DarkColorScheme.background),
            "Dark secondary on surface" to (DarkColorScheme.secondary to DarkColorScheme.surface),
            "Dark onSecondary on secondary" to (DarkColorScheme.onSecondary to DarkColorScheme.secondary),
            "Dark onSecondaryContainer on secondaryContainer" to (DarkColorScheme.onSecondaryContainer to DarkColorScheme.secondaryContainer),
            "Dark tertiary on background" to (DarkColorScheme.tertiary to DarkColorScheme.background),
            "Dark tertiary on surface" to (DarkColorScheme.tertiary to DarkColorScheme.surface),
            "Dark tertiary on NavyPrimaryContainerDark (AcademicPulse)" to (DarkColorScheme.tertiary to DarkColorScheme.primaryContainer),
            "Dark onTertiary on tertiary" to (DarkColorScheme.onTertiary to DarkColorScheme.tertiary),
            "Dark onTertiaryContainer on tertiaryContainer" to (DarkColorScheme.onTertiaryContainer to DarkColorScheme.tertiaryContainer),
            "Dark onBackground on background" to (DarkColorScheme.onBackground to DarkColorScheme.background),
            "Dark onSurface on surface" to (DarkColorScheme.onSurface to DarkColorScheme.surface),
            "Dark onSurface on surfaceVariant" to (DarkColorScheme.onSurface to DarkColorScheme.surfaceVariant),
            "Dark onSurface on surfaceContainerHigh" to (DarkColorScheme.onSurface to DarkColorScheme.surfaceContainerHigh),
            "Dark onSurfaceVariant on background" to (DarkColorScheme.onSurfaceVariant to DarkColorScheme.background),
            "Dark onSurfaceVariant on surface" to (DarkColorScheme.onSurfaceVariant to DarkColorScheme.surface),
            "Dark onSurfaceVariant on surfaceVariant" to (DarkColorScheme.onSurfaceVariant to DarkColorScheme.surfaceVariant),
            "Dark error on surface" to (DarkColorScheme.error to DarkColorScheme.surface),
            "Dark error on errorContainer" to (DarkColorScheme.error to DarkColorScheme.errorContainer),
            "Dark onError on error" to (DarkColorScheme.onError to DarkColorScheme.error),
            "Dark onErrorContainer on errorContainer" to (DarkColorScheme.onErrorContainer to DarkColorScheme.errorContainer),
            // Extended semantic tokens
            "Dark success on surface" to (DarkExtendedColors.success to DarkColorScheme.surface),
            "Dark success on successContainer" to (DarkExtendedColors.success to DarkExtendedColors.successContainer),
            "Dark onSuccess on success" to (DarkExtendedColors.onSuccess to DarkExtendedColors.success),
            "Dark onSuccessContainer on successContainer" to (DarkExtendedColors.onSuccessContainer to DarkExtendedColors.successContainer),
            "Dark warning on surface" to (DarkExtendedColors.warning to DarkColorScheme.surface),
            "Dark warning on warningContainer" to (DarkExtendedColors.warning to DarkExtendedColors.warningContainer),
            "Dark onWarning on warning" to (DarkExtendedColors.onWarning to DarkExtendedColors.warning),
            "Dark onWarningContainer on warningContainer" to (DarkExtendedColors.onWarningContainer to DarkExtendedColors.warningContainer),
            "Dark info on surface" to (DarkExtendedColors.info to DarkColorScheme.surface),
            "Dark info on infoContainer" to (DarkExtendedColors.info to DarkExtendedColors.infoContainer),
            "Dark onInfo on info" to (DarkExtendedColors.onInfo to DarkExtendedColors.info),
            "Dark onInfoContainer on infoContainer" to (DarkExtendedColors.onInfoContainer to DarkExtendedColors.infoContainer),
            "Dark neutral on surface" to (DarkExtendedColors.neutral to DarkColorScheme.surface),
            "Dark neutral on neutralContainer" to (DarkExtendedColors.neutral to DarkExtendedColors.neutralContainer),
            "Dark onNeutral on neutral" to (DarkExtendedColors.onNeutral to DarkExtendedColors.neutral),
            "Dark onNeutralContainer on neutralContainer" to (DarkExtendedColors.onNeutralContainer to DarkExtendedColors.neutralContainer),
            "Dark cyanAccent on surface" to (DarkExtendedColors.cyanAccent to DarkColorScheme.surface),
            "Dark onCyanAccent on cyanAccent" to (DarkExtendedColors.onCyanAccent to DarkExtendedColors.cyanAccent)
        )

        pairs.forEach { (name, pair) ->
            assertContrastAtLeast(name, pair.first, pair.second, 4.5)
        }

        // UI component border contrast >= 3.0:1
        assertContrastAtLeast("Dark outline on surface", DarkColorScheme.outline, DarkColorScheme.surface, 3.0)
        assertContrastAtLeast("Dark outline on background", DarkColorScheme.outline, DarkColorScheme.background, 3.0)
    }

    private fun alphaComposite(foreground: Color, background: Color): Color {
        val a = foreground.alpha.coerceIn(0f, 1f)
        return Color(
            red = foreground.red * a + background.red * (1f - a),
            green = foreground.green * a + background.green * (1f - a),
            blue = foreground.blue * a + background.blue * (1f - a),
            alpha = 1f
        )
    }

    @Test
    fun lightGlassColors_compositedOverLightBackdrops_meetWcagAA() {
        val backdrops = listOf(
            "LightBackground (#F8FAFC)" to LightBackground,
            "SoftBlue (#DBEAFE)" to Color(0xFFDBEAFE),
            "BrightOrbPeak (#BFDBFE)" to Color(0xFFBFDBFE)
        )
        val glassFills = listOf(
            "fillUltraThin" to LightGlassColors.fillUltraThin,
            "fillRegular" to LightGlassColors.fillRegular,
            "fillThick" to LightGlassColors.fillThick,
            "fillHero" to LightGlassColors.fillHero,
            "inputFill" to LightGlassColors.inputFill
        )
        val fallbackFills = listOf(
            "fallbackFillUltraThin" to LightGlassColors.fallbackFillUltraThin,
            "fallbackFillRegular" to LightGlassColors.fallbackFillRegular,
            "fallbackFillThick" to LightGlassColors.fallbackFillThick,
            "fallbackFillHero" to LightGlassColors.fallbackFillHero
        )

        backdrops.forEach { (bgName, backdrop) ->
            (glassFills + fallbackFills).forEach { (fillName, fill) ->
                val compositedSurface = alphaComposite(fill, backdrop)
                assertContrastAtLeast(
                    "LightGlass $fillName/$bgName vs textPrimary",
                    LightGlassColors.textPrimary,
                    compositedSurface,
                    4.5
                )
                assertContrastAtLeast(
                    "LightGlass $fillName/$bgName vs textSecondary",
                    LightGlassColors.textSecondary,
                    compositedSurface,
                    4.5
                )
            }
            val compositedInput = alphaComposite(LightGlassColors.inputFill, backdrop)
            assertContrastAtLeast(
                "LightGlass inputBorder on inputFill/$bgName",
                LightGlassColors.inputBorder,
                compositedInput,
                3.0
            )
            assertContrastAtLeast(
                "LightGlass inputBorderFocused on inputFill/$bgName",
                LightGlassColors.inputBorderFocused,
                compositedInput,
                3.0
            )
        }
    }

    @Test
    fun darkGlassColors_compositedOverDarkBackdrops_meetWcagAA() {
        val backdrops = listOf(
            "DarkBackground (#090F1E)" to DarkBackground,
            "RoyalSecondary (#1E3A8A)" to RoyalSecondary,
            "BrightOrbPeak (#2563EB)" to Color(0xFF2563EB)
        )
        val glassFills = listOf(
            "fillUltraThin" to DarkGlassColors.fillUltraThin,
            "fillRegular" to DarkGlassColors.fillRegular,
            "fillThick" to DarkGlassColors.fillThick,
            "fillHero" to DarkGlassColors.fillHero,
            "inputFill" to DarkGlassColors.inputFill
        )
        val fallbackFills = listOf(
            "fallbackFillUltraThin" to DarkGlassColors.fallbackFillUltraThin,
            "fallbackFillRegular" to DarkGlassColors.fallbackFillRegular,
            "fallbackFillThick" to DarkGlassColors.fallbackFillThick,
            "fallbackFillHero" to DarkGlassColors.fallbackFillHero
        )

        backdrops.forEach { (bgName, backdrop) ->
            (glassFills + fallbackFills).forEach { (fillName, fill) ->
                val compositedSurface = alphaComposite(fill, backdrop)
                assertContrastAtLeast(
                    "DarkGlass $fillName/$bgName vs textPrimary",
                    DarkGlassColors.textPrimary,
                    compositedSurface,
                    4.5
                )
                assertContrastAtLeast(
                    "DarkGlass $fillName/$bgName vs textSecondary",
                    DarkGlassColors.textSecondary,
                    compositedSurface,
                    4.5
                )
            }
            val compositedInput = alphaComposite(DarkGlassColors.inputFill, backdrop)
            assertContrastAtLeast(
                "DarkGlass inputBorder on inputFill/$bgName",
                DarkGlassColors.inputBorder,
                compositedInput,
                3.0
            )
            assertContrastAtLeast(
                "DarkGlass inputBorderFocused on inputFill/$bgName",
                DarkGlassColors.inputBorderFocused,
                compositedInput,
                3.0
            )
        }
    }

    @Test
    fun glassHeroBackdropCard_sapphireFrostOverBrightOrbs_meetsWcagAA() {
        // GlassHeroBackdropCard uses Color(0xFF0E2352).copy(alpha = 0.44f) as its Haze tint
        val heroTint = Color(0xFF0E2352).copy(alpha = 0.44f)
        val heroFallbackTint = Color(0xFF0E2352).copy(alpha = 0.78f)
        // Brightest orbs inside the hero card backdrop
        val brightOrbs = listOf(
            "CyanOrb (#38BDF8)" to Color(0xFF38BDF8),
            "OrangeOrb (#F97316)" to Color(0xFFF97316),
            "BlueOrb (#2563EB)" to Color(0xFF2563EB),
            "SkyBlueOrb (#60A5FA)" to Color(0xFF60A5FA)
        )
        val textOnHero = Color.White

        brightOrbs.forEach { (orbName, orbColor) ->
            val compositedHaze = alphaComposite(heroTint, orbColor)
            assertContrastAtLeast(
                "HeroCard hazeTint over $orbName vs White",
                textOnHero,
                compositedHaze,
                4.5
            )
            val compositedFallback = alphaComposite(heroFallbackTint, orbColor)
            assertContrastAtLeast(
                "HeroCard fallbackTint over $orbName vs White",
                textOnHero,
                compositedFallback,
                4.5
            )
        }
    }

    @Test
    fun glassHeroBackdropCard_lightPastelOverBrightOrbs_meetsWcagAA() {
        val pastelVeil = Color.White.copy(alpha = 0.46f)
        val pastelOrbs = listOf(
            "SkyOrb (#BFDBFE)" to Color(0xFFBFDBFE),
            "RoyalSkyOrb (#60A5FA)" to Color(0xFF60A5FA),
            "WarmPeachBase (#FDE8D4)" to Color(0xFFFDE8D4),
            "CreamGoldBase (#FEF3C7)" to Color(0xFFFEF3C7),
            "CyanMist (#E6F4FE)" to Color(0xFFE6F4FE)
        )
        pastelOrbs.forEach { (orbName, orbColor) ->
            val composited = alphaComposite(pastelVeil, orbColor)
            assertContrastAtLeast(
                "PastelHero NavyPrimary over $orbName",
                NavyPrimary,
                composited,
                4.5
            )
            assertContrastAtLeast(
                "PastelHero RoyalSecondary over $orbName",
                RoyalSecondary,
                composited,
                4.5
            )
        }
        assertContrastAtLeast(
            "PastelHero primary CTA (#1D4ED8) vs White",
            Color.White,
            Color(0xFF1D4ED8),
            4.5
        )
    }

    @Test
    fun readabilityScrim_compositedOverBrandGradients_meetsWcagAA() {
        val brandStops = listOf(
            "RoyalSecondary (#1E3A8A)" to Color(0xFF1E3A8A),
            "BrightBlue (#2563EB)" to Color(0xFF2563EB),
            "OceanCyan (#0284C7)" to Color(0xFF0284C7)
        )

        brandStops.forEach { (stopName, stopColor) ->
            val lightScrimMid = alphaComposite(
                LightGlassColors.readabilityScrim.copy(alpha = LightGlassColors.readabilityScrim.alpha * 0.65f),
                stopColor
            )
            val lightScrimBottom = alphaComposite(LightGlassColors.readabilityScrim, stopColor)
            assertContrastAtLeast(
                "Light readabilityScrim mid/$stopName vs textOnGradient",
                LightGlassColors.textOnGradient,
                lightScrimMid,
                4.5
            )
            assertContrastAtLeast(
                "Light readabilityScrim bottom/$stopName vs textOnGradient",
                LightGlassColors.textOnGradient,
                lightScrimBottom,
                4.5
            )

            val darkScrimMid = alphaComposite(
                DarkGlassColors.readabilityScrim.copy(alpha = DarkGlassColors.readabilityScrim.alpha * 0.65f),
                stopColor
            )
            val darkScrimBottom = alphaComposite(DarkGlassColors.readabilityScrim, stopColor)
            assertContrastAtLeast(
                "Dark readabilityScrim mid/$stopName vs textOnGradient",
                DarkGlassColors.textOnGradient,
                darkScrimMid,
                4.5
            )
            assertContrastAtLeast(
                "Dark readabilityScrim bottom/$stopName vs textOnGradient",
                DarkGlassColors.textOnGradient,
                darkScrimBottom,
                4.5
            )
        }
    }

    // ========================================================================
    // 2. Typography & Touch Target Invariants (Apple Design Skill Lens 1 & 3)
    // ========================================================================

    @Test
    fun typographyAndSpacing_meetAppleDesignAndMaterialAccessibilityFloors() {
        val allStyles = listOf(
            CampusTypography.displayLarge,
            CampusTypography.displayMedium,
            CampusTypography.displaySmall,
            CampusTypography.headlineLarge,
            CampusTypography.headlineMedium,
            CampusTypography.headlineSmall,
            CampusTypography.titleLarge,
            CampusTypography.titleMedium,
            CampusTypography.titleSmall,
            CampusTypography.bodyLarge,
            CampusTypography.bodyMedium,
            CampusTypography.bodySmall,
            CampusTypography.labelLarge,
            CampusTypography.labelMedium,
            CampusTypography.labelSmall
        )

        val disallowedWeights = setOf(FontWeight.Thin, FontWeight.ExtraLight, FontWeight.Light)

        allStyles.forEach { style ->
            assertTrue("Font size ${style.fontSize} below 11sp floor", style.fontSize.value >= 11f)
            assertFalse("Avoid Thin/Light weights for legibility", style.fontWeight in disallowedWeights)
        }

        assertTrue("bodyMedium must be >= 14sp", CampusTypography.bodyMedium.fontSize.value >= 14f)
        assertTrue("bodyLarge must be >= 16sp", CampusTypography.bodyLarge.fontSize.value >= 16f)
        assertTrue("minTouchTarget must be >= 48dp", CampusSpacing.minTouchTarget >= 48.dp)

        // Tabular numeral feature settings on data styles
        assertEquals("tnum", CampusTextStyles.tabularDisplay.fontFeatureSettings)
        assertEquals("tnum", CampusTextStyles.tabularMetric.fontFeatureSettings)
        assertEquals("tnum", CampusTextStyles.tabularBody.fontFeatureSettings)
        assertEquals("tnum", CampusTextStyles.tabularLabel.fontFeatureSettings)
        assertEquals("tnum", CampusTextStyles.courseCode.fontFeatureSettings)
    }

    // ========================================================================
    // 3. RBAC Isolation Across All 7 Roles
    // ========================================================================

    @Test
    fun rbac_allSevenRoles_enforceStrictRouteAndNavIsolation() {
        val adminOnlyRoutes = listOf(
            CampusRoute.AdminDashboard,
            CampusRoute.UserManagement,
            CampusRoute.UserDetailAdmin("u-student-1"),
            CampusRoute.FacultyManagement,
            CampusRoute.DepartmentManagement,
            CampusRoute.CourseManagementAdmin,
            CampusRoute.EnrollmentManagement,
            CampusRoute.RolesPermissions,
            CampusRoute.SystemAnalytics,
            CampusRoute.AuditLogs,
            CampusRoute.SystemSettings
        )

        // Every role's bottom nav has <= 5 tabs, bilingual labels, and only authorized routes
        UserRole.entries.forEach { role ->
            val tabs = bottomNavTabsForRole(role)
            assertTrue("Role $role should have 3..5 bottom nav tabs", tabs.size in 3..5)
            tabs.forEach { tab ->
                assertTrue("Role $role must be allowed to access own tab ${tab.route}", CampusRbac.canAccessRoute(role, tab.route))
                assertTrue("Tab EN label blank for $role", tab.labelEn.isNotBlank())
                assertTrue("Tab AR label blank for $role", tab.labelAr.isNotBlank())
            }
            assertTrue("Role $role must be allowed to access its home route", CampusRbac.canAccessRoute(role, homeRouteForRole(role)))
        }

        // Student exact 5 bottom nav tabs with Home centered: Academics, Community, Home, Notifications, Profile
        val studentTabLabels = bottomNavTabsForRole(UserRole.STUDENT).map { it.labelEn }
        assertEquals(listOf("Academics", "Community", "Home", "Notifications", "Profile"), studentTabLabels)

        // Non-admin roles are strictly blocked from all Admin routes
        UserRole.entries.filter { it != UserRole.ADMIN }.forEach { nonAdmin ->
            adminOnlyRoutes.forEach { route ->
                assertFalse("$nonAdmin must NOT access $route", CampusRbac.canAccessRoute(nonAdmin, route))
            }
        }
        adminOnlyRoutes.forEach { route ->
            assertTrue("ADMIN must access $route", CampusRbac.canAccessRoute(UserRole.ADMIN, route))
        }

        // Student restrictions
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.InstructorHome))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.GradeManagement))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.GradeEntry("c-cs401")))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.GradeApprovalQueue))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.GradePublishing))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.MarkAttendance("c-cs401")))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.CourseRoster("c-cs401")))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.CreateAnnouncement()))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.StudentAffairsDashboard))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.AcademicAffairsDashboard))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.DeptHeadDashboard))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.SupportAgentDashboard))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STUDENT, CampusRoute.StaffRequestReview("REQ-1001")))

        // Teaching Assistant permissions & boundaries
        assertTrue(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.InstructorHome))
        assertTrue(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.GradeManagement))
        assertTrue(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.GradeEntry("c-cs401")))
        assertTrue(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.MarkAttendance("c-cs401")))
        assertTrue(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.CreateAnnouncement()))
        assertFalse(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.GradeApprovalQueue))
        assertFalse(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.GradePublishing))
        assertFalse(CampusRbac.canAccessRoute(UserRole.TEACHING_ASSISTANT, CampusRoute.DeptHeadDashboard))

        // Department Head permissions & boundaries
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_DEPT_HEAD, CampusRoute.DeptHeadDashboard))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_DEPT_HEAD, CampusRoute.GradeApprovalQueue))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_DEPT_HEAD, CampusRoute.GradeManagement))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STAFF_DEPT_HEAD, CampusRoute.GradePublishing))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STAFF_DEPT_HEAD, CampusRoute.SupportAgentDashboard))

        // Academic Affairs permissions & boundaries
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_ACADEMIC_AFFAIRS, CampusRoute.AcademicAffairsDashboard))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_ACADEMIC_AFFAIRS, CampusRoute.GradePublishing))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_ACADEMIC_AFFAIRS, CampusRoute.GradeApprovalQueue))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STAFF_ACADEMIC_AFFAIRS, CampusRoute.StudentAffairsDashboard))

        // Student Affairs & Support boundaries
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_STUDENT_AFFAIRS, CampusRoute.StudentAffairsDashboard))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_STUDENT_AFFAIRS, CampusRoute.StaffRequestReview("REQ-1")))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STAFF_STUDENT_AFFAIRS, CampusRoute.GradeManagement))
        assertTrue(CampusRbac.canAccessRoute(UserRole.STAFF_SUPPORT, CampusRoute.SupportAgentDashboard))
        assertFalse(CampusRbac.canAccessRoute(UserRole.STAFF_SUPPORT, CampusRoute.GradeManagement))
    }

    @Test
    fun appState_startsUnauthenticated_blocksProtectedNavigationAndMutations() {
        val state = CampusAppState()
        val initial = state.uiState.value

        assertFalse(initial.isAuthenticated)
        assertTrue(initial.currentUser.id.isBlank())
        assertTrue(initial.data.courses.isEmpty())
        assertTrue(initial.data.grades.isEmpty())
        assertTrue(initial.data.adminRequests.isEmpty())
        assertTrue(initial.data.users.isEmpty())

        val allowed = state.navigateTo(CampusRoute.AdminDashboard)
        assertFalse("Unauthenticated navigation to AdminDashboard must be denied", allowed)
        assertEquals(CampusRoute.Welcome, state.uiState.value.currentRoute)
        assertTrue(state.uiState.value.isBannerError)

        var createdUser: User? = User.empty()
        state.adminCreateUser("Test", "test@sgu.edu.eg", "Pass123!", UserRole.STUDENT) { created ->
            createdUser = created
        }
        assertNull(createdUser)

        var assignmentOk: Boolean? = null
        state.submitAssignment("a-1", "Homework note") { ok -> assignmentOk = ok }
        assertEquals(false, assignmentOk)
    }

    // ========================================================================
    // 4. Grade Governance Visibility Isolation (Student vs Faculty/Admin)
    // ========================================================================

    @Test
    fun gradeVisibility_studentRoleOnlySeesPublishedGrades() {
        fun sampleGrade(id: String, score: Double, letter: String, status: GradeStatus) = GradeItem(
            id = id,
            courseId = "c-1",
            courseCode = "CS401",
            courseNameEn = "Distributed Systems",
            courseNameAr = "الأنظمة الموزعة",
            assessmentNameEn = "Final Exam",
            assessmentNameAr = "الامتحان النهائي",
            score = score,
            maxScore = 100.0,
            weightPercentage = 50,
            letterGrade = letter,
            status = status,
            semesterEn = "Spring 2027",
            semesterAr = "ربيع 2027",
            updatedAt = "2027-01-10T10:00:00Z",
            studentId = "stu-1",
            studentNameEn = "Yousef Mansour",
            studentNameAr = "يوسف منصور"
        )

        val allGrades = listOf(
            sampleGrade("gr-draft", 65.0, "D+", GradeStatus.DRAFT),
            sampleGrade("gr-sub", 78.0, "C+", GradeStatus.SUBMITTED),
            sampleGrade("gr-app", 86.0, "B+", GradeStatus.APPROVED),
            sampleGrade("gr-pub", 95.0, "A+", GradeStatus.PUBLISHED)
        )
        val snapshot = CampusDataSnapshot(grades = allGrades)
        val studentUser = User.empty().copy(id = "stu-1", role = UserRole.STUDENT)
        val taUser = User.empty().copy(id = "ta-1", role = UserRole.TEACHING_ASSISTANT)
        val deptHeadUser = User.empty().copy(id = "dh-1", role = UserRole.STAFF_DEPT_HEAD)

        val studentState = CampusUiState(isAuthenticated = true, currentUser = studentUser, data = snapshot)
        assertEquals(listOf("gr-pub"), studentState.visibleGradesForCurrentUser.map { it.id })

        val taState = CampusUiState(isAuthenticated = true, currentUser = taUser, data = snapshot)
        assertEquals(4, taState.visibleGradesForCurrentUser.size)

        val deptHeadState = CampusUiState(isAuthenticated = true, currentUser = deptHeadUser, data = snapshot)
        assertEquals(4, deptHeadState.visibleGradesForCurrentUser.size)
    }

    // ========================================================================
    // 5. Bilingual English / Arabic Completeness & Zero Lorem Ipsum
    // ========================================================================

    @Test
    fun enumLabelsAndBilingualHelper_allPresentAndNoLoremIpsum() {
        assertEquals("Hello", bi("Hello", "مرحباً", isArabic = false))
        assertEquals("مرحباً", bi("Hello", "مرحباً", isArabic = true))

        val arabicRegex = Regex("[\\u0600-\\u06FF]")
        fun checkBi(label: String, en: String, ar: String) {
            assertTrue("EN blank for $label", en.isNotBlank())
            assertTrue("AR blank for $label", ar.isNotBlank())
            assertTrue("AR missing Arabic script for $label: '$ar'", arabicRegex.containsMatchIn(ar))
            assertFalse("Lorem ipsum found in EN ($label)", en.contains("lorem ipsum", ignoreCase = true))
            assertFalse("Lorem ipsum found in AR ($label)", ar.contains("lorem ipsum", ignoreCase = true))
        }

        UserRole.entries.forEach { checkBi("UserRole.$it", it.displayNameEn, it.displayNameAr) }
        GradeStatus.entries.forEach { checkBi("GradeStatus.$it", it.labelEn, it.labelAr) }
        AssignmentStatus.entries.forEach { checkBi("AssignmentStatus.$it", it.labelEn, it.labelAr) }
        AttendanceStatus.entries.forEach { checkBi("AttendanceStatus.$it", it.labelEn, it.labelAr) }
        RequestStatus.entries.forEach { checkBi("RequestStatus.$it", it.labelEn, it.labelAr) }
        TicketPriority.entries.forEach { checkBi("TicketPriority.$it", it.labelEn, it.labelAr) }
        TicketStatus.entries.forEach { checkBi("TicketStatus.$it", it.labelEn, it.labelAr) }
        AnnouncementScope.entries.forEach { checkBi("AnnouncementScope.$it", it.labelEn, it.labelAr) }
    }

    // ========================================================================
    // 6. Repository Helpers & Live Backend Grade / Auth Integration
    // ========================================================================

    @Test
    fun repositoryDomainHelpers_gpaAndLetterGrades_areAccurate() {
        assertEquals("A+", CampusRepository.scoreToLetterGrade(96.0))
        assertEquals("A", CampusRepository.scoreToLetterGrade(91.5))
        assertEquals("B+", CampusRepository.scoreToLetterGrade(82.0))
        assertEquals("F", CampusRepository.scoreToLetterGrade(44.0))

        assertEquals(4.0, CampusRepository.letterToGradePoints("A"), 0.001)
        assertEquals(3.7, CampusRepository.letterToGradePoints("A-"), 0.001)
        assertEquals(3.3, CampusRepository.letterToGradePoints("B+"), 0.001)

        val gpa = CampusRepository.calculateGpa(listOf(3 to 4.0, 3 to 3.7, 3 to 3.3, 3 to 4.0))
        assertEquals(3.75, gpa, 0.01)
        assertEquals(0.0, CampusRepository.calculateGpa(emptyList()), 0.001)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun appState_repositoryAndSyncService_endToEndFailClosedAndLiveAuth() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val server = MockWebServer()
        try {
            server.dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val path = request.requestUrl?.encodedPath.orEmpty()
                    return when {
                        path.endsWith("/auth/login") && request.method == "POST" -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "data": {
                                    "user": {
                                      "id": "adm-1",
                                      "public_id": "01JADMIN1",
                                      "name": "System Admin",
                                      "email": "admin@sgu.edu.eg"
                                    },
                                    "access_token": "acc-adm",
                                    "refresh_token": "ref-adm"
                                  }
                                }
                                """.trimIndent()
                            )
                        path.endsWith("/auth/me") && (request.method == "GET" || request.method == "PATCH") -> MockResponse()
                            .setResponseCode(200)
                            .setBody(
                                """
                                {
                                  "data": {
                                    "id": "adm-1",
                                    "public_id": "01JADMIN1",
                                    "name": "System Admin",
                                    "email": "admin@sgu.edu.eg",
                                    "roles": [{"id": "1", "slug": "admin", "name": "System Admin"}]
                                  }
                                }
                                """.trimIndent()
                            )
                        path.endsWith("/auth/logout") && request.method == "POST" -> MockResponse()
                            .setResponseCode(200)
                            .setBody("{}")
                        path.endsWith("/sync/delta") -> MockResponse()
                            .setResponseCode(200)
                            .setBody("""{"data":{"server_time":"2026-11-27T18:00:00Z","entities":{}}}""")
                        path.endsWith("/grades") && request.method == "POST" -> MockResponse()
                            .setResponseCode(201)
                            .setBody(
                                """
                                {
                                  "data": {
                                    "id": "gr-99",
                                    "public_id": "gr-99",
                                    "enrollment_id": "enr-1",
                                    "course_offering_id": "off-1",
                                    "student_id": "stu-1",
                                    "numeric_score": 94.0,
                                    "letter_grade": "A",
                                    "status": "draft"
                                  }
                                }
                                """.trimIndent()
                            )
                        path.endsWith("/grades/gr-99") && request.method == "PUT" -> {
                            val reqBody = request.body.readUtf8()
                            val nextStatus = when {
                                reqBody.contains("submitted") -> "submitted"
                                reqBody.contains("approved") -> "approved"
                                reqBody.contains("published") -> "published"
                                else -> "draft"
                            }
                            MockResponse()
                                .setResponseCode(200)
                                .setBody(
                                    """
                                    {
                                      "data": {
                                        "id": "gr-99",
                                        "public_id": "gr-99",
                                        "enrollment_id": "enr-1",
                                        "course_offering_id": "off-1",
                                        "student_id": "stu-1",
                                        "numeric_score": 94.0,
                                        "letter_grade": "A",
                                        "status": "$nextStatus"
                                      }
                                    }
                                    """.trimIndent()
                                )
                        }
                        path.endsWith("/grades/gr-99/publish") -> MockResponse()
                            .setResponseCode(200)
                            .setBody("""{"data":{"id":"gr-99","public_id":"gr-99","numeric_score":94.0,"letter_grade":"A","status":"published"}}""")
                        else -> MockResponse().setResponseCode(200).setBody("""{"data":[]}""")
                    }
                }
            }
            server.start()

            fun awaitUntil(condition: () -> Boolean) {
                val deadline = System.currentTimeMillis() + 5_000
                while (System.currentTimeMillis() < deadline) {
                    if (condition()) return
                    Thread.sleep(15)
                }
                assertTrue("Timed out waiting for state update", condition())
            }

            val tokens = InMemoryTokenStorage()
            val apiClient = CampusApiClient(
                tokenStorage = tokens,
                baseUrl = server.url("/api/api/v1").toString()
            )
            val state = CampusAppState(
                repository = CampusRepository(),
                syncService = RemoteCampusSyncService(apiClient, tokens)
            )

            assertTrue(state.loginWithCredentials("admin@sgu.edu.eg", "AdminPass123!"))
            awaitUntil { state.uiState.value.isAuthenticated }
            assertEquals(UserRole.ADMIN, state.uiState.value.currentUser.role)
            assertEquals(CampusRoute.AdminDashboard, state.uiState.value.currentRoute)

            // Theme & locale toggles flip cleanly.
            state.toggleDarkTheme()
            assertTrue(state.uiState.value.isDarkTheme)
            state.toggleLanguage()
            awaitUntil { state.uiState.value.isArabic }
            assertTrue(state.uiState.value.isArabic)

            // Grade lifecycle (Draft -> Submitted -> Rejected -> Draft -> Submitted -> Approved -> Published)
            var createdOk = false
            state.createGrade(courseId = "off-1", studentId = "stu-1", numericScore = 94.0) { ok ->
                createdOk = ok
            }
            awaitUntil { createdOk && state.uiState.value.data.grades.any { it.id == "gr-99" } }
            assertEquals(GradeStatus.DRAFT, state.uiState.value.data.grades.first { it.id == "gr-99" }.status)

            state.submitGradeForApproval("gr-99")
            awaitUntil { state.uiState.value.data.grades.first { it.id == "gr-99" }.status == GradeStatus.SUBMITTED }

            state.rejectGradeToDraft("gr-99", "Verify rubric curve")
            awaitUntil { state.uiState.value.data.grades.first { it.id == "gr-99" }.status == GradeStatus.DRAFT }

            state.submitGradeForApproval("gr-99")
            awaitUntil { state.uiState.value.data.grades.first { it.id == "gr-99" }.status == GradeStatus.SUBMITTED }

            state.approveGrade("gr-99")
            awaitUntil { state.uiState.value.data.grades.first { it.id == "gr-99" }.status == GradeStatus.APPROVED }

            state.publishGrade("gr-99")
            awaitUntil { state.uiState.value.data.grades.first { it.id == "gr-99" }.status == GradeStatus.PUBLISHED }

            state.logout()
            assertFalse(state.uiState.value.isAuthenticated)
            assertEquals(CampusRoute.Welcome, state.uiState.value.currentRoute)
            assertTrue(state.uiState.value.data.grades.isEmpty())
        } finally {
            server.shutdown()
            Dispatchers.resetMain()
        }
    }
}
