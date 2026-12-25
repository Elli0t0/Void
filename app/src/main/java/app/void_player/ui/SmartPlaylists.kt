package app.void_player.ui

import androidx.compose.foundation.layout.PaddingValues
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

@Composable
fun SmartPlaylistList(songs: List<Song>, repository: SongRepository) {
    val context = LocalContext.current
    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val top by VoidDatabase.get(context).historyDao()
        .observeTopSongs().collectAsState(initial = emptyList())
    val byId = remember(songs) { songs.associateBy { it.id } }
    val mostPlayed = top.mapNotNull { byId[it.songId] }
    val recentlyAdded = remember(songs) {
        songs.sortedByDescending { it.dateModified }.take(50)
    }
    val favorites = songs.filter { it.id in favoriteIds.toSet() }
    LazyColumn(contentPadding = PaddingValues(bottom = LocalBottomInset.current + 16.dp)) {
        item {
            Text(
                stringResource(R.string.most_played),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )
        }
        itemsIndexed(mostPlayed, key = { _, song -> "top-${song.id}" }) { index, song ->
            SongRow(song, mostPlayed, index, repository, song.id in favoriteIds)
        }
        item {
            Text(
                stringResource(R.string.recently_added),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            )
        }
        itemsIndexed(
            recentlyAdded,
            key = { _, song -> "recent-${song.id}" }
        ) { index, song ->
            SongRow(song, recentlyAdded, index, repository, song.id in favoriteIds)
        }
        item {
            Text(
                stringResource(R.string.section_favorites),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
            )
        }
        itemsIndexed(favorites, key = { _, song -> "fav-${song.id}" }) { index, song ->
            SongRow(song, favorites, index, repository, true)
        }
    }
}
