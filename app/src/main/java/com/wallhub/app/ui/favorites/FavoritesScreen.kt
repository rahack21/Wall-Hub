package com.wallhub.app.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.wallhub.app.data.WallpaperRepository
import com.wallhub.app.data.model.Wallpaper
import com.wallhub.app.ui.components.MessageState
import com.wallhub.app.ui.components.UiEvent
import com.wallhub.app.ui.components.WallpaperCard
import com.wallhub.app.ui.components.appViewModel
import com.wallhub.app.util.WallpaperActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FavoritesViewModel(
    private val repository: WallpaperRepository,
    private val actions: WallpaperActions,
) : ViewModel() {

    /** null while Room is loading. Favorites are stored locally, so this works offline. */
    val favorites: StateFlow<List<Wallpaper>?> =
        repository.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _sharing = MutableStateFlow(false)
    val sharing: StateFlow<Boolean> = _sharing.asStateFlow()

    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    fun toggleFavorite(wallpaper: Wallpaper, notifyRemoval: Boolean = true) {
        viewModelScope.launch {
            val added = repository.toggleFavorite(wallpaper)
            if (!added && notifyRemoval) _events.send(UiEvent.Removed(wallpaper))
        }
    }

    fun share(items: List<Wallpaper>) {
        if (items.isEmpty() || _sharing.value) return
        viewModelScope.launch {
            _sharing.value = true
            try {
                if (items.size > WallpaperActions.MAX_SHARE) {
                    _events.send(UiEvent.Message("Sharing your ${WallpaperActions.MAX_SHARE} most recent favorites"))
                }
                _events.send(UiEvent.Launch(actions.shareIntent(items)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.send(UiEvent.Message("Couldn't prepare the share: ${e.message ?: "try again"}"))
            } finally {
                _sharing.value = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    contentPadding: PaddingValues,
    onOpenWallpaper: (Wallpaper) -> Unit,
    onBrowse: () -> Unit,
) {
    val vm = appViewModel { FavoritesViewModel(it.repository, it.actions) }
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val sharing by vm.sharing.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Message -> launch { snackbar.showSnackbar(event.text) }
                is UiEvent.Launch -> context.startActivity(event.intent)
                is UiEvent.Removed -> launch {
                    val result = snackbar.showSnackbar(
                        message = "Removed from favorites",
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) vm.toggleFavorite(event.wallpaper, notifyRemoval = false)
                }
            }
        }
    }

    val list = favorites
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = contentPadding.calculateBottomPadding())) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (list.isNullOrEmpty()) "Favorites" else "Favorites · ${list.size}",
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    if (!list.isNullOrEmpty()) {
                        IconButton(onClick = { vm.share(list) }, enabled = !sharing) {
                            if (sharing) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Share, contentDescription = "Share favorites")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { inner ->
        when {
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            list.isEmpty() -> Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                MessageState(
                    icon = Icons.Rounded.FavoriteBorder,
                    title = "No favorites yet",
                    message = "Tap the heart on any wallpaper to keep it here. Favorites stay available offline.",
                    actionLabel = "Browse wallpapers",
                    onAction = onBrowse,
                )
            }

            else -> LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Adaptive(160.dp),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    end = 12.dp,
                    top = inner.calculateTopPadding() + 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 16.dp,
                ),
                verticalItemSpacing = 12.dp,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        "Long-press a wallpaper to share it, or use ↗ to post them all.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                items(list, key = { it.id }) { wallpaper ->
                    WallpaperCard(
                        wallpaper = wallpaper,
                        isFavorite = true,
                        sharedKey = "fav-${wallpaper.id}",
                        onClick = { onOpenWallpaper(wallpaper) },
                        onToggleFavorite = { vm.toggleFavorite(wallpaper) },
                        onLongClick = { vm.share(listOf(wallpaper)) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}
