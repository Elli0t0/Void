package app.void_player.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val songId: Long,
    val playedAt: Long
)

@Dao
interface HistoryDao {

    @Insert
    suspend fun insert(entry: HistoryEntity)

    @Query(
        "SELECT songId FROM history GROUP BY songId " +
            "ORDER BY MAX(playedAt) DESC LIMIT 50"
    )
    fun observeRecentSongIds(): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM history")
    fun observePlayCount(): Flow<Int>

    @Query(
        "SELECT songId, COUNT(*) AS plays FROM history " +
            "GROUP BY songId ORDER BY plays DESC LIMIT 10"
    )
    fun observeTopSongs(): Flow<List<TopSong>>
}

data class TopSong(val songId: Long, val plays: Int)
