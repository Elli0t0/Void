package app.void_player.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.ui.graphics.Color
import app.void_player.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Artwork accent colour, computed in Rust from a 64x64 thumbnail. */
object Accent {
    private val _color = MutableStateFlow(Color(0xFF8AB4F8))
    val color: StateFlow<Color> = _color
    private val cache = android.util.LruCache<Long, Int>(64)

    suspend fun prepare(context: Context, song: Song): Int? =
        cache[song.id] ?: computeArgb(context, song)
            ?.also { cache.put(song.id, it) }

    suspend fun update(context: Context, song: Song?) {
        if (song == null) return
        val argb = prepare(context, song) ?: return
        _color.value = readable(Color(argb))
    }

    private suspend fun computeArgb(
        context: Context,
        song: Song
    ): Int? {
        return withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse(
                    "content://media/external/audio/media/${song.id}"
                )
                val bitmap = if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver
                        .loadThumbnail(uri, Size(64, 64), null)
                } else {
                    null
                } ?: return@runCatching null
                val scaled = Bitmap.createScaledBitmap(bitmap, 64, 64, true)
                val pixels = IntArray(64 * 64)
                scaled.getPixels(pixels, 0, 64, 0, 0, 64, 64)
                uniffi.void_core.accentColor(
                    pixels.map { it.toUInt() }
                ).toInt()
            }.getOrNull()
        }
    }

    /** Boost saturation, lift value; keep hue so accent stays vivid. */
    private fun readable(color: Color): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(
            android.graphics.Color.argb(
                255,
                (color.red * 255).toInt(),
                (color.green * 255).toInt(),
                (color.blue * 255).toInt()
            ),
            hsv
        )
        hsv[1] = (hsv[1] * 1.4f).coerceIn(0.55f, 1f)
        hsv[2] = hsv[2].coerceIn(0.75f, 1f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }
}
