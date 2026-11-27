package com.example.sgumobile

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sgumobile.data.CampusRepository
import com.example.sgumobile.data.SampleData
import com.example.sgumobile.model.*
import com.example.sgumobile.navigation.CampusRbac
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.navigation.bottomNavTabsForRole
import com.example.sgumobile.navigation.homeRouteForRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.theme.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow

/**
 * Automated Wave 1 QA & Apple Design Skill Verification Suite for SGU (El Saleheya El Gadida University).
 *
 * Verifies:
 * 1. Exact WCAG 2.1 contrast ratios for EVERY Light & Dark color pair in ui/theme/Color.kt & Theme.kt.
 * 2. Typography scale floors (>= 11sp minimum, >= 14sp body, no Thin/Light weights, tabular numerals) & 48dp touch targets.
 * 3. Strict RBAC isolation across all 7 UserRoles (routes, bottom nav tabs, and guarded mutations).
 * 4. Complete Grade Governance lifecycle (Draft -> Submitted -> Approved -> Published) & student visibility isolation.
 * 5. Bilingual EN/AR completeness & zero Lorem Ipsum across SampleData and bi() helpers.
 * 6. Interactive CampusAppState & CampusRepository CRUD mutations across all campus modules.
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
    fun appState_navigateToUnauthorizedRoute_blocksAndSetsPermissionDenied() {
        val state = CampusAppState()
        state.loginAsRole(UserRole.STUDENT)

        val allowed = state.navigateTo(CampusRoute.AdminDashboard)
        assertFalse("Student navigation to AdminDashboard must be denied", allowed)
        assertEquals(CampusRoute.AdminDashboard, state.uiState.value.permissionDeniedRoute)
        assertEquals(CampusRoute.StudentHome, state.uiState.value.currentRoute)

        state.clearPermissionDenied()
        assertNull(state.uiState.value.permissionDeniedRoute)
    }

    // ========================================================================
    // 4. Grade Governance Workflow (Draft -> Submitted -> Approved -> Published)
    // ========================================================================

    @Test
    fun gradeWorkflow_draftSubmittedApprovedPublished_andStudentVisibilityIsolation() {
        val state = CampusAppState()

        // Step 0: Student only sees PUBLISHED grades (never DRAFT, SUBMITTED, or APPROVED)
        state.loginAsRole(UserRole.STUDENT)
        val initialVisible = state.uiState.value.visibleGradesForCurrentUser
        assertTrue("Student should see initial published grades", initialVisible.isNotEmpty())
        assertTrue(
            "Student must ONLY see PUBLISHED grades",
            initialVisible.all { it.status == GradeStatus.PUBLISHED }
        )
        assertTrue(
            "Repository should include non-published grades hidden from students",
            state.uiState.value.data.grades.any { it.status != GradeStatus.PUBLISHED }
        )
        // Student cannot mutate or submit grades
        assertFalse(state.updateStudentGrade("gr-6", 28.0, 28.0, 38.0))
        assertFalse(state.submitGradeForApproval("gr-6"))

        // Step 1: Teaching Assistant edits DRAFT row gr-6 and submits -> SUBMITTED
        state.loginAsRole(UserRole.TEACHING_ASSISTANT)
        assertTrue(state.updateStudentGrade("gr-6", 28.0, 28.0, 38.0))
        val edited = state.uiState.value.data.studentGradeRows.first { it.id == "gr-6" }
        assertEquals(94.0, edited.totalScore, 0.01)
        assertEquals("A", edited.letterGrade)
        assertEquals(GradeStatus.DRAFT, edited.status)

        assertTrue(state.submitGradeForApproval("gr-6"))
        assertEquals(GradeStatus.SUBMITTED, state.uiState.value.data.studentGradeRows.first { it.id == "gr-6" }.status)
        // TA cannot approve or publish
        assertFalse(state.approveGrade("gr-6"))
        assertFalse(state.publishGrade("gr-6"))

        // Step 2: Department Head rejects back to DRAFT, TA re-submits, Dept Head approves -> APPROVED
        state.loginAsRole(UserRole.STAFF_DEPT_HEAD)
        assertTrue(state.rejectGradeToDraft("gr-6", "Verify rubric curve", "مراجعة توزيع الدرجات"))
        assertEquals(GradeStatus.DRAFT, state.uiState.value.data.studentGradeRows.first { it.id == "gr-6" }.status)

        state.loginAsRole(UserRole.TEACHING_ASSISTANT)
        assertTrue(state.submitGradeForApproval("gr-6"))
        assertEquals(GradeStatus.SUBMITTED, state.uiState.value.data.studentGradeRows.first { it.id == "gr-6" }.status)

        state.loginAsRole(UserRole.STAFF_DEPT_HEAD)
        assertTrue(state.approveGrade("gr-6"))
        assertEquals(GradeStatus.APPROVED, state.uiState.value.data.studentGradeRows.first { it.id == "gr-6" }.status)
        // Dept Head cannot publish directly
        assertFalse(state.publishGrade("gr-6"))

        // Step 3: Academic Affairs publishes -> PUBLISHED + student notification + audit log
        val beforeGradeCount = state.uiState.value.data.grades.size
        val beforeNotifCount = state.uiState.value.data.notifications.size
        val beforeAuditCount = state.uiState.value.data.auditLogs.size

        state.loginAsRole(UserRole.STAFF_ACADEMIC_AFFAIRS)
        assertTrue(state.publishGrade("gr-6"))
        assertEquals(GradeStatus.PUBLISHED, state.uiState.value.data.studentGradeRows.first { it.id == "gr-6" }.status)
        assertEquals(beforeGradeCount + 1, state.uiState.value.data.grades.size)
        assertEquals(beforeNotifCount + 1, state.uiState.value.data.notifications.size)
        assertEquals(beforeAuditCount + 1, state.uiState.value.data.auditLogs.size)

        // Step 4: Student now sees the newly published grade
        state.loginAsRole(UserRole.STUDENT)
        assertEquals(initialVisible.size + 1, state.uiState.value.visibleGradesForCurrentUser.size)
        assertTrue(state.uiState.value.visibleGradesForCurrentUser.all { it.status == GradeStatus.PUBLISHED })
    }

    // ========================================================================
    // 5. Bilingual English / Arabic Completeness & Zero Lorem Ipsum
    // ========================================================================

    @Test
    fun sampleData_bilingualCompleteness_allRolesPresent_andNoLoremIpsum() {
        assertEquals("Hello", bi("Hello", "مرحباً", isArabic = false))
        assertEquals("مرحباً", bi("Hello", "مرحباً", isArabic = true))

        // All 7 roles have a demo user
        UserRole.entries.forEach { role ->
            val user = SampleData.userForRole(role)
            assertEquals("Demo user missing for role $role", role, user.role)
        }

        val arabicRegex = Regex("[\\u0600-\\u06FF]")
        fun checkBi(label: String, en: String, ar: String) {
            assertTrue("EN blank for $label", en.isNotBlank())
            assertTrue("AR blank for $label", ar.isNotBlank())
            assertTrue("AR missing Arabic script for $label: '$ar'", arabicRegex.containsMatchIn(ar))
            assertFalse("Lorem ipsum found in EN ($label)", en.contains("lorem ipsum", ignoreCase = true))
            assertFalse("Lorem ipsum found in AR ($label)", ar.contains("lorem ipsum", ignoreCase = true))
        }

        SampleData.users.forEach { u ->
            checkBi("User ${u.id} name", u.nameEn, u.nameAr)
            checkBi("User ${u.id} faculty", u.facultyEn, u.facultyAr)
            checkBi("User ${u.id} dept", u.departmentEn, u.departmentAr)
        }
        SampleData.courses.forEach { c ->
            checkBi("Course ${c.code} name", c.nameEn, c.nameAr)
            checkBi("Course ${c.code} instructor", c.instructorEn, c.instructorAr)
        }
        SampleData.assignments.forEach { a ->
            checkBi("Assignment ${a.id}", a.titleEn, a.titleAr)
            checkBi("Assignment desc ${a.id}", a.descriptionEn, a.descriptionAr)
        }
        SampleData.grades.forEach { g ->
            checkBi("Grade ${g.id}", g.assessmentNameEn, g.assessmentNameAr)
        }
        SampleData.announcements.forEach { a ->
            checkBi("Announcement ${a.id}", a.titleEn, a.titleAr)
            checkBi("Announcement body ${a.id}", a.bodyEn, a.bodyAr)
        }
        SampleData.campusEvents.forEach { e ->
            checkBi("Event ${e.id}", e.titleEn, e.titleAr)
            checkBi("Event location ${e.id}", e.locationEn, e.locationAr)
        }
        SampleData.libraryBooks.forEach { b ->
            checkBi("Book ${b.id}", b.titleEn, b.titleAr)
            checkBi("Book author ${b.id}", b.authorEn, b.authorAr)
        }
        SampleData.universityServices.forEach { s ->
            checkBi("Service ${s.id}", s.nameEn, s.nameAr)
        }
        SampleData.adminRequests.forEach { r ->
            checkBi("Request ${r.id}", r.titleEn, r.titleAr)
            r.timeline.forEach { step ->
                checkBi("Request ${r.id} timeline ${step.id}", step.titleEn, step.titleAr)
            }
        }
        SampleData.supportTickets.forEach { t ->
            checkBi("Ticket ${t.id}", t.subjectEn, t.subjectAr)
        }
        SampleData.faqs.forEach { f ->
            checkBi("FAQ ${f.id}", f.questionEn, f.questionAr)
            checkBi("FAQ ans ${f.id}", f.answerEn, f.answerAr)
        }
        SampleData.socialPosts.forEach { p ->
            checkBi("Post ${p.id}", p.contentEn, p.contentAr)
        }
        SampleData.studentGroups.forEach { g ->
            checkBi("Group ${g.id}", g.nameEn, g.nameAr)
        }
        SampleData.universityClubs.forEach { c ->
            checkBi("Club ${c.id}", c.nameEn, c.nameAr)
        }
        SampleData.notifications.forEach { n ->
            checkBi("Notification ${n.id}", n.titleEn, n.titleAr)
            checkBi("Notification body ${n.id}", n.bodyEn, n.bodyAr)
        }
        SampleData.faculties.forEach { f ->
            checkBi("Faculty ${f.id}", f.nameEn, f.nameAr)
        }
        SampleData.departments.forEach { d ->
            checkBi("Department ${d.id}", d.nameEn, d.nameAr)
        }
        SampleData.auditLogs.forEach { l ->
            checkBi("AuditLog ${l.id}", l.actionEn, l.actionAr)
        }
    }

    // ========================================================================
    // 6. Repository Helpers & CampusAppState CRUD Mutations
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

    @Test
    fun appState_authProfileCoursesChatRequestsSupportSocialLibraryAndAdminCrud() {
        val state = CampusAppState()

        // Auth & Password Recovery
        state.completeOnboarding()
        assertEquals(CampusRoute.Welcome, state.uiState.value.currentRoute)
        assertFalse(state.requestPasswordReset("invalid-email"))
        assertTrue(state.requestPasswordReset("yousef.mansour@sgu.edu.eg"))
        assertEquals(CampusRoute.OtpVerification, state.uiState.value.currentRoute)
        assertFalse(state.verifyOtp("12"))
        assertTrue(state.verifyOtp("482910"))
        assertEquals(CampusRoute.ResetPassword, state.uiState.value.currentRoute)
        assertFalse(state.resetPassword("123"))
        assertTrue(state.resetPassword("SguPortal2026!"))
        assertTrue(state.loginWithCredentials("20230418", "password123"))
        assertTrue(state.uiState.value.isAuthenticated)
        assertEquals(UserRole.STUDENT, state.uiState.value.currentUser.role)
        assertTrue(state.loginWithCredentials("admin", "password123"))
        assertEquals(UserRole.ADMIN, state.uiState.value.currentUser.role)
        assertTrue(state.loginWithCredentials("ta", "password123"))
        assertEquals(UserRole.TEACHING_ASSISTANT, state.uiState.value.currentUser.role)
        assertFalse(state.loginWithCredentials("unknown_non_student", "password123"))
        assertTrue(state.loginWithCredentials("20230418", "password123"))

        // Theme (Light-only enforced), Locale & Simulation Mode
        state.toggleDarkTheme()
        assertFalse(state.uiState.value.isDarkTheme)
        state.toggleLanguage()
        assertTrue(state.uiState.value.isArabic)
        state.setSimulationMode(UiSimulationMode.LOADING)
        assertEquals(UiSimulationMode.LOADING, state.uiState.value.simulationMode)
        state.setSimulationMode(UiSimulationMode.NORMAL)

        // Profile & Active Sessions
        state.updateProfile("Yousef A. Mansour", "يوسف أ. منصور", "+20 100 999 0000", "Updated bio", "نبذة محدثة")
        assertEquals("Yousef A. Mansour", state.uiState.value.currentUser.nameEn)
        state.revokeAllOtherSessions()
        assertEquals(1, state.uiState.value.data.activeSessions.size)
        assertTrue(state.uiState.value.data.activeSessions.first().isCurrent)

        // Courses & Assignments
        state.enrollInCourse("c-cs418")
        assertTrue(state.uiState.value.data.courses.first { it.id == "c-cs418" }.isEnrolled)
        state.dropCourse("c-cs418")
        assertFalse(state.uiState.value.data.courses.first { it.id == "c-cs418" }.isEnrolled)
        state.submitAssignment("a-1", "Attached full Compose project", "campus_hub.zip")
        assertEquals(AssignmentStatus.SUBMITTED, state.uiState.value.data.assignments.first { it.id == "a-1" }.status)

        // Announcements RBAC: blocked for student, allowed for staff/admin
        assertFalse(state.createAnnouncement("Student Test", "اختبار", "Body", "نص", AnnouncementScope.UNIVERSITY))

        // Events RSVP & Feedback
        val firstEvent = state.uiState.value.data.campusEvents.first()
        val wasRegistered = firstEvent.isRegistered
        state.toggleEventRsvp(firstEvent.id)
        assertEquals(!wasRegistered, state.uiState.value.data.campusEvents.first { it.id == firstEvent.id }.isRegistered)
        state.submitEventFeedback(firstEvent.id, 5, "Great campus summit!", "قمة رائعة!")
        assertTrue(state.uiState.value.data.eventFeedbacks.any { it.commentEn == "Great campus summit!" })

        // Chat Messaging, Reactions & Shared Media
        val convId = state.uiState.value.data.conversations.first().id
        val msgCountBefore = state.uiState.value.data.chatMessages.size
        val mediaCountBefore = state.uiState.value.data.sharedMediaItems.size
        state.sendMessage(
            conversationId = convId,
            text = "Here is the updated lab report.",
            attachment = ChatAttachment("att-new", "lab_report.pdf", "PDF", "1.2 MB")
        )
        assertEquals(msgCountBefore + 1, state.uiState.value.data.chatMessages.size)
        assertEquals(mediaCountBefore + 1, state.uiState.value.data.sharedMediaItems.size)
        val sentId = state.uiState.value.data.chatMessages.last().id
        state.toggleMessageReaction(sentId, "👍")
        assertTrue("👍" in state.uiState.value.data.chatMessages.last().reactions)

        // Service Request & Staff Review
        val req = state.submitServiceRequest(
            serviceId = null,
            titleEn = "Official Enrollment Letter",
            titleAr = "خطاب قيد رسمي",
            typeEn = "Certificates",
            typeAr = "الشهادات",
            descriptionEn = "Needed for embassy visa application.",
            descriptionAr = "مطلوب لتقديم طلب التأشيرة."
        )
        assertEquals(RequestStatus.PENDING, req.status)
        // Student cannot approve own request
        assertFalse(state.updateRequestStatus(req.id, RequestStatus.APPROVED, "Self approve", "موافقة ذاتية"))
        state.loginAsRole(UserRole.STAFF_STUDENT_AFFAIRS)
        assertTrue(state.updateRequestStatus(req.id, RequestStatus.APPROVED, "Verified and stamped", "تم التحقق والختم"))
        val updatedReq = state.uiState.value.data.adminRequests.first { it.id == req.id }
        assertEquals(RequestStatus.APPROVED, updatedReq.status)
        assertEquals(2, updatedReq.timeline.size)

        // Support Ticket & Social & Library
        state.loginAsRole(UserRole.STUDENT)
        val ticket = state.createSupportTicket("Wi-Fi drop", "انقطاع الشبكة", "Network", "الشبكات", "Lab 3 drops Wi-Fi", "انقطاع بالمعمل", TicketPriority.HIGH)
        state.replyToSupportTicket(ticket.id, "Still occurring on 5GHz band.")
        assertEquals(2, state.uiState.value.data.supportTickets.first { it.id == ticket.id }.messages.size)
        state.rateSupportTicket(ticket.id, 5, "Fast resolution", "حل سريع")
        assertEquals(5, state.uiState.value.data.supportTickets.first { it.id == ticket.id }.rating)

        val postsBefore = state.uiState.value.data.socialPosts.size
        state.createSocialPost("Study group forming for CS405 Raft lab!", "مجموعة مذاكرة لمعمل CS405!")
        assertEquals(postsBefore + 1, state.uiState.value.data.socialPosts.size)
        val newPostId = state.uiState.value.data.socialPosts.first().id
        state.togglePostLike(newPostId)
        state.addPostComment(newPostId, "Count me in!", "أنا معكم!")
        assertEquals(1, state.uiState.value.data.socialPosts.first { it.id == newPostId }.likesCount)
        assertEquals(1, state.uiState.value.data.socialPosts.first { it.id == newPostId }.commentsCount)

        val availBook = state.uiState.value.data.libraryBooks.first { it.isAvailable && !it.borrowedByMe }
        assertTrue(state.borrowBook(availBook.id))
        assertTrue(state.uiState.value.data.libraryBooks.first { it.id == availBook.id }.borrowedByMe)
        assertTrue(state.returnBook(availBook.id))
        assertFalse(state.uiState.value.data.libraryBooks.first { it.id == availBook.id }.borrowedByMe)

        // Notifications
        state.markAllNotificationsRead()
        assertEquals(0, state.uiState.value.unreadNotificationsCount)

        // Admin CRUD RBAC: blocked for Student, succeeds for Admin
        assertNull(state.adminCreateUser("Unauthorized", "غير مصرح", "x@sgu.edu.eg", UserRole.STUDENT, "999", "CS", "حاسبات", "CS", "حاسبات"))
        state.loginAsRole(UserRole.ADMIN)
        val createdUser = state.adminCreateUser(
            "Lina Hassan", "لينا حسن", "lina.hassan@sgu.edu.eg", UserRole.STUDENT,
            "20260999", "Faculty of CS & AI", "كلية علوم الحاسب", "CS & AI", "علوم الحاسب"
        )
        assertNotNull(createdUser)
        assertTrue(state.adminUpdateUserRole(createdUser!!.id, UserRole.TEACHING_ASSISTANT))
        assertEquals(UserRole.TEACHING_ASSISTANT, state.uiState.value.data.users.first { it.id == createdUser.id }.role)
        assertTrue(state.adminToggleUserActive(createdUser.id))
        assertFalse(state.uiState.value.data.users.first { it.id == createdUser.id }.isActive)
        // Admin cannot delete themselves
        assertFalse(state.adminDeleteUser(state.uiState.value.currentUser.id))
        assertTrue(state.adminDeleteUser(createdUser.id))
        assertFalse(state.uiState.value.data.users.any { it.id == createdUser.id })

        val fac = state.adminCreateFaculty("MED", "Faculty of Medicine", "كلية الطب", "Dr. Nadia Kamel", "د. نادية كامل")
        assertNotNull(fac)
        val dep = state.adminCreateDepartment(fac!!.id, "BIO", "Biomedical Informatics", "المعلوماتية الحيوية", "Dr. Adel", "د. عادل")
        assertNotNull(dep)
        assertTrue(state.adminDeleteDepartment(dep!!.id))
        assertTrue(state.adminDeleteFaculty(fac.id))

        val course = state.adminCreateCourse("CS499", "Senior Capstone", "مشروع التخرج", 4, "Dr. Khaled", "د. خالد", "CS & AI", "علوم الحاسب", 40)
        assertNotNull(course)
        val enr = state.adminCreateEnrollment(course!!.id, "20230418")
        assertNotNull(enr)
        assertTrue(state.adminRemoveEnrollment(enr!!.id))
        assertTrue(state.adminDeleteCourse(course.id))

        val firstPerm = state.uiState.value.data.rolePermissions.first()
        val beforeApprove = firstPerm.canApprove
        assertTrue(state.adminToggleRolePermission(firstPerm.id, "approve"))
        assertEquals(!beforeApprove, state.uiState.value.data.rolePermissions.first { it.id == firstPerm.id }.canApprove)

        // Logout returns cleanly to Welcome
        state.logout()
        assertFalse(state.uiState.value.isAuthenticated)
        assertEquals(CampusRoute.Welcome, state.uiState.value.currentRoute)
    }
}
