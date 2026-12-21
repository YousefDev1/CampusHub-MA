package com.sgu.app.features.academic

import java.util.Locale

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*

private data class AcademicMenuTile(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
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
    val enrolledCount = uiState.data.courses.count { it.isEnrolled }

    val menuItems = listOf(
        AcademicMenuTile(
            titleEn = "Courses",
            titleAr = "المقررات",
            subtitleEn = if (enrolledCount > 0) "$enrolledCount enrolled · ${uiState.data.courses.size} faculty" else "${uiState.data.courses.size} faculty courses",
            subtitleAr = if (enrolledCount > 0) "$enrolledCount مسجل · ${uiState.data.courses.size} بالكلية" else "${uiState.data.courses.size} مقرر بالكلية",
            route = SguRoute.MyCourses
        ),
        AcademicMenuTile(
            titleEn = "Timetable",
            titleAr = "الجدول الدراسي",
            subtitleEn = if (classesCount > 0) "$classesCount classes" else "Weekly schedule",
            subtitleAr = if (classesCount > 0) "$classesCount محاضرة" else "الجدول الأسبوعي",
            route = SguRoute.Timetable
        ),
        AcademicMenuTile(
            titleEn = "Grades",
            titleAr = "الدرجات",
            subtitleEn = user.gpa?.let { "GPA ${String.format(Locale.US, "%.2f", it)}" } ?: "Coursework & term results",
            subtitleAr = user.gpa?.let { "المعدل ${String.format(Locale.US, "%.2f", it)}" } ?: "أعمال السنة والنتائج",
            route = SguRoute.GradesOverview
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Academics", "الشؤون الأكاديمية", isArabic = isArabic),
                subtitle = user.facultyEn.takeIf { it.isNotBlank() }
                    ?: bi("Courses, timetable & grades", "المقررات والجدول والدرجات", isArabic = isArabic)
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
            .heightIn(min = 92.dp),
        variant = SguCardVariant.Outlined,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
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
                color = surfaceColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
