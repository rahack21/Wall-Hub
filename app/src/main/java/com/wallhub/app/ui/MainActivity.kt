package com.wallhub.app.ui

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wallhub.app.appContainer
import com.wallhub.app.data.prefs.ThemeMode
import com.wallhub.app.ui.navigation.WallHubNavHost
import com.wallhub.app.ui.theme.WallHubTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Wallpaper id handed over by the widget (cold start or while running). */
    private val pendingWallpaperId = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingWallpaperId.value = intent.getStringExtra(EXTRA_WALLPAPER_ID)

        val settings = appContainer.settings
        setContent {
            val themeMode by settings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.DARK)
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(darkTheme) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            val scope = rememberCoroutineScope()
            WallHubTheme(darkTheme = darkTheme) {
                WallHubNavHost(
                    themeMode = themeMode,
                    onThemeModeChange = { scope.launch { settings.setThemeMode(it) } },
                    pendingWallpaperId = pendingWallpaperId,
                    onPendingConsumed = { pendingWallpaperId.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_WALLPAPER_ID)?.let { pendingWallpaperId.value = it }
    }

    companion object {
        const val EXTRA_WALLPAPER_ID = "wallpaper_id"
    }
}
