package app.void_player.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri

object AudioInfo {
    fun describe(context: Context, song: Song): String {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(
                context,
                Uri.parse("content://media/external/audio/media/${song.id}"),
                null
            )
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (!mime.startsWith("audio/")) continue
                val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else {
                    0
                }
                val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else {
                    0
                }
                val bitrate = if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                    format.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                } else {
                    0
                }
                return "$mime · ${sampleRate} Hz · $channels ch · $bitrate kbps"
            }
            ""
        } catch (e: Exception) {
            ""
        } finally {
            extractor.release()
        }
    }
}
