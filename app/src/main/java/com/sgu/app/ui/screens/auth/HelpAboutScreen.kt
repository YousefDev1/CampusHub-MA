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
fun HelpAboutScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    servicesViewModel: ServicesViewModel = viewModel(),
    onOpenSupport: () -> Unit = { appState.navigateTo(SguRoute.SupportHome) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val glass = SguSurfaceTheme.colors
    var expandedFaqId by remember { mutableStateOf<String?>(uiState.data.faqs.firstOrNull()?.id) }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Help and about", "المساعدة وحول المنصة"),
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Institutional About header
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SguCrestLogo(size = 60.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = bi("SGU", "SGU · جامعة الصالحية الجديدة"),
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.textPrimary
                            )
                            Text(
                                text = uiState.data.currentTermLabel.ifBlank { bi("SGU Portal", "بوابة الجامعة") },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = bi(
                                    "El Saleheya El Gadida University Official Portal",
                                    "البوابة الرقمية الرسمية لجامعة الصالحية الجديدة"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                // Frequently Asked Questions
                SguSectionContainer(
                    title = bi("Frequently asked questions", "الأسئلة الشائعة"),
                    subtitle = bi("Tap any topic to expand guidance", "اضغط على أي سؤال لعرض الإرشادات")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.data.faqs.forEach { faq ->
                            val expanded = expandedFaqId == faq.id
                            SguSurface(
                                modifier = Modifier.fillMaxWidth(),
                                tone = if (expanded) SguSurfaceTone.Hero else SguSurfaceTone.Regular,
                                shape = SguSurfaceShapes.control,
                                elevation = SguSurfaceElevation.subtle
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 52.dp)
                                            .clickable {
                                                expandedFaqId = if (expanded) null else faq.id
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            SguTagChip(text = bi(faq.categoryEn, faq.categoryAr))
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = bi(faq.questionEn, faq.questionAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = glass.textPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (expanded) {
                                                bi("Collapse answer", "طي الإجابة")
                                            } else {
                                                bi("Expand answer", "عرض الإجابة")
                                            },
                                            tint = glass.textSecondary
                                        )
                                    }
                                    AnimatedVisibility(visible = expanded) {
                                        Column(
                                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            HorizontalDivider(color = glass.borderSubtle)
                                            Text(
                                                text = bi(faq.answerEn, faq.answerAr),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glass.textSecondary
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                SguTextButton(
                                                    text = if (faq.isMarkedHelpful) {
                                                        bi("Helpful (${faq.helpfulCount})", "مفيد (${faq.helpfulCount})")
                                                    } else {
                                                        bi("Mark helpful (${faq.helpfulCount})", "تحديد كمفيد (${faq.helpfulCount})")
                                                    },
                                                    onClick = { servicesViewModel.toggleFaqHelpful(faq.id) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Campus Support Contacts
                SguSectionContainer(title = bi("University support offices", "مكاتب الدعم الجامعي")) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.data.departmentContacts.take(3).forEach { contact ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bi(contact.departmentEn, contact.departmentAr),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "${contact.email} · ${contact.phone}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = bi(contact.officeHoursEn, contact.officeHoursAr),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                            HorizontalDivider(color = glass.borderSubtle)
                        }
                        SguActionButton(
                            text = bi("Open campus IT support", "فتح مركز الدعم الفني"),
                            onClick = onOpenSupport,
                            prominent = true,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(
                                    Icons.Default.SupportAgent,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }

                // Accessibility & Governance note
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero
                ) {
                    Text(
                        text = bi("Accessibility and privacy commitment", "التزام إتاحة الوصول والخصوصية"),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(
                            "SGU adheres to WCAG 2.2 AA contrast in Light and Dark themes, supports 200% dynamic font scaling, full Arabic right-to-left mirroring, and strict role-based data protection.",
                            "تلتزم بوابة SGU بمعيار التباين WCAG 2.2 AA في الوضعين الفاتح والداكن وتدعم تكبير الخط حتى ٢٠٠٪ واللغة العربية الكاملة وحماية البيانات القائمة على الأدوار."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
