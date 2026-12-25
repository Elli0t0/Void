package app.void_player.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.util.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.void_player.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

/** Artwork accent colour, computed in Rust from a 64x64 thumbnail. */
object Accent {
    private val _color = MutableStateFlow(Color(0xFF8AB4F8))
    val color: StateFlow<Color> = _color

    suspend fun update(context: Context, song: Song?) {
        if (song == null) return
        val argb = withContext(Dispatchers.IO) {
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
        } ?: return
        _color.value = readable(Color(argb))
    }

    /** Lighten dark accents so text/icons on black stay readable. */
    private fun readable(color: Color): Color {
        var result = color
        var steps = 0
        while (result.luminance() < 0.25f && steps < 6) {
            result = Color(
                red = result.red + (1f - result.red) * 0.25f,
                green = result.green + (1f - result.green) * 0.25f,
                blue = result.blue + (1f - result.blue) * 0.25f
            )
            steps++
        }
        return result
    }
}
