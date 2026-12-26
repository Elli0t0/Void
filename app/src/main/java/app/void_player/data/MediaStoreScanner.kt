package app.void_player.data

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaStoreScanner {

    suspend fun scan(context: Context): List<Song> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE
        )
        if (Build.VERSION.SDK_INT >= 29) {
            projection += MediaStore.Audio.Media.RELATIVE_PATH
        }
        if (Build.VERSION.SDK_INT >= 30) {
            projection += MediaStore.Audio.Media.GENRE
        }
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val songs = mutableListOf<Song>()
        context.contentResolver.query(
            collection, projection.toTypedArray(), selection, null, sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            val genreCol = if (Build.VERSION.SDK_INT >= 30) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else {
                -1
            }
            val minDurationMs = context
                .getSharedPreferences("library", Context.MODE_PRIVATE)
                .getInt("min_duration_s", 30) * 1000L
            val excludedFolders = context
                .getSharedPreferences("library", Context.MODE_PRIVATE)
                .getString("excluded_folders", "")
                ?.split(",")
                ?.map { it.trim().lowercase() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList()
            while (cursor.moveToNext()) {
                val durationMs = cursor.getLong(durationCol)
                val folder = if (pathCol >= 0) {
                    (cursor.getString(pathCol) ?: "").trimEnd('/')
                } else {
                    ""
                }
                if (isExcluded(folder, durationMs, excludedFolders, minDurationMs)) continue
                val id = cursor.getLong(idCol)
                songs += Song(
                    id = id,
                    title = cursor.getString(titleCol) ?: "",
                    artist = cursor.getString(artistCol)
                        ?.takeUnless { it == "<unknown>" }
                        ?: "Unknown artist",
                    album = cursor.getString(albumCol) ?: "",
                    durationMs = durationMs,
                    dateModified = cursor.getLong(modifiedCol),
                    albumId = cursor.getLong(albumIdCol),
                    genre = if (genreCol >= 0) cursor.getString(genreCol) ?: "" else "",
                    folder = folder,
                    dateAdded = cursor.getLong(addedCol),
                    year = cursor.getInt(yearCol),
                    mimeType = cursor.getString(mimeCol) ?: "",
                    sizeBytes = cursor.getLong(sizeCol),
                    uri = ContentUris.withAppendedId(collection, id)
                )
            }
        }
        songs
    }

    private fun isExcluded(
        folder: String,
        durationMs: Long,
        excludedFolders: List<String>,
        minDurationMs: Long = 30_000
    ): Boolean {
        if (durationMs in 1 until minDurationMs) return true
        val lower = folder.lowercase()
        val recordingWords = listOf(
            "recording", "recordings", "voice", "call", "calls",
            "whatsapp audio", "telegram audio"
        )
        if (recordingWords.any { lower.contains(it) }) return true
        return excludedFolders.any { lower.contains(it) }
    }
}
