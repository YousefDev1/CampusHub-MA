package com.sgu.app.features.schedule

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
import com.sgu.app.core.model.RoomBuildingInfo
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.cards.TimetableCard
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi

@Composable
fun RoomDirectoryScreen(
    uiState: SguUiState,
    appState: SguAppState,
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
            SguTopBar(
                title = bi("Room & building directory", "دليل القاعات والمباني"),
                subtitle = bi("Campus halls, labs & amenities", "قاعات المحاضرات والمعامل والتجهيزات"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && uiState.data.roomsAndBuildings.isEmpty(),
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
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                // Frosted Search & Building Filter Dock
                item(key = "room_directory_filters") {
                    SguCard(
                        modifier = Modifier.fillMaxWidth(),
                        tone = SguSurfaceTone.Regular,
                        shape = SguSurfaceShapes.card,
                        contentPadding = PaddingValues(SguSpacing.md)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
                            SguSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = bi("Search room code, lab, building, or facility...", "ابحث برقم القاعة أو المبنى أو التجهيزات...")
                            )
                            SguFilterChipRow(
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
                            onClick = { appState.navigateTo(SguRoute.RoomDetail(room.id)) }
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

    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SguTagChip(text = room.roomCode)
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
        Spacer(modifier = Modifier.height(SguSpacing.sm))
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
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                facilities.take(3).forEach { amenity ->
                    SguTagChip(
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
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    val room = remember(uiState.data.roomsAndBuildings, roomId) {
        uiState.data.roomsAndBuildings.firstOrNull { it.id == roomId }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = room?.roomCode ?: bi("Room details", "تفاصيل القاعة"),
                subtitle = room?.let { if (isArabic) it.buildingAr else it.buildingEn },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && room == null,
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
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
                ) {
                    item(key = "room_hero_spec") {
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Hero,
                            accentGlow = CyanAccent
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SguTagChip(text = room.roomCode)
                                SguTagChip(
                                    text = bi("${room.capacity} seats", "${room.capacity} مقعد"),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.height(SguSpacing.sm))
                            Text(
                                text = if (isArabic) room.typeAr else room.typeEn,
                                style = MaterialTheme.typography.titleLarge,
                                color = surfaceColors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(SguSpacing.md))
                            RoomSpecRow(
                                icon = Icons.Default.Apartment,
                                label = if (isArabic) room.buildingAr else room.buildingEn
                            )
                            val floorLabel = (if (isArabic) room.floorAr else room.floorEn).trim()
                            if (floorLabel.isNotBlank()) {
                                Spacer(modifier = Modifier.height(SguSpacing.sm))
                                RoomSpecRow(
                                    icon = Icons.Default.Layers,
                                    label = floorLabel
                                )
                            }
                            Spacer(modifier = Modifier.height(SguSpacing.sm))
                            RoomSpecRow(
                                icon = Icons.Default.Groups,
                                label = bi("Maximum capacity: ${room.capacity} students", "السعة القصوى: ${room.capacity} طالب")
                            )
                        }
                    }

                    item(key = "room_amenities") {
                        SguSectionContainer(
                            title = bi("Amenities & equipment", "التجهيزات والمرافق"),
                            tone = SguSurfaceTone.Regular
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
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
                        SguSectionContainer(
                            title = bi("Campus directions", "إرشادات الوصول"),
                            tone = SguSurfaceTone.Regular
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                                    contentDescription = null,
                                    tint = SguSurfaceTheme.colors.iconAccent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = if (isArabic) room.directionsAr else room.directionsEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = surfaceColors.textSecondary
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
                                onClick = { appState.navigateTo(SguRoute.CourseDetail(session.courseId)) }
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
        horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = SguSurfaceTheme.colors.iconAccent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = SguSurfaceTheme.colors.textSecondary
        )
    }
}
