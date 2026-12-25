package app.void_player.ui.player

import androidx.activity.compose.BackHandler

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import app.void_player.ui.albumArtUri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import app.void_player.data.AudioInfo
import app.void_player.data.Lyrics
import app.void_player.ui.Artwork
import app.void_player.data.Waveform
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

@Composable
fun MiniPlayer(song: Song, backdrop: LayerBackdrop, onOpen: () -> Unit) {
    val isPlaying by PlayerController.isPlaying.collectAsState()
    GlassSurface(
        backdrop = backdrop,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -80f) onOpen() }
                ) { _, dragAmount -> total += dragAmount }
            }
            .clickable { onOpen() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Artwork(song = song, size = 44.dp)
            Spacer(modifier = Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = { PlayerController.togglePlayPause() }) {
                Icon(
                    painter = painterResource(
                        if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                    ),
                    contentDescription = stringResource(
                        if (isPlaying) R.string.pause else R.string.play
                    )
                )
            }
            IconButton(onClick = { PlayerController.next() }) {
                Icon(
                    painter = painterResource(R.drawable.ic_next),
                    contentDescription = stringResource(R.string.next)
                )
            }
        }
    }
}

@Composable
fun FullPlayer(song: Song, onClose: () -> Unit) {
    val isPlaying by PlayerController.isPlaying.collectAsState()
    var positionMs by remember(song.id) { mutableLongStateOf(0L) }
    LaunchedEffect(song.id, isPlaying) {
        while (true) {
            positionMs = PlayerController.positionMs()
            delay(500)
        }
    }
    val durationMs = song.durationMs.coerceAtLeast(1L)
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total > 120f) onClose() }
                ) { _, dragAmount -> total += dragAmount }
            },
        color = MaterialTheme.colorScheme.background
    ) {
      Box(modifier = Modifier.fillMaxSize()) {
        if (Build.VERSION.SDK_INT >= 31) {
            AsyncImage(
                model = albumArtUri(song.albumId),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(64.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Artwork(song = song, size = 300.dp)
            Spacer(modifier = Modifier.height(32.dp))
            Text(song.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                song.artist,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            val infoContext = LocalContext.current
            var audioInfo by remember(song.id) {
                androidx.compose.runtime.mutableStateOf("")
            }
            LaunchedEffect(song.id) {
                audioInfo = withContext(Dispatchers.IO) {
                    AudioInfo.describe(infoContext, song)
                }
            }
            if (audioInfo.isNotEmpty()) {
                Text(
                    text = audioInfo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                Text(formatTime(durationMs), style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.height(16.dp))
            var showQueue by remember { androidx.compose.runtime.mutableStateOf(false) }
            BackHandler(enabled = showQueue) { showQueue = false }
            if (showQueue) {
                QueueList(onClose = { showQueue = false })
                return@Surface
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { PlayerController.previous() }, modifier = Modifier.size(56.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_previous),
                    contentDescription = stringResource(R.string.previous),
                    modifier = Modifier.size(36.dp)
                )
            }
            IconButton(
                onClick = { PlayerController.togglePlayPause() },
                modifier = Modifier.size(72.dp)
            ) {
                Icon(
                    painter = painterResource(
                        if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                    ),
                    contentDescription = stringResource(
                        if (isPlaying) R.string.pause else R.string.play
                    ),
                    modifier = Modifier.size(48.dp)
                )
            }
            IconButton(onClick = { PlayerController.next() }, modifier = Modifier.size(56.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_next),
                    contentDescription = stringResource(R.string.next),
                    modifier = Modifier.size(36.dp)
                )
            }
            }
            Spacer(modifier = Modifier.height(16.dp))
            val shuffle by PlayerController.shuffle.collectAsState()
            val repeatMode by PlayerController.repeatMode.collectAsState()
            Row {
                Text(
                    text = stringResource(
                        if (shuffle) R.string.shuffle_on else R.string.shuffle_off
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (shuffle) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.clickable { PlayerController.toggleShuffle() }
                )
                Text(
                    text = stringResource(
                        when (repeatMode) {
                            Player.REPEAT_MODE_ALL -> R.string.repeat_all
                            Player.REPEAT_MODE_ONE -> R.string.repeat_one
                            else -> R.string.repeat_off
                        }
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (repeatMode != Player.REPEAT_MODE_OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .padding(start = 32.dp)
                        .clickable { PlayerController.cycleRepeat() }
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.queue),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable { showQueue = true }
            )
            Spacer(modifier = Modifier.height(16.dp))
            var showLyrics by remember(song.id) {
                androidx.compose.runtime.mutableStateOf(false)
            }
            Text(
                text = stringResource(R.string.lyrics),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable { showLyrics = !showLyrics }
            )
            BackHandler(enabled = showLyrics) { showLyrics = false }
            if (showLyrics) {
                LyricsView(song = song, positionMs = positionMs)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.close),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable { onClose() }
            )
        }
      }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = ms / 1000
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun QueueList(onClose: () -> Unit) {
    val queue by PlayerController.queue.collectAsState()
    val currentId by PlayerController.currentSongId.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text(stringResource(R.string.queue), style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))
        LazyColumn(modifier = Modifier.weight(1f)) {
            itemsIndexed(queue, key = { index, song -> "$index-${song.id}" }) { index, song ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { PlayerController.jumpTo(index) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            song.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (song.id == currentId) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                        Text(
                            song.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        stringResource(R.string.move_up),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clickable { PlayerController.moveInQueue(index, index - 1) }
                            .padding(8.dp)
                    )
                    Text(
                        stringResource(R.string.move_down),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clickable { PlayerController.moveInQueue(index, index + 1) }
                            .padding(8.dp)
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.close),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable { onClose() }
        )
    }
}


@Composable
private fun WaveformSeekbar(song: Song, progress: Float, onSeek: (Float) -> Unit) {
    val context = LocalContext.current
    var peaks by remember(song.id) {
        androidx.compose.runtime.mutableStateOf<List<Float>>(emptyList())
    }
    LaunchedEffect(song.id) {
        peaks = withContext(Dispatchers.IO) {
            runCatching { Waveform.compute(context, song) }.getOrDefault(emptyList())
        }
    }
    val played = MaterialTheme.colorScheme.primary
    val rest = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .pointerInput(song.id) {
                detectTapGestures { offset ->
                    onSeek((offset.x / size.width).coerceIn(0f, 1f))
                }
            }
    ) {
        val bars = if (peaks.isEmpty()) List(64) { 0.15f } else peaks
        val barWidth = size.width / bars.size
        bars.forEachIndexed { index, peak ->
            val height = (peak.coerceIn(0.05f, 1f)) * size.height
            drawRoundRect(
                color = if (index.toFloat() / bars.size <= progress) played else rest,
                topLeft = Offset(
                    index * barWidth + barWidth * 0.2f,
                    (size.height - height) / 2f
                ),
                size = Size(barWidth * 0.6f, height),
                cornerRadius = CornerRadius(barWidth * 0.3f, barWidth * 0.3f)
            )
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
    Row {
        Text(
            text = stringResource(R.string.import_lrc),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .clickable { picker.launch(arrayOf("*/*")) }
                .padding(end = 24.dp)
        )
        Text(
            text = "-0.5s",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .clickable {
                    offsetMs -= 500
                    context.getSharedPreferences(
                        "lyrics", android.content.Context.MODE_PRIVATE
                    ).edit().putLong("offset-${song.id}", offsetMs).apply()
                }
                .padding(end = 16.dp)
        )
        Text(
            text = "+0.5s",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clickable {
                offsetMs += 500
                context.getSharedPreferences(
                    "lyrics", android.content.Context.MODE_PRIVATE
                ).edit().putLong("offset-${song.id}", offsetMs).apply()
            }
        )
    }
    if (lines.isEmpty()) {
        Text(
            text = stringResource(R.string.no_lyrics),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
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
            Text(
                text = line.text,
                fontSize = if (isCurrent) 20.sp else 16.sp,
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.onSurface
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
