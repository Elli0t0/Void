package app.void_player.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import app.void_player.data.Song
import app.void_player.data.SongRepository
import app.void_player.playback.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.void_core.SearchItem
import uniffi.void_core.search

@Composable
fun SearchScreen() {
    val context = LocalContext.current
    val repository = remember { SongRepository(context) }
    val songs by repository.songs.collectAsState(initial = emptyList())
    var query by remember { mutableStateOf("") }
    val prefs = remember {
        context.getSharedPreferences("search", android.content.Context.MODE_PRIVATE)
    }
    var recents by remember {
        mutableStateOf(
            prefs.getString("recents", "")?.split("\n")
                ?.filter { it.isNotBlank() } ?: emptyList()
        )
    }
    val favoriteIds by repository.favoriteIds
        .collectAsState(initial = emptyList())
    var results by remember { mutableStateOf<List<Song>>(emptyList()) }

    LaunchedEffect(query, songs) {
        delay(150)
        results = if (query.isBlank()) {
            emptyList()
        } else {
            withContext(Dispatchers.Default) {
                val items = songs.map { song ->
                    SearchItem(song.id, song.title, song.artist, song.album)
                }
                val byId = songs.associateBy { it.id }
                search(query, items).mapNotNull { byId[it] }.also { found ->
                    if (found.isNotEmpty()) {
                        val updated = (listOf(query) + recents)
                            .distinct().take(8)
                        if (updated != recents) {
                            recents = updated
                            prefs.edit()
                                .putString("recents", updated.joinToString("\n"))
                                .apply()
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(
                            Icons.Rounded.Clear,
                            contentDescription = "Clear"
                        )
                    }
                }
            },
            shape = RoundedCornerShape(28.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (query.isBlank() && recents.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Recent searches",
                style = MaterialTheme.typography.titleMedium
            )
            recents.forEach { recent ->
                Text(
                    recent,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { query = recent }
                        .padding(vertical = 10.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (query.isNotBlank() && results.isEmpty()) {
            Text(
                text = stringResource(R.string.search_no_results),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 16.dp)
        ) {
            items(results.withIndex().toList(), key = { it.value.id }) { (index, song) ->
                SongRow(song, results, index, repository, song.id in favoriteIds)
            }
        }
    }
}
