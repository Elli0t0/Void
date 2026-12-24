package app.void_player.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File
import uniffi.void_core.LyricLine
import uniffi.void_core.parseLrc

object Lyrics {
    /** Sidecar .lrc next to the audio file, parsed in Rust. */
    fun load(context: Context, song: Song): List<LyricLine> {
        val path = queryPath(context, song.id) ?: return emptyList()
        val lrc = File(path.substringBeforeLast('.') + ".lrc")
        if (!lrc.exists()) return emptyList()
        return runCatching { parseLrc(lrc.readText()) }.getOrDefault(emptyList())
    }

    private fun queryPath(context: Context, songId: Long): String? {
        val uri = Uri.parse("content://media/external/audio/media/$songId")
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.Audio.Media.DATA),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) return cursor.getString(0)
        }
        return null
    }
}
