package app.void_player.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import app.void_player.data.db.FavoriteEntity
import app.void_player.data.db.PlaylistEntity
import app.void_player.data.db.PlaylistSongEntity
import app.void_player.data.db.SongEntity
import app.void_player.data.db.VoidDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SongRepository private constructor(context: Context) {

    companion object {
        @Volatile
        private var instance: SongRepository? = null

        operator fun invoke(context: Context): SongRepository =
            instance ?: synchronized(this) {
                instance ?: SongRepository(
                    context.applicationContext
                ).also { instance = it }
            }
    }

    private val dao = VoidDatabase.get(context).songDao()
    private val playlistDao = VoidDatabase.get(context).playlistDao()

    val playlists = playlistDao.observePlaylists()
    val favoriteIds = playlistDao.observeFavoriteIds()

    fun playlistSongIds(playlistId: Long) = playlistDao.observePlaylistSongIds(playlistId)

    suspend fun createPlaylist(name: String): Long =
        playlistDao.insertPlaylist(PlaylistEntity(name = name))

    suspend fun deletePlaylist(playlist: PlaylistEntity) =
        playlistDao.deletePlaylist(playlist)

    suspend fun addToPlaylist(playlistId: Long, songId: Long) {
        val position = playlistDao.maxPosition(playlistId) + 1
        runCatching {
            playlistDao.insertPlaylistSong(
                PlaylistSongEntity(playlistId, songId, position)
            )
        }
    }

    suspend fun removeFromPlaylist(playlistId: Long, songId: Long) =
        playlistDao.removePlaylistSong(playlistId, songId)

    suspend fun setFavorite(songId: Long, favorite: Boolean) {
        if (favorite) {
            runCatching { playlistDao.insertFavorite(FavoriteEntity(songId)) }
        } else {
            playlistDao.deleteFavorite(songId)
        }
    }

    suspend fun updateTags(song: Song, title: String, artist: String, album: String) {
        dao.updateTags(song.id, title, artist, album)
    }

    val songs: Flow<List<Song>> = dao.observeAll().map { rows ->
        rows.map { it.toSong() }
    }

    /** Incremental scan: upsert new/changed rows, delete removed ones. */
    suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
        val scanned = MediaStoreScanner.scan(context)
        val cached = dao.idAndModified().associateBy { it.id }
        val changed = scanned.filter {
            val row = cached[it.id]
            row == null || row.dateModified != it.dateModified ||
                row.albumId == 0L || row.folder.isEmpty() || row.dateAdded == 0L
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
                    folder = song.folder,
                    dateAdded = song.dateAdded,
                    year = song.year,
                    mimeType = song.mimeType,
                    sizeBytes = song.sizeBytes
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

fun SongEntity.toSong(): Song = Song(
    id = id,
    title = title,
    artist = artist.takeUnless {
        it.isBlank() || it == "<unknown>"
    } ?: "Unknown artist",
    album = album.takeUnless {
        it.isBlank() || it == "<unknown>"
    } ?: "Unknown album",
    durationMs = durationMs,
    dateModified = dateModified,
    albumId = albumId,
    genre = genre,
    folder = folder,
    dateAdded = dateAdded,
    year = year,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    uri = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id
    )
)
