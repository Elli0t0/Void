package app.void_player.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import app.void_player.data.db.SongEntity
import app.void_player.data.db.VoidDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SongRepository(context: Context) {

    private val dao = VoidDatabase.get(context).songDao()

    val songs: Flow<List<Song>> = dao.observeAll().map { rows ->
        rows.map { row ->
            Song(
                id = row.id,
                title = row.title,
                artist = row.artist,
                album = row.album,
                durationMs = row.durationMs,
                uri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    row.id
                )
            )
        }
    }

    /** Incremental scan: upsert new/changed rows, delete removed ones. */
    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        val scanned = MediaStoreScanner.scan(context)
        val cached = dao.idAndModified().associateBy { it.id }
        val changed = scanned.filter {
            val row = cached[it.id]
            row == null || row.dateModified != it.dateModified || row.albumId == 0L || row.folder.isEmpty()
        }
        if (changed.isNotEmpty()) {
            dao.upsertAll(changed.map { song ->
                SongEntity(
                    id = song.id,
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    durationMs = song.durationMs,
                    dateModified = song.dateModified,
                    albumId = song.albumId,
                    genre = song.genre,
                    folder = song.folder
                )
            })
        }
        val scannedIds = scanned.mapTo(mutableSetOf()) { it.id }
        val removed = cached.keys.filter { it !in scannedIds }
        if (removed.isNotEmpty()) {
            dao.deleteByIds(removed)
        }
    }
}
