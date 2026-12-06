package com.sgu.app.features.academic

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
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.bi
import java.util.Locale
import kotlin.math.roundToInt

private data class AcademicMenuTile(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val icon: ImageVector,
    val accentColor: Color,
    val route: SguRoute
)

@Composable
fun CoursesListScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val classesCount = uiState.data.timetable.size
    val examsCount = uiState.data.exams.size
    val enrolledCoursesCount = uiState.data.courses.count { it.isEnrolled }
    val attTotal = uiState.data.attendanceRecords.sumOf { it.totalSessions }
    val attAttended = uiState.data.attendanceRecords.sumOf { it.attendedSessions }
    val attPct = if (attTotal > 0) ((attAttended.toFloat() / attTotal) * 100f).roundToInt() else null

    val menuItems = listOf(
        AcademicMenuTile(
            titleEn = "Schedules",
            titleAr = "الجداول والامتحانات",
            subtitleEn = if (classesCount + examsCount > 0) "$classesCount classes · $examsCount exams" else "Timetable & exams",
            subtitleAr = if (classesCount + examsCount > 0) "$classesCount محاضرة · $examsCount امتحان" else "الجدول الدراسي والامتحانات",
            icon = Icons.Default.CalendarMonth,
            accentColor = Color(0xFF2563EB),
            route = SguRoute.Timetable
        ),
        AcademicMenuTile(
            titleEn = "Grades",
            titleAr = "الدرجات",
            subtitleEn = user.gpa?.let { "GPA ${String.format(Locale.US, "%.2f", it)} · Term results" } ?: "Midterm, practical & terms",
            subtitleAr = user.gpa?.let { "المعدل ${String.format(Locale.US, "%.2f", it)} · نتائج الفصول" } ?: "الميدتيرم والعملي ودرجات الفصول",
            icon = Icons.Default.Grade,
            accentColor = Color(0xFF059669),
            route = SguRoute.GradesOverview
        ),
        AcademicMenuTile(
            titleEn = "Attendance",
            titleAr = "الحضور والغياب",
            subtitleEn = attPct?.let { "$it% attendance rate" } ?: "Session records & ratio",
            subtitleAr = attPct?.let { "نسبة الحضور $it%" } ?: "سجل الحضور ونسب الغياب",
            icon = Icons.AutoMirrored.Filled.FactCheck,
            accentColor = Color(0xFFD97706),
            route = SguRoute.AttendanceOverview
        ),
        AcademicMenuTile(
            titleEn = "Registration",
            titleAr = "تسجيل المقررات",
            subtitleEn = if (enrolledCoursesCount > 0) "$enrolledCoursesCount enrolled · Add & drop" else "Add, drop & enrolled courses",
            subtitleAr = if (enrolledCoursesCount > 0) "$enrolledCoursesCount مقرر مسجل · إضافة وحذف" else "إضافة وحذف المقررات المسجلة",
            icon = Icons.Default.HowToReg,
            accentColor = Color(0xFF7C3AED),
            route = SguRoute.CourseRegistration
        ),
        AcademicMenuTile(
            titleEn = "GPA Calculator",
            titleAr = "حاسبة المعدل",
            subtitleEn = "Simulate target GPA",
            subtitleAr = "احسب معدلك التراكمي المتوقع",
            icon = Icons.Default.Calculate,
            accentColor = Color(0xFF4F46E5),
            route = SguRoute.GpaCalculator
        ),
        AcademicMenuTile(
            titleEn = "Room Directory",
            titleAr = "دليل القاعات",
            subtitleEn = if (uiState.data.roomsAndBuildings.isNotEmpty()) "${uiState.data.roomsAndBuildings.size} halls & labs" else "Buildings, halls & labs",
            subtitleAr = if (uiState.data.roomsAndBuildings.isNotEmpty()) "${uiState.data.roomsAndBuildings.size} قاعة ومعمل" else "المباني والمدرجات والمعامل",
            icon = Icons.Default.MeetingRoom,
            accentColor = Color(0xFF0D9488),
            route = SguRoute.RoomDirectory
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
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
                start = SguSpacing.screenHorizontal,
                end = SguSpacing.screenHorizontal,
                top = SguSpacing.sm,
                bottom = LocalBottomBarHeight.current + SguSpacing.xl
            ),
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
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
    val surfaceColors = SguSurfaceTheme.colors
    SguSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(112.dp),
        variant = SguCardVariant.Outlined,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(surfaceColors.iconAccent.copy(alpha = 0.09f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = surfaceColors.iconAccent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isArabic) item.titleAr else item.titleEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isArabic) item.subtitleAr else item.subtitleEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = SguSurfaceTheme.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
