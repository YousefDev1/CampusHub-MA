package com.example.sgumobile.ui.screens.services

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.ComplaintItem
import com.example.sgumobile.model.DepartmentContact
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.components.SuccessBanner
import com.example.sgumobile.ui.components.SuccessStateView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

@Composable
fun DepartmentDirectoryScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val contacts = uiState.data.departmentContacts
    val context = LocalContext.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFaculty by rememberSaveable { mutableStateOf("ALL") }
    var copiedMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val faculties = remember(contacts) {
        listOf("ALL" to "الكل") + contacts.map { it.facultyEn to it.facultyAr }.distinctBy { it.first }
    }

    val filtered = remember(contacts, searchQuery, selectedFaculty) {
        val q = searchQuery.trim().lowercase()
        contacts.filter { dept ->
            val matchesFac = selectedFaculty == "ALL" || dept.facultyEn == selectedFaculty
            val matchesQ = q.isEmpty() ||
                dept.departmentEn.lowercase().contains(q) ||
                dept.departmentAr.lowercase().contains(q) ||
                dept.headNameEn.lowercase().contains(q) ||
                dept.headNameAr.lowercase().contains(q) ||
                dept.officeLocationEn.lowercase().contains(q) ||
                dept.officeLocationAr.lowercase().contains(q) ||
                dept.email.lowercase().contains(q)
            matchesFac && matchesQ
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Department directory", "دليل الإدارات والأقسام"),
                subtitle = bi("${contacts.size} university offices", "${contacts.size} إدارات وأقسام"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!copiedMessage.isNullOrBlank()) {
                ServiceInlineBanner(
                    message = copiedMessage!!,
                    dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                    onDismiss = { copiedMessage = null },
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> {
                    SkeletonCardList(modifier = Modifier.padding(CampusSpacing.screenHorizontal))
                }
                UiSimulationMode.EMPTY -> {
                    EmptyStateView(
                        icon = Icons.Filled.Business,
                        title = bi("Directory unavailable", "الدليل غير متاح"),
                        description = bi("University office contacts will appear here.", "ستظهر بيانات التواصل هنا."),
                        actionLabel = bi("Reload", "تحديث"),
                        onAction = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                UiSimulationMode.ERROR -> {
                    ErrorStateView(
                        title = bi("Unable to load directory", "تعذر تحميل الدليل"),
                        description = bi("Check your connection and try again.", "تحقق من الاتصال وأعد المحاولة."),
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
                UiSimulationMode.OFFLINE -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        OfflineBanner(
                            message = bi("You are offline. Office hours may have changed.", "أنت غير متصل بالإنترنت."),
                            modifier = Modifier.padding(
                                horizontal = CampusSpacing.screenHorizontal,
                                vertical = CampusSpacing.sm
                            )
                        )
                        OfflineStateView(
                            title = bi("Directory offline", "الدليل غير متصل"),
                            description = bi("Reconnect to refresh office contacts.", "أعد الاتصال لتحديث البيانات."),
                            retryLabel = bi("Reconnect", "إعادة الاتصال"),
                            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                UiSimulationMode.NORMAL -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        item(key = "dir_search") {
                            Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                CampusSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = bi(
                                        "Search departments, buildings, or leads...",
                                        "ابحث عن الأقسام أو المباني أو المسؤولين..."
                                    )
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                ) {
                                    faculties.forEach { (en, ar) ->
                                        FilterChip(
                                            selected = selectedFaculty == en,
                                            onClick = { selectedFaculty = en },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = GlassTheme.colors.fillUltraThin,
                                                labelColor = GlassTheme.colors.textPrimary
                                            ),
                                            label = {
                                                Text(
                                                    text = if (en == "ALL") bi("All offices", "الكل") else bi(en, ar),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "dir_empty") {
                                EmptyStateView(
                                    icon = Icons.Filled.SearchOff,
                                    title = bi("No matching departments", "لا توجد أقسام مطابقة"),
                                    description = bi(
                                        "Try another department name or clear your filters.",
                                        "جرب اسم قسم آخر أو امسح التصفية."
                                    ),
                                    actionLabel = bi("Reset search", "مسح البحث"),
                                    onAction = {
                                        searchQuery = ""
                                        selectedFaculty = "ALL"
                                    }
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { contact ->
                                DepartmentContactCard(
                                    contact = contact,
                                    onCopyEmail = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("email", contact.email))
                                        copiedMessage = if (uiState.isArabic) {
                                            "تم نسخ البريد الإلكتروني: ${contact.email}"
                                        } else {
                                            "Copied email: ${contact.email}"
                                        }
                                    },
                                    onCopyPhone = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("phone", contact.phone))
                                        copiedMessage = if (uiState.isArabic) {
                                            "تم نسخ رقم الهاتف: ${contact.phone}"
                                        } else {
                                            "Copied phone: ${contact.phone}"
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DepartmentContactCard(
    contact: DepartmentContact,
    onCopyEmail: () -> Unit,
    onCopyPhone: () -> Unit
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined
    ) {
        CampusTagChip(text = bi(contact.facultyEn, contact.facultyAr))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = bi(contact.departmentEn, contact.departmentAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DirectoryDetailLine(
                icon = Icons.Filled.Person,
                text = bi(contact.headNameEn, contact.headNameAr)
            )
            DirectoryDetailLine(
                icon = Icons.Filled.LocationOn,
                text = bi(contact.officeLocationEn, contact.officeLocationAr)
            )
            DirectoryDetailLine(
                icon = Icons.Filled.Schedule,
                text = bi(contact.officeHoursEn, contact.officeHoursAr)
            )
            DirectoryDetailLine(
                icon = Icons.Filled.Call,
                text = contact.phone
            )
            DirectoryDetailLine(
                icon = Icons.Filled.Email,
                text = contact.email
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CampusSecondaryButton(
                text = bi("Copy email", "نسخ البريد"),
                onClick = onCopyEmail,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Email,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )
            CampusOutlinedButton(
                text = bi("Copy phone", "نسخ الهاتف"),
                onClick = onCopyPhone,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DirectoryDetailLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ComplaintsListScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val isStaffReviewer = uiState.currentUser.role.isStaff || uiState.currentUser.role == UserRole.ADMIN
    val complaints = uiState.data.complaints

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedStatusIdx by rememberSaveable { mutableIntStateOf(0) }
    var activeDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var staffResolutionNote by rememberSaveable(activeDetailId) { mutableStateOf("") }

    val statusFilters: List<RequestStatus?> = listOf(
        null,
        RequestStatus.PENDING,
        RequestStatus.IN_REVIEW,
        RequestStatus.COMPLETED
    )
    val selectedStatus = statusFilters.getOrNull(selectedStatusIdx)

    val filtered = remember(complaints, searchQuery, selectedStatus) {
        val q = searchQuery.trim().lowercase()
        complaints.filter { cmp ->
            val matchesStatus = selectedStatus == null || cmp.status == selectedStatus
            val matchesQ = q.isEmpty() ||
                cmp.id.lowercase().contains(q) ||
                cmp.subjectEn.lowercase().contains(q) ||
                cmp.subjectAr.lowercase().contains(q) ||
                cmp.categoryEn.lowercase().contains(q) ||
                cmp.categoryAr.lowercase().contains(q) ||
                cmp.targetDepartmentEn.lowercase().contains(q) ||
                cmp.targetDepartmentAr.lowercase().contains(q)
            matchesStatus && matchesQ
        }
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Complaints & suggestions", "الشكاوى والمقترحات"),
                subtitle = bi("${complaints.size} submissions", "${complaints.size} بلاغات ومقترحات"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { appState.navigateTo(CampusRoute.SubmitComplaint) },
                icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                text = {
                    Text(
                        text = bi("New submission", "شكوى أو مقترح"),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!bannerText.isNullOrBlank()) {
                ServiceInlineBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                    onDismiss = { appState.clearBannerMessage() },
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> SkeletonCardList(modifier = Modifier.padding(CampusSpacing.screenHorizontal))
                UiSimulationMode.EMPTY -> EmptyStateView(
                    icon = Icons.Filled.Feedback,
                    title = bi("No submissions yet", "لا توجد شكاوى أو مقترحات"),
                    description = bi(
                        "Share campus improvement ideas or report facility concerns confidentially.",
                        "شارك مقترحات تطوير الحرم الجامعي أو أبلغ عن أي مشكلة بسرية تامة."
                    ),
                    actionLabel = bi("Submit feedback", "إرسال مقترح"),
                    onAction = { appState.navigateTo(CampusRoute.SubmitComplaint) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.ERROR -> ErrorStateView(
                    title = bi("Unable to load submissions", "تعذر تحميل القائمة"),
                    description = bi("Check your connection and try again.", "تحقق من اتصالك وأعد المحاولة."),
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.OFFLINE -> OfflineStateView(
                    title = bi("Offline mode", "غير متصل بالإنترنت"),
                    description = bi("Reconnect to view or submit complaints.", "أعد الاتصال لعرض أو تقديم الشكاوى."),
                    retryLabel = bi("Reconnect", "إعادة الاتصال"),
                    onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.NORMAL -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = CampusSpacing.screenHorizontal,
                            end = CampusSpacing.screenHorizontal,
                            top = CampusSpacing.md,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        item(key = "cmp_search") {
                            Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                CampusSearchBar(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    placeholder = bi("Search complaints or departments...", "ابحث في الشكاوى أو الإدارات...")
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                ) {
                                    statusFilters.forEachIndexed { idx, st ->
                                        FilterChip(
                                            selected = selectedStatusIdx == idx,
                                            onClick = { selectedStatusIdx = idx },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = GlassTheme.colors.fillUltraThin,
                                                labelColor = GlassTheme.colors.textPrimary
                                            ),
                                            label = {
                                                Text(
                                                    text = st?.let { bi(it.labelEn, it.labelAr) } ?: bi("All", "الكل"),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty()) {
                            item(key = "cmp_empty") {
                                EmptyStateView(
                                    icon = Icons.Filled.SearchOff,
                                    title = bi("No matching submissions", "لا توجد نتائج مطابقة"),
                                    description = bi("Clear filters or create a new complaint or suggestion.", "امسح التصفية أو أضف بلاغاً جديداً."),
                                    actionLabel = bi("Clear filters", "مسح التصفية"),
                                    onAction = {
                                        searchQuery = ""
                                        selectedStatusIdx = 0
                                    }
                                )
                            }
                        } else {
                            items(filtered, key = { it.id }) { item ->
                                ComplaintCard(
                                    item = item,
                                    onClick = { activeDetailId = item.id }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeDetail = activeDetailId?.let { id -> complaints.firstOrNull { it.id == id } }
    if (activeDetail != null) {
        CampusModalBottomSheet(
            onDismissRequest = { activeDetailId = null },
            title = bi(activeDetail.subjectEn, activeDetail.subjectAr)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTagChip(text = "${activeDetail.id} · ${bi(activeDetail.categoryEn, activeDetail.categoryAr)}")
                    RequestStatusPill(status = activeDetail.status)
                }

                if (activeDetail.isAnonymous) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = CampusTheme.extendedColors.neutralContainer,
                        contentColor = CampusTheme.extendedColors.onNeutralContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = bi("Submitted anonymously", "مُقدّم بسرية (بدون اسم)"),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }

                Text(
                    text = "${bi("Target office:", "الإدارة المختصة:")} ${bi(activeDetail.targetDepartmentEn, activeDetail.targetDepartmentAr)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Text(
                    text = bi(activeDetail.descriptionEn, activeDetail.descriptionAr),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (!activeDetail.resolutionNoteEn.isNullOrBlank()) {
                    SuccessBanner(
                        message = "${bi("Resolution:", "الرد والمعالجة:")} ${bi(activeDetail.resolutionNoteEn, activeDetail.resolutionNoteAr ?: activeDetail.resolutionNoteEn)}"
                    )
                }

                if (isStaffReviewer && activeDetail.status != RequestStatus.COMPLETED) {
                    CampusTextField(
                        value = staffResolutionNote,
                        onValueChange = { staffResolutionNote = it },
                        label = bi("Resolution note", "ملاحظة الحل"),
                        placeholder = bi("Describe action taken...", "وضح الإجراء المتخذ..."),
                        singleLine = false,
                        maxLines = 3
                    )
                    CampusPrimaryButton(
                        text = bi("Mark resolved", "تحديد كمحلول"),
                        onClick = {
                            appState.updateComplaintStatus(
                                complaintId = activeDetail.id,
                                status = RequestStatus.COMPLETED,
                                resolutionNoteEn = staffResolutionNote.trim().ifBlank { "Reviewed and addressed by campus office." },
                                resolutionNoteAr = staffResolutionNote.trim().ifBlank { "تمت المراجعة والمعالجة من الإدارة المختصة." }
                            )
                            staffResolutionNote = ""
                            activeDetailId = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CampusOutlinedButton(
                    text = bi("Close", "إغلاق"),
                    onClick = { activeDetailId = null },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ComplaintCard(
    item: ComplaintItem,
    onClick: () -> Unit
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CampusTagChip(text = item.id)
                if (item.isAnonymous) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = CampusTheme.extendedColors.neutralContainer,
                        contentColor = CampusTheme.extendedColors.onNeutralContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = bi("Anonymous", "سري"),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
            RequestStatusPill(status = item.status)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = bi(item.subjectEn, item.subjectAr),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = bi(item.descriptionEn, item.descriptionAr),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "${bi(item.targetDepartmentEn, item.targetDepartmentAr)} · ${item.updatedAt}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubmitComplaintScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val departments = uiState.data.departmentContacts

    var submissionKind by rememberSaveable { mutableIntStateOf(0) } // 0 = Complaint, 1 = Suggestion
    val categories = remember {
        listOf(
            "Facilities" to "المرافق",
            "Transportation" to "المواصلات",
            "Academic Services" to "الخدمات الأكاديمية",
            "Student Services" to "خدمات الطلاب",
            "IT & Wi-Fi" to "الشبكة والدعم الفني",
            "Campus Life" to "الحياة الجامعية"
        )
    }
    var selectedCategoryIdx by rememberSaveable { mutableIntStateOf(0) }
    var selectedDeptIdx by rememberSaveable { mutableIntStateOf(0) }
    var subject by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var isAnonymous by rememberSaveable { mutableStateOf(false) }
    var attemptedSubmit by rememberSaveable { mutableStateOf(false) }
    var submittedId by rememberSaveable { mutableStateOf<String?>(null) }

    val subjectError = if (attemptedSubmit && subject.trim().length < 5) {
        bi("Enter a clear subject (at least 5 characters).", "أدخل موضوعاً واضحاً (٥ أحرف على الأقل).")
    } else null
    val descriptionError = if (attemptedSubmit && description.trim().length < 15) {
        bi("Describe the details (at least 15 characters).", "اشرح التفاصيل (١٥ حرفاً على الأقل).")
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Submit complaint or suggestion", "تقديم شكوى أو مقترح"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (submittedId != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SuccessStateView(
                    title = bi("Submission recorded", "تم تسجيل البلاغ بنجاح"),
                    description = bi(
                        "Reference $submittedId has been routed to the relevant campus office.",
                        "تم توجيه البلاغ رقم $submittedId إلى الإدارة الجامعية المختصة."
                    ),
                    actionLabel = bi("View submissions", "عرض الشكاوى والمقترحات"),
                    onAction = { appState.navigateBack() }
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
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val types = listOf(bi("Complaint", "شكوى"), bi("Suggestion", "مقترح"))
                    types.forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = submissionKind == idx,
                            onClick = { submissionKind = idx },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = types.size),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(text = label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                GlassContainer(
                    title = bi("Submission details", "تفاصيل الشكوى أو المقترح")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CampusDropdownField(
                            label = bi("Category", "التصنيف"),
                            options = categories,
                            selectedOption = categories.getOrNull(selectedCategoryIdx),
                            onOptionSelected = { selectedCategoryIdx = categories.indexOf(it).coerceAtLeast(0) },
                            optionLabel = { (en, ar) -> if (isArabic) ar else en }
                        )

                        if (departments.isNotEmpty()) {
                            CampusDropdownField(
                                label = bi("Target department", "الإدارة المعنية"),
                                options = departments,
                                selectedOption = departments.getOrNull(selectedDeptIdx),
                                onOptionSelected = { selectedDeptIdx = departments.indexOf(it).coerceAtLeast(0) },
                                optionLabel = { d -> if (isArabic) d.departmentAr else d.departmentEn }
                            )
                        }

                        CampusTextField(
                            value = subject,
                            onValueChange = { subject = it },
                            label = bi("Subject", "العنوان"),
                            placeholder = bi(
                                "Summarize the issue or improvement idea",
                                "لخص المشكلة أو فكرة التطوير"
                            ),
                            errorText = subjectError
                        )

                        CampusTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = bi("Details", "التفاصيل"),
                            placeholder = bi(
                                "Include location, time, and any helpful context...",
                                "اذكر الموقع والوقت وأي تفاصيل مساعدة..."
                            ),
                            singleLine = false,
                            maxLines = 5,
                            errorText = descriptionError
                        )
                    }
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Regular
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Submit anonymously", "تقديم بشكل سري"),
                                style = MaterialTheme.typography.titleSmall,
                                color = GlassTheme.colors.textPrimary
                            )
                            Text(
                                text = bi(
                                    "Hide your name and university ID from the receiving department.",
                                    "إخفاء اسمك ورقمك الجامعي عن الإدارة المستلمة."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = GlassTheme.colors.textSecondary
                            )
                        }
                        Switch(
                            checked = isAnonymous,
                            onCheckedChange = { isAnonymous = it }
                        )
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
                        text = if (submissionKind == 0) {
                            bi("Submit complaint", "إرسال الشكوى")
                        } else {
                            bi("Submit suggestion", "إرسال المقترح")
                        },
                        onClick = {
                            attemptedSubmit = true
                            if (subject.trim().length >= 5 && description.trim().length >= 15) {
                                val (catEn, catAr) = categories[selectedCategoryIdx]
                                val dept = departments.getOrNull(selectedDeptIdx)
                                val created = appState.submitComplaint(
                                    subjectEn = subject.trim(),
                                    subjectAr = subject.trim(),
                                    categoryEn = catEn,
                                    categoryAr = catAr,
                                    descriptionEn = description.trim(),
                                    descriptionAr = description.trim(),
                                    targetDepartmentEn = dept?.departmentEn ?: "Student Affairs Directorate",
                                    targetDepartmentAr = dept?.departmentAr ?: "إدارة شؤون الطلاب",
                                    isAnonymous = isAnonymous
                                )
                                submittedId = created.id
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
