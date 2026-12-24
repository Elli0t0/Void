package app.void_player.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.void_player.R
import app.void_player.playback.PlayerController
import app.void_player.ui.player.FullPlayer
import app.void_player.ui.player.MiniPlayer
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import uniffi.void_core.coreVersion

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Home(R.string.tab_home, Icons.Filled.Home),
    Library(R.string.tab_library, Icons.Filled.Star),
    Search(R.string.tab_search, Icons.Filled.Search),
    Settings(R.string.tab_settings, Icons.Filled.Settings)
}

@Composable
fun AppRoot() {
    var selected by rememberSaveable { mutableStateOf(Tab.Home) }
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    val currentSong by PlayerController.currentSong.collectAsState()
    val context = LocalContext.current
    val backdrop = rememberLayerBackdrop()
    LaunchedEffect(Unit) { PlayerController.ensureConnected(context) }
    if (showFullPlayer) {
        currentSong?.let { song ->
            FullPlayer(song = song, onClose = { showFullPlayer = false })
            return
        }
    }
    Scaffold(
        bottomBar = {
            Column {
                currentSong?.let { song ->
                    MiniPlayer(song = song, backdrop = backdrop, onOpen = { showFullPlayer = true })
                }
                NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                        label = { Text(stringResource(tab.labelRes)) }
                    )
                }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(backdrop)
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            when (selected) {
                Tab.Home -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = coreVersion(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Tab.Library -> LibraryScreen()
                Tab.Search -> SearchScreen()
                Tab.Settings -> Placeholder(R.string.settings_empty)
            }
        }
    }
}

@Composable
private fun Placeholder(labelRes: Int) {
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.titleLarge
    )
}
