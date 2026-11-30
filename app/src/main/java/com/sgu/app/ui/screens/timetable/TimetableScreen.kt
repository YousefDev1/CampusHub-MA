package com.sgu.app.ui.screens.timetable

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgu.app.model.TimetableEntry
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.glass.GlassBottomSheet
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

/**
 * SGU Weekly Timetable Screen.
 * Clean, zero-clutter color-coded horizontal day bands with one-tap PNG export to Gallery & Share.
 */
@Composable
fun TimetableScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val isDark = uiState.isDarkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val context = LocalContext.current

    val groupedDays = remember(uiState.data.timetable) {
        groupTimetableByDay(uiState.data.timetable)
    }
    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }
    var lastExportedUri by remember { mutableStateOf<Uri?>(null) }
    var exportStatusMessage by remember { mutableStateOf<String?>(null) }
    var exportIsError by remember { mutableStateOf(false) }

    fun triggerExport(shareImmediately: Boolean = false) {
        if (groupedDays.isEmpty()) return
        val studentName = if (isArabic) uiState.currentUser.nameAr else uiState.currentUser.nameEn
        val result = TimetableImageExporter.exportToGallery(
            context = context,
            groupedDays = groupedDays,
            studentName = studentName,
            termLabel = uiState.data.currentTermLabel,
            isArabic = isArabic,
            isDark = isDark,
        )
        result.onSuccess { uri ->
            lastExportedUri = uri
            exportIsError = false
            exportStatusMessage = if (isArabic) {
                "تم حفظ الجدول كصورة في المعرض (Pictures/SGU)"
            } else {
                "Timetable saved to Gallery (Pictures/SGU)"
            }
            if (shareImmediately) {
                runCatching { TimetableImageExporter.shareExportedImage(context, uri, isArabic) }
            }
        }.onFailure { err ->
            exportIsError = true
            exportStatusMessage = if (isArabic) {
                "تعذر حفظ الصورة: ${err.localizedMessage ?: "خطأ غير متوقع"}"
            } else {
                "Could not export image: ${err.localizedMessage ?: "Unexpected error"}"
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Timetable", "الجدول الدراسي"),
                subtitle = uiState.data.currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Weekly schedule", "الجدول الأسبوعي"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    if (groupedDays.isNotEmpty()) {
                        IconButton(onClick = { triggerExport(shareImmediately = false) }) {
                            Icon(
                                imageVector = Icons.Default.Download,
                                contentDescription = bi("Save timetable as image", "حفظ الجدول كصورة"),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    IconButton(onClick = { appState.navigateTo(CampusRoute.RoomDirectory) }) {
                        Icon(
                            imageVector = Icons.Default.Apartment,
                            contentDescription = bi("Room directory", "دليل القاعات"),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = { appState.navigateTo(CampusRoute.ExamsSchedule) }) {
                        Icon(
                            imageVector = Icons.Default.Quiz,
                            contentDescription = bi("Exams schedule", "جدول الامتحانات"),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.timetable.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.timetable.isEmpty(),
            errorMessage = if (uiState.data.timetable.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = groupedDays.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No scheduled classes", "لا توجد محاضرات مجدولة"),
            emptyDescription = bi(
                "Enroll in courses to populate your weekly schedule.",
                "سجّل في المقررات لعرض جدولك الأسبوعي."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 8.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Compact summary + Export Image action bar
                item(key = "timetable_export_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val totalClasses = uiState.data.timetable.size
                        Text(
                            text = bi(
                                "${groupedDays.size} days · $totalClasses classes",
                                "${groupedDays.size} أيام · $totalClasses محاضرات"
                            ),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = { triggerExport(shareImmediately = false) },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDark) Color(0xFF1E293B) else Color(0xFFE8EEF8)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        tint = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = bi("Save PNG", "حفظ كصورة"),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E3A8A)
                                    )
                                }
                            }
                            if (lastExportedUri != null) {
                                Surface(
                                    onClick = {
                                        lastExportedUri?.let { uri ->
                                            runCatching {
                                                TimetableImageExporter.shareExportedImage(context, uri, isArabic)
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDark) Color(0xFF1E293B) else Color(0xFFE8EEF8)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = bi("Share image", "مشاركة الصورة"),
                                        tint = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8),
                                        modifier = Modifier
                                            .padding(7.dp)
                                            .size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline export feedback banner
                exportStatusMessage?.let { msg ->
                    item(key = "export_feedback") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (exportIsError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else if (isDark) {
                                Color(0xFF0F2D24)
                            } else {
                                Color(0xFFECFDF5)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (exportIsError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else if (isDark) {
                                        Color(0xFFA7F3D0)
                                    } else {
                                        Color(0xFF065F46)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                if (!exportIsError && lastExportedUri != null) {
                                    Text(
                                        text = bi("Share", "مشاركة"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                lastExportedUri?.let { uri ->
                                                    runCatching {
                                                        TimetableImageExporter.shareExportedImage(context, uri, isArabic)
                                                    }
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Color-coded horizontal day capsules
                items(items = groupedDays, key = { it.dayOrder }) { day ->
                    DayScheduleCapsule(
                        day = day,
                        isArabic = isArabic,
                        isDark = isDark,
                        onSelectLecture = { selectedLecture = it }
                    )
                }

                item(key = "nav_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }

    // Lecture Details Bottom Sheet
    selectedLecture?.let { entry ->
        GlassBottomSheet(
            onDismissRequest = { selectedLecture = null },
            title = bi("Class details", "تفاصيل المحاضرة")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (entry.courseCode.isNotBlank()) {
                    CampusTagChip(text = entry.courseCode)
                }
                val typeLabel = (if (isArabic) entry.typeAr else entry.typeEn).trim()
                if (typeLabel.isNotBlank()) {
                    CampusTagChip(
                        text = typeLabel,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Text(
                text = (if (isArabic) entry.courseNameAr else entry.courseNameEn).ifBlank { entry.courseCode },
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = GlassTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            TimetableMetaRow(
                icon = Icons.Default.Schedule,
                label = bi(
                    "${entry.dayOfWeekEn} · ${entry.startTime} – ${entry.endTime}",
                    "${entry.dayOfWeekAr} · ${entry.startTime} – ${entry.endTime}"
                )
            )
            val locRoom = entry.room.trim()
            val locBldg = (if (isArabic) entry.buildingAr else entry.buildingEn).trim()
            val locLabel = when {
                locRoom.isBlank() -> locBldg
                locBldg.isBlank() || locRoom.equals(locBldg, true) || locRoom.contains(locBldg, true) -> locRoom
                locBldg.contains(locRoom, true) -> locBldg
                else -> "$locRoom · $locBldg"
            }
            if (locLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                TimetableMetaRow(icon = Icons.Default.LocationOn, label = locLabel)
            }
            val instrName = (if (isArabic) entry.instructorAr else entry.instructorEn).trim()
            if (instrName.isNotBlank()) {
                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                TimetableMetaRow(icon = Icons.Default.School, label = instrName)
            }
            Spacer(modifier = Modifier.height(CampusSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                CampusOutlinedButton(
                    text = bi("Room info", "تفاصيل القاعة"),
                    onClick = {
                        selectedLecture = null
                        val room = uiState.data.roomsAndBuildings.firstOrNull {
                            it.roomCode.equals(entry.room, ignoreCase = true)
                        }
                        if (room != null) {
                            appState.navigateTo(CampusRoute.RoomDetail(room.id))
                        } else {
                            appState.navigateTo(CampusRoute.RoomDirectory)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        selectedLecture = null
                        appState.navigateTo(CampusRoute.CourseDetail(entry.courseId))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DayScheduleCapsule(
    day: GroupedDaySchedule,
    isArabic: Boolean,
    isDark: Boolean,
    onSelectLecture: (TimetableEntry) -> Unit,
) {
    val palette = remember(day.dayOrder, isDark) { dayBandPaletteFor(day.dayOrder, isDark) }
    val bgColor = Color(palette.backgroundArgb)
    val dayLabelColor = Color(palette.dayLabelArgb)
    val primaryColor = Color(palette.primaryTextArgb)
    val secondaryColor = Color(palette.secondaryTextArgb)
    val dividerColor = Color(palette.dividerArgb)

    val capsuleShape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = capsuleShape,
        color = bgColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left / Start Day Name Column
            Box(
                modifier = Modifier.width(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isArabic) day.shortLabelAr else day.shortLabelEn,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isArabic) 16.sp else 19.sp
                    ),
                    color = dayLabelColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right / End Classes Column
            Column(modifier = Modifier.weight(1f)) {
                day.entries.forEachIndexed { idx, entry ->
                    if (idx > 0) {
                        HorizontalDivider(
                            color = dividerColor,
                            thickness = 0.8.dp,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                    val typeStr = (if (isArabic) entry.typeAr else entry.typeEn).trim()
                    val courseLabel = buildString {
                        append(entry.courseCode.ifBlank { if (isArabic) entry.courseNameAr else entry.courseNameEn })
                        if (typeStr.isNotBlank()) append(" · $typeStr")
                    }
                    val roomLabel = entry.room.trim().ifBlank { (if (isArabic) entry.buildingAr else entry.buildingEn).trim() }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectLecture(entry) }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = courseLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = primaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = "${entry.startTime} - ${entry.endTime}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    ),
                                    color = secondaryColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        if (roomLabel.isNotBlank()) {
                            Text(
                                text = roomLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 11.5.sp
                                ),
                                color = secondaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimetableMetaRow(
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = GlassTheme.colors.textPrimary
        )
    }
}
