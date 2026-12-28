package app.void_player.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import app.void_player.data.Song
import app.void_player.data.SongRepository
import app.void_player.playback.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class SortOrder(val labelRes: Int) {
    Title(R.string.sort_title),
    Artist(R.string.sort_artist),
    Album(R.string.sort_album),
    Duration(R.string.sort_duration),
    DateAdded(R.string.sort_date_added)
}

@Composable
fun SongsSection(songs: List<Song>, repository: SongRepository, onScroll: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val prefs = remember {
        context.getSharedPreferences("library", Context.MODE_PRIVATE)
    }
    var sort by remember {
        mutableStateOf(
            SortOrder.entries.getOrElse(prefs.getInt("sort", 0)) { SortOrder.Title }
        )
    }
    var favoritesOnly by remember { mutableStateOf(false) }
    var reversed by remember {
        mutableStateOf(prefs.getBoolean("sort_reversed", false))
    }
    var selecting by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    val favoriteIds by repository.favoriteIds.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val haptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current

    var visible by remember {
        mutableStateOf<List<Song>>(emptyList())
    }
    LaunchedEffect(songs, sort, favoritesOnly, favoriteIds, reversed) {
        visible = withContext(Dispatchers.Default) {
            val filtered = if (favoritesOnly) {
                songs.filter { it.id in favoriteIds }
            } else {
                songs
            }
            when (sort) {
                SortOrder.Title ->
                    filtered.sortedBy { it.title.lowercase() }
                SortOrder.Artist -> filtered.sortedWith(
                    compareBy(
                        { it.artist.lowercase() },
                        { it.title.lowercase() }
                    )
                )
                SortOrder.Album -> filtered.sortedWith(
                    compareBy(
                        { it.album.lowercase() },
                        { it.title.lowercase() }
                    )
                )
                SortOrder.Duration ->
                    filtered.sortedBy { it.durationMs }
                SortOrder.DateAdded ->
                    filtered.sortedByDescending { it.dateAdded }
            }.let { if (reversed) it.reversed() else it }
        }
    }
    val selectedSongs = remember(visible, selectedIds) {
        visible.filter { it.id in selectedIds }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = visible.size.toString() + " Tracks",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            Box {
                Text(
                    text = stringResource(sort.labelRes) +
                        if (reversed) " ↑" else " ↓",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable {
                        haptics.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback
                                .HapticFeedbackType.TextHandleMove
                        )
                        sortMenuOpen = true
                    }.padding(8.dp)
                )
                DropdownMenu(
                    expanded = sortMenuOpen,
                    onDismissRequest = { sortMenuOpen = false }
                ) {
                    SortOrder.entries.forEachIndexed { index, order ->
                        DropdownMenuItem(
                            text = {
                                Text(stringResource(order.labelRes))
                            },
                            trailingIcon = {
                                if (order == sort) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null
                                    )
                                }
                            },
                            onClick = {
                                sort = order
                                prefs.edit().putInt("sort", index)
                                    .apply()
                                sortMenuOpen = false
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Reverse") },
                        onClick = {
                            reversed = !reversed
                            prefs.edit()
                                .putBoolean("sort_reversed", reversed)
                                .apply()
                            sortMenuOpen = false
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    R.string.section_favorites
                                )
                            )
                        },
                        onClick = {
                            favoritesOnly = !favoritesOnly
                            sortMenuOpen = false
                        }
                    )
                }
            }
            Text(
                text = stringResource(
                    if (selecting) R.string.cancel else R.string.select
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    selecting = !selecting
                    if (!selecting) selectedIds = emptySet()
                }.padding(8.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        val listState = androidx.compose.foundation.lazy
            .rememberLazyListState()
        val scrollScope = androidx.compose.runtime.rememberCoroutineScope()
        val currentId by PlayerController.currentSongId
            .collectAsState()
        val isPlaying by PlayerController.isPlaying
            .collectAsState()
        Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = LocalBottomInset.current + 96.dp)
        ) {
            if (selecting) {
                items(visible, key = { it.id }, contentType = { "select" }) { song ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (song.id in selectedIds) {
                                    MaterialTheme.colorScheme
                                        .primaryContainer
                                } else {
                                    MaterialTheme.colorScheme
                                        .surfaceVariant
                                }
                            )
                            .clickable {
                                selectedIds = if (song.id in selectedIds) {
                                    selectedIds - song.id
                                } else {
                                    selectedIds + song.id
                                }
                            }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Artwork(song = song, size = 48.dp)
                        Checkbox(
                            checked = song.id in selectedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) {
                                    selectedIds + song.id
                                } else {
                                    selectedIds - song.id
                                }
                            }
                        )
                        Column {
                            Text(
                                song.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Text(
                                song.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    visible,
                    key = { _, song -> song.id },
                    contentType = { _, _ -> "song" }
                ) { index, song ->
                    Box {
                    SongRow(
                        song, visible, index, repository,
                        song.id in favoriteIds,
                        isCurrent = song.id == currentId,
                        isPlaying = isPlaying,
                        onLongPress = {
                            selecting = true
                            selectedIds = selectedIds + song.id
                        }
                    )
                    }
                }
            }
        }
        if (selecting && selectedSongs.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp, end = 16.dp,
                        bottom = LocalBottomInset.current + 16.dp
                    ),
                horizontalArrangement =
                    androidx.compose.foundation.layout.Arrangement
                        .spacedBy(8.dp)
            ) {
                PillButton(
                    stringResource(
                        R.string.play_selected, selectedSongs.size
                    ),
                    Icons.Rounded.PlayArrow,
                    Modifier.weight(1f),
                    filled = true
                ) {
                    PlayerController.playQueue(context, selectedSongs, 0)
                }
                PillButton(
                    stringResource(R.string.favorite),
                    Icons.Rounded.Favorite,
                    Modifier.weight(1f)
                ) {
                    scope.launch {
                        selectedSongs.forEach {
                            repository.setFavorite(it.id, true)
                        }
                    }
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = !listState.isScrollInProgress,
            enter = androidx.compose.animation.fadeIn() +
                androidx.compose.animation.slideInVertically { it / 2 },
            exit = androidx.compose.animation.fadeOut() +
                androidx.compose.animation.slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomEnd)
        ) {
        Column(
            modifier = Modifier
                .padding(end = 16.dp, bottom = LocalBottomInset.current + 24.dp),
            verticalArrangement =
                androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            androidx.compose.material3.SmallFloatingActionButton(
                onClick = {
                    val index = visible.indexOfFirst {
                        it.id == currentId
                    }
                    if (index >= 0) {
                        scrollScope.launch {
                            listState.animateScrollToItem(index)
                        }
                    }
                }
            ) {
                androidx.compose.material3.Icon(
                    Icons.Rounded.MyLocation,
                    contentDescription = "Current track"
                )
            }
            androidx.compose.material3.SmallFloatingActionButton(
                onClick = {
                    if (visible.isNotEmpty()) {
                        PlayerController.playQueue(
                            context, visible.shuffled(), 0
                        )
                    }
                }
            ) {
                androidx.compose.material3.Icon(
                    Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle"
                )
            }
        }
        }
        if (visible.size > 30) {
            var touching by remember { mutableStateOf(false) }
            var lastTarget by remember {
                mutableIntStateOf(-1)
            }
            var scrollJob by remember {
                mutableStateOf<kotlinx.coroutines.Job?>(null)
            }
            val fraction = if (visible.isEmpty()) {
                0f
            } else {
                listState.firstVisibleItemIndex.toFloat() /
                    visible.size.toFloat()
            }
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight(0.7f)
                    .width(24.dp)
                    .pointerInput(visible.size) {
                        detectVerticalDragGestures(
                            onDragStart = { touching = true },
                            onDragEnd = { touching = false },
                            onDragCancel = { touching = false }
                        ) { change, _ ->
                            change.consume()
                            val f = (change.position.y / this.size.height)
                                .coerceIn(0f, 1f)
                            val target = (f * visible.size)
                                .toInt()
                                .coerceIn(0, visible.size - 1)
                            if (target != lastTarget) {
                                lastTarget = target
                                scrollJob?.cancel()
                                scrollJob = scrollScope.launch {
                                    listState.scrollToItem(target)
                                }
                            }
                        }
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                if (touching) {
                    val letterItem = visible.getOrNull(
                        listState.firstVisibleItemIndex
                    )
                    val letter = when (sort) {
                        SortOrder.Artist -> letterItem?.artist
                        SortOrder.Album -> letterItem?.album
                        else -> letterItem?.title
                    }?.firstOrNull()?.uppercaseChar()
                        ?.toString() ?: ""
                    Box(
                        modifier = Modifier
                            .offset(
                                x = (-36).dp,
                                y = maxHeight * fraction
                            )
                            .size(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                MaterialTheme.colorScheme.primary
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            letter,
                            color = MaterialTheme.colorScheme.onPrimary,
                            style = MaterialTheme.typography
                                .titleMedium
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .offset(y = maxHeight * fraction)
                        .size(width = if (touching) 8.dp else 3.dp, height = if (touching) 56.dp else 36.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f))
                )
            }
        }
        }
    }
}
