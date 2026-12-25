package app.void_player.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Build

object AudioInfo {

    data class Quality(
        val format: String,
        val kbps: Int,
        val hz: Int,
        val bits: Int
    )

    fun quality(context: Context, song: Song): Quality {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, song.uri)
            fun num(key: Int) =
                retriever.extractMetadata(key)?.toIntOrNull() ?: 0
            val api31 = Build.VERSION.SDK_INT >= 31
            val bitrate = num(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                .takeIf { it > 0 }
                ?: (song.sizeBytes * 8000 /
                    song.durationMs.coerceAtLeast(1)).toInt()
            Quality(
                format = song.mimeType.substringAfter('/')
                    .removePrefix("x-").uppercase(),
                kbps = bitrate / 1000,
                hz = if (api31) {
                    num(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                } else {
                    0
                },
                bits = if (api31) {
                    num(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)
                } else {
                    0
                }
            )
        } catch (e: Exception) {
            Quality("", 0, 0, 0)
        } finally {
            retriever.release()
        }
    }

    fun describe(context: Context, song: Song): String {
        val q = quality(context, song)
        val parts = mutableListOf<String>()
        if (q.format.isNotEmpty()) parts += q.format
        if (q.kbps > 0) parts += "${q.kbps} kb/s"
        if (q.hz > 0) {
            val khz = q.hz / 1000.0
            parts += if (khz % 1.0 == 0.0) {
                "${khz.toInt()} kHz"
            } else {
                "$khz kHz"
            }
        }
        if (q.bits > 0) parts += "${q.bits}-bit"
        return parts.joinToString(" · ")
    }
}
