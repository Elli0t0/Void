package app.void_player.data

import android.net.Uri

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateModified: Long = 0,
    val albumId: Long = 0,
    val genre: String = "",
    val folder: String = "",
    val uri: Uri
)
