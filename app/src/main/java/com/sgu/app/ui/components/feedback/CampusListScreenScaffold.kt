package com.sgu.app.ui.components.feedback

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

/**
 * Reusable horizontal [FilterChip] selector row used across list & CRUD screens.
 */
@Composable
fun CampusFilterChipRow(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val unselectedBg = if (isDark) Color(0xFF182238) else Color(0xFFE8EEF8)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)
    ) {
        labels.forEachIndexed { index, label ->
            FilterChip(
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
                border = null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = unselectedBg,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                ),
                label = { Text(label, maxLines = 1, softWrap = false) }
            )
        }
    }
}

/**
 * Reusable list-screen scaffold combining [Scaffold], [CampusTopBar], optional
 * [CampusSearchBar], optional [CampusFilterChipRow], [CampusStateScaffold], and
 * a bottom-nav-padded [LazyColumn].
 */
@Composable
fun CampusListScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    topBarActions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    searchQuery: String? = null,
    onSearchQueryChange: ((String) -> Unit)? = null,
    searchPlaceholder: String = bi("Search...", "بحث..."),
    filterLabels: List<String> = emptyList(),
    selectedFilterIndex: Int = 0,
    onFilterSelect: ((Int) -> Unit)? = null,
    isLoading: Boolean = false,
    isOffline: Boolean = false,
    errorMessage: String? = null,
    isEmpty: Boolean = false,
    emptyTitle: String = bi("Nothing here yet", "لا يوجد شيء هنا بعد"),
    emptyDescription: String = bi("Pull down to refresh from the server.", "اسحب لتحت للتحديث من الخادم."),
    onRetry: (() -> Unit)? = null,
    listContent: LazyListScope.() -> Unit
) {
    val bottomPadding = LocalBottomBarHeight.current + CampusSpacing.xl
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                backContentDescription = bi("Back", "رجوع"),
                actions = topBarActions
            )
        },
        floatingActionButton = floatingActionButton
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (searchQuery != null && onSearchQueryChange != null) {
                CampusSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = searchPlaceholder,
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.xs
                    )
                )
            }
            if (filterLabels.isNotEmpty() && onFilterSelect != null) {
                CampusFilterChipRow(
                    labels = filterLabels,
                    selectedIndex = selectedFilterIndex,
                    onSelect = onFilterSelect,
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.xs
                    )
                )
            }
            CampusStateScaffold(
                isLoading = isLoading,
                isOffline = isOffline,
                errorMessage = errorMessage,
                isEmpty = isEmpty,
                emptyTitle = emptyTitle,
                emptyDescription = emptyDescription,
                onRetry = onRetry,
                modifier = Modifier.weight(1f)
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = CampusSpacing.screenHorizontal,
                        end = CampusSpacing.screenHorizontal,
                        top = CampusSpacing.sm,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                    content = listContent
                )
            }
        }
    }
}
