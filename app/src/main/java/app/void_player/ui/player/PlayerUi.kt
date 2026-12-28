package app.void_player.ui.player

import androidx.compose.animation.togetherWith

import androidx.activity.compose.BackHandler

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import coil.compose.AsyncImage
import app.void_player.ui.albumArtUri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import app.void_player.data.SongRepository
import app.void_player.ui.PillButton
import app.void_player.ui.RoundIconButton
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.void_player.R
import app.void_player.data.Song
import androidx.media3.common.Player
import app.void_player.playback.PlayerController
import app.void_player.ui.glass.GlassSurface
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Canvas
import app.void_player.data.Waveform
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import app.void_player.data.AudioInfo
import app.void_player.data.Lyrics
import app.void_player.ui.Artwork
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp


class MorphState {
    var miniArt by androidx.compose.runtime.mutableStateOf<
        androidx.compose.ui.geometry.Rect?
    >(null)
    var fullArt by androidx.compose.runtime.mutableStateOf<
        androidx.compose.ui.geometry.Rect?
    >(null)
    var miniTitle by androidx.compose.runtime.mutableStateOf<
        androidx.compose.ui.geometry.Rect?
    >(null)
    var fullTitle by androidx.compose.runtime.mutableStateOf<
        androidx.compose.ui.geometry.Rect?
    >(null)
    val ready: Boolean
        get() = miniArt != null && fullArt != null
    var miniTop by androidx.compose.runtime
        .mutableFloatStateOf(0f)
    var sheet: androidx.compose.ui.layout
        .LayoutCoordinates? = null
}

fun MorphState.inSheet(
    child: androidx.compose.ui.layout.LayoutCoordinates
): androidx.compose.ui.geometry.Rect? =
    sheet?.takeIf { it.isAttached }
        ?.localBoundingBoxOf(child, clipBounds = false)

val LocalMorph = androidx.compose.runtime
    .staticCompositionLocalOf { MorphState() }

@Composable
fun MiniPlayer(
    song: Song,
    backdrop: LayerBackdrop,
    onOpen: () -> Unit,
    expandState: (() -> Float)? = null
) {
    val isPlaying by PlayerController.isPlaying.collectAsState()
    val haptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    var positionMs by remember(song.id) { mutableLongStateOf(0L) }
    LaunchedEffect(song.id, isPlaying) {
        while (true) {
            positionMs = PlayerController.positionMs()
            delay(1000)
        }
    }
    val morph = LocalMorph.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .pointerInput(song.id) {
                var totalX = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalX = 0f },
                    onDragEnd = {
                        if (totalX < -80f) {
                            haptics.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback
                                    .HapticFeedbackType.TextHandleMove
                            )
                            PlayerController.next()
                        } else if (totalX > 80f) {
                            haptics.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback
                                    .HapticFeedbackType.TextHandleMove
                            )
                            PlayerController.previous()
                        }
                    }
                ) { _, dragAmount -> totalX += dragAmount }
            }
            .onGloballyPositioned {
                if ((expandState?.invoke() ?: 0f) == 0f) {
                    morph.miniTop = it.boundsInRoot().top
                }
            }
            .clickable { onOpen() }
    ) {
      Column {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Artwork(
                song = song,
                size = 44.dp,
                modifier = Modifier
                    .onGloballyPositioned {
                            if ((expandState?.invoke() ?: 0f) == 0f) {
                                morph.miniArt =
                                    it.boundsInRoot()
                            }
                        }
                    .graphicsLayer {
                        val e = expandState?.invoke() ?: 0f
                        alpha = if (morph.ready && e > 0f &&
                            e < 1f
                        ) 0f else 1f
                    }
            )
            Spacer(modifier = Modifier.size(12.dp))
            Column(
                modifier = Modifier.weight(1f)
                    .onGloballyPositioned {
                        if ((expandState?.invoke() ?: 0f) == 0f) {
                            morph.miniTitle = it.boundsInRoot()
                        }
                    }
            ) {
                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style
                        .TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = {
                haptics.performHapticFeedback(
                    androidx.compose.ui.hapticfeedback
                        .HapticFeedbackType.TextHandleMove
                )
                PlayerController.previous()
            }) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous"
                )
            }
            FilledIconButton(
                onClick = {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.LongPress
                    )
                    PlayerController.togglePlayPause()
                }
            ) {
                Icon(
                    if (isPlaying) {
                        Icons.Rounded.Pause
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = null
                )
            }
            IconButton(onClick = {
                haptics.performHapticFeedback(
                    androidx.compose.ui.hapticfeedback
                        .HapticFeedbackType.TextHandleMove
                )
                PlayerController.next()
            }) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next"
                )
            }
        }
        val fraction = if (song.durationMs > 0) {
            (positionMs.toFloat() / song.durationMs.toFloat())
                .coerceIn(0f, 1f)
        } else {
            0f
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    MaterialTheme.colorScheme.onSurfaceVariant
                        .copy(alpha = 0.3f)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
      }
    }
}

