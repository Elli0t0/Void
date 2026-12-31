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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import uniffi.void_core.SearchItem
import uniffi.void_core.search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import app.void_player.R
import app.void_player.data.Song
import app.void_player.data.SongRepository
import app.void_player.ui.glass.GlassDialog
import app.void_player.playback.PlayerController
import kotlinx.coroutines.launch

val LocalGoTo = androidx.compose.runtime
    .compositionLocalOf<(Int, String) -> Unit> { { _, _ -> } }

private val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

@Composable
fun LibraryScreen(initialSection: Int = 0, onMenu: () -> Unit = {}, onSettings: () -> Unit = {}) {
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
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (granted) {
            SongList(initialSection, onMenu, onSettings)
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
private fun SongList(initialSection: Int, onMenu: () -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { SongRepository(context) }
    val listOrNull by repository.songs
        .collectAsState(initial = null)
    val list = listOrNull ?: emptyList()
    when {
        listOrNull == null -> Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.material3.CircularProgressIndicator()
        }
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
        else -> {
            var query by remember { mutableStateOf("") }
            var results by remember { mutableStateOf<List<Song>>(emptyList()) }
            var searchedQuery by remember { mutableStateOf("") }
            val favoriteIds by repository.favoriteIds
                .collectAsState(initial = emptyList())
            LaunchedEffect(query, list) {
                delay(150)
                results = if (query.isBlank()) {
                    emptyList()
                } else {
                    withContext(Dispatchers.Default) {
                        val items = list.map { song ->
                            SearchItem(
                                song.id, song.title, song.artist, song.album
                            )
                        }
                        val byId = list.associateBy { it.id }
                        search(query, items).mapNotNull { byId[it] }
                            .also { searchedQuery = query }
                    }
                }
            }
            var section by remember(initialSection) { mutableStateOf(initialSection) }
            var menuOpen by remember { mutableStateOf(false) }
            var showSearch by remember { mutableStateOf(false) }
            var searchFilter by remember { mutableStateOf(0) }
            var openedAlbum by remember { mutableStateOf<String?>(null) }
            var openedArtist by remember { mutableStateOf<String?>(null) }
            var openedFolder by remember { mutableStateOf<String?>(null) }
            val topOffsetState = remember {
                androidx.compose.runtime.mutableFloatStateOf(0f)
            }
            val searchOpenState = androidx.compose.runtime
                .rememberUpdatedState(showSearch)
            val topBarHeightPx = with(LocalDensity.current) {
                56.dp.toPx()
            }
            val topConnection = remember(topBarHeightPx) {
                object : NestedScrollConnection {
                    override fun onPreScroll(
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        if (searchOpenState.value || available.y == 0f) {
                            return Offset.Zero
                        }
                        val old = topOffsetState.floatValue
                        val new = (old + available.y)
                            .coerceIn(-topBarHeightPx, 0f)
                        topOffsetState.floatValue = new
                        return Offset(0f, new - old)
                    }

                    override fun onPostScroll(
                        consumed: Offset,
                        available: Offset,
                        source: NestedScrollSource
                    ): Offset {
                        if (searchOpenState.value || available.y <= 0f) {
                            return Offset.Zero
                        }
                        val old = topOffsetState.floatValue
                        val new = (old + available.y)
                            .coerceIn(-topBarHeightPx, 0f)
                        topOffsetState.floatValue = new
                        return Offset(0f, new - old)
                    }
                }
            }
            LaunchedEffect(showSearch) {
                if (showSearch) topOffsetState.floatValue = 0f
            }
            val goTo: (Int, String) -> Unit = { target, key ->
                query = ""
                showSearch = false
                section = target
                when (target) {
                    1 -> openedAlbum = key
                    2 -> openedArtist = key
                    3 -> openedFolder = key
                }
            }
            Box(
                modifier = Modifier.fillMaxSize()
                    .clipToBounds()
                    .nestedScroll(topConnection)
            ) {
            Column(
                modifier = Modifier.fillMaxSize().layout {
                    measurable, constraints ->
                    val top = (topBarHeightPx +
                        topOffsetState.floatValue).roundToInt()
                        .coerceAtLeast(0)
                    val placeable = measurable.measure(
                        constraints.copy(
                            minHeight = 0,
                            maxHeight = (constraints.maxHeight - top)
                                .coerceAtLeast(0)
                        )
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(0, top)
                    }
                }
            ) {
            if (showSearch) OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text("Search") },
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
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                keyboardOptions = androidx.compose.foundation.text
                    .KeyboardOptions(
                        imeAction = androidx.compose.ui.text.input
                            .ImeAction.Search
                    ),
                keyboardActions = androidx.compose.foundation.text
                    .KeyboardActions(onSearch = {
                        if (query.isNotBlank()) {
                            val prefs = context.getSharedPreferences(
                                "search", android.content.Context.MODE_PRIVATE
                            )
                            val old = prefs.getString("recent", "")
                                ?.split("\n")?.filter { it.isNotBlank() }
                                ?: emptyList()
                            prefs.edit().putString(
                                "recent",
                                (listOf(query) + old).distinct()
                                    .take(8).joinToString("\n")
                            ).apply()
                        }
                    })
            )
            if (showSearch && query.isBlank()) {
                val recent = remember(showSearch) {
                    context.getSharedPreferences(
                        "search", android.content.Context.MODE_PRIVATE
                    ).getString("recent", "")?.split("\n")
                        ?.filter { it.isNotBlank() } ?: emptyList()
                }
                if (recent.isNotEmpty()) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow {
                        Text(
                            "Recent",
                            style = MaterialTheme.typography
                                .titleSmall,
                            modifier = Modifier.padding(
                                end = 8.dp, top = 8.dp
                            )
                        )
                        recent.forEach { term ->
                            FilterChip(
                                selected = false,
                                onClick = { query = term },
                                label = { Text(term) },
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                    }
                }
            }
            if (showSearch && query.isNotBlank()) {
                Row(modifier = Modifier.padding(vertical = 4.dp)) {
                    listOf("All", "Title", "Artist", "Album").forEachIndexed {
                        index, label ->
                        FilterChip(
                            selected = searchFilter == index,
                            onClick = { searchFilter = index },
                            label = { Text(label) },
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                }
            }
            val counts = remember(list) {
                listOf(
                    list.size,
                    list.map { it.album }.distinct().size,
                    list.map { it.artist }.distinct().size,
                    list.map { it.folder }.distinct().size,
                    list.map { it.genre }.distinct().size,
                    -1, -1, -1
                )
            }
            if (false) Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                listOf(
                    R.string.section_songs,
                    R.string.section_albums,
                    R.string.section_artists,
                    R.string.section_folders,
                    R.string.section_genres,
                    R.string.section_playlists,
                    R.string.section_favorites,
                    R.string.section_smart
                ).forEachIndexed { index, label ->
                    FilterChip(
                        selected = section == index,
                        onClick = { section = index },
                        label = {
                            Text(
                                if (counts[index] >= 0) {
                                    stringResource(label) +
                                        " " + counts[index]
                                } else {
                                    stringResource(label)
                                }
                            )
                        },
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(24.dp)
                    .background(
                        androidx.compose.ui.graphics.Brush
                            .verticalGradient(
                                listOf(
                                    MaterialTheme.colorScheme
                                        .background,
                                    androidx.compose.ui.graphics
                                        .Color.Transparent
                                )
                            )
                    )
            )
            androidx.compose.runtime.CompositionLocalProvider(
                LocalGoTo provides goTo
            ) {
            if (query.isNotBlank()) {
                if (results.isEmpty() && searchedQuery == query) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            stringResource(
                                R.string.search_no_results
                            ),
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
                val shownResults = remember(
                    results, searchFilter, query
                ) { results.filter { song ->
                    when (searchFilter) {
                        1 -> song.title.contains(
                            query, ignoreCase = true
                        )
                        2 -> song.artist.contains(
                            query, ignoreCase = true
                        )
                        3 -> song.album.contains(
                            query, ignoreCase = true
                        )
                        else -> true
                    }
                } }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout
                        .PaddingValues(
                            bottom = LocalBottomInset.current + 16.dp
                        )
                ) {
                    val albumHits = shownResults
                        .map { it.album }.distinct()
                        .filter { it.isNotBlank() }
                    val artistHits = shownResults
                        .map { it.artist }.distinct()
                        .filter { it.isNotBlank() }
                    if (albumHits.isNotEmpty()) {
                        item(contentType = "header") {
                            Text(
                                "Albums  " + albumHits.size,
                                style = MaterialTheme.typography
                                    .titleMedium,
                                modifier = Modifier.padding(
                                    vertical = 8.dp
                                )
                            )
                        }
                        items(albumHits, key = { "album-$it" }) {
                            Text(
                                it,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { goTo(1, it) }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                    if (artistHits.isNotEmpty()) {
                        item(contentType = "header") {
                            Text(
                                "Artists  " + artistHits.size,
                                style = MaterialTheme.typography
                                    .titleMedium,
                                modifier = Modifier.padding(
                                    vertical = 8.dp
                                )
                            )
                        }
                        items(artistHits, key = { "artist-$it" }) {
                            Text(
                                it,
                                modifier = Modifier.fillMaxWidth()
                                    .clickable { goTo(2, it) }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                    item(contentType = "header") {
                        Text(
                            "Tracks  " + shownResults.size,
                            style = MaterialTheme.typography
                                .titleMedium,
                            modifier = Modifier.padding(
                                vertical = 8.dp
                            )
                        )
                    }
                    itemsIndexed(
                        shownResults,
                        key = { _, song -> song.id },
                        contentType = { _, _ -> "song" }
                    ) { index, song ->
                        Box {
                            SongRow(
                                song, shownResults, index, repository,
                                song.id in favoriteIds
                            )
                        }
                    }
                }
            } else when (section) {
                1 -> AlbumList(list, openedAlbum) { openedAlbum = it }
                2 -> ArtistList(list, openedArtist) {
                    openedArtist = it
                }
                3 -> FolderList(list, openedFolder) {
                    openedFolder = it
                }
                4 -> GenreList(list)
                5 -> PlaylistList(list, repository)
                6 -> FavoriteList(list, repository)
                7 -> SmartPlaylistList(list, repository)
                else -> SongsSection(list, repository)
            }
            }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp)
                    .align(Alignment.TopCenter)
                    .offset {
                        IntOffset(
                            0,
                            topOffsetState.floatValue.roundToInt()
                        )
                    }
                    .background(MaterialTheme.colorScheme.background),
                verticalAlignment = Alignment.CenterVertically
            ) {
            Box {
                IconButton(onClick = onMenu) {
                    Icon(
                        Icons.Rounded.Menu,
                        contentDescription = "Menu"
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    listOf(
                        5 to R.string.section_playlists,
                        6 to R.string.section_favorites,
                        7 to R.string.section_smart,
                        4 to R.string.section_genres
                    ).forEach { (index, label) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = {
                                section = index
                                menuOpen = false
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = {
                showSearch = !showSearch
                if (!showSearch) query = ""
            }) {
                Icon(
                    Icons.Rounded.Search,
                    contentDescription = "Search"
                )
            }
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings"
                )
            }
            }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SongRow(song: Song, songs: List<Song>, index: Int, repository: SongRepository, isFavorite: Boolean, isCurrent: Boolean = false, isPlaying: Boolean = false, onLongPress: (() -> Unit)? = null) {
    val context = LocalContext.current
    var playlistPicker by remember { mutableStateOf(false) }
    var tagEditor by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val goTo = LocalGoTo.current
    val openMenu = LocalSongMenu.current
    val haptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    Box {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { PlayerController.playQueue(context, songs, index) },
                onLongClick = {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.LongPress
                    )
                    if (onLongPress != null) {
                        onLongPress()
                    } else {
                        openMenu(
                            SongMenuRequest(
                                song, isFavorite, repository, goTo,
                                { playlistPicker = true },
                                { tagEditor = true }
                            )
                        )
                    }
                }
            )
            .background(
                if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                        .copy(alpha = 0.12f)
                } else {
                    androidx.compose.ui.graphics.Color.Transparent
                }
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Artwork(song = song, size = 52.dp)
        Spacer(modifier = Modifier.size(12.dp))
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
            val albumYear = listOf(
                song.album,
                if (song.year > 0) song.year.toString() else ""
            ).filter { it.isNotEmpty() }.joinToString(" • ")
            if (albumYear.isNotEmpty()) {
                Text(
                    text = albumYear,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (isCurrent) {
                Icon(
                    if (isPlaying) {
                        Icons.Rounded.Equalizer
                    } else {
                        Icons.Rounded.Pause
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = formatDuration(song.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                if (isFavorite) {
                    Icons.Rounded.Favorite
                } else {
                    Icons.Rounded.FavoriteBorder
                },
                contentDescription = stringResource(R.string.favorite),
                tint = if (isFavorite) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier
                    .clickable {
                        scope.launch {
                            repository.setFavorite(song.id, !isFavorite)
                        }
                    }
                    .padding(4.dp)
            )
        }
        Icon(
            Icons.Filled.MoreVert,
            contentDescription = null,
            modifier = Modifier
                .clickable {
                        openMenu(
                            SongMenuRequest(
                                song, isFavorite, repository,
                                goTo,
                                { playlistPicker = true },
                                { tagEditor = true }
                            )
                        )
                    }
                .padding(4.dp)
        )
    }
    if (tagEditor) {
        var title by remember(song.id) { mutableStateOf(song.title) }
        var artist by remember(song.id) { mutableStateOf(song.artist) }
        var album by remember(song.id) { mutableStateOf(song.album) }
        GlassDialog(onDismiss = { tagEditor = false }) {
            Column {
                Text(
                    stringResource(R.string.edit_tags),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(12.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.title)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text(stringResource(R.string.artist)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = album,
                    onValueChange = { album = it },
                    label = { Text(stringResource(R.string.album)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row {
                    TextButton(onClick = { tagEditor = false }) {
                        Text(stringResource(R.string.cancel))
                    }
                    TextButton(onClick = {
                        scope.launch {
                            repository.updateTags(song, title, artist, album)
                        }
                        tagEditor = false
                    }) {
                        Text(stringResource(R.string.save))
                    }
                }
            }
        }
    }
    if (playlistPicker) {
        val playlists by repository.playlists.collectAsState(initial = emptyList())
        GlassDialog(onDismiss = { playlistPicker = false }) {
            Column {
                Text(
                    stringResource(R.string.add_to_playlist),
                    style = MaterialTheme.typography.titleLarge
                )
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
                TextButton(onClick = { playlistPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
    }
}

data class SongMenuRequest(
    val song: Song,
    val isFavorite: Boolean,
    val repository: SongRepository,
    val goTo: (Int, String) -> Unit,
    val onPlaylist: () -> Unit,
    val onTags: () -> Unit
)

val LocalSongMenu =
    androidx.compose.runtime.staticCompositionLocalOf<
        (SongMenuRequest) -> Unit> { {} }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SongMenuSheet(request: SongMenuRequest, onDismiss: () -> Unit) {
    val song = request.song
    val isFavorite = request.isFavorite
    val repository = request.repository
    val goTo = request.goTo
    val onPlaylist = request.onPlaylist
    val onTags = request.onTags
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
val sheetState = androidx.compose.material3
    .rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )
androidx.compose.material3.ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
    scrimColor = androidx.compose.ui.graphics.Color.Black
        .copy(alpha = 0.5f),
    sheetState = sheetState,
    shape = RoundedCornerShape(
        topStart = 28.dp, topEnd = 28.dp
    ),
    dragHandle = null,
    contentColor = MaterialTheme.colorScheme.onSurface,
    tonalElevation = 0.dp
) {
        Column(
            modifier = Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                bottom = 12.dp
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Artwork(song = song, size = 64.dp)
                Spacer(modifier = Modifier.size(12.dp))
                Column {
                    Text(
                        song.title,
                        style = MaterialTheme.typography
                            .titleMedium,
                        maxLines = 1
                    )
                    Text(
                        song.artist,
                        style = MaterialTheme.typography
                            .bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        song.album,
                        style = MaterialTheme.typography
                            .bodySmall,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            listOf(
                stringResource(R.string.play_next) to {
                    PlayerController.playNext(context, song)
                },
                stringResource(R.string.add_to_queue) to {
                    PlayerController.addToQueue(context, song)
                },
                "Go to Album" to { goTo(1, song.album) },
                "Go to Artist" to { goTo(2, song.artist) },
                "Go to Folder" to {
                    goTo(3, song.folder.ifEmpty { "/" })
                },
                stringResource(
                    if (isFavorite) {
                        R.string.unfavorite
                    } else {
                        R.string.favorite
                    }
                ) to {
                    scope.launch {
                        repository.setFavorite(
                            song.id, !isFavorite
                        )
                    }
                },
                stringResource(R.string.add_to_playlist) to {
                    onPlaylist()
                },
                stringResource(R.string.edit_tags) to {
                    onTags()
                }
            ).forEachIndexed { menuIndex, (label, action) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            scope.launch {
                                sheetState.hide()
                            }.invokeOnCompletion {
                                onDismiss()
                                action()
                            }
                        }
                        .padding(
                            horizontal = 8.dp,
                            vertical = 12.dp
                        ),
                    verticalAlignment =
                        Alignment.CenterVertically
                ) {
                    Icon(
                        listOf(
                            Icons.Rounded.SkipNext,
                            Icons.Rounded.QueueMusic,
                            Icons.Rounded.Album,
                            Icons.Rounded.Person,
                            Icons.Rounded.Folder,
                            Icons.Rounded.Favorite,
                            Icons.Rounded.PlaylistAdd,
                            Icons.Rounded.Edit
                        )[menuIndex],
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                    Spacer(
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        label,
                        style = MaterialTheme.typography
                            .bodyLarge
                    )
                }
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60)
}
