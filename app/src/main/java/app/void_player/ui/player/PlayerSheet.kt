package app.void_player.ui.player

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.util.lerp as lerpF
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 0 = mini, 1 = player, 2 = queue */
class PlayerSheetState(private val scope: CoroutineScope) {
    var p by mutableFloatStateOf(0f)
        private set
    val progress: Float get() = p
    val e: Float get() = p.coerceIn(0f, 1f)
    val q: Float get() = (p - 1f).coerceIn(0f, 1f)
    private var job: Job? = null

    fun stop() { job?.cancel() }

    fun snap(value: Float) {
        stop()
        p = value.coerceIn(0f, 2f)
    }

    /** Segment-clamped drag; returns dy consumed. dy<0 = up. */
    fun dragBy(dyPx: Float, d01: Float, d12: Float): Float {
        stop()
        val seg = if (p < 1f) 0 else 1
        val d = (if (seg == 0) d01 else d12).coerceAtLeast(1f)
        val up = dyPx < 0f
        val limit = if (up) seg + 1f else seg.toFloat()
        val room = (limit - p) * -d
        val used = if (up) maxOf(dyPx, room) else minOf(dyPx, room)
        p = (p - used / d).coerceIn(0f, 2f)
        return used
    }

    fun settle(vPxPerSec: Float, d01: Float, d12: Float) {
        val t = settleTarget(p, vPxPerSec)
        val d = (if (p < 1f) d01 else d12).coerceAtLeast(1f)
        animateTo(t.toFloat(), -vPxPerSec / d)
    }

    fun animateTo(target: Float, velocity: Float = 0f) {
        stop()
        job = scope.launch {
            Animatable(p).animateTo(
                target,
                spring(dampingRatio = 0.9f, stiffness = 300f),
                velocity
            ) { p = value.coerceIn(0f, 2f) }
        }
    }

    companion object {
        fun settleTarget(p: Float, vPxPerSec: Float): Int {
            val t = when {
                vPxPerSec < -400f -> kotlin.math.ceil(p + 0.01f)
                vPxPerSec > 400f -> kotlin.math.floor(p - 0.01f)
                else -> kotlin.math.round(p)
            }
            return t.toInt().coerceIn(0, 2)
        }
    }
}

@Composable
fun rememberPlayerSheetState(): PlayerSheetState {
    val scope = rememberCoroutineScope()
    return remember { PlayerSheetState(scope) }
}

@Composable
fun PlayerSheet(
    state: PlayerSheetState,
    bottomBarHeight: Dp,
    mini: @Composable () -> Unit,   // no artwork; starts 72.dp from the left
    full: @Composable (coverSize: Dp) -> Unit,
    cover: @Composable (size: Dp) -> Unit,
    queue: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val miniHeight = 72.dp
        val miniCover = 48.dp
        val fullCover = min(maxWidth - 48.dp, maxHeight * 0.42f)
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val heightPx = constraints.maxHeight.toFloat()
        val widthPx = constraints.maxWidth.toFloat()
        val travel = with(density) {
            heightPx - (bottomBarHeight + miniHeight).toPx()
        }.coerceAtLeast(1f)

        val showMini by remember { derivedStateOf { state.progress < 0.3f } }
        val showFull by remember { derivedStateOf { state.progress >= 0.3f } }
        val showQueue by remember { derivedStateOf { state.progress > 1f } }
        val isOpen by remember { derivedStateOf { state.progress > 0f } }
        var start by remember { mutableFloatStateOf(0f) }

        val drag = rememberDraggableState { dy ->
            val p = state.progress
            val range = if (p > 1f || (p == 1f && dy < 0f)) heightPx else travel
            state.snap(p - dy / range)
        }

        PredictiveBackHandler(enabled = isOpen) { events ->
            val from = if (state.progress > 1f) 2f else 1f
            try {
                events.collect { state.snap(from - it.progress) }
                state.animateTo(from - 1f)
            } catch (e: CancellationException) {
                state.animateTo(from)
                throw e
            }
        }

        val miniColor = MaterialTheme.colorScheme.surfaceVariant
        Box(
            Modifier
                .fillMaxSize()
                .offset {
                    val e = state.progress.coerceIn(0f, 1f)
                    IntOffset(0, (travel * (1f - e)).roundToInt())
                }
                .draggable(
                    drag, Orientation.Vertical,
                    onDragStarted = { state.stop(); start = state.progress },
                    onDragStopped = { v ->
                        val p = state.progress
                        val target = when {
                            v < -500f -> kotlin.math.ceil(p)
                            v > 500f -> kotlin.math.floor(p)
                            else -> kotlin.math.round(p)
                        }.coerceIn(0f, 2f)
                        val range = if (start > 1f) heightPx else travel
                        state.animateTo(target, -v / range)
                    }
                )
                .graphicsLayer { clip = true }
                .background(Color.Black)
        ) {
            // Opaque colour change instead of two layers cross-fading
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    alpha = 1f - state.progress.coerceIn(0f, 1f)
                }.background(miniColor)
            )
            if (showMini) Box(Modifier.fillMaxWidth().height(miniHeight)) { mini() }
            if (showFull) full(fullCover)

            // The only cover
            Box(
                Modifier.size(fullCover).graphicsLayer {
                    val t = state.progress.coerceIn(0f, 1f)
                    val s = lerpF(miniCover.toPx() / fullCover.toPx(), 1f, t)
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = lerpF(
                        12.dp.toPx(), (widthPx - fullCover.toPx()) / 2f, t
                    )
                    translationY = lerpF(12.dp.toPx(), (status + 96.dp).toPx(), t)
                }
            ) { cover(fullCover) }

            if (showQueue) Box(
                Modifier.fillMaxSize().graphicsLayer {
                    translationY = (2f - state.progress) * size.height
                }.background(MaterialTheme.colorScheme.background)
            ) { queue() }
        }
    }
}
