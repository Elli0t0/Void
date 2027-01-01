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
        else minOf(w - dp(32), dp(440), h - status - nav - dp(360)))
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
        if (q > .8f) return Rect(
            c.right + dp(12), c.center.y - dp(28),
            w - dp(64), c.center.y + dp(28)
        )
        if (land) return if (q > 0f) {
            Rect(c.right + dp(24), c.top, w - dp(24), c.top + dp(72))
        } else {
            val top = lerp(c.center.y - dp(28), c.top, e)
            val r = ((e - .2f) / .8f).coerceIn(0f, 1f)
            Rect(
                c.right + lerp(dp(12), dp(24), e), top,
                w - lerp(dp(152), dp(24), r), top + lerp(dp(56), dp(72), e)
            )
        }
        if (q > 0f) return (c.bottom + dp(16) * (1 - q)).let {
            Rect(dp(24), it, w - dp(24), it + dp(72))
        }
        val down = (e / .1f).coerceIn(0f, 1f)
        val across = ((e - .1f) / .25f).coerceIn(0f, 1f)
        val top = lerp(c.center.y - dp(28), c.bottom, down) + dp(16) * across
        return Rect(
            lerp(c.right + dp(12), dp(24), across), top,
            lerp(w - dp(152), w - dp(24), across),
            top + lerp(dp(56), dp(72), down)
        )
    }
    fun controls(e: Float): Rect {
        val c = cover(e, 0f)
        return if (land) Rect(c.right + dp(24), c.top + dp(72), w - dp(24), h - nav)
        else Rect(dp(24), h - nav - tabs - dp(224), w - dp(24), h - nav - tabs)
    }
    fun header(e: Float) = cover(e, 0f).let { Rect(0f, it.top - dp(56), w, it.top) }
    fun panel(e: Float, q: Float) = sheet(e).height.let {
        Rect(0f, lerp(it, status + dp(72), q), w, it)
    }
    fun miniButtons() = Rect(w - dp(148), dp(12), w - dp(4), dp(60))
    fun queueClose() = Rect(w - dp(56), status + dp(12), w - dp(8), status + dp(60))
}
