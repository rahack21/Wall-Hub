package com.wallhub.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC9BEFF),
    onPrimary = Color(0xFF2A1F6B),
    primaryContainer = Color(0xFF3F3392),
    onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFF8FD3FF),
    onSecondary = Color(0xFF00344D),
    secondaryContainer = Color(0xFF243140),
    onSecondaryContainer = Color(0xFFCDE6FF),
    background = Color(0xFF0E0F13),
    onBackground = Color(0xFFE5E3EA),
    surface = Color(0xFF0E0F13),
    onSurface = Color(0xFFE5E3EA),
    surfaceVariant = Color(0xFF22242B),
    onSurfaceVariant = Color(0xFFB4B2BC),
    surfaceContainer = Color(0xFF17191F),
    surfaceContainerHigh = Color(0xFF1E2027),
    surfaceContainerHighest = Color(0xFF262830),
    outline = Color(0xFF6C6A75),
    outlineVariant = Color(0xFF34353D),
    error = Color(0xFFFFB4AB),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF5B4BDB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF),
    onPrimaryContainer = Color(0xFF1A0E63),
    secondary = Color(0xFF00658E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6ECFF),
    onSecondaryContainer = Color(0xFF001E2E),
    background = Color(0xFFF8F7FC),
    onBackground = Color(0xFF1B1B21),
    surface = Color(0xFFF8F7FC),
    onSurface = Color(0xFF1B1B21),
    surfaceVariant = Color(0xFFE6E3F0),
    onSurfaceVariant = Color(0xFF48464F),
    surfaceContainer = Color(0xFFF0EEF6),
    surfaceContainerHigh = Color(0xFFEAE8F1),
    surfaceContainerHighest = Color(0xFFE4E2EB),
    outline = Color(0xFF79767F),
    outlineVariant = Color(0xFFCAC6D2),
)

@Composable
fun WallHubTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography(),
        content = content,
    )
}
