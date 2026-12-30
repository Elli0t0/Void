package app.void_player.ui.player

import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSheetStateTest {
    private fun state() =
        PlayerSheetState(CoroutineScope(Dispatchers.Unconfined))

    @Test fun dragCrossesSegmentInTwoCalls() {
        val s = state()
        assertEquals(-100f, s.dragBy(-150f, 100f, 200f), 0.01f)
        assertEquals(1f, s.p, 0.01f)
        assertEquals(-50f, s.dragBy(-50f, 100f, 200f), 0.01f)
        assertEquals(1.25f, s.p, 0.01f)
    }

    @Test fun dragReverseMidDrag() {
        val s = state()
        s.dragBy(-40f, 100f, 100f)
        s.dragBy(40f, 100f, 100f)
        assertEquals(0f, s.p, 0.01f)
    }

    @Test fun dragDownFromExpandedMoves() {
        val s = state()
        s.dragBy(-100f, 100f, 200f)
        assertEquals(50f, s.dragBy(50f, 100f, 200f), 0.01f)
        assertEquals(0.5f, s.p, 0.01f)
    }

    @Test fun settleFlingAndRound() {
        assertEquals(1, PlayerSheetState.settleTarget(0.4f, -500f))
        assertEquals(0, PlayerSheetState.settleTarget(0.6f, 500f))
        assertEquals(0, PlayerSheetState.settleTarget(0.4f, 0f))
        assertEquals(2, PlayerSheetState.settleTarget(1.6f, 0f))
    }

    @Test fun lerpRectMidpoint() {
        val r = lerpRect(Rect(0f, 0f, 10f, 10f), Rect(10f, 20f, 30f, 40f), 0.5f)
        assertEquals(Rect(5f, 10f, 20f, 25f), r)
    }
}
