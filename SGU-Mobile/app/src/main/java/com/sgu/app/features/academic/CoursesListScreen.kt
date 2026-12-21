package com.sgu.app.features.academic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import java.util.Locale

private data class AcademicMenuTile(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val route: SguRoute,
)

@Composable
fun CoursesListScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
    val user = uiState.currentUser
    val classesCount = uiState.data.timetable.size
    val enrolledCount = uiState.data.courses.count { it.isEnrolled }

    val menuItems = listOf(
        AcademicMenuTile(
            title = "Courses",
            subtitle = if (enrolledCount > 0) "$enrolledCount enrolled · ${uiState.data.courses.size} faculty" else "${uiState.data.courses.size} faculty courses",
            icon = Icons.Rounded.MenuBook,
            route = SguRoute.MyCourses,
        ),
        AcademicMenuTile(
            title = "Timetable",
            subtitle = if (classesCount > 0) "$classesCount classes" else "Weekly schedule",
            icon = Icons.Rounded.CalendarMonth,
            route = SguRoute.Timetable,
        ),
        AcademicMenuTile(
            title = "Grades",
            subtitle = user.gpa?.let { "GPA ${String.format(Locale.US, "%.2f", it)}" } ?: "Coursework & term results",
            icon = Icons.Rounded.Grade,
            route = SguRoute.GradesOverview,
        ),
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = "Academics",
                subtitle = user.facultyEn.takeIf { it.isNotBlank() } ?: "Courses, timetable & grades",
            )
        },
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
                bottom = LocalBottomBarHeight.current + SguSpacing.xl,
            ),
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
        ) {
            items(menuItems.take(2), key = { it.title }) { item ->
                AcademicMenuGridCard(
                    item = item,
                    onClick = { appState.navigateTo(item.route) },
                )
            }
            item(
                key = "grades_full_width",
                span = { GridItemSpan(maxLineSpan) },
            ) {
                AcademicMenuGridCard(
                    item = menuItems[2],
                    onClick = { appState.navigateTo(menuItems[2].route) },
                )
            }
        }
    }
}

@Composable
private fun AcademicMenuGridCard(
    item: AcademicMenuTile,
    onClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 104.dp),
        variant = SguCardVariant.Outlined,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(surfaceColors.iconAccent.copy(alpha = 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = surfaceColors.iconAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