@Composable
fun FullPlayer(
    song: Song,
    onClose: () -> Unit,
    expandState: (() -> Float)? = null,
    onQueueChange: (Boolean) -> Unit = {},
    onQueueDrag: (Float) -> Unit = {}
) {
    val isPlaying by PlayerController.isPlaying.collectAsState()
    val morph = LocalMorph.current
    val haptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    val artworkOffset = remember {
        androidx.compose.animation.core.Animatable(0f)
    }
    val artworkScope =
        androidx.compose.runtime.rememberCoroutineScope()
    val playerQueue by PlayerController.queue.collectAsState()
    val playerIndex by PlayerController.currentIndex
        .collectAsState()
    val pager = rememberPagerState(
        initialPage = playerIndex
    ) { playerQueue.size.coerceAtLeast(1) }
    var userSwiped by remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val preloadContext = LocalContext.current
    LaunchedEffect(playerIndex, playerQueue) {
        listOf(
            playerIndex - 1, playerIndex, playerIndex + 1,
            playerIndex + 2
        ).forEach { i ->
            playerQueue.getOrNull(i)?.let {
                app.void_player.ui.preloadArtwork(
                    preloadContext, it, 1024
                )
            }
        }
    }
    LaunchedEffect(playerIndex) {
        if (pager.currentPage == playerIndex) {
            return@LaunchedEffect
        }
        if (kotlin.math.abs(
                pager.currentPage - playerIndex
            ) == 1
        ) {
            pager.animateScrollToPage(playerIndex)
        } else {
            pager.scrollToPage(playerIndex)
        }
    }
    LaunchedEffect(pager) {
        pager.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) userSwiped = true
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress }
            .collect { moving ->
                if (!moving && userSwiped) {
                    userSwiped = false
                    if (pager.currentPage !=
                        PlayerController.currentIndex.value
                    ) {
                        PlayerController.jumpTo(pager.currentPage)
                    }
                }
            }
    }
    var positionMs by remember(song.id) { mutableLongStateOf(0L) }
    LaunchedEffect(song.id, isPlaying) {
        while (true) {
            positionMs = PlayerController.positionMs()
            delay(500)
        }
    }
    val durationMs = song.durationMs.coerceAtLeast(1L)
    var showLyrics by remember(song.id) {
        androidx.compose.runtime.mutableStateOf(false)
    }
    Box(modifier = Modifier.fillMaxSize()) {
    androidx.compose.material3.MaterialTheme(
        colorScheme = androidx.compose.material3.darkColorScheme(
            primary = MaterialTheme.colorScheme.primary,
            onPrimary = MaterialTheme.colorScheme.onPrimary,
            primaryContainer = MaterialTheme.colorScheme
                .primaryContainer,
            onPrimaryContainer = MaterialTheme.colorScheme
                .onPrimaryContainer,
            background = androidx.compose.ui.graphics.Color.Black,
            surface = androidx.compose.ui.graphics.Color(0xFF0A0A0A),
            surfaceVariant = androidx.compose.ui.graphics.Color(
                0xFF1A1A1A
            ),
            onSurface = androidx.compose.ui.graphics.Color(0xFFF2F2F2),
            onSurfaceVariant = androidx.compose.ui.graphics.Color(
                0xFFB3B3B3
            )
        )
    ) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        color = Color.Transparent
    ) {
      Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val e = (expandState?.invoke() ?: 1f)
                    .coerceIn(0f, 1f)
                translationY = (1f - e) * morph.miniTop
            }
            .onGloballyPositioned { morph.sheet = it }
            .background(Color.Black)
      ) {
        BlurredBackground(song)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RoundIconButton(
                    Icons.Rounded.KeyboardArrowDown, "Close"
                ) { onClose() }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "NOW PLAYING",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        "Local songs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    var menuOpen by remember {
                        androidx.compose.runtime.mutableStateOf(false)
                    }
                    val menuContext = LocalContext.current
                    val menuRepository = remember {
                        SongRepository(menuContext)
                    }
                    val menuFavorites by menuRepository.favoriteIds
                        .collectAsState(initial = emptyList())
                    val menuScope =
                        androidx.compose.runtime.rememberCoroutineScope()
                    RoundIconButton(Icons.Rounded.MoreVert, "More") {
                        menuOpen = true
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (song.id in menuFavorites) {
                                        "Remove favorite"
                                    } else {
                                        "Add favorite"
                                    }
                                )
                            },
                            onClick = {
                                menuScope.launch {
                                    menuRepository.setFavorite(
                                        song.id,
                                        song.id !in menuFavorites
                                    )
                                }
                                menuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep timer 30 min") },
                            onClick = {
                                PlayerController.setSleepTimer(30)
                                menuOpen = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep timer off") },
                            onClick = {
                                PlayerController.setSleepTimer(0)
                                menuOpen = false
                            }
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier.fillMaxWidth()
                    .graphicsLayer {
                        val e = expandState?.invoke() ?: 1f
                        alpha = if (morph.ready && e > 0f &&
                            e < 1f
                        ) 0f else 1f
                    },
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedContent(
                    targetState = showLyrics,
                    transitionSpec = {
                        androidx.compose.animation.fadeIn(
                            androidx.compose.animation.core.tween(
                                150, delayMillis = 100
                            )
                        ).togetherWith(
                            androidx.compose.animation.fadeOut(
                                androidx.compose.animation.core
                                    .tween(100)
                            )
                        )
                    },
                    label = "artworkLyrics"
                ) { lyrics ->
                    if (lyrics) {
                        Box(
                            modifier = Modifier.size(300.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LyricsView(
                                song = song,
                                positionMs = positionMs
                            )
                        }
                    } else {
                        HorizontalPager(
                            state = pager,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = androidx.compose
                                .foundation.layout.PaddingValues(
                                    horizontal = 24.dp
                                ),
                            pageSpacing = 32.dp,
                            beyondViewportPageCount = 1
                        ) { page ->
                            BoxWithConstraints(
                                modifier = Modifier.fillMaxWidth()
                                    .aspectRatio(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                playerQueue.getOrNull(page)
                                    ?.let { pageSong ->
                                        val coverSize = maxWidth
                                        Box(
                                            modifier = Modifier
                                                .size(coverSize)
                                                .onGloballyPositioned {
                                                    if (page ==
                                                        pager.settledPage
                                                    ) {
                                                        morph.inSheet(it)
                                                            ?.let { r ->
                                                                morph.fullArt = r
                                                            }
                                                    }
                                                }
                                                .graphicsLayer {
                                                    val e =
                                                        expandState
                                                            ?.invoke()
                                                            ?: 1f
                                                    alpha = if (
                                                        morph.ready &&
                                                        e > 0f && e < 1f &&
                                                        page ==
                                                        pager.settledPage
                                                    ) 0f else 1f
                                                }
                                        ) {
                                            Artwork(
                                                song = pageSong,
                                                size = coverSize,
                                                keepOld = true
                                            )
                                        }
                                    }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            val favContext = LocalContext.current
            val favRepository = remember { SongRepository(favContext) }
            val favoriteIds by favRepository.favoriteIds
                .collectAsState(initial = emptyList())
            val isFavorite = song.id in favoriteIds
            val favScope = androidx.compose.runtime.rememberCoroutineScope()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    androidx.compose.animation.AnimatedContent(
                        targetState = playerQueue.getOrNull(
                            pager.currentPage
                        ) ?: song,
                        contentKey = { it.id },
                        transitionSpec = {
                            (androidx.compose.animation
                                .slideInHorizontally { it / 3 } +
                                androidx.compose.animation.fadeIn())
                                .togetherWith(
                                    androidx.compose.animation
                                        .slideOutHorizontally {
                                            -it / 3
                                        } +
                                        androidx.compose.animation
                                            .fadeOut()
                                )
                        },
                        label = "playerTitle"
                    ) { s ->
                        Column {
                            Text(
                                s.title,
                                style = MaterialTheme.typography
                                    .headlineSmall,
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                s.artist,
                                style = MaterialTheme.typography
                                    .bodyLarge,
                                color = Color.White.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                        }
                    }
                }
                RoundIconButton(
                    if (isFavorite) {
                        Icons.Rounded.Favorite
                    } else {
                        Icons.Rounded.FavoriteBorder
                    },
                    "Favorite",
                    tint = if (isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        null
                    }
                ) {
                    favScope.launch {
                        favRepository.setFavorite(song.id, !isFavorite)
                    }
                }
            }
            val infoContext = LocalContext.current
            var audioInfo by remember(song.id) {
                androidx.compose.runtime.mutableStateOf("")
            }
            LaunchedEffect(song.id) {
                audioInfo = withContext(Dispatchers.IO) {
                    AudioInfo.describe(infoContext, song)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            WaveformSeekbar(
                song = song,
                progress = positionMs.toFloat() / durationMs.toFloat(),
                onSeek = { fraction ->
                    PlayerController.seekTo((fraction * durationMs).toLong())
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(positionMs), style = MaterialTheme.typography.labelMedium)
                if (audioInfo.isNotEmpty()) {
                    Text(
                        text = audioInfo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Text(
                    "-" + formatTime(
                        (durationMs - positionMs).coerceAtLeast(0L)
                    ),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                RoundIconButton(
                    Icons.Rounded.SkipPrevious, "Previous", size = 56.dp
                ) {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    PlayerController.previous()
                }
                FilledIconButton(
                    onClick = {
                        haptics.performHapticFeedback(
                            androidx.compose.ui.hapticfeedback
                                .HapticFeedbackType.LongPress
                        )
                        PlayerController.togglePlayPause()
                    },
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(32.dp)
                ) {
                    Icon(
                        if (isPlaying) {
                            Icons.Rounded.Pause
                        } else {
                            Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        modifier = Modifier.size(36.dp)
                    )
                }
                RoundIconButton(
                    Icons.Rounded.SkipNext, "Next", size = 56.dp
                ) {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    PlayerController.next()
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            val shuffle by PlayerController.shuffle.collectAsState()
            val repeatMode by PlayerController.repeatMode.collectAsState()
            BackHandler(enabled = showLyrics) { showLyrics = false }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                RoundIconButton(
                    Icons.Rounded.Shuffle, "Shuffle",
                    tint = if (shuffle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        null
                    }
                ) {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    PlayerController.toggleShuffle()
                }
                RoundIconButton(
                    if (repeatMode == Player.REPEAT_MODE_ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    "Repeat",
                    tint = if (repeatMode != Player.REPEAT_MODE_OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        null
                    }
                ) {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    PlayerController.cycleRepeat()
                }
                RoundIconButton(
                    Icons.Rounded.Lyrics, "Lyrics",
                    tint = if (showLyrics) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        null
                    }
                ) {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    showLyrics = !showLyrics
                }
                RoundIconButton(Icons.Rounded.QueueMusic, "Queue") {
                    haptics.performHapticFeedback(
                        androidx.compose.ui.hapticfeedback
                            .HapticFeedbackType.TextHandleMove
                    )
                    onQueueChange(true)
                }
            }
        }
      }
    }
    val queueVisible by remember {
        androidx.compose.runtime.derivedStateOf {
            (expandState?.invoke() ?: 1f) > 1.01f
        }
    }
    if (queueVisible) {
        Surface(
            modifier = Modifier.fillMaxSize().statusBarsPadding()
                .graphicsLayer {
                    translationY = (2f -
                        (expandState?.invoke() ?: 2f)) *
                        size.height
                },
            color = MaterialTheme.colorScheme.background,
            shape = RoundedCornerShape(
                topStart = 24.dp,
                topEnd = 24.dp
            )
        ) {
            QueueList(
                onClose = { onQueueChange(false) },
                onOpen = { onQueueChange(true) },
                expandState = expandState,
                onQueueDrag = onQueueDrag
            )
        }
    }
    }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun QueueList(
    onClose: () -> Unit,
    onOpen: () -> Unit = {},
    expandState: (() -> Float)? = null,
    onQueueDrag: (Float) -> Unit = {}
) {
    val queue by PlayerController.queue.collectAsState()
    val currentIndex by PlayerController.currentIndex
        .collectAsState()
    var localQueue by remember {
        androidx.compose.runtime.mutableStateOf<List<Song>>(
            emptyList()
        )
    }
    var draggingKey by remember {
        androidx.compose.runtime.mutableStateOf<String?>(null)
    }
    var dragStartIndex by remember {
        androidx.compose.runtime.mutableIntStateOf(-1)
    }
    LaunchedEffect(queue) {
        if (draggingKey == null) localQueue = queue
    }
    val shownQueue = if (localQueue.isEmpty()) queue else localQueue
    val queueKeys = remember(shownQueue) {
        val seen = HashMap<Long, Int>()
        shownQueue.map { song ->
            val n = (seen[song.id] ?: 0) + 1
            seen[song.id] = n
            "${song.id}-$n"
        }
    }
    val listState = androidx.compose.foundation.lazy
        .rememberLazyListState(
            initialFirstVisibleItemIndex =
                (currentIndex - 2).coerceAtLeast(0)
        )
    LaunchedEffect(queue) {
        if (draggingKey == null &&
            listState.firstVisibleItemIndex > 0
        ) {
            listState.requestScrollToItem(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset
            )
        }
    }
    val queueHaptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    val reorderState = sh.calvin.reorderable
        .rememberReorderableLazyListState(listState) { from, to ->
            queueHaptics.performHapticFeedback(
                androidx.compose.ui.hapticfeedback
                    .HapticFeedbackType.TextHandleMove
            )
            localQueue = shownQueue.toMutableList().apply {
                add(to.index, removeAt(from.index))
            }
        }
    val nestedScroll = remember {
        object : androidx.compose.ui.input.nestedscroll
            .NestedScrollConnection {
            override fun onPreScroll(
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll
                    .NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                val atTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                return if (available.y > 0f && atTop &&
                    (expandState?.invoke() ?: 2f) > 1f
                ) {
                    onQueueDrag(available.y)
                    available
                } else {
                    androidx.compose.ui.geometry.Offset.Zero
                }
            }
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll
                    .NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                return if (available.y > 0f &&
                    (expandState?.invoke() ?: 2f) > 1f
                ) {
                    onQueueDrag(available.y)
                    available
                } else {
                    androidx.compose.ui.geometry.Offset.Zero
                }
            }
            override suspend fun onPreFling(
                available: androidx.compose.ui.unit.Velocity
            ): androidx.compose.ui.unit.Velocity {
                val e = expandState?.invoke() ?: 2f
                if (e >= 1.999f) {
                    return androidx.compose.ui.unit.Velocity.Zero
                }
                val close = available.y > 500f ||
                    (available.y > -500f && e < 1.5f)
                if (close) onClose() else onOpen()
                return available
            }
        }
    }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        shownQueue.getOrNull(currentIndex)?.let { current ->
            Row(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                    .clickable { onClose() }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Artwork(song = current, size = 48.dp)
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        current.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1
                    )
                    Text(
                        current.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Back to player"
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(R.string.queue) +
                    if (shownQueue.isNotEmpty()) {
                        "  ${currentIndex + 1}/${shownQueue.size}"
                    } else {
                        ""
                    },
                style = MaterialTheme.typography.headlineSmall
            )
            RoundIconButton(Icons.Rounded.Close, "Close") { onClose() }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f)
.nestedScroll(nestedScroll),
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(bottom = 16.dp)
        ) {
            itemsIndexed(
                shownQueue,
                key = { index, _ -> queueKeys[index] },
                contentType = { _, _ -> "queue" }
            ) { index, song ->
                val latestIndex by androidx.compose.runtime
                    .rememberUpdatedState(index)
                val latestKeys by androidx.compose.runtime
                    .rememberUpdatedState(queueKeys)
                var dragY by remember(queueKeys[index]) {
                    androidx.compose.runtime.mutableFloatStateOf(0f)
                }
                val dismissState = androidx.compose.material3
                    .rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value != androidx.compose.material3
                                    .SwipeToDismissBoxValue.Settled &&
                                index != currentIndex
                            ) {
                                PlayerController.removeFromQueue(latestIndex)
                                true
                            } else {
                                false
                            }
                        }
                    )
                ReorderableItem(
                    reorderState,
                    key = queueKeys[index]
                ) { isDragging ->
                val lift by androidx.compose.animation.core
                    .animateFloatAsState(
                        if (isDragging) 1f else 0f,
                        label = "queueLift"
                    )
                androidx.compose.material3.SwipeToDismissBox(
                    state = dismissState,
                    backgroundContent = {},
                    modifier = Modifier.graphicsLayer {
                        scaleX = 1f + 0.03f * lift
                        scaleY = scaleX
                        shadowElevation = 12.dp.toPx() * lift
                        shape = RoundedCornerShape(16.dp)
                    }
                ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (index == currentIndex) {
                                MaterialTheme.colorScheme.primary
                                    .copy(alpha = 0.12f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .clickable { PlayerController.jumpTo(latestIndex) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Artwork(song = song, size = 56.dp)
                    Spacer(modifier = Modifier.size(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            song.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (index == currentIndex) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                        Text(
                            song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            song.album,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = "Drag to reorder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(8.dp)
                            .draggableHandle(
                                onDragStarted = {
                                    draggingKey = latestKeys[latestIndex]
                                    dragStartIndex = latestIndex
                                    queueHaptics
                                        .performHapticFeedback(
                                            androidx.compose.ui
                                                .hapticfeedback
                                                .HapticFeedbackType
                                                .LongPress
                                        )
                                },
                                onDragStopped = {
                                    val finalIndex =
                                        latestKeys.indexOf(
                                            draggingKey
                                        )
                                    if (dragStartIndex >= 0 &&
                                        finalIndex >= 0 &&
                                        finalIndex != dragStartIndex
                                    ) {
                                        PlayerController
                                            .moveInQueue(
                                                dragStartIndex,
                                                finalIndex
                                            )
                                    }
                                    draggingKey = null
                                    dragStartIndex = -1
                                    queueHaptics
                                        .performHapticFeedback(
                                            androidx.compose.ui
                                                .hapticfeedback
                                                .HapticFeedbackType
                                                .TextHandleMove
                                        )
                                }
                            )
                    )
                }
                }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            PillButton(
                label = "Shuffle",
                icon = Icons.Rounded.Shuffle
            ) {
                listState.requestScrollToItem(
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset
                )
                PlayerController.toggleShuffle()
            }
        }
    }
}


private object BlurCache :
    android.util.LruCache<Long, androidx.compose.ui.graphics
        .ImageBitmap>(8)

@Composable
private fun BlurredBackground(song: Song) {
    val context = LocalContext.current
    var bitmap by remember {
        androidx.compose.runtime.mutableStateOf<
            androidx.compose.ui.graphics.ImageBitmap?
        >(null)
    }
    LaunchedEffect(song.id) {
        BlurCache[song.id]?.let { bitmap = it; return@LaunchedEffect }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val uri = android.net.Uri.parse(
                    "content://media/external/audio/media/" +
                        song.id
                )
                val source = if (
                    android.os.Build.VERSION.SDK_INT >= 29
                ) {
                    context.contentResolver.loadThumbnail(
                        uri,
                        android.util.Size(128, 128),
                        null
                    )
                } else {
                    null
                } ?: return@runCatching null
                val small = android.graphics.Bitmap
                    .createScaledBitmap(source, 48, 48, true)
                val pixels = IntArray(48 * 48)
                small.getPixels(pixels, 0, 48, 0, 0, 48, 48)
                repeat(3) {
                    val copy = pixels.copyOf()
                    for (y in 0 until 48) {
                        for (x in 0 until 48) {
                            var r = 0; var g = 0; var b = 0
                            var n = 0
                            for (dy in -1..1) {
                                for (dx in -1..1) {
                                    val nx = x + dx
                                    val ny = y + dy
                                    if (nx in 0 until 48 &&
                                        ny in 0 until 48
                                    ) {
                                        val c = copy[ny * 48 + nx]
                                        r += android.graphics.Color
                                            .red(c)
                                        g += android.graphics.Color
                                            .green(c)
                                        b += android.graphics.Color
                                            .blue(c)
                                        n++
                                    }
                                }
                            }
                            pixels[y * 48 + x] =
                                android.graphics.Color.rgb(
                                    r / n, g / n, b / n
                                )
                        }
                    }
                }
                android.graphics.Bitmap.createBitmap(
                    pixels, 48, 48,
                    android.graphics.Bitmap.Config.ARGB_8888
                ).asImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            BlurCache.put(song.id, loaded)
            bitmap = loaded
        }
    }
    androidx.compose.animation.Crossfade(
        targetState = bitmap,
        animationSpec = androidx.compose.animation.core
            .tween(400),
        label = "blurredBg"
    ) { image ->
        if (image != null) {
            androidx.compose.foundation.Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun WaveformSeekbar(song: Song, progress: Float, onSeek: (Float) -> Unit) {
    val context = LocalContext.current
    var peaks by remember(song.id) {
        androidx.compose.runtime.mutableStateOf(
            Waveform.cached(context, song.id) ?: emptyList()
        )
    }
    LaunchedEffect(song.id) {
        peaks = withContext(Dispatchers.IO) {
            runCatching {
                Waveform.compute(
                    context,
                    song,
                    priority = true,
                    onProgress = { partial -> peaks = partial }
                ) { isActive }
            }.getOrDefault(emptyList())
        }
    }
    var drag by remember(song.id) {
        androidx.compose.runtime.mutableStateOf<Float?>(null)
    }
    val grow by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (peaks.isEmpty()) 0.05f else 1f,
        animationSpec = androidx.compose.animation.core.tween(600),
        label = "waveformGrow"
    )
    val played = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    val waveformPlaying by PlayerController.isPlaying
        .collectAsState()
    var smooth by remember(song.id) {
        androidx.compose.runtime.mutableFloatStateOf(progress)
    }
    LaunchedEffect(progress, waveformPlaying) {
        smooth = progress
        if (!waveformPlaying || song.durationMs <= 0) {
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                smooth = (progress +
                    (now - start) / 1e6f / song.durationMs)
                    .coerceAtMost(1f)
            }
        }
    }
    val shown = drag ?: smooth
    val waveformHaptics = androidx.compose.ui.platform
        .LocalHapticFeedback.current
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxWidth()
    ) {
        if (drag != null) {
            val targetMs = (drag!! * song.durationMs).toLong()
            val deltaMs = targetMs - (progress * song.durationMs).toLong()
            val sign = if (deltaMs >= 0) "+" else "-"
            val absSec = kotlin.math.abs(deltaMs) / 1000
            Text(
                text = sign + (absSec / 60) + ":" +
                    (absSec % 60).toString().padStart(2, '0'),
                color = played,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.align(Alignment.TopStart)
                    .offset(
                        x = (maxWidth * drag!! - 24.dp)
                            .coerceIn(0.dp, maxWidth - 48.dp)
                    )
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .padding(top = 28.dp)
                .pointerInput(song.id) {
                    detectTapGestures { offset ->
                            waveformHaptics.performHapticFeedback(
                                androidx.compose.ui.hapticfeedback
                                    .HapticFeedbackType.TextHandleMove
                            )
                            onSeek(
                                (offset.x / size.width).coerceIn(0f, 1f)
                            )
                        }
                }
                .pointerInput(song.id) {
                    detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                drag = (offset.x / size.width)
                                    .coerceIn(0f, 1f)
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                drag = (change.position.x / size.width)
                                    .coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                waveformHaptics
                                    .performHapticFeedback(
                                        androidx.compose.ui
                                            .hapticfeedback
                                            .HapticFeedbackType
                                            .TextHandleMove
                                    )
                                drag?.let { onSeek(it) }
                                drag = null
                            },
                            onDragCancel = { drag = null }
                        )
                }
        ) {
            val bars = if (peaks.isEmpty()) List(96) { 0.05f } else peaks
            val barWidth = size.width / bars.size
            bars.forEachIndexed { index, peak ->
                val fraction = index.toFloat() / bars.size
                val near = if (drag == null) {
                    1f
                } else {
                    val distance = kotlin.math.abs(fraction - drag!!)
                    1f + (1f - (distance * 8f).coerceIn(0f, 1f)) * 0.6f
                }
                val height = (peak.coerceIn(0.05f, 1f) * near * grow)
                    .coerceAtMost(1f) * size.height
                drawRoundRect(
                    color = if (fraction <= shown) played else rest,
                    topLeft = Offset(
                        index * barWidth + barWidth * 0.2f,
                        (size.height - height) / 2f
                    ),
                    size = Size(barWidth * 0.6f, height),
                    cornerRadius = CornerRadius(
                        barWidth * 0.3f, barWidth * 0.3f
                    )
                )
            }
        }
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricsView(song: Song, positionMs: Long) {
    val context = LocalContext.current
    var lines by remember(song.id) {
        androidx.compose.runtime.mutableStateOf<List<uniffi.void_core.LyricLine>>(emptyList())
    }
    LaunchedEffect(song.id) {
        lines = withContext(Dispatchers.IO) {
            runCatching { Lyrics.load(context, song) }.getOrDefault(emptyList())
        }
    }
    var reload by remember(song.id) {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    LaunchedEffect(song.id, reload) {
        if (reload > 0) {
            lines = withContext(Dispatchers.IO) {
                runCatching { Lyrics.load(context, song) }.getOrDefault(emptyList())
            }
        }
    }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            Lyrics.import(context, song.id, uri)
            reload++
        }
    }
    var offsetMs by remember(song.id) {
        androidx.compose.runtime.mutableLongStateOf(
            context.getSharedPreferences("lyrics", android.content.Context.MODE_PRIVATE)
                .getLong("offset-${song.id}", 0L)
        )
    }
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = false,
            onClick = { picker.launch(arrayOf("*/*")) },
            label = { Text(stringResource(R.string.import_lrc)) }
        )
        FilterChip(
            selected = false,
            onClick = {
                offsetMs -= 500
                context.getSharedPreferences(
                    "lyrics", android.content.Context.MODE_PRIVATE
                ).edit().putLong("offset-${song.id}", offsetMs).apply()
            },
            label = { Text("-0.5s") }
        )
        FilterChip(
            selected = false,
            onClick = {
                offsetMs += 500
                context.getSharedPreferences(
                    "lyrics", android.content.Context.MODE_PRIVATE
                ).edit().putLong("offset-${song.id}", offsetMs).apply()
            },
            label = { Text("+0.5s") }
        )
    }
    if (lines.isEmpty()) {
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.no_lyrics),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return@Column
    }
    val currentIndex = lines.indexOfLast { it.timeMs + offsetMs <= positionMs }
    var selected by remember(song.id) {
        androidx.compose.runtime.mutableStateOf<Set<Int>>(emptySet())
    }
    if (selected.isNotEmpty()) {
        Text(
            text = stringResource(R.string.share_card),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable {
                ShareCard.share(
                    context,
                    song,
                    selected.sorted().map { lines[it].text }
                )
            }
        )
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(currentIndex) {
        if (currentIndex >= 0) {
            listState.animateScrollToItem(currentIndex)
        }
    }
    LazyColumn(state = listState, modifier = Modifier.height(220.dp)) {
        itemsIndexed(lines) { index, line ->
            val isCurrent = index == currentIndex
            val isRtl = line.text.any { it in '\u0590'..'\u08FF' }
            val lyricSize by androidx.compose.animation.core
                .animateFloatAsState(
                    targetValue = if (isCurrent) 20f else 16f,
                    animationSpec = androidx.compose.animation
                        .core.tween(250),
                    label = "lyricSize"
                )
            Text(
                text = line.text,
                fontSize = lyricSize.sp,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                textAlign = if (isRtl) TextAlign.End else TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (index in selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                        } else {
                            androidx.compose.ui.graphics.Color.Transparent
                        }
                    )
                    .combinedClickable(
                        onClick = { PlayerController.seekTo(line.timeMs) },
                        onLongClick = {
                            selected = if (index in selected) {
                                selected - index
                            } else {
                                selected + index
                            }
                        }
                    )
                    .padding(vertical = 6.dp)
            )
        }
    }
    }
}
