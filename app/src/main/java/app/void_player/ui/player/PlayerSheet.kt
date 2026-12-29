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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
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
    cover: @Composable () -> Unit,
    title: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    miniRow: @Composable () -> Unit,
    queue: @Composable () -> Unit,
    nowPlaying: @Composable () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val miniHeight = 72.dp
        val status = WindowInsets.statusBars
            .asPaddingValues().calculateTopPadding()
        val geo = with(density) {
            sheetGeometry(
                p = state.p,
                widthPx = widthPx,
                heightPx = heightPx,
                miniHeightPx = miniHeight.toPx(),
                tabsHeightPx = bottomBarHeight.toPx(),
                statusPx = status.toPx(),
                padPx = 24.dp.toPx(),
                barPx = 56.dp.toPx(),
                titleHeightPx = 72.dp.toPx(),
                controlsHeightPx = 220.dp.toPx(),
                gapPx = 16.dp.toPx(),
                maxCoverPx = 360.dp.toPx()
            )
        }
        val travel01 = (heightPx - with(density) {
            (bottomBarHeight + miniHeight).toPx()
        }).coerceAtLeast(1f)
        val drag = rememberDraggableState { dy ->
            var rest = dy
            rest -= state.dragBy(rest, travel01, heightPx)
            if (rest != 0f) state.dragBy(rest, travel01, heightPx)
        }
        PredictiveBackHandler(enabled = state.p > 0f) { events ->
            val from = if (state.p > 1f) 2f else 1f
            try {
                events.collect { state.snap(from - it.progress) }
                state.animateTo(from - 1f)
            } catch (e: CancellationException) {
                state.animateTo(from)
                throw e
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .draggable(
                    drag, Orientation.Vertical,
                    onDragStarted = { state.stop() },
                    onDragStopped = { v ->
                        state.settle(v, travel01, heightPx)
                    }
                )
        ) {
            // Opaque sheet surface, layout-phase offset only.
            Box(
                Modifier
                    .fillMaxWidth()
                    .offset { IntOffset(0, geo.sheetTop.roundToInt()) }
                    .height(with(density) {
                        (heightPx - geo.sheetTop).toDp()
                    })
                    .background(
                        MaterialTheme.colorScheme.surfaceContainer
                    )
            )
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            geo.cover.left.roundToInt(),
                            geo.cover.top.roundToInt()
                        )
                    }
                    .size(with(density) {
                        geo.cover.width.toDp()
                    })
            ) { cover() }
            Box(
                Modifier
                    .offset {
                        IntOffset(
                            geo.title.left.roundToInt(),
                            geo.title.top.roundToInt()
                        )
                    }
                    .width(with(density) { geo.title.width.toDp() })
            ) { title() }
            Box(
                Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(
                            0,
                            (geo.title.bottom + with(density) {
                                16.dp.toPx()
                            }).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        alpha = ((state.e - 0.55f) / 0.45f)
                            .coerceIn(0f, 1f)
                    }
            ) { controls() }
            if (state.e < 0.34f) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(miniHeight)
                        .offset {
                            IntOffset(0, geo.sheetTop.roundToInt())
                        }
                        .graphicsLayer {
                            alpha = (1f - state.e * 3f)
                                .coerceIn(0f, 1f)
                        }
                ) { miniRow() }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(
                            0,
                            (statusPx(density, status)).roundToInt()
                        )
                    }
                    .graphicsLayer { alpha = state.e }
            ) { nowPlaying() }
            if (state.q > 0f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .offset {
                            IntOffset(0, geo.queueTop.roundToInt())
                        }
                        .background(
                            MaterialTheme.colorScheme.background
                        )
                ) { queue() }
            }
        }
    }
}

private fun statusPx(
    density: androidx.compose.ui.unit.Density,
    status: Dp
): Float = with(density) { status.toPx() }
