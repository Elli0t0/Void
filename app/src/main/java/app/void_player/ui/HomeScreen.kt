package app.void_player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed as rowItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import app.void_player.data.Song
import app.void_player.data.SongRepository
import app.void_player.data.db.VoidDatabase
import app.void_player.playback.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val repository = remember { SongRepository(context) }
    val songs by repository.songs.collectAsState(initial = emptyList())
    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val recentIds by VoidDatabase.get(context).historyDao()
        .observeRecentSongIds().collectAsState(initial = emptyList())
    val playCount by VoidDatabase.get(context).historyDao()
        .observePlayCount().collectAsState(initial = 0)
    val topSongs by VoidDatabase.get(context).historyDao()
        .observeTopSongs().collectAsState(initial = emptyList())
    var mostPlayed by remember {
        mutableStateOf<List<app.void_player.data.Song>>(emptyList())
    }
    var recentlyPlayed by remember {
        mutableStateOf<List<app.void_player.data.Song>>(emptyList())
    }
    var recentlyAdded by remember {
        mutableStateOf<List<app.void_player.data.Song>>(emptyList())
    }
    var favorites by remember {
        mutableStateOf<List<app.void_player.data.Song>>(emptyList())
    }
    LaunchedEffect(songs, topSongs, recentIds, favoriteIds) {
        val computed = withContext(Dispatchers.Default) {
            val byId = songs.associateBy { it.id }
            listOf(
                topSongs.mapNotNull { byId[it.songId] },
                recentIds.mapNotNull { byId[it] }.take(10),
                songs.sortedByDescending { it.dateAdded }
                    .take(10),
                songs.filter { it.id in favoriteIds.toSet() }
                    .take(10)
            )
        }
        mostPlayed = computed[0]
        recentlyPlayed = computed[1]
        recentlyAdded = computed[2]
        favorites = computed[3]
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomInset.current + 32.dp)
    ) {
        item {
            Text(
                text = when (java.util.Calendar.getInstance()
                    .get(java.util.Calendar.HOUR_OF_DAY)) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    in 18..22 -> "Good evening"
                    else -> "Good night"
                },
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(24.dp)
            )
        }
        item {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PillButton(
                    "Shuffle",
                    Icons.Rounded.Shuffle,
                    Modifier
                ) {
                    if (songs.isNotEmpty()) {
                        PlayerController.playQueue(
                            context, songs.shuffled(), 0
                        )
                    }
                }
                PillButton(
                    "Play",
                    Icons.Rounded.PlayArrow,
                    Modifier,
                    filled = true
                ) {
                    if (songs.isNotEmpty()) {
                        PlayerController.playQueue(context, songs, 0)
                    }
                }
            }
        }
        section(R.string.recently_added, recentlyAdded, context)
        section(R.string.recently_played, recentlyPlayed, context)
        section(R.string.most_played, mostPlayed, context)
        section(R.string.section_favorites, favorites, context)
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp)
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall)
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    titleRes: Int,
    songs: List<Song>,
    context: android.content.Context
) {
    if (songs.isEmpty()) return
    item {
        Column {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems(songs, key = { _, song -> song.id }, contentType = { _, _ -> "card" }) { index, song ->
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                            .clickable {
                                PlayerController.playQueue(
                                    context,
                                    songs, index
                                )
                            }
                            .padding(8.dp)
                    ) {
                        Artwork(song = song, size = 112.dp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            song.title,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.height(20.dp)
                        )
                        Text(
                            song.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color =
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.height(18.dp)
                        )
                    }
                }
            }
        }
    }
}
