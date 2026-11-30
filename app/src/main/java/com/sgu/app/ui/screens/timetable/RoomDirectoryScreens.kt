package com.sgu.app.ui.screens.timetable

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.sgu.app.model.RoomBuildingInfo
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.cards.TimetableCard
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun RoomDirectoryScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    var query by rememberSaveable { mutableStateOf("") }
    var selectedBuildingIndex by rememberSaveable { mutableIntStateOf(0) }

    val buildingKeys = remember(uiState.data.roomsAndBuildings) {
        listOf("ALL") + uiState.data.roomsAndBuildings.map { it.buildingEn }.distinct()
    }
    val buildingChipLabels = buildingKeys.mapIndexed { idx, key ->
        if (idx == 0) {
            bi("All buildings", "كل المباني")
        } else {
            val match = uiState.data.roomsAndBuildings.firstOrNull { it.buildingEn == key }
            if (isArabic) match?.buildingAr ?: key else key
        }
    }

    val filteredRooms = remember(uiState.data.roomsAndBuildings, query, selectedBuildingIndex, buildingKeys) {
        val q = query.trim().lowercase()
        uiState.data.roomsAndBuildings.filter { room ->
            val buildingOk = selectedBuildingIndex == 0 ||
                (selectedBuildingIndex < buildingKeys.size && room.buildingEn == buildingKeys[selectedBuildingIndex])
            val queryOk = q.isEmpty() ||
                room.roomCode.lowercase().contains(q) ||
                room.buildingEn.lowercase().contains(q) ||
                room.buildingAr.contains(query.trim()) ||
                room.typeEn.lowercase().contains(q) ||
                room.typeAr.contains(query.trim()) ||
                room.facilitiesEn.any { it.lowercase().contains(q) }
            buildingOk && queryOk
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Room & building directory", "دليل القاعات والمباني"),
                subtitle = bi("Campus halls, labs & amenities", "قاعات المحاضرات والمعامل والتجهيزات"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.roomsAndBuildings.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.roomsAndBuildings.isEmpty(),
            errorMessage = if (uiState.data.roomsAndBuildings.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = uiState.data.roomsAndBuildings.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No rooms listed", "لا توجد قاعات مسجلة"),
            emptyDescription = bi("Campus building information will appear here once synced.", "ستظهر بيانات المباني والقاعات هنا بعد المزامنة."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                // Frosted Search & Building Filter Dock
                item(key = "room_directory_filters") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        intensity = GlassIntensity.Regular,
                        shape = GlassShapes.card,
                        contentPadding = PaddingValues(CampusSpacing.md)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
                            CampusSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = bi("Search room code, lab, building, or facility...", "ابحث برقم القاعة أو المبنى أو التجهيزات...")
                            )
                            CampusFilterChipRow(
                                options = buildingChipLabels,
                                selectedIndex = selectedBuildingIndex,
                                onSelected = { selectedBuildingIndex = it }
                            )
                        }
                    }
                }

                if (filteredRooms.isEmpty()) {
                    item(key = "rooms_empty_result") {
                        EmptyStateView(
                            title = bi("No matching rooms", "لا توجد قاعات مطابقة"),
                            description = bi("Try another room code or select All buildings.", "جرّب البحث برمز قاعة آخر أو اختر كل المباني."),
                            icon = Icons.Default.Apartment,
                            actionLabel = bi("Clear search", "مسح البحث"),
                            onAction = {
                                query = ""
                                selectedBuildingIndex = 0
                            }
                        )
                    }
                } else {
                    items(filteredRooms, key = { it.id }) { room ->
                        RoomDirectoryCard(
                            room = room,
                            isArabic = isArabic,
                            onClick = { appState.navigateTo(CampusRoute.RoomDetail(room.id)) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomDirectoryCard(
    room: RoomBuildingInfo,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val facilities = if (isArabic) room.facilitiesAr else room.facilitiesEn

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CampusTagChip(text = room.roomCode)
                Text(
                    text = bi("${room.capacity} seats", "${room.capacity} مقعد"),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Text(
            text = if (isArabic) room.typeAr else room.typeEn,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = listOf(if (isArabic) room.buildingAr else room.buildingEn, if (isArabic) room.floorAr else room.floorEn).filter { it.isNotBlank() }.joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (facilities.isNotEmpty()) {
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                facilities.take(3).forEach { amenity ->
                    CampusTagChip(
                        text = amenity,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomDetailScreen(
    roomId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    val room = remember(uiState.data.roomsAndBuildings, roomId) {
        uiState.data.roomsAndBuildings.firstOrNull { it.id == roomId }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = room?.roomCode ?: bi("Room details", "تفاصيل القاعة"),
                subtitle = room?.let { if (isArabic) it.buildingAr else it.buildingEn },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && room == null,
            isOffline = uiState.isOffline && room == null,
            errorMessage = if (room == null) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Room not found", "القاعة غير موجودة"),
            emptyDescription = bi("Return to the campus directory to locate another room.", "عد إلى دليل القاعات لاختيار قاعة أخرى."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            if (room == null) {
                EmptyStateView(
                    title = bi("Room unavailable", "بيانات القاعة غير متاحة"),
                    description = bi("Check the room directory for updated hall listings.", "راجع دليل القاعات لعرض القائمة المحدثة."),
                    actionLabel = bi("Back", "رجوع"),
                    onAction = { appState.navigateBack() }
                )
            } else {
                val facilities = if (isArabic) room.facilitiesAr else room.facilitiesEn
                val roomSessions = remember(uiState.data.timetable, room.roomCode) {
                    uiState.data.timetable.filter { it.room.equals(room.roomCode, ignoreCase = true) }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                ) {
                    item(key = "room_hero_spec") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Hero,
                            accentGlow = CyanAccent
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampusTagChip(text = room.roomCode)
                                CampusTagChip(
                                    text = bi("${room.capacity} seats", "${room.capacity} مقعد"),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.sm))
                            Text(
                                text = if (isArabic) room.typeAr else room.typeEn,
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.textPrimary
                            )
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            RoomSpecRow(
                                icon = Icons.Default.Apartment,
                                label = if (isArabic) room.buildingAr else room.buildingEn
                            )
                            val floorLabel = (if (isArabic) room.floorAr else room.floorEn).trim()
                            if (floorLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                                RoomSpecRow(
                                    icon = Icons.Default.Layers,
                                    label = floorLabel
                                )
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.sm))
                            RoomSpecRow(
                                icon = Icons.Default.Groups,
                                label = bi("Maximum capacity: ${room.capacity} students", "السعة القصوى: ${room.capacity} طالب")
                            )
                        }
                    }

                    item(key = "room_amenities") {
                        GlassContainer(
                            title = bi("Amenities & equipment", "التجهيزات والمرافق"),
                            intensity = GlassIntensity.Regular
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                            ) {
                                facilities.forEach { amenity ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = amenity,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "room_directions") {
                        GlassContainer(
                            title = bi("Campus directions", "إرشادات الوصول"),
                            intensity = GlassIntensity.Regular
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (isArabic) room.directionsAr else room.directionsEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    if (roomSessions.isNotEmpty()) {
                        item(key = "room_sessions_header") {
                            Text(
                                text = bi("Your classes in ${room.roomCode}", "محاضراتك في ${room.roomCode}"),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        items(roomSessions, key = { it.id }) { session ->
                            TimetableCard(
                                timeRange = "${if (isArabic) session.dayOfWeekAr else session.dayOfWeekEn}\n${session.startTime}",
                                courseCode = session.courseCode,
                                courseTitle = if (isArabic) session.courseNameAr else session.courseNameEn,
                                room = "${session.startTime} – ${session.endTime}",
                                instructor = if (isArabic) session.instructorAr else session.instructorEn,
                                onClick = { appState.navigateTo(CampusRoute.CourseDetail(session.courseId)) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomSpecRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = GlassTheme.colors.textSecondary
        )
    }
}
