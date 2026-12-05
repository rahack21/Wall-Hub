package com.wallhub.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CropLandscape
import androidx.compose.material.icons.rounded.CropPortrait
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallhub.app.data.model.Orientation
import com.wallhub.app.data.model.ResolutionFilter
import com.wallhub.app.data.model.Wallpaper
import com.wallhub.app.data.prefs.ThemeMode
import com.wallhub.app.ui.components.FeaturedHero
import com.wallhub.app.ui.components.MessageState
import com.wallhub.app.ui.components.ShimmerCard
import com.wallhub.app.ui.components.WallpaperCard
import com.wallhub.app.ui.components.appViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpenWallpaper: (Wallpaper, origin: String) -> Unit,
) {
    val vm = appViewModel { HomeViewModel(it.repository) }
    val state by vm.state.collectAsStateWithLifecycle()
    var showFilters by rememberSaveable { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val gridState = rememberLazyStaggeredGridState()
    val background = MaterialTheme.colorScheme.background

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            Column(Modifier.background(background)) {
                TopAppBar(
                    title = { Text("WallHub", fontWeight = FontWeight.Bold) },
                    actions = { ThemeMenu(themeMode, onThemeModeChange) },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = background,
                        scrolledContainerColor = background,
                    ),
                )
                SearchField(
                    query = state.filters.query,
                    activeFilterCount = state.filters.advancedCount,
                    onQueryChange = vm::onQueryChange,
                    onToggleFilters = { showFilters = !showFilters },
                )
                AnimatedVisibility(
                    visible = showFilters,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    FilterPanel(
                        resolution = state.filters.resolution,
                        orientation = state.filters.orientation,
                        showReset = state.filters.advancedCount > 0,
                        onResolution = vm::onResolutionSelected,
                        onOrientation = vm::onOrientationSelected,
                        onReset = vm::resetAdvanced,
                    )
                }
                CategoryRow(
                    categories = state.categories,
                    selected = state.filters.category,
                    onSelect = vm::onCategorySelected,
                )
            }
        },
    ) { inner ->
        LazyVerticalStaggeredGrid(
            state = gridState,
            columns = StaggeredGridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = inner.calculateTopPadding() + 8.dp,
                bottom = contentPadding.calculateBottomPadding() + 16.dp,
            ),
            verticalItemSpacing = 12.dp,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            val featured = state.featured
            if (featured != null && !state.filters.isActive && !state.loading) {
                item(key = "featured", span = StaggeredGridItemSpan.FullLine) {
                    FeaturedHero(
                        wallpaper = featured,
                        onClick = { onOpenWallpaper(featured, "featured") },
                        modifier = Modifier.animateItem(),
                    )
                }
            }

            when {
                state.loading -> items(8) { index -> ShimmerCard(index) }

                state.error != null && state.wallpapers.isEmpty() -> item(span = StaggeredGridItemSpan.FullLine) {
                    MessageState(
                        icon = Icons.Rounded.CloudOff,
                        title = "Can't reach the gallery",
                        message = "${state.error}\nRetrying automatically…",
                    )
                }

                state.wallpapers.isEmpty() -> item(span = StaggeredGridItemSpan.FullLine) {
                    MessageState(
                        icon = Icons.Rounded.SearchOff,
                        title = "No wallpapers found",
                        message = "Try another search term or loosen the filters.",
                        actionLabel = if (state.filters.isActive) "Clear filters" else null,
                        onAction = vm::clearAll,
                    )
                }
            }

            items(state.wallpapers, key = { it.id }) { wallpaper ->
                WallpaperCard(
                    wallpaper = wallpaper,
                    isFavorite = wallpaper.id in state.favoriteIds,
                    sharedKey = "grid-${wallpaper.id}",
                    onClick = { onOpenWallpaper(wallpaper, "grid") },
                    onToggleFavorite = { vm.toggleFavorite(wallpaper) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    activeFilterCount: Int,
    onQueryChange: (String) -> Unit,
    onToggleFilters: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val container = MaterialTheme.colorScheme.surfaceContainerHigh
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text("Search wallpapers, tags, artists…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            Row {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
                IconButton(onClick = onToggleFilters) {
                    BadgedBox(badge = { if (activeFilterCount > 0) Badge { Text("$activeFilterCount") } }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Filters")
                    }
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterPanel(
    resolution: ResolutionFilter,
    orientation: Orientation,
    showReset: Boolean,
    onResolution: (ResolutionFilter) -> Unit,
    onOrientation: (Orientation) -> Unit,
    onReset: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        FilterGroup("Resolution") {
            ResolutionFilter.entries.forEach { r ->
                FilterChip(
                    selected = resolution == r,
                    onClick = { onResolution(r) },
                    label = { Text(r.label) },
                )
            }
        }
        FilterGroup("Orientation") {
            Orientation.entries.forEach { o ->
                FilterChip(
                    selected = orientation == o,
                    onClick = { onOrientation(o) },
                    label = { Text(o.label) },
                    leadingIcon = if (o == Orientation.ANY) null else {
                        {
                            Icon(
                                if (o == Orientation.PORTRAIT) Icons.Rounded.CropPortrait else Icons.Rounded.CropLandscape,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    },
                )
            }
        }
        if (showReset) {
            TextButton(onClick = onReset) { Text("Reset filters") }
        }
    }
}

@Composable
private fun FilterGroup(title: String, content: @Composable RowScope.() -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryRow(categories: List<String>, selected: String?, onSelect: (String?) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "__all") {
            FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("All") })
        }
        items(categories, key = { it }) { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(if (selected == category) null else category) },
                label = { Text(category) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun ThemeMenu(mode: ThemeMode, onChange: (ThemeMode) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                imageVector = when (mode) {
                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                },
                contentDescription = "Theme",
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            ThemeMode.entries.forEach { m ->
                DropdownMenuItem(
                    text = { Text(m.label) },
                    onClick = {
                        onChange(m)
                        open = false
                    },
                    trailingIcon = { if (m == mode) Icon(Icons.Rounded.Check, contentDescription = null) },
                )
            }
        }
    }
}
