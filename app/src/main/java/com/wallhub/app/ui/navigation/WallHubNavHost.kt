package com.wallhub.app.ui.navigation

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wallhub.app.data.prefs.ThemeMode
import com.wallhub.app.ui.components.LocalNavAnimatedScope
import com.wallhub.app.ui.components.LocalSharedTransitionScope
import com.wallhub.app.ui.detail.DetailScreen
import com.wallhub.app.ui.favorites.FavoritesScreen
import com.wallhub.app.ui.home.HomeScreen
import kotlinx.coroutines.flow.StateFlow

object Routes {
    const val HOME = "home"
    const val FAVORITES = "favorites"
    const val DETAIL = "detail/{id}?origin={origin}"

    /** [origin] picks which thumbnail the shared-element animation grows from. */
    fun detail(id: String, origin: String) = "detail/${Uri.encode(id)}?origin=$origin"
}

private data class Tab(val route: String, val label: String, val selected: ImageVector, val unselected: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "Explore", Icons.Rounded.Explore, Icons.Outlined.Explore),
    Tab(Routes.FAVORITES, "Favorites", Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder),
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun WallHubNavHost(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    pendingWallpaperId: StateFlow<String?>,
    onPendingConsumed: () -> Unit,
) {
    val nav = rememberNavController()
    val pending by pendingWallpaperId.collectAsStateWithLifecycle()
    LaunchedEffect(pending) {
        pending?.let {
            nav.navigate(Routes.detail(it, "widget")) { launchSingleTop = true }
            onPendingConsumed()
        }
    }

    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBottomBar = currentRoute == Routes.HOME || currentRoute == Routes.FAVORITES

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                NavigationBar {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.switchTab(tab.route) },
                            icon = { Icon(if (selected) tab.selected else tab.unselected, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                NavHost(
                    navController = nav,
                    startDestination = Routes.HOME,
                    enterTransition = { fadeIn(tween(300)) },
                    exitTransition = { fadeOut(tween(300)) },
                    popEnterTransition = { fadeIn(tween(300)) },
                    popExitTransition = { fadeOut(tween(300)) },
                ) {
                    composable(Routes.HOME) {
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                            HomeScreen(
                                contentPadding = padding,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                onOpenWallpaper = { w, origin -> nav.navigate(Routes.detail(w.id, origin)) },
                            )
                        }
                    }
                    composable(Routes.FAVORITES) {
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                            FavoritesScreen(
                                contentPadding = padding,
                                onOpenWallpaper = { w -> nav.navigate(Routes.detail(w.id, "fav")) },
                                onBrowse = { nav.switchTab(Routes.HOME) },
                            )
                        }
                    }
                    composable(
                        route = Routes.DETAIL,
                        arguments = listOf(
                            navArgument("id") { type = NavType.StringType },
                            navArgument("origin") { type = NavType.StringType; defaultValue = "grid" },
                        ),
                    ) { entry ->
                        CompositionLocalProvider(LocalNavAnimatedScope provides this) {
                            DetailScreen(
                                wallpaperId = entry.arguments?.getString("id").orEmpty(),
                                origin = entry.arguments?.getString("origin") ?: "grid",
                                onBack = { nav.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
