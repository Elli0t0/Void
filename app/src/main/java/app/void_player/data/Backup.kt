package app.void_player.data

import android.content.Context
import app.void_player.data.db.FavoriteEntity
import app.void_player.data.db.PlaylistEntity
import app.void_player.data.db.PlaylistSongEntity
import app.void_player.data.db.VoidDatabase
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

object Backup {

    suspend fun export(context: Context): String {
        val db = VoidDatabase.get(context)
        val root = JSONObject()
        val favorites = JSONArray()
        db.playlistDao().observeFavoriteIds().first().forEach {
            favorites.put(it)
        }
        root.put("favorites", favorites)
        val playlists = JSONArray()
        db.playlistDao().observePlaylists().first().forEach { playlist ->
            val entry = JSONObject()
            entry.put("name", playlist.name)
            val ids = JSONArray()
            db.playlistDao().observePlaylistSongIds(playlist.id).first()
                .forEach { ids.put(it) }
            entry.put("songIds", ids)
            playlists.put(entry)
        }
        root.put("playlists", playlists)
        val prefs = JSONObject()
        listOf("audio", "appearance").forEach { name ->
            val values = JSONObject()
            context.getSharedPreferences(name, Context.MODE_PRIVATE).all
                .forEach { (key, value) -> values.put(key, value) }
            prefs.put(name, values)
        }
        root.put("prefs", prefs)
        return root.toString(2)
    }

    suspend fun import(context: Context, text: String) {
        val root = JSONObject(text)
        val db = VoidDatabase.get(context)
        val favorites = root.optJSONArray("favorites") ?: JSONArray()
        for (i in 0 until favorites.length()) {
            db.playlistDao().insertFavorite(
                FavoriteEntity(songId = favorites.getLong(i))
            )
        }
        val playlists = root.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until playlists.length()) {
            val entry = playlists.getJSONObject(i)
            val id = db.playlistDao().insertPlaylist(
                PlaylistEntity(name = entry.getString("name"))
            )
            val ids = entry.optJSONArray("songIds") ?: JSONArray()
            for (position in 0 until ids.length()) {
                db.playlistDao().insertPlaylistSong(
                    PlaylistSongEntity(
                        playlistId = id,
                        songId = ids.getLong(position),
                        position = position
                    )
                )
            }
        }
        val prefs = root.optJSONObject("prefs") ?: JSONObject()
        prefs.keys().forEach { name ->
            val values = prefs.getJSONObject(name)
            val editor = context
                .getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            values.keys().forEach { key ->
                when (val value = values.get(key)) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Double -> editor.putFloat(key, value.toFloat())
                    is String -> editor.putString(key, value)
                }
            }
            editor.apply()
        }
    }
}
