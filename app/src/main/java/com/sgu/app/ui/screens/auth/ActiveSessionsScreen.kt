package com.sgu.app.ui.screens.auth

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.services.ServicesViewModel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.profile.ProfileViewModel
import com.sgu.app.feature.profile.SecurityViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ActiveSession
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.ui.components.feedback.SguConfirmationDialog
import com.sgu.app.ui.components.buttons.SguDestructiveButton
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.inputs.SguPasswordField
import com.sgu.app.ui.components.feedback.SguStatus
import com.sgu.app.ui.components.feedback.SguConfirmDialog
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.buttons.SguTextButton
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.components.surfaces.SguActionButton
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguSurface
import com.sgu.app.ui.components.surfaces.SguScreenBackdrop
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.SguBackdropVariant
import com.sgu.app.ui.theme.SguSurfaceElevation
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.bi

@Composable
fun ActiveSessionsScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: SecurityViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val glass = SguSurfaceTheme.colors
    val sessions = profileUiState.activeSessions
    val otherSessionsCount = sessions.count { !it.isCurrent }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        appState.refreshCurrentScreen(silent = true)
    }

    androidx.compose.runtime.DisposableEffect(Unit) {
        profileViewModel.clearBanner()
        onDispose { profileViewModel.clearBanner() }
    }

    var pendingRevokeSession by remember { mutableStateOf<ActiveSession?>(null) }
    var showRevokeAllDialog by remember { mutableStateOf(false) }

    pendingRevokeSession?.let { target ->
        val locEn = target.locationEn.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val locAr = target.locationAr.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        SguConfirmationDialog(
            title = bi("Revoke this session?", "إنهاء هذه الجلسة؟"),
            message = bi(
                "Sign out ${target.deviceNameEn}$locEn. That device will need to authenticate again.",
                "سيتم تسجيل الخروج من ${target.deviceNameAr}$locAr وسيحتاج لإعادة تسجيل الدخول."
            ),
            confirmLabel = bi("Revoke session", "إنهاء الجلسة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                profileViewModel.revokeSession(target.id)
                pendingRevokeSession = null
            },
            onDismiss = { pendingRevokeSession = null }
        )
    }

    if (showRevokeAllDialog) {
        SguConfirmationDialog(
            title = bi("Revoke all other sessions?", "إنهاء جميع الجلسات الأخرى؟"),
            message = bi(
                "Sign out of $otherSessionsCount other device(s). Your current device will remain signed in.",
                "سيتم تسجيل الخروج من $otherSessionsCount جهاز آخر، وسيبقى جهازك الحالي مسجلاً."
            ),
            confirmLabel = bi("Revoke all sessions", "إنهاء جميع الجلسات"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                profileViewModel.revokeAllOtherSessions()
                showRevokeAllDialog = false
            },
            onDismiss = { showRevokeAllDialog = false }
        )
    }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Active sessions", "الجلسات النشطة"),
                    subtitle = bi(
                        "${sessions.size} signed-in device(s)",
                        "${sessions.size} أجهزة مسجل الدخول منها"
                    ),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val banner = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn
                if (!banner.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = banner,
                        isError = profileUiState.isBannerError,
                        isSuccess = !profileUiState.isBannerError
                    )
                }

                if (sessions.isEmpty()) {
                    com.sgu.app.ui.components.feedback.EmptyStateView(
                        title = bi("No active sessions found", "لا توجد جلسات نشطة"),
                        description = bi(
                            "Registered device sessions synced from the server will appear here.",
                            "ستظهر جلسات الأجهزة المسجلة بعد المزامنة مع الخادم."
                        ),
                        actionLabel = bi("Refresh", "تحديث"),
                        onAction = { appState.refreshCurrentScreen() }
                    )
                } else {
                    Text(
                        text = bi(
                            "If you see an unfamiliar device or campus location, revoke its session immediately and update your password.",
                            "إذا لاحظت جهازاً أو موقعاً غير مألوف، قم بإنهاء جلسته فوراً وتحديث كلمة المرور."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )

                    sessions.forEach { session ->
                        ActiveSessionCard(
                            session = session,
                            enabled = !profileUiState.isMutatingSecurityOrAccount,
                            onRevoke = { pendingRevokeSession = session }
                        )
                    }

                    if (otherSessionsCount > 0) {
                        SguDestructiveButton(
                            text = bi(
                                "Revoke all other sessions ($otherSessionsCount)",
                                "إنهاء جميع الجلسات الأخرى ($otherSessionsCount)"
                            ),
                            enabled = !profileUiState.isMutatingSecurityOrAccount,
                            onClick = { showRevokeAllDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        InlineFeedbackBanner(
                            message = bi(
                                "Only this device is currently signed in to your SGU account.",
                                "هذا الجهاز فقط مسجل الدخول حالياً إلى حسابك الجامعي."
                            ),
                            isSuccess = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ActiveSessionCard(
    session: ActiveSession,
    enabled: Boolean = true,
    onRevoke: () -> Unit
) {
    val glass = SguSurfaceTheme.colors
    val deviceIcon = when {
        session.deviceNameEn.contains("MacBook", ignoreCase = true) ||
            session.osVersion.contains("macOS", ignoreCase = true) ||
            session.osVersion.contains("Windows", ignoreCase = true) -> Icons.Default.Computer
        session.deviceNameEn.contains("iPad", ignoreCase = true) ||
            session.osVersion.contains("iPadOS", ignoreCase = true) -> Icons.Default.TabletMac
        else -> Icons.Default.PhoneAndroid
    }
    val platformAndLocation = listOf(
        session.osVersion.trim(),
        bi(session.locationEn, session.locationAr).trim()
    ).filter { it.isNotBlank() }.joinToString(" · ")
    val activityAndIp = listOfNotNull(
        bi(session.lastActiveEn, session.lastActiveAr).trim().takeIf { it.isNotBlank() },
        session.ipAddress.trim().takeIf { it.isNotBlank() }?.let { "IP $it" }
    ).joinToString(" · ")

    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = if (session.isCurrent) SguSurfaceTone.Hero else SguSurfaceTone.Regular,
        accentGlow = if (session.isCurrent) SguTheme.extendedColors.success else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = deviceIcon,
                    contentDescription = null,
                    tint = glass.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(session.deviceNameEn, session.deviceNameAr),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (session.isCurrent) {
                        StatusBadge(
                            status = SguStatus.Approved,
                            label = bi("Current device", "الجهاز الحالي")
                        )
                    }
                }
                if (platformAndLocation.isNotBlank()) {
                    Text(
                        text = platformAndLocation,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }
                if (activityAndIp.isNotBlank()) {
                    Text(
                        text = activityAndIp,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = glass.textSecondary
                    )
                }
            }
        }

        if (!session.isCurrent) {
            Spacer(modifier = Modifier.height(12.dp))
            SguOutlinedButton(
                text = bi("Revoke session", "إنهاء الجلسة"),
                enabled = enabled,
                onClick = onRevoke,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Module C – Help & About Screen.
 * Institutional version metadata, interactive frosted FAQ accordion,
 * campus office contacts, and accessibility/privacy governance disclosures.
 */
