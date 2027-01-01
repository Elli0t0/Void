package app.void_player.ui.player

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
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
class PlayerSheetState(
    private val scope: CoroutineScope,
    initial: Int = 0,
    private val onTarget: (Int) -> Unit = {}
) {
    var p by mutableFloatStateOf(initial.toFloat())
        private set
    var target by mutableIntStateOf(initial)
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
        val seg = if (p < 1f || (p == 1f && dyPx > 0f)) 0 else 1
        val d = (if (seg == 0) d01 else d12).coerceAtLeast(1f)
        val up = dyPx < 0f
        val limit = if (up) seg + 1f else seg.toFloat()
        val room = (limit - p) * -d
        val used = if (up) maxOf(dyPx, room) else minOf(dyPx, room)
        p = if (used == room) limit else (p - used / d).coerceIn(0f, 2f)
        return used
    }

    fun settle(vPxPerSec: Float, d01: Float, d12: Float) {
        val t = settleTarget(p, vPxPerSec)
        val d = (if (p < 1f) d01 else d12).coerceAtLeast(1f)
        animateTo(t.toFloat(), -vPxPerSec / d)
    }

    fun animateTo(to: Float, velocity: Float = 0f) {
        stop()
        target = to.roundToInt()
        onTarget(target)
        job = scope.launch {
            Animatable(p).animateTo(
                to,
                spring(dampingRatio = 1f, stiffness = 400f, visibilityThreshold = 0.0005f),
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
    var saved by androidx.compose.runtime.saveable.rememberSaveable {
        androidx.compose.runtime.mutableIntStateOf(0)
    }
    return remember { PlayerSheetState(scope, saved) { saved = it } }
}

fun Modifier.placeRect(rect: () -> Rect) = layout { m, c ->
    val r = rect()
    val p = m.measure(
        Constraints.fixed(
            r.width.roundToInt().coerceAtLeast(0),
            r.height.roundToInt().coerceAtLeast(0)
        )
    )
    layout(c.maxWidth, c.maxHeight) {
        p.place(r.left.roundToInt(), r.top.roundToInt())
    }
}

@Composable
fun PlayerSheet(
    sheet: PlayerSheetState,
    tabsPx: Float,
    expandedColor: Color,
    onOpen: () -> Unit,
    artwork: @Composable (peek: Dp) -> Unit,
    title: @Composable (beside: Boolean) -> Unit,
    header: @Composable () -> Unit,
    controls: @Composable () -> Unit,
    miniButtons: @Composable () -> Unit,
    queue: @Composable (d12: Float) -> Unit,
    queueClose: @Composable () -> Unit
) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val d = LocalDensity.current
    val status = WindowInsets.statusBars.getTop(d).toFloat()
    val nav = WindowInsets.navigationBars.getBottom(d).toFloat()
    val w = constraints.maxWidth.toFloat()
    val h = constraints.maxHeight.toFloat()
    val g = remember(w, h, tabsPx, status, nav, d) {
        PlayerGeometry(w, h, tabsPx, status, nav, d)
    }
    val atMini by remember { derivedStateOf { sheet.p == 0f } }
    val atPlayer by remember { derivedStateOf { sheet.p == 1f } }
    val small by remember { derivedStateOf { sheet.e < .2f } }
    val showHeader by remember {
        derivedStateOf { sheet.e > .8f && sheet.q == 0f }
    }
    val queueOn by remember { derivedStateOf { sheet.q > 0f } }
    val queueHead by remember { derivedStateOf { sheet.q > .8f } }
    val beside by remember(g) {
        derivedStateOf { g.beside(sheet.e, sheet.q) }
    }
    val drag = rememberDraggableState {
        var rest = it - sheet.dragBy(it, g.d01, g.d12)
        if (rest != 0f) sheet.dragBy(rest, g.d01, g.d12)
    }
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().drawBehind {
        drawRect(
            Color.Black,
            size = androidx.compose.ui.geometry.Size(
                size.width, g.sheet(sheet.e).top.coerceAtLeast(0f)
            ),
            alpha = .6f * sheet.e
        )
    })
    Box(
        Modifier
            .placeRect { g.sheet(sheet.e) }
            .drawWithContent {
                val r = g.sheet(sheet.e)
                val rad = g.dp(24) * maxOf(
                    kotlin.math.sin(Math.PI * sheet.e).toFloat(),
                    sheet.q
                )
                val path = Path().apply {
                    moveTo(r.left, r.bottom)
                    lineTo(r.left, r.top + rad)
                    quadraticBezierTo(r.left, r.top, r.left + rad, r.top)
                    lineTo(r.right - rad, r.top)
                    quadraticBezierTo(r.right, r.top, r.right, r.top + rad)
                    lineTo(r.right, r.bottom)
                    close()
                }
                clipPath(path) { this@drawWithContent.drawContent() }
            }
            .drawBehind {
                drawRect(
                    androidx.compose.ui.graphics.lerp(
                        scheme.surfaceContainer, expandedColor, sheet.e
                    )
                )
            }
            .draggable(
                drag, Orientation.Vertical,
                onDragStarted = { sheet.stop() },
                onDragStopped = { v -> sheet.settle(v, g.d01, g.d12) }
            )
            .clickable(enabled = atMini, onClick = onOpen)
    ) {
        CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides
                scheme.onSurface
        ) {
            if (!small) Box(
                Modifier.placeRect { g.controls(sheet.e) }
            ) { controls() }
            if (queueOn) Box(
                Modifier.placeRect { g.panel(sheet.e, sheet.q) }
                    .background(expandedColor)
            ) { queue(g.d12) }
            val band = atPlayer && !g.land
            val peek = if (band) with(d) {
                ((g.w - g.side) / 2).toDp()
            } else 0.dp
            Box(
                Modifier.placeRect {
                    val c = g.cover(sheet.e, sheet.q)
                    if (band) Rect(0f, c.top, g.w, c.bottom) else c
                }.clipToBounds()
            ) { artwork(peek) }
            Box(
                Modifier.placeRect { g.title(sheet.e, sheet.q) }
                    .clipToBounds()
            ) { title(beside) }
            if (showHeader) Box(
                Modifier.placeRect { g.header(sheet.e) }
            ) { header() }
            if (small) Box(
                Modifier.placeRect { g.miniButtons() }
            ) { miniButtons() }
            if (queueHead) Box(
                Modifier.placeRect { g.queueClose() }
            ) { queueClose() }
        }
    }
}
