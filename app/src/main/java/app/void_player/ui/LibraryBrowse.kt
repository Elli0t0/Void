package app.void_player.ui

import android.content.ContentUris
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.runtime.collectAsState
import app.void_player.data.SongRepository
import app.void_player.playback.PlayerController
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import coil.request.ImageRequest

fun albumArtUri(albumId: Long): Uri = ContentUris.withAppendedId(
    Uri.parse("content://media/external/audio/albumart"),
    albumId
)

@Composable
fun AlbumList(
    songs: List<Song>,
    openedName: String? = null,
    onOpenedChange: (String?) -> Unit = {}
) {
    var albums by remember {
        mutableStateOf<List<Map.Entry<String, List<Song>>>>(
            emptyList()
        )
    }
    LaunchedEffect(songs) {
        albums = withContext(Dispatchers.Default) {
            songs.groupBy { it.album }.entries
                .sortedBy { it.key.lowercase() }
        }
    }
    val openedSongs = openedName?.let { name ->
        albums.firstOrNull { it.key == name }?.value
    }
    if (openedSongs != null) {
        GroupSongs(
            title = openedName.orEmpty(),
            songs = openedSongs,
            onBack = { onOpenedChange(null) }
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
        gridItems(albums, key = { it.key }, contentType = { "album" }) { (name, albumSongs) ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onOpenedChange(name) }
                    .padding(8.dp)
            ) {
                Artwork(song = albumSongs.first(), size = 140.dp)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(20.dp)
                )
                Text(
                    text = albumSongs.first().artist +
                        " · ${albumSongs.size} songs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.height(18.dp)
                )
            }
        }
    }
}

@Composable
fun ArtistList(
    songs: List<Song>,
    openedName: String? = null,
    onOpenedChange: (String?) -> Unit = {}
) {
    var artists by remember {
        mutableStateOf<List<Map.Entry<String, List<Song>>>>(
            emptyList()
        )
    }
    LaunchedEffect(songs) {
        artists = withContext(Dispatchers.Default) {
            songs.groupBy { it.artist }.entries
                .sortedBy { it.key.lowercase() }
        }
    }
    val openedSongs = openedName?.let { name ->
        artists.firstOrNull { it.key == name }?.value
    }
    if (openedSongs != null) {
        GroupSongs(
            title = openedName.orEmpty(),
            songs = openedSongs,
            onBack = { onOpenedChange(null) }
        )
        return
    }
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
        items(artists, key = { it.key }, contentType = { "artist" }) { (name, artistSongs) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onOpenedChange(name) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Artwork(song = artistSongs.first(), size = 56.dp)
                Column(modifier = Modifier.padding(start = 16.dp)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.height(24.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.song_count, artistSongs.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupSongs(title: String, songs: List<Song>, onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { SongRepository(context) }
    val favoriteIds by repository.favoriteIds
        .collectAsState(initial = emptyList())
    val currentId by PlayerController.currentSongId
        .collectAsState()
    val isPlaying by PlayerController.isPlaying.collectAsState()
    BackHandler { onBack() }
    Column(modifier = Modifier.fillMaxSize()) {
        androidx.compose.animation.AnimatedVisibility(
            visible = true,
            enter = androidx.compose.animation.fadeIn(
                androidx.compose.animation.core.tween(220)
            ) + androidx.compose.animation.slideInVertically { it / 4 }
        ) {
        Column {
        RoundIconButton(Icons.Rounded.ArrowBack, "Back") { onBack() }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            songs.firstOrNull()?.let { Artwork(song = it, size = 96.dp) }
            Spacer(modifier = Modifier.size(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${songs.size} songs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton(
                "Shuffle", Icons.Rounded.Shuffle, Modifier.weight(1f)
            ) {
                if (songs.isNotEmpty()) {
                    PlayerController.playQueue(context, songs.shuffled(), 0)
                }
            }
            PillButton(
                "Play", Icons.Rounded.PlayArrow,
                Modifier.weight(1f), filled = true
            ) {
                if (songs.isNotEmpty()) {
                    PlayerController.playQueue(context, songs, 0)
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
            itemsIndexed(
                songs,
                key = { _, song -> song.id },
                contentType = { _, _ -> "song" }
            ) { index, song ->
                Box {
                    SongRow(
                        song, songs, index, repository,
                        song.id in favoriteIds,
                        isCurrent = song.id == currentId,
                        isPlaying = isPlaying
                    )
                }
            }
        }
    }
}

@Composable
fun FolderList(
    songs: List<Song>,
    openedName: String? = null,
    onOpenedChange: (String?) -> Unit = {}
) {
    GroupList(songs, { it.folder.ifEmpty { "/" } },
        openedName, onOpenedChange, folderIcon = true)
}

@Composable
fun GenreList(songs: List<Song>) {
    GroupList(songs, { it.genre.ifEmpty { "Unknown" } })
}

@Composable
private fun GroupList(
    songs: List<Song>,
    selector: (Song) -> String,
    openedName: String? = null,
    onOpenedChange: ((String?) -> Unit)? = null,
    folderIcon: Boolean = false
) {
    var internalOpened by remember { mutableStateOf<String?>(null) }
    val opened = if (onOpenedChange != null) {
        openedName
    } else {
        internalOpened
    }
    fun setOpened(value: String?) {
        if (onOpenedChange != null) {
            onOpenedChange(value)
        } else {
            internalOpened = value
        }
    }
    var entries by remember {
        mutableStateOf<List<Map.Entry<String, List<Song>>>>(
            emptyList()
        )
    }
    LaunchedEffect(songs) {
        entries = withContext(Dispatchers.Default) {
            songs.groupBy(selector).entries
                .sortedBy { it.key.lowercase() }
        }
    }
    val openedSongs = opened?.let { name -> entries.firstOrNull { it.key == name }?.value }
    if (openedSongs != null) {
        GroupSongs(title = opened.orEmpty(), songs = openedSongs, onBack = { setOpened(null) })
        return
    }
    LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
        items(entries, key = { it.key }, contentType = { "group" }) { (name, groupSongs) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { setOpened(name) }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (folderIcon) {
                    Box(
                        modifier = Modifier.size(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme
                                    .primaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = name,
                            tint = MaterialTheme.colorScheme
                                .onPrimaryContainer
                        )
                    }
                } else {
                    groupSongs.firstOrNull()?.let {
                        Artwork(song = it, size = 56.dp)
                    }
                }
                Spacer(modifier = Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.height(24.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.song_count, groupSongs.size
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        modifier = Modifier.height(20.dp)
                    )
                }
            }
        }
    }
}
