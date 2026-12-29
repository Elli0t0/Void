package app.void_player.ui.player

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.util.lerp

class PlayerGeometry(
    val w: Float, val h: Float, val tabs: Float,
    val status: Float, val nav: Float, density: Density
) {
    private val u = density.density
    fun dp(v: Int) = v * u
    val land = w > h
    val d01 = (h - tabs - dp(72)).coerceAtLeast(1f)
    val d12 = (h - status - dp(72)).coerceAtLeast(1f)
    val side = (if (land) minOf(h - status - nav - dp(72), w * .4f)
        else minOf(w - dp(48), dp(360), h - status - nav - dp(392)))
        .coerceAtLeast(dp(120))

    fun sheet(e: Float) = Rect(0f, d01 * (1 - e), w, h - tabs * (1 - e))
    fun cover(e: Float, q: Float): Rect {
        val mini = Rect(Offset(dp(16), dp(12)), Size(dp(48), dp(48)))
        val full = Rect(
            Offset(if (land) dp(24) else (w - side) / 2, status + dp(56)),
            Size(side, side)
        )
        val head = Rect(Offset(dp(16), status + dp(12)), Size(dp(48), dp(48)))
        return lerpRect(lerpRect(mini, full, e), head, q)
    }
    fun beside(e: Float, q: Float) = e < .2f || q > .8f
    fun title(e: Float, q: Float): Rect {
        val c = cover(e, q)
        return when {
            beside(e, q) -> Rect(
                c.right + dp(12), c.center.y - dp(28),
                w - if (q > .8f) dp(64) else dp(152), c.center.y + dp(28)
            )
            land -> Rect(c.right + dp(24), c.top, w - dp(24), c.top + dp(72))
            else -> (c.bottom + dp(16) * (1 - q)).let {
                Rect(dp(24), it, w - dp(24), it + dp(72))
            }
        }
    }
    fun controls(e: Float): Rect {
        val c = cover(e, 0f)
        return if (land) Rect(c.right + dp(24), c.top + dp(72), w - dp(24), h - nav)
        else Rect(dp(24), c.bottom + dp(104), w - dp(24), c.bottom + dp(336))
    }
    fun header(e: Float) = cover(e, 0f).let { Rect(0f, it.top - dp(56), w, it.top) }
    fun panel(e: Float, q: Float) = sheet(e).height.let {
        Rect(0f, lerp(it, status + dp(72), q), w, it)
    }
    fun miniButtons() = Rect(w - dp(148), dp(12), w - dp(4), dp(60))
    fun queueClose() = Rect(w - dp(56), status + dp(12), w - dp(8), status + dp(60))
}
