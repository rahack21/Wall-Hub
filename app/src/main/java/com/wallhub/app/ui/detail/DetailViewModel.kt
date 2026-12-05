package com.wallhub.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wallhub.app.data.Feed
import com.wallhub.app.data.WallpaperRepository
import com.wallhub.app.data.model.Wallpaper
import com.wallhub.app.ui.components.UiEvent
import com.wallhub.app.util.WallpaperActions
import com.wallhub.app.util.WallpaperTarget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class BusyAction { DOWNLOAD, SET, SHARE }

data class DetailUiState(
    val wallpaper: Wallpaper? = null,
    val loading: Boolean = true,
    val isFavorite: Boolean = false,
    val busy: BusyAction? = null,
)

class DetailViewModel(
    private val id: String,
    private val repository: WallpaperRepository,
    private val actions: WallpaperActions,
) : ViewModel() {

    private val busy = MutableStateFlow<BusyAction?>(null)
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    /** Live from Firestore when available, otherwise the offline copy saved with the favorite. */
    val state: StateFlow<DetailUiState> = combine(repository.feed, repository.favorites, busy) { feed, favorites, b ->
        val live = (feed as? Feed.Ready)?.items?.firstOrNull { it.id == id }
        val saved = favorites.firstOrNull { it.id == id }
        DetailUiState(
            wallpaper = live ?: saved,
            loading = feed is Feed.Loading && live == null && saved == null,
            isFavorite = saved != null,
            busy = b,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState())

    fun toggleFavorite() {
        val wallpaper = state.value.wallpaper ?: return
        viewModelScope.launch {
            val added = repository.toggleFavorite(wallpaper)
            _events.send(UiEvent.Message(if (added) "Added to favorites" else "Removed from favorites"))
        }
    }

    fun download() = perform(BusyAction.DOWNLOAD) { w ->
        actions.download(w)
        UiEvent.Message("Saved to Pictures/WallHub — available offline")
    }

    fun setWallpaper(target: WallpaperTarget) = perform(BusyAction.SET) { w ->
        actions.setWallpaper(w, target)
        UiEvent.Message("Wallpaper set on ${target.label.lowercase()}")
    }

    fun share() = perform(BusyAction.SHARE) { w -> UiEvent.Launch(actions.shareIntent(listOf(w))) }

    private fun perform(action: BusyAction, block: suspend (Wallpaper) -> UiEvent) {
        val wallpaper = state.value.wallpaper ?: return
        if (busy.value != null) return
        viewModelScope.launch {
            busy.value = action
            val event = try {
                block(wallpaper)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UiEvent.Message("Something went wrong: ${e.message ?: "please try again"}")
            } finally {
                busy.value = null
            }
            _events.send(event)
        }
    }
}
