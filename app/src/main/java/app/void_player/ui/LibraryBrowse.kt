package app.void_player.ui

import android.content.ContentUris
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import app.void_player.data.Song
import app.void_player.playback.PlayerController
import coil.compose.AsyncImage
import coil.request.ImageRequest

fun albumArtUri(albumId: Long): Uri = ContentUris.withAppendedId(
    Uri.parse("content://media/external/audio/albumart"),
    albumId
)

@Composable
fun AlbumList(songs: List<Song>) {
    var opened by remember { mutableStateOf<String?>(null) }
    val albums = remember(songs) {
        songs.groupBy { it.album }.entries.sortedBy { it.key.lowercase() }
    }
    val openedSongs = opened?.let { name -> albums.firstOrNull { it.key == name }?.value }
    if (openedSongs != null) {
        GroupSongs(
            title = opened.orEmpty(),
            songs = openedSongs,
            onBack = { opened = null }
        )
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            bottom = LocalBottomInset.current + 16.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        gridItems(albums, key = { it.key }) { (name, albumSongs) ->
            Column(
                modifier = Modifier.clickable { opened = name }
            ) {
                Artwork(song = albumSongs.first(), size = 160.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = albumSongs.first().artist +
                        " · ${albumSongs.size} songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun ArtistList(songs: List<Song>) {
    var opened by remember { mutableStateOf<String?>(null) }
    val artists = remember(songs) {
        songs.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
    }
    val openedSongs = opened?.let { name -> artists.firstOrNull { it.key == name }?.value }
    if (openedSongs != null) {
        GroupSongs(
            title = opened.orEmpty(),
            songs = openedSongs,
            onBack = { opened = null }
        )
        return
    }
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
        items(artists, key = { it.key }) { (name, artistSongs) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { opened = name }
                    .padding(vertical = 12.dp)
            ) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    text = stringResource(R.string.song_count, artistSongs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun GroupSongs(title: String, songs: List<Song>, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = stringResource(R.string.back),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable { onBack() }
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.play_all),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable {
                PlayerController.playQueue(context, songs, 0)
            }
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
            items(songs.withIndex().toList(), key = { it.value.id }) { (index, song) ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { PlayerController.playQueue(context, songs, index) }
                        .padding(vertical = 8.dp)
                ) {
                    Column {
                        Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FolderList(songs: List<Song>) {
    GroupList(songs.groupBy { it.folder.ifEmpty { "/" } })
}

@Composable
fun GenreList(songs: List<Song>) {
    GroupList(songs.groupBy { it.genre.ifEmpty { "Unknown" } })
}

@Composable
private fun GroupList(groups: Map<String, List<Song>>) {
    var opened by remember { mutableStateOf<String?>(null) }
    val entries = remember(groups) {
        groups.entries.sortedBy { it.key.lowercase() }
    }
    val openedSongs = opened?.let { name -> entries.firstOrNull { it.key == name }?.value }
    if (openedSongs != null) {
        GroupSongs(title = opened.orEmpty(), songs = openedSongs, onBack = { opened = null })
        return
    }
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
        items(entries, key = { it.key }) { (name, groupSongs) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { opened = name }
                    .padding(vertical = 12.dp)
            ) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    text = stringResource(R.string.song_count, groupSongs.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
