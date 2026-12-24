package app.void_player.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.void_player.R
import app.void_player.data.SongRepository
import app.void_player.data.Song
import app.void_player.playback.PlayerController
import kotlinx.coroutines.launch

private val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { result -> granted = result }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (granted) {
            SongList()
        } else {
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.permission_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(onClick = { launcher.launch(audioPermission) }) {
                Text(stringResource(R.string.permission_grant))
            }
        }
    }
}

@Composable
private fun SongList() {
    val context = LocalContext.current
    val repository = remember { SongRepository(context) }
    val list by repository.songs.collectAsState(initial = emptyList())
    LaunchedEffect(Unit) { repository.refresh(context) }
    when {
        list.isEmpty() -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.library_empty_title),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.library_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        else -> Column(modifier = Modifier.fillMaxSize()) {
            var section by remember { mutableStateOf(0) }
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(
                    R.string.section_songs,
                    R.string.section_albums,
                    R.string.section_artists,
                    R.string.section_folders,
                    R.string.section_genres,
                    R.string.section_playlists,
                    R.string.section_favorites
                ).forEachIndexed { index, label ->
                    FilterChip(
                        selected = section == index,
                        onClick = { section = index },
                        label = { Text(stringResource(label)) },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when (section) {
                1 -> AlbumList(list)
                2 -> ArtistList(list)
                3 -> FolderList(list)
                4 -> GenreList(list)
                5 -> PlaylistList(list, repository)
                6 -> FavoriteList(list, repository)
                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(list.withIndex().toList(), key = { it.value.id }) { (index, song) ->
                        SongRow(song, list, index, repository)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SongRow(song: Song, songs: List<Song>, index: Int, repository: SongRepository) {
    val context = LocalContext.current
    val currentId by PlayerController.currentSongId.collectAsState()
    val isPlaying by PlayerController.isPlaying.collectAsState()
    val isCurrent = currentId == song.id
    var menuOpen by remember { mutableStateOf(false) }
    var playlistPicker by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val isFavorite = song.id in favoriteIds
    Box {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { PlayerController.playQueue(context, songs, index) },
                onLongClick = { menuOpen = true }
            )
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (isCurrent) {
            Text(
                text = if (isPlaying) {
                    stringResource(R.string.now_playing)
                } else {
                    stringResource(R.string.now_paused)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
        }
    }
    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
        DropdownMenuItem(
            text = { Text(stringResource(R.string.play_next)) },
            onClick = {
                menuOpen = false
                PlayerController.playNext(context, song)
            }
        )
        DropdownMenuItem(
            text = {
                Text(
                    stringResource(
                        if (isFavorite) R.string.unfavorite else R.string.favorite
                    )
                )
            },
            onClick = {
                menuOpen = false
                scope.launch { repository.setFavorite(song.id, !isFavorite) }
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.add_to_playlist)) },
            onClick = {
                menuOpen = false
                playlistPicker = true
            }
        )
        DropdownMenuItem(
            text = { Text(stringResource(R.string.add_to_queue)) },
            onClick = {
                menuOpen = false
                PlayerController.addToQueue(context, song)
            }
        )
    }
    if (playlistPicker) {
        val playlists by repository.playlists.collectAsState(initial = emptyList())
        AlertDialog(
            onDismissRequest = { playlistPicker = false },
            title = { Text(stringResource(R.string.add_to_playlist)) },
            text = {
                Column {
                    playlists.forEach { playlist ->
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch {
                                        repository.addToPlaylist(playlist.id, song.id)
                                    }
                                    playlistPicker = false
                                }
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { playlistPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    }
}
