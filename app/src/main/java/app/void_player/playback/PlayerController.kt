package app.void_player.playback

import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.void_player.data.Song
import app.void_player.data.db.VoidDatabase
import app.void_player.data.toSong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

object PlayerController {

    private var controller: MediaController? = null
    private val scope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.Dispatchers.Main
    )
    private var pendingAction: ((MediaController) -> Unit)? = null
    private var appContext: Context? = null

    private val _currentSongId = MutableStateFlow<Long?>(null)
    val currentSongId: StateFlow<Long?> = _currentSongId
    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue

    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode

    private val _speed = MutableStateFlow(1f)
    val speed: StateFlow<Float> = _speed

    private val _skipSilence = MutableStateFlow(false)
    val skipSilence: StateFlow<Boolean> = _skipSilence

    private val _pitch = MutableStateFlow(1f)
    val pitch: StateFlow<Float> = _pitch

    fun setSpeed(value: Float) {
        _speed.value = value
        controller?.playbackParameters = PlaybackParameters(value, _pitch.value)
        persistAudio()
    }

    fun setPitch(value: Float) {
        _pitch.value = value
        controller?.playbackParameters = PlaybackParameters(_speed.value, value)
        persistAudio()
    }

    fun setSkipSilence(value: Boolean) {
        _skipSilence.value = value
        // Applied in the service via custom command-free path:
        // ExoPlayer skipSilence is set through the controller's
        // underlying player when available.
        persistAudio()
    }

    private fun persistAudio() {
        val context = appContext ?: return
        context.getSharedPreferences("audio", Context.MODE_PRIVATE).edit()
            .putFloat("speed", _speed.value)
            .putFloat("pitch", _pitch.value)
            .putBoolean("skip_silence", _skipSilence.value)
            .apply()
    }

    private fun restoreAudio(mediaController: MediaController) {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences("audio", Context.MODE_PRIVATE)
        _speed.value = prefs.getFloat("speed", 1f)
        _pitch.value = prefs.getFloat("pitch", 1f)
        _skipSilence.value = prefs.getBoolean("skip_silence", false)
        mediaController.playbackParameters = PlaybackParameters(_speed.value, _pitch.value)
    }

    private var sleepJob: kotlinx.coroutines.Job? = null
    private val _sleepMinutes = MutableStateFlow(0)
    val sleepMinutes: StateFlow<Int> = _sleepMinutes

    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        _sleepMinutes.value = minutes
        if (minutes <= 0) return
        sleepJob = scope.launch {
            kotlinx.coroutines.delay(minutes * 60_000L)
            controller?.pause()
            _sleepMinutes.value = 0
        }
    }

    private var originalOrder: List<Song> = emptyList()

    fun toggleShuffle() {
        val mediaController = controller ?: return
        val queue = _queue.value
        val from = mediaController.currentMediaItemIndex + 1
        if (from > queue.size) return
        val enable = !_shuffle.value
        val upcoming = queue.drop(from)
        val next = if (enable) {
            originalOrder = queue
            if (upcoming.size > 1) {
                val order = uniffi.void_core.smartShuffle(
                    upcoming.map { "${it.artist}|${it.album}" },
                    System.currentTimeMillis().toULong()
                )
                order.map { upcoming[it.toInt()] }
            } else {
                upcoming
            }
        } else {
            val rank = originalOrder.withIndex()
                .associate { it.value.id to it.index }
            upcoming.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
        }
        mediaController.shuffleModeEnabled = false
        if (next.isNotEmpty()) {
            mediaController.replaceMediaItems(
                from, queue.size, next.map { it.toMediaItem() }
            )
        }
        _queue.value = queue.take(from) + next
        _shuffle.value = enable
        persist()
        persistModes()
    }

    fun cycleRepeat() {
        val mediaController = controller ?: return
        _repeatMode.value = when (_repeatMode.value) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        mediaController.repeatMode = _repeatMode.value
        persistModes()
    }

    private fun persistModes() {
        val context = appContext ?: return
        context.getSharedPreferences("queue", Context.MODE_PRIVATE).edit()
            .putBoolean("shuffle", _shuffle.value)
            .putInt("repeat", _repeatMode.value)
            .apply()
    }

    private fun restoreModes(mediaController: MediaController) {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences("queue", Context.MODE_PRIVATE)
        _shuffle.value = prefs.getBoolean("shuffle", false)
        _repeatMode.value = prefs.getInt("repeat", Player.REPEAT_MODE_OFF)
        mediaController.shuffleModeEnabled = false
        mediaController.repeatMode = _repeatMode.value
    }

    fun ensureConnected(context: Context) {
        appContext = context.applicationContext
        if (controller == null) connect(context)
    }

    fun togglePlayPause() {
        val mediaController = controller ?: return
        if (mediaController.isPlaying) mediaController.pause() else mediaController.play()
    }

    private var fadeJob: kotlinx.coroutines.Job? = null

    fun startCrossfadeMonitor(context: Context) {
        if (fadeJob != null) return
        fadeJob = scope.launch {
            while (true) {
                kotlinx.coroutines.delay(500)
                val mediaController = controller ?: continue
                val seconds = context.getSharedPreferences(
                    "audio", Context.MODE_PRIVATE
                ).getInt("crossfade", 0)
                if (seconds <= 0 || !mediaController.isPlaying) {
                    if (mediaController.volume != 1f) {
                        mediaController.volume = 1f
                    }
                    continue
                }
                val remaining = mediaController.duration -
                    mediaController.currentPosition
                val fadeMs = seconds * 1000L
                mediaController.volume = when {
                    remaining in 0..fadeMs ->
                        (remaining.toFloat() / fadeMs).coerceIn(0f, 1f)
                    mediaController.currentPosition in 0..fadeMs ->
                        (mediaController.currentPosition.toFloat() / fadeMs)
                            .coerceIn(0f, 1f)
                    else -> 1f
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
    }

    fun positionMs(): Long = controller?.currentPosition ?: 0L

    fun next() {
        controller?.seekToNextMediaItem()
    }

    fun previous() {
        controller?.seekToPreviousMediaItem()
    }

    fun play(context: Context, song: Song) = playQueue(context, listOf(song), 0)

    fun playQueue(context: Context, songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) return
        val current = _currentSong.value
        if (current != null && songs.getOrNull(startIndex)?.id == current.id &&
            _queue.value.map { it.id } == songs.map { it.id }
        ) {
            togglePlayPause()
            return
        }
        withController(context) { mediaController ->
            _queue.value = songs
            mediaController.setMediaItems(songs.map { it.toMediaItem() }, startIndex, 0L)
            mediaController.prepare()
            mediaController.play()
            persist()
        }
    }

    fun playNext(context: Context, song: Song) {
        withController(context) { mediaController ->
            val insertAt = (mediaController.currentMediaItemIndex + 1)
                .coerceIn(0, _queue.value.size)
            _queue.value = _queue.value.toMutableList().apply { add(insertAt, song) }
            mediaController.addMediaItem(insertAt, song.toMediaItem())
            mediaController.prepare()
            _currentIndex.value = mediaController.currentMediaItemIndex
            _currentSong.value = _queue.value.getOrNull(_currentIndex.value)
            persist()
        }
    }

    fun addToQueue(context: Context, song: Song) {
        withController(context) { mediaController ->
            _queue.value = _queue.value + song
            mediaController.addMediaItem(song.toMediaItem())
            mediaController.prepare()
            persist()
        }
    }

    fun moveInQueue(from: Int, to: Int) {
        val mediaController = controller ?: return
        if (from !in _queue.value.indices || to !in _queue.value.indices) return
        _queue.value = _queue.value.toMutableList().apply {
            add(to, removeAt(from))
        }
        mediaController.moveMediaItem(from, to)
        _currentIndex.value = mediaController.currentMediaItemIndex
        _currentSong.value = _queue.value.getOrNull(_currentIndex.value)
        persist()
    }

    fun removeFromQueue(index: Int) {
        val mediaController = controller ?: return
        if (index !in _queue.value.indices) return
        _queue.value = _queue.value.filterIndexed { i, _ -> i != index }
        mediaController.removeMediaItem(index)
        _currentIndex.value = mediaController.currentMediaItemIndex
        _currentSong.value = _queue.value.getOrNull(_currentIndex.value)
        persist()
    }

    fun jumpTo(index: Int) {
        val mediaController = controller ?: return
        if (index !in _queue.value.indices) return
        _currentIndex.value = index
        mediaController.seekTo(index, 0L)
        mediaController.play()
    }

    private fun withController(context: Context, action: (MediaController) -> Unit) {
        appContext = context.applicationContext
        val mediaController = controller
        if (mediaController == null) {
            pendingAction = action
            connect(context)
        } else {
            action(mediaController)
        }
    }

    private fun connect(context: Context) {
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        future.addListener(
            {
                val mediaController = future.get()
                controller = mediaController
                mediaController.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _isPlaying.value = isPlaying
                    }

                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        val id = mediaItem?.mediaId?.toLongOrNull()
                        _currentSongId.value = id
                        _currentIndex.value =
                            mediaController.currentMediaItemIndex
                        _currentSong.value =
                            _queue.value.getOrNull(
                                _currentIndex.value
                            )
                        persist()
                    }
                })
                restoreModes(mediaController)
                restoreAudio(mediaController)
                startCrossfadeMonitor(app)
                val pending = pendingAction
                pendingAction = null
                if (pending != null) {
                    pending(mediaController)
                } else {
                    restore(mediaController)
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun persist() {
        val context = appContext ?: return
        val index = controller?.currentMediaItemIndex ?: 0
        context.getSharedPreferences("queue", Context.MODE_PRIVATE).edit()
            .putString("ids", _queue.value.joinToString(",") { it.id.toString() })
            .putInt("index", index)
            .apply()
    }

    private fun restore(mediaController: MediaController) {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences("queue", Context.MODE_PRIVATE)
        val ids = prefs.getString("ids", null)
            ?.split(",")?.mapNotNull { it.toLongOrNull() }
            ?: return
        if (ids.isEmpty()) return
        scope.launch {
            val rows = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO
            ) {
                VoidDatabase.get(context).songDao().byIds(ids)
            }
            val byId = rows.associateBy { it.id }
            val songs = ids.mapNotNull { byId[it]?.toSong() }
            if (songs.isEmpty()) return@launch
            val index = prefs.getInt("index", 0).coerceIn(0, songs.lastIndex)
            _queue.value = songs
            _currentSong.value = songs[index]
            _currentSongId.value = songs[index].id
            _currentIndex.value = index
            mediaController.setMediaItems(
                songs.map { it.toMediaItem() }, index, 0L
            )
            mediaController.prepare()
        }
    }

    private fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
        .setUri(uri)
        .setMediaId(id.toString())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .build()
        )
        .build()
}
