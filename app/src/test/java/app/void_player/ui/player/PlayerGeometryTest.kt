package app.void_player.ui.player

import androidx.compose.ui.unit.Density
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerGeometryTest {
    @Test fun coverNeverOverlapsTitle() {
        listOf(360f to 800f, 360f to 640f, 800f to 360f).forEach { (w, h) ->
            val g = PlayerGeometry(w, h, 64f, 24f, 0f, Density(1f))
            for (i in 0..100) {
                val e = i / 100f
                assertFalse(g.cover(e, 0f).overlaps(g.title(e, 0f)))
            }
            for (i in 0..100) {
                val q = i / 100f
                assertFalse(g.cover(1f, q).overlaps(g.title(1f, q)))
                if (q > 0f) {
                    assertTrue(g.panel(1f, q).top >= g.title(1f, q).bottom - 80f)
                }
            }
        }
    }
}
