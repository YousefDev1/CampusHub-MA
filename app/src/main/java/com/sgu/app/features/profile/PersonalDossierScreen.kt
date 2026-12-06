package com.sgu.app.features.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.network.ApiResult
import com.sgu.app.core.network.UpsertStudentPersonalDetailsRequest
import com.sgu.app.state.SguAppState
import kotlinx.coroutines.launch

/**
 * Student Personal Dossier & Military Education Screen
 * Wired to GET /api/v1/me/personal-details and PUT /api/v1/me/personal-details.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonalDossierScreen(
    appState: SguAppState,
    onBack: () -> Unit = { appState.navigateBack() },
    modifier: Modifier = Modifier,
    profileViewModel: PersonalDossierViewModel = viewModel(),
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val isArabic = uiState.isArabic
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val pageBg = if (isDark) Color(0xFF0A0F1C) else Color(0xFFF5F7FA)
    val cardBg = if (isDark) Color(0xFF131C2E) else Color.White
    val primaryBlue = if (isDark) Color(0xFF2563EB) else Color(0xFF1D4ED8)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var isLoadingDossier by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    // Identity
    var nationalId by remember { mutableStateOf("") }
    var passportNumber by remember { mutableStateOf("") }
    var dateOfBirth by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf("") }
    var nationality by remember { mutableStateOf("") }

    // Address & Housing
    var governorate by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var housingType by remember { mutableStateOf("") }

    // Emergency Contact
    var emergencyName by remember { mutableStateOf("") }
    var emergencyRelation by remember { mutableStateOf("") }
    var emergencyPhone by remember { mutableStateOf("") }

    // Medical & Accessibility
    var bloodType by remember { mutableStateOf("") }
    var medicalNotes by remember { mutableStateOf("") }
    var accessibilityNeeds by remember { mutableStateOf("") }

    // Prior Education
    var previousSchool by remember { mutableStateOf("") }
    var graduationYear by remember { mutableStateOf("") }
    var highSchoolScore by remember { mutableStateOf("") }
    var scholarshipType by remember { mutableStateOf("") }

    // Military Education
    var militaryStatus by remember { mutableStateOf("") }
    var militaryEduStatus by remember { mutableStateOf("") }
    var militaryBatch by remember { mutableStateOf("") }
    var militaryGrade by remember { mutableStateOf("") }
    var militaryCertNumber by remember { mutableStateOf("") }
    var militaryCompletedAt by remember { mutableStateOf("") }

    var loadAttempt by remember { mutableStateOf(0) }
    val loadError = if (isArabic) profileUiState.personalDetailsErrorAr else profileUiState.personalDetailsErrorEn

    LaunchedEffect(profileUiState.user.id, loadAttempt) {
        isLoadingDossier = true
        nationalId = ""; passportNumber = ""; dateOfBirth = ""; gender = ""; nationality = ""
        governorate = ""; city = ""; address = ""; housingType = ""
        emergencyName = ""; emergencyRelation = ""; emergencyPhone = ""
        bloodType = ""; medicalNotes = ""; accessibilityNeeds = ""
        previousSchool = ""; graduationYear = ""; highSchoolScore = ""; scholarshipType = ""
        militaryStatus = ""; militaryEduStatus = ""; militaryBatch = ""
        militaryGrade = ""; militaryCertNumber = ""; militaryCompletedAt = ""
        profileViewModel.loadStudentDocuments()
        profileViewModel.loadPersonalDetails { res ->
            isLoadingDossier = false
            if (res is ApiResult.Success) {
                val d = res.data
                if (d != null) {
                    nationalId = d.national_id.orEmpty()
                    passportNumber = d.passport_number.orEmpty()
                    dateOfBirth = d.date_of_birth.orEmpty()
                    gender = d.gender.orEmpty()
                    nationality = d.nationality.orEmpty()
                    governorate = d.governorate.orEmpty()
                    city = d.city.orEmpty()
                    address = d.address.orEmpty()
                    housingType = d.housing_type.orEmpty()
                    emergencyName = d.emergency_contact_name.orEmpty()
                    emergencyRelation = d.emergency_contact_relation.orEmpty()
                    emergencyPhone = d.emergency_contact_phone.orEmpty()
                    bloodType = d.blood_type.orEmpty()
                    medicalNotes = d.medical_notes.orEmpty()
                    accessibilityNeeds = d.accessibility_needs.orEmpty()
                    previousSchool = d.previous_school.orEmpty()
                    graduationYear = d.graduation_year?.toString().orEmpty()
                    highSchoolScore = d.high_school_score?.toString().orEmpty()
                    scholarshipType = d.scholarship_type.orEmpty()
                    militaryStatus = d.military_status.orEmpty()
                    militaryEduStatus = d.military_education_status.orEmpty()
                    militaryBatch = d.military_education_batch.orEmpty()
                    militaryGrade = d.military_education_grade.orEmpty()
                    militaryCertNumber = d.military_education_certificate_number.orEmpty()
                    militaryCompletedAt = d.military_education_completed_at.orEmpty()
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(pageBg),
        containerColor = pageBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cardBg,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = bi("Back", "رجوع", isArabic),
                            tint = SguSurfaceTheme.colors.iconAccent,
                        )
                    }
                },
                title = {
                    Text(
                        text = bi("Personal Dossier", "ملفي الشخصي والتربية العسكرية", isArabic),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                },
            )
        },
    ) { innerPadding ->
        if (isLoadingDossier) {
            SkeletonCardList(
                count = 4,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        } else if (loadError != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = loadError, color = MaterialTheme.colorScheme.error)
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = { loadAttempt++ }, shape = RectangleShape) {
                    Text(bi("Retry", "إعادة المحاولة", isArabic))
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    DossierSectionCard(
                        title = bi("Identity", "الهوية الشخصية", isArabic),
                        initiallyExpanded = true,
                        cardBg = cardBg,
                    ) {
                        DossierField(nationalId, { nationalId = it }, bi("National ID", "الرقم القومي", isArabic))
                        DossierField(passportNumber, { passportNumber = it }, bi("Passport Number", "رقم جواز السفر", isArabic))
                        DossierField(dateOfBirth, { dateOfBirth = it }, bi("Date of Birth (YYYY-MM-DD)", "تاريخ الميلاد (YYYY-MM-DD)", isArabic))
                        DossierField(nationality, { nationality = it }, bi("Nationality", "الجنسية", isArabic))
                        Text(
                            text = bi("Gender", "النوع", isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("male" to bi("Male", "ذكر", isArabic), "female" to bi("Female", "أنثى", isArabic)).forEach { (key, label) ->
                                FilterChip(
                                    selected = gender == key,
                                    onClick = { gender = if (gender == key) "" else key },
                                    border = null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = if (isDark) Color(0xFF182238) else Color(0xFFE8EEF8),
                                        selectedContainerColor = primaryBlue,
                                        selectedLabelColor = Color.White,
                                    ),
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }

                item {
                    DossierSectionCard(
                        title = bi("Address & Housing", "العنوان والسكن", isArabic),
                        cardBg = cardBg,
                    ) {
                        DossierField(governorate, { governorate = it }, bi("Governorate", "المحافظة", isArabic))
                        DossierField(city, { city = it }, bi("City", "المدينة", isArabic))
                        DossierField(address, { address = it }, bi("Full Address", "العنوان التفصيلي", isArabic), maxLines = 2)
                        Text(
                            text = bi("Housing Type", "نوع السكن", isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "campus_dorm" to bi("Campus Dorm", "سكن جامعي", isArabic),
                                "off_campus" to bi("Off Campus", "سكن خارجي", isArabic),
                                "family" to bi("Family Home", "مع الأسرة", isArabic),
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = housingType == key,
                                    onClick = { housingType = if (housingType == key) "" else key },
                                    border = null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = if (isDark) Color(0xFF182238) else Color(0xFFE8EEF8),
                                        selectedContainerColor = primaryBlue,
                                        selectedLabelColor = Color.White,
                                    ),
                                    label = { Text(label) },
                                )
                            }
                        }
                    }
                }

                item {
                    DossierSectionCard(
                        title = bi("Emergency Contact", "جهة اتصال الطوارئ", isArabic),
                        cardBg = cardBg,
                    ) {
                        DossierField(emergencyName, { emergencyName = it }, bi("Contact Name", "اسم جهة الاتصال", isArabic))
                        DossierField(emergencyRelation, { emergencyRelation = it }, bi("Relationship", "صلة القرابة", isArabic))
                        DossierField(emergencyPhone, { emergencyPhone = it }, bi("Phone Number", "رقم الهاتف", isArabic))
                    }
                }

                item {
                    DossierSectionCard(
                        title = bi("Military Education", "التربية العسكرية", isArabic),
                        cardBg = cardBg,
                    ) {
                        DossierField(militaryStatus, { militaryStatus = it }, bi("Military Status", "الموقف من التجنيد", isArabic))
                        Text(
                            text = bi("Military Education Course", "حالة دورة التربية العسكرية", isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "not_started" to bi("Not Started", "لم تبدأ", isArabic),
                                "registered" to bi("Registered", "مسجّل", isArabic),
                                "passed" to bi("Passed", "ناجح", isArabic),
                                "exempted" to bi("Exempted", "معفى", isArabic),
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = militaryEduStatus == key,
                                    onClick = { militaryEduStatus = if (militaryEduStatus == key) "" else key },
                                    border = null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = if (isDark) Color(0xFF182238) else Color(0xFFE8EEF8),
                                        selectedContainerColor = primaryBlue,
                                        selectedLabelColor = Color.White,
                                    ),
                                    label = { Text(label) },
                                )
                            }
                        }
                        DossierField(militaryBatch, { militaryBatch = it }, bi("Batch", "رقم الدورة / الدفعة", isArabic))
                        DossierField(militaryGrade, { militaryGrade = it }, bi("Grade", "التقدير", isArabic))
                        DossierField(militaryCertNumber, { militaryCertNumber = it }, bi("Certificate Number", "رقم الشهادة", isArabic))
                        DossierField(militaryCompletedAt, { militaryCompletedAt = it }, bi("Completion Date (YYYY-MM-DD)", "تاريخ الإتمام (YYYY-MM-DD)", isArabic))
                    }
                }

                item {
                    DossierSectionCard(
                        title = bi("Prior Education", "التعليم السابق", isArabic),
                        cardBg = cardBg,
                    ) {
                        DossierField(previousSchool, { previousSchool = it }, bi("Previous School", "المدرسة الثانوية", isArabic))
                        DossierField(graduationYear, { graduationYear = it }, bi("Graduation Year", "سنة التخرج", isArabic))
                        DossierField(highSchoolScore, { highSchoolScore = it }, bi("High School Score (%)", "مجموع الثانوية (%)", isArabic))
                        DossierField(scholarshipType, { scholarshipType = it }, bi("Scholarship Type", "نوع المنحة", isArabic))
                    }
                }

                item {
                    DossierSectionCard(
                        title = bi("Medical & Accessibility", "البيانات الطبية وإتاحة الوصول", isArabic),
                        cardBg = cardBg,
                    ) {
                        DossierField(bloodType, { bloodType = it }, bi("Blood Type (e.g. O+)", "فصيلة الدم (مثل O+)", isArabic))
                        DossierField(medicalNotes, { medicalNotes = it }, bi("Medical Notes", "ملاحظات طبية", isArabic), maxLines = 3)
                        DossierField(accessibilityNeeds, { accessibilityNeeds = it }, bi("Accessibility Needs", "احتياجات خاصة / إتاحة وصول", isArabic), maxLines = 2)
                    }
                }

                item {
                    DossierSectionCard(
                        title = bi("Official & Uploaded Documents", "المستندات الرسمية والمرفوعة", isArabic),
                        cardBg = cardBg,
                    ) {
                        if (profileUiState.isLoadingDocuments) {
                            SkeletonCardList(count = 2)
                        } else if (profileUiState.studentDocuments.isEmpty()) {
                            Text(
                                text = bi(
                                    "No official or uploaded documents on record.",
                                    "لا توجد مستندات رسمية أو مرفوعة مسجلة حالياً.",
                                    isArabic,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            profileUiState.studentDocuments.forEach { doc ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RectangleShape,
                                    color = if (isDark) Color(0xFF1A253D) else Color(0xFFEFF3F8),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = null,
                                            tint = SguSurfaceTheme.colors.iconAccent,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = doc.title.ifBlank {
                                                    doc.document_type.ifBlank { bi("Document", "مستند", isArabic) }
                                                },
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (doc.document_type.isNotBlank()) {
                                                SguTagChip(text = doc.document_type)
                                            }
                                        }
                                        val docStatus = when (doc.status.lowercase()) {
                                            "verified", "approved" -> SguStatus.Approved
                                            "rejected" -> SguStatus.Rejected
                                            "submitted" -> SguStatus.Submitted
                                            else -> SguStatus.Pending
                                        }
                                        StatusBadge(
                                            status = docStatus,
                                            label = doc.status.ifBlank { bi("Recorded", "مسجل", isArabic) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            if (isSaving) return@Button
                            isSaving = true
                            fun opt(s: String): String? = s.trim().takeIf { it.isNotEmpty() }
                            val req = UpsertStudentPersonalDetailsRequest(
                                national_id = opt(nationalId),
                                passport_number = opt(passportNumber),
                                date_of_birth = opt(dateOfBirth),
                                gender = opt(gender),
                                nationality = opt(nationality),
                                governorate = opt(governorate),
                                city = opt(city),
                                address = opt(address),
                                housing_type = opt(housingType),
                                emergency_contact_name = opt(emergencyName),
                                emergency_contact_relation = opt(emergencyRelation),
                                emergency_contact_phone = opt(emergencyPhone),
                                blood_type = opt(bloodType),
                                medical_notes = opt(medicalNotes),
                                accessibility_needs = opt(accessibilityNeeds),
                                previous_school = opt(previousSchool),
                                graduation_year = graduationYear.trim().toIntOrNull(),
                                high_school_score = highSchoolScore.trim().toDoubleOrNull(),
                                scholarship_type = opt(scholarshipType),
                                military_status = opt(militaryStatus),
                                military_education_status = opt(militaryEduStatus),
                                military_education_batch = opt(militaryBatch),
                                military_education_grade = opt(militaryGrade),
                                military_education_certificate_number = opt(militaryCertNumber),
                                military_education_completed_at = opt(militaryCompletedAt),
                            )
                            profileViewModel.savePersonalDetails(req) { res ->
                                isSaving = false
                                scope.launch {
                                    when (res) {
                                        is ApiResult.Success -> snackbarHostState.showSnackbar(
                                            bi("Personal dossier saved.", "تم حفظ بيانات ملفك الشخصي بنجاح.", isArabic),
                                        )
                                        is ApiResult.HttpError -> snackbarHostState.showSnackbar(
                                            res.message.ifBlank { bi("Could not save details.", "تعذر حفظ البيانات.", isArabic) },
                                        )
                                        is ApiResult.NetworkError -> snackbarHostState.showSnackbar(
                                            bi("Network error while saving.", "خطأ في الاتصال أثناء الحفظ.", isArabic),
                                        )
                                    }
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RectangleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = Color.White,
                            )
                        } else {
                            Text(
                                text = bi("Save Personal Dossier", "حفظ بيانات الملف الشخصي", isArabic),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun DossierSectionCard(
    title: String,
    cardBg: Color,
    initiallyExpanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
        color = cardBg,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = SguSurfaceTheme.colors.iconAccent,
                    modifier = Modifier.size(20.dp),
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun DossierField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    maxLines: Int = 1,
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val fill = if (isDark) Color(0xFF1A253D) else Color(0xFFEFF3F8)
    OutlinedTextField(
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.Transparent,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            errorBorderColor = Color.Transparent,
            focusedContainerColor = fill,
            unfocusedContainerColor = fill,
        ),
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        maxLines = maxLines,
        singleLine = maxLines == 1,
        modifier = Modifier.fillMaxWidth(),
        shape = RectangleShape,
    )
}
