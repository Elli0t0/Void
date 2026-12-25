package app.void_player.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateModified: Long,
    val albumId: Long = 0,
    val genre: String = "",
    val folder: String = "",
    val dateAdded: Long = 0,
    val year: Int = 0,
    val mimeType: String = "",
    val sizeBytes: Long = 0
)
