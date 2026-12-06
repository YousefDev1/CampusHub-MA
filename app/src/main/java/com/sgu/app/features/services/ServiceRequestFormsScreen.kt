package com.sgu.app.features.services

import androidx.lifecycle.viewmodel.compose.viewModel
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sgu.app.features.services.ServicesViewModel
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.designsystem.components.media.SafeUriReadResult
import com.sgu.app.core.designsystem.components.media.SafeUriReader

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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.cards.SguMetricCard
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.feedback.SuccessStateView
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi

@Composable
fun ServiceDetailScreen(
    serviceId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val service = uiState.data.universityServices.firstOrNull { it.id == serviceId }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Service requirements", "متطلبات الخدمة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (service == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (service == null) {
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
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero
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
                            SguTagChip(text = bi(service.categoryEn, service.categoryAr))
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bi(service.nameEn, service.nameAr),
                                style = MaterialTheme.typography.titleLarge,
                                color = SguSurfaceTheme.colors.textPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = bi(service.descriptionEn, service.descriptionAr),
                        style = MaterialTheme.typography.bodyLarge,
                        color = SguSurfaceTheme.colors.textSecondary
                    )
                }

                // SLA & Fee cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
                ) {
                    SguMetricCard(
                        label = bi("Estimated SLA", "مدة الإنجاز المتوقعة"),
                        value = bi(service.estimatedDaysEn, service.estimatedDaysAr),
                        supportingText = bi("Working days", "أيام عمل"),
                        accentColor = SguTheme.extendedColors.info,
                        modifier = Modifier.weight(1f)
                    )
                    SguMetricCard(
                        label = bi("Service fee", "رسوم الخدمة"),
                        value = bi(service.feeEn, service.feeAr),
                        supportingText = bi("Payable on pickup", "تُدفع عند الاستلام"),
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Responsible office
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Regular
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Business,
                            contentDescription = null,
                            tint = SguSurfaceTheme.colors.iconAccent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = bi("Processing office", "الجهة المختصة"),
                                style = MaterialTheme.typography.labelSmall,
                                color = SguSurfaceTheme.colors.textSecondary
                            )
                            Text(
                                text = bi(service.officeEn, service.officeAr),
                                style = MaterialTheme.typography.titleSmall,
                                color = SguSurfaceTheme.colors.textPrimary
                            )
                        }
                    }
                }

                // Required documents
                SguSectionContainer(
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
                                    tint = SguTheme.extendedColors.success,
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

                SguPrimaryButton(
                    text = bi("Start service request", "تقديم طلب لهذه الخدمة"),
                    onClick = { appState.navigateTo(SguRoute.SubmitServiceRequest(service.id)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }
}

@Composable
fun SubmitServiceRequestScreen(
    appState: SguAppState,
    serviceId: String? = null,
    modifier: Modifier = Modifier,
    servicesViewModel: ServicesViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val servicesUiState by servicesViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val services = uiState.data.universityServices
    val initialService = serviceId?.let { id -> services.firstOrNull { it.id == id } }

    var selectedServiceId by rememberSaveable(serviceId) { mutableStateOf(initialService?.id ?: "") }
    val selectedService = services.firstOrNull { it.id == selectedServiceId }

    var title by rememberSaveable(serviceId) {
        mutableStateOf(
            if (isArabic) selectedService?.nameAr ?: "" else selectedService?.nameEn ?: ""
        )
    }
    var details by rememberSaveable(serviceId) { mutableStateOf("") }
    var attemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var createdRequestId by rememberSaveable { mutableStateOf<String?>(null) }
    var attachedFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var attachedMediaId by rememberSaveable { mutableStateOf<String?>(null) }
    var attachmentError by rememberSaveable { mutableStateOf<String?>(null) }
    var isUploadingDoc by remember { mutableStateOf(false) }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isUploadingDoc = true
                attachmentError = null
                when (
                    val readResult = SafeUriReader.readUri(
                        context = context,
                        uri = uri,
                        defaultFileName = "service_document"
                    )
                ) {
                    is SafeUriReadResult.TooLarge -> {
                        isUploadingDoc = false
                        attachmentError = if (isArabic) {
                            "يتجاوز الملف الحد الأقصى للرفع (١٥ ميجابايت)."
                        } else {
                            "File exceeds the 15 MB upload limit."
                        }
                    }
                    SafeUriReadResult.EmptyOrUnreadable -> {
                        isUploadingDoc = false
                        attachmentError = if (isArabic) {
                            "تعذر قراءة الملف المختار."
                        } else {
                            "Could not read selected file."
                        }
                    }
                    is SafeUriReadResult.Success -> {
                        appState.uploadMedia(
                            bytes = readResult.bytes,
                            filename = readResult.fileName,
                            mimeType = readResult.mimeType,
                            category = "service_request"
                        ) { result ->
                            isUploadingDoc = false
                            when (result) {
                                is ApiResult.Success -> {
                                    attachedMediaId = result.data.effectiveMediaId.ifBlank { null }
                                    attachedFileName = if (attachedMediaId != null) readResult.fileName else null
                                    attachmentError = if (attachedMediaId == null) {
                                        if (isArabic) {
                                            "تعذر حفظ معرف الملف المرفوع."
                                        } else {
                                            "Upload succeeded without a media ID."
                                        }
                                    } else null
                                }
                                is ApiResult.HttpError -> {
                                    attachedMediaId = null
                                    attachedFileName = null
                                    attachmentError = result.message.ifBlank {
                                        if (isArabic) "رفض الخادم رفع المستند." else "Upload rejected by server."
                                    }
                                }
                                is ApiResult.NetworkError -> {
                                    attachedMediaId = null
                                    attachedFileName = null
                                    attachmentError = result.message.ifBlank {
                                        if (isArabic) {
                                            "خطأ في الشبكة أثناء رفع المستند."
                                        } else {
                                            "Network error during upload."
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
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
            SguTopBar(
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
                    .padding(SguSpacing.screenHorizontal),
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
                    onAction = { appState.navigateTo(SguRoute.RequestDetail(createdRequestId!!)) }
                )
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                SguOutlinedButton(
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
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                SguSectionContainer(
                    title = bi("Request details", "بيانات الطلب"),
                    subtitle = bi(
                        "Submitting as ${uiState.currentUser.nameEn} (${uiState.currentUser.universityId})",
                        "تقديم باسم ${uiState.currentUser.nameAr} (${uiState.currentUser.universityId})"
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SguDropdownField(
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
                                    color = SguTheme.extendedColors.infoContainer,
                                    contentColor = SguTheme.extendedColors.onInfoContainer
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
                                    color = SguTheme.extendedColors.neutralContainer,
                                    contentColor = SguTheme.extendedColors.onNeutralContainer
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

                        SguTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = bi("Request subject", "موضوع الطلب"),
                            placeholder = bi("e.g. Official enrollment certificate", "مثال: شهادة قيد رسمية"),
                            errorText = titleError
                        )

                        SguTextField(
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

                if (uiState.isBannerError) {
                    val bannerMsg = bi(
                        uiState.lastBannerMessageEn.orEmpty(),
                        uiState.lastBannerMessageAr.orEmpty()
                    )
                    if (bannerMsg.isNotBlank()) {
                        com.sgu.app.core.designsystem.components.feedback.ErrorBanner(message = bannerMsg)
                    }
                }

                // Request submission attachments info
                SguSectionContainer(
                    title = bi("Supporting documents", "المستندات الداعمة"),
                    subtitle = bi(
                        "Attach an optional supporting file (PDF, image, or document up to 15 MB).",
                        "أرفق مستنداً داعماً اختيارياً (PDF أو صورة أو مستند بحد أقصى ١٥ ميجابايت)."
                    )
                ) {
                    if (attachedFileName != null && attachedMediaId != null) {
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Regular
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = null,
                                    tint = SguSurfaceTheme.colors.iconAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = attachedFileName.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        attachedFileName = null
                                        attachedMediaId = null
                                        attachmentError = null
                                    },
                                    enabled = !servicesUiState.isMutating && !isUploadingDoc
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = bi("Remove file", "إزالة الملف"),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        SguOutlinedButton(
                            text = if (isUploadingDoc) {
                                bi("Uploading document...", "جاري رفع المستند...")
                            } else {
                                bi("Attach document", "إرفاق مستند")
                            },
                            onClick = { documentPicker.launch(arrayOf("*/*")) },
                            enabled = !isUploadingDoc && !servicesUiState.isMutating,
                            loading = isUploadingDoc,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AttachFile,
                                    contentDescription = null,
                                    tint = SguSurfaceTheme.colors.iconAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!attachmentError.isNullOrBlank()) {
                        Text(
                            text = attachmentError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
                ) {
                    SguOutlinedButton(
                        text = bi("Cancel", "إلغاء"),
                        onClick = { appState.navigateBack() },
                        modifier = Modifier.weight(1f)
                    )
                    SguPrimaryButton(
                        text = bi("Submit request", "إرسال الطلب"),
                        enabled = !uiState.isSyncing && !servicesUiState.isMutating && !isUploadingDoc && selectedService != null,
                        loading = servicesUiState.isMutating || isUploadingDoc,
                        onClick = {
                            attemptedSubmit = true
                            val targetService = selectedService
                            if (targetService != null && title.trim().length >= 4 && details.trim().length >= 10) {
                                val combinedNotes = "${title.trim()}\n${details.trim()}"
                                servicesViewModel.submitServiceRequest(
                                    serviceId = targetService.id,
                                    notes = combinedNotes
                                ) { created ->
                                    if (created != null) {
                                        val pendingMediaId = attachedMediaId
                                        if (!pendingMediaId.isNullOrBlank()) {
                                            servicesViewModel.updateServiceRequestInfo(
                                                requestId = created.id,
                                                notes = "",
                                                mediaFileId = pendingMediaId
                                            ) {
                                                createdRequestId = created.id
                                            }
                                        } else {
                                            createdRequestId = created.id
                                        }
                                    }
                                }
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

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }
}
