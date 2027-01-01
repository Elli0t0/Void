package app.void_player.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File
import uniffi.void_core.LyricLine
import uniffi.void_core.id3Lyrics
import uniffi.void_core.parseLrc

object Lyrics {
    /** Sidecar .lrc next to the audio file, parsed in Rust. */
    fun load(context: Context, song: Song): List<LyricLine> {
        val imported = File(context.filesDir, "lyrics/${song.id}.lrc")
        if (imported.exists()) {
            return runCatching { parseLrc(imported.readText()) }
                .getOrDefault(emptyList())
        }
        embedded(context, song)?.let { return it }
        val path = queryPath(context, song.id) ?: return lrclib(context, song)
        val lrc = File(path.substringBeforeLast('.') + ".lrc")
        if (lrc.exists()) {
            return runCatching { parseLrc(lrc.readText()) }
                .getOrDefault(emptyList())
        }
        return lrclib(context, song)
    }

    private fun lrclib(context: Context, song: Song): List<LyricLine> {
        val url = android.net.Uri.parse("https://lrclib.net/api/get")
            .buildUpon()
            .appendQueryParameter("artist_name", song.artist)
            .appendQueryParameter("track_name", song.title)
            .appendQueryParameter("album_name", song.album)
            .appendQueryParameter("duration", (song.durationMs / 1000).toString())
            .build().toString()
        val text = runCatching {
            val c = java.net.URL(url).openConnection()
                as java.net.HttpURLConnection
            c.setRequestProperty("User-Agent", "Void/1.10 (local player)")
            c.connectTimeout = 5000; c.readTimeout = 5000
            c.inputStream.bufferedReader().readText()
        }.getOrNull() ?: return emptyList()
        var synced = org.json.JSONObject(text)
            .optString("syncedLyrics")
        if (synced.isBlank()) {
            val q = android.net.Uri.parse("https://lrclib.net/api/search")
                .buildUpon()
                .appendQueryParameter("track_name", song.title)
                .appendQueryParameter("artist_name", song.artist)
                .build().toString()
            val arr = runCatching {
                val c = java.net.URL(q).openConnection()
                    as java.net.HttpURLConnection
                c.setRequestProperty("User-Agent", "Void/1.10 (local player)")
                c.connectTimeout = 5000; c.readTimeout = 5000
                org.json.JSONArray(c.inputStream.bufferedReader().readText())
            }.getOrNull()
            if (arr != null && arr.length() > 0) {
                synced = arr.getJSONObject(0).optString("syncedLyrics")
                if (synced.isBlank()) {
                    synced = arr.getJSONObject(0).optString("plainLyrics")
                }
            }
        }
        if (synced.isBlank()) return emptyList()
        val f = File(context.filesDir, "lyrics/${song.id}.lrc")
        f.parentFile?.mkdirs(); f.writeText(synced)
        return runCatching { parseLrc(synced) }.getOrDefault(emptyList())
    }

    /** Embedded ID3 USLT lyrics, parsed in Rust. */
    private fun embedded(context: Context, song: Song): List<LyricLine>? {
        val uri = Uri.parse("content://media/external/audio/media/${song.id}")
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(10)
                if (input.read(header) < 10) return@use null
                val size = ((header[6].toInt() and 0x7f) shl 21) or
                    ((header[7].toInt() and 0x7f) shl 14) or
                    ((header[8].toInt() and 0x7f) shl 7) or
                    (header[9].toInt() and 0x7f)
                val rest = ByteArray(size.coerceAtMost(2_000_000))
                var read = 0
                while (read < rest.size) {
                    val chunk = input.read(rest, read, rest.size - read)
                    if (chunk < 0) break
                    read += chunk
                }
                header + rest.copyOf(read)
            }
        }.getOrNull() ?: return null
        val text = id3Lyrics(bytes)
        if (text.isBlank()) return null
        val synced = parseLrc(text)
        if (synced.isNotEmpty()) return synced
        return text.lines().filter { it.isNotBlank() }
            .map { LyricLine(0L, it) }
    }

    fun import(context: Context, songId: Long, uri: Uri) {
        val dir = File(context.filesDir, "lyrics").apply { mkdirs() }
        context.contentResolver.openInputStream(uri)?.use { input ->
            File(dir, "$songId.lrc").outputStream().use { input.copyTo(it) }
        }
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
