package com.wallhub.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wallhub.app.data.Feed
import com.wallhub.app.data.WallpaperRepository
import com.wallhub.app.data.model.Orientation
import com.wallhub.app.data.model.ResolutionFilter
import com.wallhub.app.data.model.Wallpaper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeFilters(
    val query: String = "",
    val category: String? = null,
    val resolution: ResolutionFilter = ResolutionFilter.ANY,
    val orientation: Orientation = Orientation.ANY,
) {
    val isActive: Boolean
        get() = query.isNotBlank() || category != null || advancedCount > 0

    val advancedCount: Int
        get() = (if (resolution != ResolutionFilter.ANY) 1 else 0) + (if (orientation != Orientation.ANY) 1 else 0)
}

data class HomeUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val wallpapers: List<Wallpaper> = emptyList(),
    val categories: List<String> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val featured: Wallpaper? = null,
    val filters: HomeFilters = HomeFilters(),
)

class HomeViewModel(private val repository: WallpaperRepository) : ViewModel() {

    private val filters = MutableStateFlow(HomeFilters())
    private val featured = MutableStateFlow<Wallpaper?>(null)

    init {
        viewModelScope.launch { featured.value = runCatching { repository.featured() }.getOrNull() }
    }

    val state: StateFlow<HomeUiState> = combine(
        repository.feed, repository.favoriteIds, filters, featured,
    ) { feed, favoriteIds, f, todaysPick ->
        val all = (feed as? Feed.Ready)?.items.orEmpty()
        HomeUiState(
            loading = feed is Feed.Loading,
            error = (feed as? Feed.Error)?.message,
            wallpapers = all.applyFilters(f),
            categories = all.map { it.category }.distinct().sorted(),
            favoriteIds = favoriteIds,
            featured = todaysPick,
            filters = f,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun onQueryChange(query: String) = filters.update { it.copy(query = query) }
    fun onCategorySelected(category: String?) = filters.update { it.copy(category = category) }
    fun onResolutionSelected(r: ResolutionFilter) = filters.update { it.copy(resolution = r) }
    fun onOrientationSelected(o: Orientation) = filters.update { it.copy(orientation = o) }
    fun resetAdvanced() = filters.update { it.copy(resolution = ResolutionFilter.ANY, orientation = Orientation.ANY) }
    fun clearAll() { filters.value = HomeFilters() }

    fun toggleFavorite(wallpaper: Wallpaper) {
        viewModelScope.launch { repository.toggleFavorite(wallpaper) }
    }
}

private fun List<Wallpaper>.applyFilters(f: HomeFilters): List<Wallpaper> {
    val q = f.query.trim().lowercase()
    return filter { w ->
        (f.category == null || w.category.equals(f.category, ignoreCase = true)) &&
            w.longSide >= f.resolution.minLongSide &&
            (f.orientation == Orientation.ANY || w.orientation == f.orientation) &&
            (q.isEmpty() ||
                w.title.lowercase().contains(q) ||
                w.category.lowercase().contains(q) ||
                w.author.lowercase().contains(q) ||
                w.tags.any { it.lowercase().contains(q) })
    }
}
