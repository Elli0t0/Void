package app.void_player.ui

import androidx.activity.compose.PredictiveBackHandler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.isActive
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.launch
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.void_player.R
import app.void_player.playback.PlayerController
import app.void_player.ui.player.FullPlayer
import app.void_player.ui.glass.GlassSurface
import androidx.compose.ui.draw.drawBehind
import app.void_player.ui.player.rememberPlayerSheetState
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

val LocalBottomInset = compositionLocalOf { 0.dp }
class SelectionActions(
    val count: Int,
    val play: () -> Unit,
    val favorite: () -> Unit,
    val cancel: () -> Unit
)
val LocalSelectionMode =
    compositionLocalOf<(SelectionActions?) -> Unit> { {} }

private data class Screen(val settings: Boolean, val tab: Tab, val section: Int)

private enum class Tab(val labelRes: Int, val icon: ImageVector) {
    Home(R.string.tab_home, Icons.Rounded.Home),
    Tracks(R.string.section_songs, Icons.Rounded.MusicNote),
    Artists(R.string.section_artists, Icons.Rounded.Person),
    Albums(R.string.section_albums, Icons.Rounded.Album),
    Folders(R.string.section_folders, Icons.Rounded.Folder)
}

@Composable
fun AppRoot() {
    var selected by rememberSaveable { mutableStateOf(Tab.Home) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var librarySection by rememberSaveable { mutableStateOf(0) }
    val drawerState = androidx.compose.material3
        .rememberDrawerState(androidx.compose.material3.DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    var selection by remember {
        mutableStateOf<SelectionActions?>(null)
    }
    val selectingMode = selection != null
    var menuRequest by remember { mutableStateOf<SongMenuRequest?>(null) }
    var tabsPx by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val currentSong by PlayerController.currentSong.collectAsState()
    val drawerContext = LocalContext.current
    val drawerSongs by remember {
        app.void_player.data.SongRepository(drawerContext).songs
    }.collectAsState(initial = emptyList())
    var drawerCounts by remember {
        mutableStateOf<Map<Int, Int>>(emptyMap())
    }
    LaunchedEffect(drawerSongs) {
        drawerCounts = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.Default
        ) {
            mapOf(
                0 to drawerSongs.size,
                1 to drawerSongs.map { it.album }.distinct().size,
                2 to drawerSongs.map { it.artist }.distinct().size,
                3 to drawerSongs.map { it.folder }.distinct().size,
                4 to drawerSongs.map { it.genre }.distinct().size
            )
        }
    }
    val accentContext = LocalContext.current
    LaunchedEffect(currentSong?.id) {
        app.void_player.ui.theme.Accent.update(accentContext, currentSong)
        val queue = PlayerController.queue.value
        val index = queue.indexOfFirst { it.id == currentSong?.id }
        listOfNotNull(
            queue.getOrNull(index - 1),
            queue.getOrNull(index + 1)
        ).forEach { song ->
            app.void_player.ui.theme.Accent
                .prepare(accentContext, song)
        }
        queue.drop(index.coerceAtLeast(0)).take(6)
            .forEach { song ->
                kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.IO
                ) {
                    runCatching {
                        app.void_player.data.Waveform
                            .compute(accentContext, song) { isActive }
                    }
                }
            }
    }
    val context = LocalContext.current
    val haptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    val bg = MaterialTheme.colorScheme.background
    val backdrop = rememberLayerBackdrop {
        drawRect(bg)
        drawContent()
    }
    LaunchedEffect(Unit) {
        app.void_player.ui.glass.GlassSettings.load(context)
        PlayerController.ensureConnected(context)
        runCatching {
            app.void_player.data.SongRepository(context).refresh(context)
        }
    }
    // One gesture value: 0 mini, 1 player, 2 queue.
    val sheet = rememberPlayerSheetState()
    val showFullPlayer by remember(sheet) {
        androidx.compose.runtime.derivedStateOf { sheet.target > 0 }
    }
    val showQueue by remember(sheet) {
        androidx.compose.runtime.derivedStateOf { sheet.target > 1 }
    }
    fun setExpandTarget(target: Float, velocity: Float = 0f) {
        sheet.animateTo(target, velocity)
    }
    fun setPlayer(open: Boolean) {
        setExpandTarget(if (open) 1f else 0f)
    }
    androidx.activity.compose.BackHandler(
        showSettings && !showFullPlayer
    ) { showSettings = false }
    if (showFullPlayer) PredictiveBackHandler { progress ->
        try {
            sheet.stop()
            val start = if (showQueue) 2f else 1f
            progress.collect { event ->
                sheet.snap(start - event.progress)
            }
            setExpandTarget(start - 1f)
        } catch (e: CancellationException) {
            setExpandTarget(if (showQueue) 2f else 1f)
            throw e
        }
    }
    CompositionLocalProvider(
        LocalSelectionMode provides { selection = it },
        LocalSongMenu provides { menuRequest = it }
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val sheetHeight = constraints.maxHeight.toFloat()
    var dragStartValue by remember {
        androidx.compose.runtime.mutableFloatStateOf(0f)
    }
    val dragState = rememberDraggableState { dy ->
        var rest = dy - sheet.dragBy(dy, sheetHeight, sheetHeight)
        if (rest != 0f) sheet.dragBy(rest, sheetHeight, sheetHeight)
    }
    val miniDragState = dragState
    val onDragStarted: () -> Unit = {
        sheet.stop()
        dragStartValue = sheet.p
    }
    val onDragStopped: suspend kotlinx.coroutines.CoroutineScope.(Float) -> Unit = { velocity ->
        if (abs(sheet.p - dragStartValue) * sheetHeight > 60f) {
            haptics.performHapticFeedback(
                androidx.compose.ui.hapticfeedback
                    .HapticFeedbackType.TextHandleMove
            )
        }
        sheet.settle(velocity, sheetHeight, sheetHeight)
    }
    val atMini by remember(sheet) {
        androidx.compose.runtime.derivedStateOf { sheet.p == 0f }
    }
    androidx.compose.material3.ModalNavigationDrawer(
        gesturesEnabled = atMini,
        drawerState = drawerState,
        drawerContent = {
            androidx.compose.material3.ModalDrawerSheet(
                modifier = Modifier.width(320.dp),
                drawerContainerColor =
                    MaterialTheme.colorScheme.surface,
                drawerContentColor =
                    MaterialTheme.colorScheme.onSurface,
                drawerTonalElevation = 0.dp
            ) {
                Text(
                    "Void",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(
                        start = 24.dp,
                        top = 24.dp,
                        bottom = 12.dp
                    )
                )
                listOf(
                    Triple("Home", -1, Icons.Rounded.Home),
                    Triple("Albums", 1, Icons.Rounded.Album),
                    Triple("Tracks", 0, Icons.Rounded.MusicNote),
                    Triple("Artists", 2, Icons.Rounded.Person),
                    Triple("Genres", 4, Icons.Rounded.Piano),
                    Triple("Folders", 3, Icons.Rounded.Folder),
                    Triple(
                        "Playlists", 5,
                        Icons.Rounded.PlaylistPlay
                    ),
                    Triple(
                        "Smart Playlists", 7,
                        Icons.Rounded.AutoAwesome
                    ),
                    Triple("Favourites", 6, Icons.Rounded.Favorite)
                ).forEach { (label, section, icon) ->
                    if (label == "Home" || label == "Playlists") {
                        Text(
                            if (label == "Home") "Library" else "Collections",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(
                                start = 28.dp, top = 12.dp, bottom = 4.dp
                            )
                        )
                    }
                    androidx.compose.material3.NavigationDrawerItem(
                        icon = {
                            Icon(icon, contentDescription = label)
                        },
                        label = { Text(label) },
                        badge = {
                            val count = drawerCounts[section] ?: 0
                            if (count > 0) Text(count.toString())
                        },
                        selected = if (section < 0) {
                            selected == Tab.Home && !showSettings
                        } else {
                            selected != Tab.Home && librarySection == section && !showSettings
                        },
                        onClick = {
                            showSettings = false
                            if (section < 0) {
                                selected = Tab.Home
                            } else {
                                librarySection = section
                                selected = when (section) {
                                    1 -> Tab.Albums
                                    2 -> Tab.Artists
                                    3 -> Tab.Folders
                                    else -> Tab.Tracks
                                }
                            }
                            drawerScope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                val lightTheme by app.void_player.ui.glass
                    .GlassSettings.lightTheme.collectAsState()
                androidx.compose.material3.NavigationDrawerItem(
                    icon = {
                        Icon(
                            if (lightTheme) {
                                Icons.Rounded.DarkMode
                            } else {
                                Icons.Rounded.LightMode
                            },
                            contentDescription = "Theme"
                        )
                    },
                    label = {
                        Text(
                            if (lightTheme) {
                                "Dark theme"
                            } else {
                                "Light theme"
                            }
                        )
                    },
                    selected = lightTheme,
                    onClick = {
                        drawerScope.launch {
                            drawerState.close()
                            app.void_player.ui.glass.GlassSettings
                                .setLightTheme(context, !lightTheme)
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                androidx.compose.material3.NavigationDrawerItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = "Sleep timer"
                        )
                    },
                    label = { Text("Sleep 30 min") },
                    selected = false,
                    onClick = {
                        PlayerController.setSleepTimer(30)
                        drawerScope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                androidx.compose.material3.NavigationDrawerItem(
                    icon = {
                        Icon(
                            Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    },
                    label = { Text("Settings") },
                    selected = showSettings,
                    onClick = {
                        drawerScope.launch {
                            drawerState.close()
                            showSettings = true
                        }
                    },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }
    ) {
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            val imeVisible = androidx.compose.foundation.layout
                .WindowInsets.ime
                .getBottom(
                    androidx.compose.ui.platform.LocalDensity
                        .current
                ) > 0
            val sel = selection
            if (sel != null) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .navigationBarsPadding()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement =
                        androidx.compose.foundation.layout.Arrangement
                            .spacedBy(8.dp)
                ) {
                    androidx.compose.material3.IconButton(
                        onClick = sel.cancel
                    ) {
                        Icon(Icons.Rounded.Close, "Cancel selection")
                    }
                    if (sel.count == 0) {
                        Text("Select tracks")
                    } else {
                        PillButton(
                            stringResource(
                                R.string.play_selected, sel.count
                            ),
                            Icons.Rounded.PlayArrow,
                            Modifier.weight(1f),
                            filled = true
                        ) { sel.play() }
                        PillButton(
                            stringResource(R.string.favorite),
                            Icons.Rounded.Favorite,
                            Modifier.weight(1f)
                        ) { sel.favorite() }
                    }
                }
            } else if (!imeVisible) Column(
                modifier = Modifier
                    .onSizeChanged { tabsPx = it.height.toFloat() }
                    .background(MaterialTheme.colorScheme.background)
                    .graphicsLayer { translationY = size.height * sheet.e }
            ) {
                androidx.compose.material3.Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 0.dp, vertical = 0.dp)
                ) {
                    Row(modifier = Modifier.padding(6.dp)) {
                        Tab.entries.forEach { tab ->
                            val isSelected = selected == tab
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                                        } else {
                                            Color.Transparent
                                        },
                                        RoundedCornerShape(26.dp)
                                    )
                                    .clip(RoundedCornerShape(26.dp))
                                    .clickable {
                                        haptics.performHapticFeedback(
                                            androidx.compose.ui
                                                .hapticfeedback
                                                .HapticFeedbackType
                                                .TextHandleMove
                                        )
                                        selected = tab
                                        showSettings = false
                                        librarySection = when (tab) {
                                            Tab.Tracks -> 0
                                            Tab.Albums -> 1
                                            Tab.Artists -> 2
                                            Tab.Folders -> 3
                                            Tab.Home -> librarySection
                                        }
                                    }
                                    .padding(vertical = 8.dp)
                            ) {
                                Icon(
                                    tab.icon,
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (isSelected) Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .layerBackdrop(backdrop),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(
                LocalBottomInset provides if (currentSong != null && !selectingMode) 72.dp + with(androidx.compose.ui.platform.LocalDensity.current) { tabsPx.toDp() } else with(androidx.compose.ui.platform.LocalDensity.current) { tabsPx.toDp() }
            ) {
                val holder = androidx.compose.runtime.saveable
                    .rememberSaveableStateHolder()
                val screen = Screen(
                    showSettings,
                    selected,
                    if (selected == Tab.Home) 0 else librarySection
                )
                holder.SaveableStateProvider(
                    screen.toString()
                ) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .statusBarsPadding()
                        .background(
                            MaterialTheme.colorScheme.background
                        )
                ) {
                if (screen.settings) {
                    SettingsScreen()
                } else when (screen.tab) {
                    Tab.Home -> HomeScreen()
                    else -> LibraryScreen(
                        screen.section,
                        onMenu = {
                            drawerScope.launch { drawerState.open() }
                        },
                        onSettings = { showSettings = true }
                    )
                }
                }
                }
        )
    }
            }
        }
    }
    if (!selectingMode) currentSong?.let { song ->
        FullPlayer(
            song = song,
            sheet = sheet,
            tabsPx = tabsPx,
            onClose = { setPlayer(false) },
            expandState = { sheet.p },
            onQueueChange = { open ->
                setExpandTarget(if (open) 2f else 1f)
            },
            onQueueDrag = { delta ->
                sheet.snap(
                    (sheet.p - delta / sheetHeight)
                        .coerceIn(1f, 2f)
                )
            }
    }
    }
    val lightThemeForStatus by app.void_player.ui.glass
        .GlassSettings.lightTheme.collectAsState()
    val statusView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.SideEffect {
        val window = (statusView.context as? android.app.Activity)
            ?.window
        if (window != null) {
            val c = androidx.core.view.WindowCompat
                .getInsetsController(window, statusView)
            c.isAppearanceLightStatusBars = lightThemeForStatus
            c.isAppearanceLightNavigationBars = lightThemeForStatus
        }
    }
    menuRequest?.let { request ->
        SongMenuSheet(request) { menuRequest = null }
    }
    }
    }
}

@Composable
private fun Placeholder(labelRes: Int) {
    Text(
        text = stringResource(labelRes),
        style = MaterialTheme.typography.titleLarge
    )
}
