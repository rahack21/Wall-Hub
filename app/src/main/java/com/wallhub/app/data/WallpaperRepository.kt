package com.wallhub.app.data

import com.wallhub.app.data.local.FavoriteDao
import com.wallhub.app.data.local.toEntity
import com.wallhub.app.data.local.toModel
import com.wallhub.app.data.model.Wallpaper
import com.wallhub.app.data.remote.WallpaperRemoteSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import java.time.LocalDate

sealed interface Feed {
    data object Loading : Feed
    data class Ready(val items: List<Wallpaper>) : Feed
    data class Error(val message: String) : Feed
}

class WallpaperRepository(
    private val remote: WallpaperRemoteSource,
    private val favoriteDao: FavoriteDao,
    scope: CoroutineScope,
) {
    /** One shared Firestore listener for the whole app, auto-retrying with backoff. */
    val feed: SharedFlow<Feed> = remote.observeAll()
        .map<List<Wallpaper>, Feed> { Feed.Ready(it) }
        .retryWhen { cause, attempt ->
            emit(Feed.Error(cause.message ?: "Couldn't load wallpapers"))
            delay(minOf(30_000L, 2_000L shl attempt.toInt().coerceAtMost(4)))
            true
        }
        .onStart { emit(Feed.Loading) }
        .shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val favorites: Flow<List<Wallpaper>> =
        favoriteDao.observeAll().map { list -> list.map { it.toModel() } }

    val favoriteIds: Flow<Set<String>> = favorites.map { list -> list.mapTo(HashSet()) { it.id } }

    /** @return true if the wallpaper is now a favorite. */
    suspend fun toggleFavorite(wallpaper: Wallpaper): Boolean =
        if (favoriteDao.exists(wallpaper.id)) {
            favoriteDao.delete(wallpaper.id)
            false
        } else {
            favoriteDao.upsert(wallpaper.toEntity())
            true
        }

    suspend fun featured(): Wallpaper? = remote.featuredFor(LocalDate.now())
}
