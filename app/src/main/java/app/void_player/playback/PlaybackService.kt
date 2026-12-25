package app.void_player.playback

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import app.void_player.R
import app.void_player.data.db.HistoryEntity
import app.void_player.data.db.VoidDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@UnstableApi
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var prefsListener: SharedPreferences.OnSharedPreferenceChangeListener? = null

    override fun onCreate() {
        super.onCreate()
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        EqState.load(this)
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(EqProcessor()))
                    .build()
            }
        }
        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        val prefs = getSharedPreferences("audio", Context.MODE_PRIVATE)
        player.skipSilenceEnabled = prefs.getBoolean("skip_silence", false)
        prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { changed, key ->
            if (key == "skip_silence") {
                player.skipSilenceEnabled = changed.getBoolean("skip_silence", false)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        var countedSongId: Long? = null
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(
                mediaItem: MediaItem?,
                reason: Int
            ) {
                val songId = mediaItem?.mediaId?.toLongOrNull() ?: return
                countedSongId = null
                // Widget update on track change.
                val widgetIntent = Intent(
                    android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE
                ).setClass(
                    this@PlaybackService,
                    app.void_player.widget.VoidWidget::class.java
                )
                val widgetManager =
                    android.appwidget.AppWidgetManager.getInstance(
                        this@PlaybackService
                    )
                val widgetIds = widgetManager.getAppWidgetIds(
                    android.content.ComponentName(
                        this@PlaybackService,
                        app.void_player.widget.VoidWidget::class.java
                    )
                )
                widgetIntent.putExtra(
                    android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS,
                    widgetIds
                )
                sendBroadcast(widgetIntent)
                CoroutineScope(Dispatchers.IO).launch {
                    // ReplayGain on every track change.
                    EqState.replayGainDb = if (
                        prefs.getBoolean("replaygain", false)
                    ) {
                        try {
                            val uri = android.net.Uri.parse(
                                "content://media/external/audio/media/$songId"
                            )
                            val bytes = contentResolver.openInputStream(uri)
                                ?.use { it.readNBytes(262144) }
                                ?: ByteArray(0)
                            uniffi.void_core.replaygainDb(bytes)
                        } catch (e: Exception) {
                            0f
                        }
                    } else {
                        0f
                    }
                }
                CoroutineScope(Dispatchers.Main).launch {
                    // Count a play after 30s or 50% of the track.
                    // Player must be accessed on the main thread.
                    while (true) {
                        delay(1000)
                        if (player.currentMediaItem?.mediaId
                                ?.toLongOrNull() != songId
                        ) {
                            break
                        }
                        val duration = player.duration
                        val position = player.currentPosition
                        val threshold = if (duration > 0) {
                            minOf(30_000L, duration / 2)
                        } else {
                            30_000L
                        }
                        if (position >= threshold &&
                            countedSongId != songId
                        ) {
                            countedSongId = songId
                            withContext(Dispatchers.IO) {
                                VoidDatabase.get(this@PlaybackService)
                                    .historyDao().insert(
                                        HistoryEntity(
                                            songId = songId,
                                            playedAt =
                                                System.currentTimeMillis()
                                        )
                                    )
                            }
                            break
                        }
                    }
                }
            }
        })
        val closeCommand = SessionCommand("close", android.os.Bundle.EMPTY)
        session = MediaSession.Builder(this, player)
            .setCallback(object : MediaSession.Callback {
                override fun onConnect(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo
                ): MediaSession.ConnectionResult {
                    val commands =
                        MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                            .buildUpon()
                            .add(closeCommand)
                            .build()
                    return MediaSession.ConnectionResult.accept(
                        commands,
                        MediaSession.ConnectionResult
                            .DEFAULT_PLAYER_COMMANDS
                    )
                }

                override fun onCustomCommand(
                    session: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    customCommand: SessionCommand,
                    args: android.os.Bundle
                ): ListenableFuture<SessionResult> {
                    if (customCommand.customAction == "close") {
                        session.player.stop()
                        session.player.clearMediaItems()
                        stopSelf()
                    }
                    return Futures.immediateFuture(
                        SessionResult(SessionResult.RESULT_SUCCESS)
                    )
                }
            })
            .build()
        session?.setCustomLayout(
            listOf(
                CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                    .setSessionCommand(closeCommand)
                    .setIconResId(R.drawable.ic_close)
                    .setDisplayName("Close")
                    .build()
            )
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
