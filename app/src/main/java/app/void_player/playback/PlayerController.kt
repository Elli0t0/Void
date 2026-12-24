package app.void_player.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import app.void_player.data.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object PlayerController {

    private var player: ExoPlayer? = null

    private val _currentSongId = MutableStateFlow<Long?>(null)
    val currentSongId: StateFlow<Long?> = _currentSongId

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying

    fun play(context: Context, song: Song) {
        val exo = player ?: ExoPlayer.Builder(context.applicationContext).build().also {
            it.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }
            })
            player = it
        }
        if (_currentSongId.value == song.id) {
            if (exo.isPlaying) exo.pause() else exo.play()
            return
        }
        _currentSongId.value = song.id
        exo.setMediaItem(MediaItem.fromUri(song.uri))
        exo.prepare()
        exo.play()
    }
}
