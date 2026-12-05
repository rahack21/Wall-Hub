package com.wallhub.app.ui.detail

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ImageNotSupported
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.wallhub.app.data.model.Wallpaper
import com.wallhub.app.ui.components.FavoriteButton
import com.wallhub.app.ui.components.MessageState
import com.wallhub.app.ui.components.UiEvent
import com.wallhub.app.ui.components.appViewModel
import com.wallhub.app.ui.components.sharedImage
import com.wallhub.app.util.WallpaperTarget
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(wallpaperId: String, origin: String, onBack: () -> Unit) {
    val vm = appViewModel(key = "detail-$wallpaperId") { DetailViewModel(wallpaperId, it.repository, it.actions) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var chromeVisible by rememberSaveable { mutableStateOf(true) }
    var showTargetSheet by remember { mutableStateOf(false) }

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.Message -> launch { snackbar.showSnackbar(event.text) }
                is UiEvent.Launch -> context.startActivity(event.intent)
                is UiEvent.Removed -> Unit
            }
        }
    }

    val wallpaper = state.wallpaper
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            wallpaper != null -> AsyncImage(
                // Full 4K source, decoded at screen size; the cached thumbnail shows instantly meanwhile.
                model = ImageRequest.Builder(context)
                    .data(wallpaper.imageUrl)
                    .placeholderMemoryCacheKey(wallpaper.thumbUrl)
                    .crossfade(400)
                    .build(),
                contentDescription = wallpaper.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .sharedImage("$origin-$wallpaperId")
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { chromeVisible = !chromeVisible },
            )

            state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))

            else -> MessageState(
                icon = Icons.Rounded.ImageNotSupported,
                title = "Wallpaper unavailable",
                message = "It may have been removed from the gallery.",
                actionLabel = "Go back",
                onAction = onBack,
                modifier = Modifier.align(Alignment.Center).background(MaterialTheme.colorScheme.background),
            )
        }

        // Top bar
        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent)))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            ) {
                IconButton(onClick = onBack) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (wallpaper != null) FavoriteButton(state.isFavorite, vm::toggleFavorite, size = 48.dp)
            }
        }

        // Bottom info + actions
        AnimatedVisibility(
            visible = chromeVisible && wallpaper != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            if (wallpaper != null) {
                DetailPanel(
                    wallpaper = wallpaper,
                    busy = state.busy,
                    onDownload = vm::download,
                    onSet = { showTargetSheet = true },
                    onShare = vm::share,
                )
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp),
        )
    }

    if (showTargetSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTargetSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Text(
                "Set wallpaper on",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            WallpaperTarget.entries.forEach { target ->
                ListItem(
                    headlineContent = { Text(target.label) },
                    leadingContent = { Icon(target.icon(), contentDescription = null) },
                    modifier = Modifier.clickable {
                        showTargetSheet = false
                        vm.setWallpaper(target)
                    },
                )
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

private fun WallpaperTarget.icon(): ImageVector = when (this) {
    WallpaperTarget.HOME -> Icons.Rounded.Home
    WallpaperTarget.LOCK -> Icons.Rounded.Lock
    WallpaperTarget.BOTH -> Icons.Rounded.PhoneAndroid
}

@Composable
private fun DetailPanel(
    wallpaper: Wallpaper,
    busy: BusyAction?,
    onDownload: () -> Unit,
    onSet: () -> Unit,
    onShare: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 16.dp),
    ) {
        Text(wallpaper.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.SemiBold)
        if (wallpaper.author.isNotBlank()) {
            Text("by ${wallpaper.author}", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
        }
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            MetaChip("${wallpaper.width} × ${wallpaper.height}")
            MetaChip(wallpaper.qualityLabel)
            MetaChip(wallpaper.orientation.label)
            MetaChip(wallpaper.category)
        }
        if (wallpaper.tags.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                wallpaper.tags.joinToString("  ") { "#$it" },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.6f),
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PanelButton(Icons.Rounded.Download, "Save", busy == BusyAction.DOWNLOAD, busy == null, primary = false, onClick = onDownload)
            PanelButton(Icons.Rounded.Wallpaper, "Apply", busy == BusyAction.SET, busy == null, primary = true, onClick = onSet)
            PanelButton(Icons.Rounded.Share, "Share", busy == BusyAction.SHARE, busy == null, primary = false, onClick = onShare)
        }
    }
}

@Composable
private fun MetaChip(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.White.copy(alpha = 0.15f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
private fun RowScope.PanelButton(
    icon: ImageVector,
    label: String,
    loading: Boolean,
    enabled: Boolean,
    primary: Boolean,
    onClick: () -> Unit,
) {
    val padding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
    val content: @Composable RowScope.() -> Unit = {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
        } else {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1)
    }
    if (primary) {
        Button(onClick, Modifier.weight(1.2f), enabled = enabled || loading, contentPadding = padding, content = content)
    } else {
        FilledTonalButton(onClick, Modifier.weight(1f), enabled = enabled || loading, contentPadding = padding, content = content)
    }
}
