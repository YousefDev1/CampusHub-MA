package com.sgu.app.features.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguTextButton
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguScreenBackdrop
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguBackdropVariant
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.features.auth.SguCrestLogo
import com.sgu.app.features.services.ServicesViewModel
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

@Composable
fun HelpAboutScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    servicesViewModel: ServicesViewModel = viewModel(),
    onOpenSupport: () -> Unit = { appState.navigateTo(SguRoute.SupportHome) },
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    var expandedFaqId by remember { mutableStateOf<String?>(uiState.data.faqs.firstOrNull()?.id) }
    var serverHealthy by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(Unit) {
        servicesViewModel.checkServerHealth { serverHealthy = it }
    }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Help and about", "المساعدة وحول المنصة"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Institutional About header
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        SguCrestLogo(size = 60.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = bi("SGU", "SGU · جامعة الصالحية الجديدة"),
                                style = MaterialTheme.typography.titleLarge,
                                color = surfaceColors.textPrimary,
                            )
                            Text(
                                text = uiState.data.currentTermLabel.ifBlank { bi("SGU Portal", "بوابة الجامعة") },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            Text(
                                text = bi(
                                    "El Saleheya El Gadida University Official Portal",
                                    "البوابة الرقمية الرسمية لجامعة الصالحية الجديدة",
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.textSecondary,
                            )
                            serverHealthy?.let { online ->
                                Spacer(modifier = Modifier.height(6.dp))
                                StatusBadge(
                                    status = if (online) SguStatus.Approved else SguStatus.Rejected,
                                    label = if (online) {
                                        bi("Portal services online", "خادم المنصة متصل")
                                    } else {
                                        bi("Server unreachable", "تعذر الاتصال بالخادم")
                                    },
                                )
                            }
                        }
                    }
                }

                // Frequently Asked Questions
                SguSectionContainer(
                    title = bi("Frequently asked questions", "الأسئلة الشائعة"),
                    subtitle = bi("Tap any topic to expand guidance", "اضغط على أي سؤال لعرض الإرشادات"),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.data.faqs.forEach { faq ->
                            val expanded = expandedFaqId == faq.id
                            SguSurface(
                                modifier = Modifier.fillMaxWidth(),
                                tone = if (expanded) SguSurfaceTone.Hero else SguSurfaceTone.Regular,
                                shape = SguSurfaceShapes.control,
                                elevation = SguSurfaceElevation.subtle,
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
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            SguTagChip(text = bi(faq.categoryEn, faq.categoryAr))
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = bi(faq.questionEn, faq.questionAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = surfaceColors.textPrimary,
                                            )
                                        }
                                        Icon(
                                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (expanded) {
                                                bi("Collapse answer", "طي الإجابة")
                                            } else {
                                                bi("Expand answer", "عرض الإجابة")
                                            },
                                            tint = surfaceColors.iconAccent,
                                        )
                                    }
                                    AnimatedVisibility(visible = expanded) {
                                        Column(
                                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            HorizontalDivider(color = surfaceColors.borderSubtle)
                                            Text(
                                                text = bi(faq.answerEn, faq.answerAr),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = surfaceColors.textSecondary,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                SguTextButton(
                                                    text = if (faq.isMarkedHelpful) {
                                                        bi("Helpful (${faq.helpfulCount})", "مفيد (${faq.helpfulCount})")
                                                    } else {
                                                        bi("Mark helpful (${faq.helpfulCount})", "تحديد كمفيد (${faq.helpfulCount})")
                                                    },
                                                    onClick = { servicesViewModel.toggleFaqHelpful(faq.id) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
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
                                    color = surfaceColors.textPrimary,
                                )
                                Text(
                                    text = "${contact.email} · ${contact.phone}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = bi(contact.officeHoursEn, contact.officeHoursAr),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = surfaceColors.textSecondary,
                                )
                            }
                            HorizontalDivider(color = surfaceColors.borderSubtle)
                        }
                        if (uiState.currentUser.role == com.sgu.app.core.model.UserRole.STUDENT) {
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
                                        modifier = Modifier.size(18.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                // Accessibility & Governance note
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                ) {
                    Text(
                        text = bi("Accessibility and privacy commitment", "التزام إتاحة الوصول والخصوصية"),
                        style = MaterialTheme.typography.titleSmall,
                        color = surfaceColors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(
                            "SGU adheres to WCAG 2.2 AA contrast in Light and Dark themes, supports 200% dynamic font scaling, full Arabic right-to-left mirroring, and strict role-based data protection.",
                            "تلتزم بوابة SGU بمعيار التباين WCAG 2.2 AA في الوضعين الفاتح والداكن وتدعم تكبير الخط حتى ٢٠٠٪ واللغة العربية الكاملة وحماية البيانات القائمة على الأدوار.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
