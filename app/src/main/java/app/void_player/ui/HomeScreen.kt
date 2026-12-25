package app.void_player.ui

import androidx.compose.foundation.layout.Column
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

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val repository = remember { SongRepository(context) }
    val songs by repository.songs.collectAsState(initial = emptyList())
    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val queue by PlayerController.queue.collectAsState()
    val recentIds by VoidDatabase.get(context).historyDao()
        .observeRecentSongIds().collectAsState(initial = emptyList())
    val playCount by VoidDatabase.get(context).historyDao()
        .observePlayCount().collectAsState(initial = 0)
    val topSongs by VoidDatabase.get(context).historyDao()
        .observeTopSongs().collectAsState(initial = emptyList())
    val mostPlayed = remember(songs, topSongs) {
        val byId = songs.associateBy { it.id }
        topSongs.mapNotNull { byId[it.songId] }
    }
    val recentlyPlayed = remember(songs, recentIds, queue) {
        val byId = songs.associateBy { it.id }
        recentIds.mapNotNull { byId[it] }.take(10).ifEmpty { queue.take(10) }
    }
    val recentlyAdded = remember(songs) {
        songs.sortedByDescending { it.dateAdded }.take(10)
    }
    val favorites = remember(songs, favoriteIds) {
        val ids = favoriteIds.toSet()
        songs.filter { it.id in ids }.take(10)
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomInset.current + 16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(24.dp)
            )
        }
        item {
            Text(
                text = stringResource(R.string.total_plays, playCount),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        section(R.string.recently_added, recentlyAdded, repository, favoriteIds)
        section(R.string.recently_played, recentlyPlayed, repository, favoriteIds)
        section(R.string.most_played, mostPlayed, repository, favoriteIds)
        section(R.string.section_favorites, favorites, repository, favoriteIds)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.section(
    titleRes: Int,
    songs: List<Song>,
    repository: SongRepository,
    favoriteIds: List<Long>
) {
    if (songs.isEmpty()) return
    item {
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge
            )
        }
    }
    itemsIndexed(songs, key = { _, song -> "$titleRes-${song.id}" }) { index, song ->
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            SongRow(song, songs, index, repository, song.id in favoriteIds)
        }
    }
}
