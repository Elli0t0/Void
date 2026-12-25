package app.void_player.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SongDao {

    @Query("SELECT * FROM songs ORDER BY title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SongEntity>>

    @Query("SELECT id, dateModified, albumId, folder, dateAdded FROM songs")
    suspend fun idAndModified(): List<IdAndModified>

    @Query("SELECT * FROM songs WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Long>): List<SongEntity>

    @Upsert
    suspend fun upsertAll(songs: List<SongEntity>)

    @Query(
        "UPDATE songs SET title = :title, artist = :artist, " +
            "album = :album WHERE id = :id"
    )
    suspend fun updateTags(id: Long, title: String, artist: String, album: String)

    @Query("DELETE FROM songs WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}

data class IdAndModified(
    val id: Long,
    val dateModified: Long,
    val albumId: Long,
    val folder: String,
    val dateAdded: Long
)
