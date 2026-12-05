package com.wallhub.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.wallhub.app.data.WallpaperRepository
import com.wallhub.app.data.local.AppDatabase
import com.wallhub.app.data.prefs.SettingsStore
import com.wallhub.app.data.remote.WallpaperRemoteSource
import com.wallhub.app.util.WallpaperActions
import com.wallhub.app.widget.FeaturedWidgetWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class WallHubApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        FeaturedWidgetWorker.schedule(this)
    }

    /**
     * App-wide Coil loader: 25% of RAM for decoded bitmaps + 512 MB on disk.
     * Ignoring server cache headers means thumbnails you've seen keep working offline.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .okHttpClient(container.httpClient)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.25).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(cacheDir.resolve("image_cache"))
                .maxSizeBytes(512L * 1024 * 1024)
                .build()
        }
        .respectCacheHeaders(false)
        .crossfade(true)
        .build()
}

/** Tiny manual DI container — enough for an app this size. */
class AppContainer(context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val firestore = FirebaseFirestore.getInstance().apply {
        // Firestore keeps the last snapshot on disk, so the gallery opens offline too.
        firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(
                PersistentCacheSettings.newBuilder().setSizeBytes(100L * 1024 * 1024).build(),
            )
            .build()
    }

    private val database = Room.databaseBuilder(context, AppDatabase::class.java, "wallhub.db").build()

    val settings = SettingsStore(context)
    val repository = WallpaperRepository(WallpaperRemoteSource(firestore), database.favoriteDao(), appScope)
    val actions = WallpaperActions(context, httpClient)
}

val Context.appContainer: AppContainer
    get() = (applicationContext as WallHubApp).container
