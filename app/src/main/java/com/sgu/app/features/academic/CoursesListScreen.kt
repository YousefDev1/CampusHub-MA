package com.sgu.app.features.academic

import java.util.Locale

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.School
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

    val menuItems = listOf(
        AcademicMenuTile(
            titleEn = "My Courses",
            titleAr = "المقررات",
            subtitleEn = "${uiState.data.courses.size} courses available",
            subtitleAr = "${uiState.data.courses.size} مقرر متاح",
            icon = Icons.Default.School,
            accentColor = Color(0xFF7C3AED),
            route = SguRoute.MyCourses
        ),
        AcademicMenuTile(
            titleEn = "Timetable",
            titleAr = "الجدول الدراسي",
            subtitleEn = if (classesCount > 0) "$classesCount classes" else "Weekly class schedule",
            subtitleAr = if (classesCount > 0) "$classesCount محاضرة" else "الجدول الأسبوعي للمحاضرات",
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
            items(menuItems.take(2), key = { it.titleEn }) { item ->
                AcademicMenuGridCard(
                    item = item,
                    isArabic = isArabic,
                    onClick = { appState.navigateTo(item.route) }
                )
            }
            item(
                key = "grades_full_width",
                span = { GridItemSpan(maxLineSpan) }
            ) {
                val gradesItem = menuItems[2]
                AcademicMenuGridCard(
                    item = gradesItem,
                    isArabic = isArabic,
                    onClick = { appState.navigateTo(gradesItem.route) }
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
