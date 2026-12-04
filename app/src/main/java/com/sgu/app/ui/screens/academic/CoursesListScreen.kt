package com.sgu.app.ui.screens.academic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

private data class AcademicMenuTile(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val icon: ImageVector,
    val accentColor: Color,
    val route: CampusRoute
)

@Composable
fun CoursesListScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic

    val menuItems = listOf(
        AcademicMenuTile(
            titleEn = "Schedules",
            titleAr = "الجداول والامتحانات",
            subtitleEn = "Timetable & exams",
            subtitleAr = "الجدول الدراسي والامتحانات",
            icon = Icons.Default.CalendarMonth,
            accentColor = Color(0xFF2563EB),
            route = CampusRoute.Timetable
        ),
        AcademicMenuTile(
            titleEn = "Grades",
            titleAr = "الدرجات",
            subtitleEn = "Midterm, practical & terms",
            subtitleAr = "الميدتيرم والعملي ودرجات الفصول",
            icon = Icons.Default.Grade,
            accentColor = Color(0xFF059669),
            route = CampusRoute.GradesOverview
        ),
        AcademicMenuTile(
            titleEn = "Attendance",
            titleAr = "الحضور والغياب",
            subtitleEn = "Session records & ratio",
            subtitleAr = "سجل الحضور ونسب الغياب",
            icon = Icons.AutoMirrored.Filled.FactCheck,
            accentColor = Color(0xFFD97706),
            route = CampusRoute.AttendanceOverview
        ),
        AcademicMenuTile(
            titleEn = "Registration",
            titleAr = "تسجيل المقررات",
            subtitleEn = "Add, drop & enrolled courses",
            subtitleAr = "إضافة وحذف المقررات المسجلة",
            icon = Icons.Default.HowToReg,
            accentColor = Color(0xFF7C3AED),
            route = CampusRoute.CourseRegistration
        ),
        AcademicMenuTile(
            titleEn = "GPA Calculator",
            titleAr = "حاسبة المعدل",
            subtitleEn = "Simulate target GPA",
            subtitleAr = "احسب معدلك التراكمي المتوقع",
            icon = Icons.Default.Calculate,
            accentColor = Color(0xFF4F46E5),
            route = CampusRoute.GpaCalculator
        ),
        AcademicMenuTile(
            titleEn = "Room Directory",
            titleAr = "دليل القاعات",
            subtitleEn = "Buildings, halls & labs",
            subtitleAr = "المباني والمدرجات والمعامل",
            icon = Icons.Default.MeetingRoom,
            accentColor = Color(0xFF0D9488),
            route = CampusRoute.RoomDirectory
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Academics", "الشؤون الأكاديمية", isArabic = isArabic),
                subtitle = bi("Grades, timetable & study tools", "الدرجات والجدول والأدوات الدراسية", isArabic = isArabic)
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = CampusSpacing.screenHorizontal,
                end = CampusSpacing.screenHorizontal,
                top = CampusSpacing.sm,
                bottom = LocalBottomBarHeight.current + CampusSpacing.xl
            ),
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
        ) {
            items(menuItems, key = { it.titleEn }) { item ->
                AcademicMenuGridCard(
                    item = item,
                    isArabic = isArabic,
                    onClick = { appState.navigateTo(item.route) }
                )
            }
        }
    }
}

@Composable
private fun AcademicMenuGridCard(
    item: AcademicMenuTile,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val monoInk = GlassTheme.colors.textPrimary
    CampusCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = monoInk,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isArabic) item.titleAr else item.titleEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = monoInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isArabic) item.subtitleAr else item.subtitleEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassTheme.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
