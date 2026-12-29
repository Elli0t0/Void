package app.void_player.ui.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.util.lerp

/** Pure sheet geometry in root pixels. No composition reads. */
data class SheetGeometry(
    val cover: Rect,
    val title: Rect,
    val sheetTop: Float,
    val queueTop: Float
)

fun lerpRect(a: Rect, b: Rect, t: Float): Rect = Rect(
    lerp(a.left, b.left, t),
    lerp(a.top, b.top, t),
    lerp(a.right, b.right, t),
    lerp(a.bottom, b.bottom, t)
)

fun sheetGeometry(
    p: Float,
    widthPx: Float,
    heightPx: Float,
    miniHeightPx: Float,
    tabsHeightPx: Float,
    statusPx: Float,
    padPx: Float,
    barPx: Float,
    titleHeightPx: Float,
    controlsHeightPx: Float,
    gapPx: Float,
    maxCoverPx: Float
): SheetGeometry {
    val e = p.coerceIn(0f, 1f)
    val q = (p - 1f).coerceIn(0f, 1f)
    val miniTop = heightPx - miniHeightPx - tabsHeightPx
    val miniCoverSide = miniHeightPx * 0.66f
    val miniCover = Rect(
        padPx,
        miniTop + (miniHeightPx - miniCoverSide) / 2f,
        padPx + miniCoverSide,
        miniTop + (miniHeightPx + miniCoverSide) / 2f
    )
    val side = minOf(
        widthPx - 2f * padPx,
        maxCoverPx,
        heightPx - statusPx - barPx - titleHeightPx -
            controlsHeightPx - gapPx
    ).coerceAtLeast(0f)
    val playerCover = Rect(
        (widthPx - side) / 2f,
        statusPx + barPx,
        (widthPx + side) / 2f,
        statusPx + barPx + side
    )
    val miniTitle = Rect(
        miniCover.right + padPx,
        miniTop,
        widthPx - padPx,
        miniTop + miniHeightPx
    )
    val playerTitle = Rect(
        padPx,
        playerCover.bottom + gapPx,
        widthPx - padPx,
        playerCover.bottom + gapPx + titleHeightPx
    )
    return SheetGeometry(
        cover = lerpRect(miniCover, playerCover, e),
        title = lerpRect(miniTitle, playerTitle, e),
        sheetTop = lerp(miniTop, 0f, e),
        queueTop = lerp(heightPx, statusPx, q)
    )
}
