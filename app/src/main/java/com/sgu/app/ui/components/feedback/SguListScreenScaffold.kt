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
import com.sgu.app.ui.components.inputs.SguFilterChipRow
import com.sgu.app.ui.components.inputs.SguSearchBar
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi

/**
 * Reusable list-screen scaffold combining [Scaffold], [SguTopBar], optional
 * [SguSearchBar], optional [SguFilterChipRow], [SguStateScaffold], and
 * a bottom-nav-padded [LazyColumn].
 */
@Composable
fun SguListScreenScaffold(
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
    val bottomPadding = LocalBottomBarHeight.current + SguSpacing.xl
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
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
                SguSearchBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = searchPlaceholder,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.xs
                    )
                )
            }
            if (filterLabels.isNotEmpty() && onFilterSelect != null) {
                SguFilterChipRow(
                    options = filterLabels,
                    selectedIndex = selectedFilterIndex,
                    onSelected = onFilterSelect,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.xs
                    )
                )
            }
            SguStateScaffold(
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
                        start = SguSpacing.screenHorizontal,
                        end = SguSpacing.screenHorizontal,
                        top = SguSpacing.sm,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                    content = listContent
                )
            }
        }
    }
}