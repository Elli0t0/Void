package app.void_player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import app.void_player.ui.glass.GlassDialog
import app.void_player.data.Song
import app.void_player.data.SongRepository
import app.void_player.data.db.PlaylistEntity
import app.void_player.playback.PlayerController
import kotlinx.coroutines.launch

@Composable
fun PlaylistList(songs: List<Song>, repository: SongRepository) {
    val playlists by repository.playlists.collectAsState(initial = emptyList())
    var opened by remember { mutableStateOf<PlaylistEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val current = opened
    if (current != null) {
        val ids by repository.playlistSongIds(current.id)
            .collectAsState(initial = emptyList())
        val byId = remember(songs) { songs.associateBy { it.id } }
        val playlistSongs = ids.mapNotNull { byId[it] }
        val favoriteIds by repository.favoriteIds
            .collectAsState(initial = emptyList())
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RoundIconButton(Icons.Rounded.ArrowBack, "Back") {
                    opened = null
                }
                RoundIconButton(Icons.Rounded.Delete, "Delete playlist") {
                    scope.launch { repository.deletePlaylist(current) }
                    opened = null
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            if (playlistSongs.isNotEmpty()) Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                Column {
                    Row {
                        Artwork(song = playlistSongs.first(), size = 90.dp)
                        Artwork(
                            song = playlistSongs.getOrNull(1) ?: playlistSongs.first(),
                            size = 90.dp
                        )
                    }
                    Row {
                        Artwork(
                            song = playlistSongs.getOrNull(2) ?: playlistSongs.first(),
                            size = 90.dp
                        )
                        Artwork(
                            song = playlistSongs.getOrNull(3) ?: playlistSongs.first(),
                            size = 90.dp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                current.name,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1
            )
            Text(
                "${playlistSongs.size} songs",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    "Shuffle", Icons.Rounded.Shuffle,
                    Modifier.weight(1f)
                ) {
                    if (playlistSongs.isNotEmpty()) {
                        PlayerController.playQueue(
                            context, playlistSongs.shuffled(), 0
                        )
                    }
                }
                PillButton(
                    "Play", Icons.Rounded.PlayArrow,
                    Modifier.weight(1f), filled = true
                ) {
                    if (playlistSongs.isNotEmpty()) {
                        PlayerController.playQueue(context, playlistSongs, 0)
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
                items(
                    playlistSongs.withIndex().toList(),
                    key = { it.value.id }
                ) { (index, song) ->
                    SongRow(
                        song, playlistSongs, index, repository,
                        song.id in favoriteIds
                    )
                }
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.new_playlist),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable { showCreate = true }
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
            items(playlists, key = { it.id }) { playlist ->
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { opened = playlist }
                        .padding(vertical = 12.dp)
                )
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        GlassDialog(onDismiss = { showCreate = false }) {
            Column {
                Text(
                    stringResource(R.string.new_playlist),
                    style = MaterialTheme.typography.titleLarge
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.playlist_name)) }
                )
                Row {
                    TextButton(onClick = { showCreate = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(
                        onClick = {
                            if (name.isNotBlank()) {
                                scope.launch { repository.createPlaylist(name.trim()) }
                            }
                            showCreate = false
                        }
                    ) { Text(stringResource(R.string.create)) }
                }
            }
        }
    }
}

@Composable
fun FavoriteList(songs: List<Song>, repository: SongRepository) {
    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val favorites = remember(songs, favoriteIds) {
        val ids = favoriteIds.toSet()
        songs.filter { it.id in ids }
    }
    if (favorites.isEmpty()) {
        Text(
            text = stringResource(R.string.no_favorites),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            "${favorites.size} songs",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                "Shuffle", Icons.Rounded.Shuffle, Modifier.weight(1f)
            ) {
                PlayerController.playQueue(context, favorites.shuffled(), 0)
            }
            PillButton(
                "Play", Icons.Rounded.PlayArrow,
                Modifier.weight(1f), filled = true
            ) {
                PlayerController.playQueue(context, favorites, 0)
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
            items(
                favorites.withIndex().toList(),
                key = { it.value.id }
            ) { (index, song) ->
                SongRow(song, favorites, index, repository, true)
            }
        }
    }
}
