package com.example.sgumobile.ui.screens.services

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusMetricCard
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.SuccessStateView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

@Composable
fun ServiceDetailScreen(
    serviceId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val service = uiState.data.universityServices.firstOrNull { it.id == serviceId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Service requirements", "متطلبات الخدمة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (service == null) {
            EmptyStateView(
                icon = Icons.Filled.Description,
                title = bi("Service not found", "الخدمة غير متاحة"),
                description = bi(
                    "Return to the catalog to select an active university service.",
                    "عد إلى الدليل لاختيار خدمة جامعية متاحة."
                ),
                actionLabel = bi("Back to catalog", "العودة للدليل"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val docs = if (isArabic) service.requiresDocumentsAr else service.requiresDocumentsEn
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = serviceIcon(service.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            CampusTagChip(text = bi(service.categoryEn, service.categoryAr))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bi(service.nameEn, service.nameAr),
                                style = MaterialTheme.typography.titleLarge,
                                color = GlassTheme.colors.textPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = bi(service.descriptionEn, service.descriptionAr),
                        style = MaterialTheme.typography.bodyLarge,
                        color = GlassTheme.colors.textSecondary
                    )
                }

                // SLA & Fee cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    CampusMetricCard(
                        label = bi("Estimated SLA", "مدة الإنجاز المتوقعة"),
                        value = bi(service.estimatedDaysEn, service.estimatedDaysAr),
                        supportingText = bi("Working days", "أيام عمل"),
                        accentColor = CampusTheme.extendedColors.info,
                        modifier = Modifier.weight(1f)
                    )
                    CampusMetricCard(
                        label = bi("Service fee", "رسوم الخدمة"),
                        value = bi(service.feeEn, service.feeAr),
                        supportingText = bi("Payable on pickup", "تُدفع عند الاستلام"),
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Responsible office
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Regular
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Business,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = bi("Processing office", "الجهة المختصة"),
                                style = MaterialTheme.typography.labelSmall,
                                color = GlassTheme.colors.textSecondary
                            )
                            Text(
                                text = bi(service.officeEn, service.officeAr),
                                style = MaterialTheme.typography.titleSmall,
                                color = GlassTheme.colors.textPrimary
                            )
                        }
                    }
                }

                // Required documents
                GlassContainer(
                    title = bi("Required documents", "المستندات المطلوبة"),
                    subtitle = bi(
                        "Prepare these items to avoid processing delays",
                        "جهّز هذه المستندات لتفادي أي تأخير في معالجة الطلب"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        docs.forEach { doc ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = CampusTheme.extendedColors.success,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = doc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                CampusPrimaryButton(
                    text = bi("Start service request", "تقديم طلب لهذه الخدمة"),
                    onClick = { appState.navigateTo(CampusRoute.SubmitServiceRequest(service.id)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }
}

@Composable
fun SubmitServiceRequestScreen(
    appState: CampusAppState,
    serviceId: String? = null,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val services = uiState.data.universityServices
    val initialService = serviceId?.let { id -> services.firstOrNull { it.id == id } } ?: services.firstOrNull()

    var selectedServiceId by rememberSaveable(serviceId) { mutableStateOf(initialService?.id ?: "") }
    val selectedService = services.firstOrNull { it.id == selectedServiceId } ?: initialService

    var title by rememberSaveable(serviceId) {
        mutableStateOf(
            if (isArabic) selectedService?.nameAr ?: "" else selectedService?.nameEn ?: ""
        )
    }
    var details by rememberSaveable(serviceId) { mutableStateOf("") }
    var customDocName by rememberSaveable { mutableStateOf("") }
    val attachments = remember(serviceId) {
        mutableStateListOf("Student_ID_${uiState.currentUser.universityId}.pdf")
    }
    var attemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var createdRequestId by rememberSaveable { mutableStateOf<String?>(null) }

    val presetDocuments = remember(uiState.currentUser.universityId) {
        listOf(
            "Student_ID_${uiState.currentUser.universityId}.pdf",
            "Tuition_Clearance_Fall2026.pdf",
            "Study_Plan_Spring2027.pdf",
            "ID_Portrait_Photo.jpg",
            "Advisor_Endorsement.pdf"
        )
    }

    val titleError = if (attemptedSubmit && title.trim().length < 4) {
        bi("Enter a clear request title (at least 4 characters).", "أدخل عنواناً واضحاً للطلب (٤ أحرف على الأقل).")
    } else null
    val detailsError = if (attemptedSubmit && details.trim().length < 10) {
        bi(
            "Describe your request purpose or recipient details (at least 10 characters).",
            "وضّح تفاصيل الطلب أو الجهة الموجه إليها (١٠ أحرف على الأقل)."
        )
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Submit service request", "تقديم طلب خدمة"),
                subtitle = selectedService?.let { bi(it.officeEn, it.officeAr) },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (createdRequestId != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SuccessStateView(
                    title = bi("Request submitted", "تم تقديم الطلب بنجاح"),
                    description = bi(
                        "Tracking ID: $createdRequestId. You can follow every approval step in My requests.",
                        "رقم المتابعة: $createdRequestId. يمكنك متابعة خطوات المراجعة من قائمة طلباتي."
                    ),
                    actionLabel = bi("Track request status", "متابعة حالة الطلب"),
                    onAction = { appState.navigateTo(CampusRoute.RequestDetail(createdRequestId!!)) }
                )
                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                CampusOutlinedButton(
                    text = bi("Back to services", "العودة للخدمات"),
                    onClick = { appState.navigateBack() }
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                GlassContainer(
                    title = bi("Request details", "بيانات الطلب"),
                    subtitle = bi(
                        "Submitting as ${uiState.currentUser.nameEn} (${uiState.currentUser.universityId})",
                        "تقديم باسم ${uiState.currentUser.nameAr} (${uiState.currentUser.universityId})"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CampusDropdownField(
                            label = bi("Service type", "نوع الخدمة"),
                            options = services,
                            selectedOption = selectedService,
                            onOptionSelected = { chosen ->
                                selectedServiceId = chosen.id
                                title = if (isArabic) chosen.nameAr else chosen.nameEn
                            },
                            optionLabel = { srv -> if (isArabic) srv.nameAr else srv.nameEn },
                            placeholder = bi("Select university service", "اختر الخدمة الجامعية")
                        )

                        if (selectedService != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = CampusTheme.extendedColors.infoContainer,
                                    contentColor = CampusTheme.extendedColors.onInfoContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = bi(selectedService.estimatedDaysEn, selectedService.estimatedDaysAr),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = CampusTheme.extendedColors.neutralContainer,
                                    contentColor = CampusTheme.extendedColors.onNeutralContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Payments,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = bi(selectedService.feeEn, selectedService.feeAr),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }
                        }

                        CampusTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = bi("Request subject", "موضوع الطلب"),
                            placeholder = bi("e.g. Official enrollment certificate", "مثال: شهادة قيد رسمية"),
                            errorText = titleError
                        )

                        CampusTextField(
                            value = details,
                            onValueChange = { details = it },
                            label = bi("Purpose & notes", "الغرض والتفاصيل"),
                            placeholder = bi(
                                "Specify recipient name, language (EN/AR), number of copies, or extra context...",
                                "اذكر الجهة الموجه إليها واللغة المطلوبة وعدد النسخ أو أي تفاصيل إضافية..."
                            ),
                            singleLine = false,
                            maxLines = 5,
                            errorText = detailsError
                        )
                    }
                }

                // Attach Documents Selector
                GlassContainer(
                    title = bi("Attach documents (${attachments.size})", "المستندات المرفقة (${attachments.size})"),
                    subtitle = bi(
                        "Add your student ID or supporting PDF files",
                        "أضف بطاقة الطالب أو ملفات PDF الداعمة للطلب"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (attachments.isEmpty()) {
                            Text(
                                text = bi(
                                    "No documents attached yet. Tap a suggested campus file below to attach.",
                                    "لم تُرفق مستندات بعد. اختر ملفاً من القائمة أدناه للإرفاق."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            attachments.forEach { fileName ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.AttachFile,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = fileName,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        IconButton(
                                            onClick = { attachments.remove(fileName) },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = bi(
                                                    "Remove attachment $fileName",
                                                    "إزالة المرفق $fileName"
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = bi("Quick-attach campus files", "إرفاق سريع لملفات جامعية"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            presetDocuments.filter { it !in attachments }.forEach { preset ->
                                AssistChip(
                                    onClick = { attachments.add(preset) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = preset,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CampusTextField(
                                value = customDocName,
                                onValueChange = { customDocName = it },
                                label = bi("Other file name", "اسم ملف آخر"),
                                placeholder = bi("e.g. Receipt_2026.pdf", "مثال: Receipt_2026.pdf"),
                                modifier = Modifier.weight(1f)
                            )
                            CampusOutlinedButton(
                                text = bi("Attach", "إرفاق"),
                                enabled = customDocName.trim().isNotEmpty(),
                                onClick = {
                                    val clean = customDocName.trim()
                                    val normalized = if (clean.contains(".")) clean else "$clean.pdf"
                                    if (normalized !in attachments) attachments.add(normalized)
                                    customDocName = ""
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    CampusOutlinedButton(
                        text = bi("Cancel", "إلغاء"),
                        onClick = { appState.navigateBack() },
                        modifier = Modifier.weight(1f)
                    )
                    CampusPrimaryButton(
                        text = bi("Submit request", "إرسال الطلب"),
                        onClick = {
                            attemptedSubmit = true
                            if (title.trim().length >= 4 && details.trim().length >= 10) {
                                val created = appState.submitServiceRequest(
                                    serviceId = selectedService?.id,
                                    titleEn = title.trim(),
                                    titleAr = title.trim(),
                                    typeEn = selectedService?.categoryEn ?: "Student Services",
                                    typeAr = selectedService?.categoryAr ?: "خدمات الطلاب",
                                    descriptionEn = details.trim(),
                                    descriptionAr = details.trim(),
                                    attachments = attachments.toList()
                                )
                                createdRequestId = created.id
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1.4f)
                    )
                }

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }
}
