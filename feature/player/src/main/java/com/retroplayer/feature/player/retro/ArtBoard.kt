package com.retroplayer.feature.player

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.min

/*
 * v1.3 layouts are specified as rectangles on a design frame (DESIGN.md 16.2 to 16.4). An
 * ArtBoard maps that frame onto the real space: positions stretch with the screen on each
 * axis, while fixed-aspect parts scale uniformly (never stretched) and stay centred in their
 * stretched slot, so nothing overlaps that did not overlap in the design.
 */

class BoardScope(
    /** Horizontal and vertical stretch from design units to dp. */
    val sx: Float,
    val sy: Float,
    private val box: BoxScope,
) : BoxScope by box {
    /** Uniform scale for fixed-aspect parts. */
    val s: Float get() = min(sx, sy)

    /** Design units to dp at the uniform scale. */
    fun u(v: Float): Dp = (v * s).dp

    /** A fixed-aspect part designed at [x], [y] with size [w] x [h]. */
    fun Modifier.slot(x: Float, y: Float, w: Float, h: Float): Modifier = this
        .offset(((x + w / 2) * sx - w * s / 2).dp, ((y + h / 2) * sy - h * s / 2).dp)
        .size((w * s).dp, (h * s).dp)

    /** A part anchored to the board bottom: [bottom] is its design distance from the bottom edge. */
    fun Modifier.slotBottom(x: Float, bottom: Float, w: Float, h: Float, boardH: Float): Modifier =
        offset(((x + w / 2) * sx - w * s / 2).dp, (boardH * sy - bottom * s - h * s).dp).size((w * s).dp, (h * s).dp)

    /** A stretchy part (text, CTAs): its left, top and width stretch with the board; height wraps. */
    fun Modifier.area(x: Float, y: Float, w: Float): Modifier = offset((x * sx).dp, (y * sy).dp).width((w * sx).dp)

    /** A stretchy part with a fixed design height. */
    fun Modifier.areaSized(x: Float, y: Float, w: Float, h: Float): Modifier =
        offset((x * sx).dp, (y * sy).dp).size((w * sx).dp, (h * sy).dp)
}

/** A design frame of [designW] x [designH] units filling this composable. */
@Composable
fun ArtBoard(designW: Float, designH: Float, modifier: Modifier = Modifier, content: @Composable BoardScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val scope = BoardScope(maxWidth.value / designW, maxHeight.value / designH, this)
        Box(Modifier.fillMaxSize()) { scope.content() }
    }
}
