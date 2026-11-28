package com.retroplayer.widget

import com.retroplayer.core.theme.PlayerStyle
import kotlin.math.min

/** The three designed sizes, in dp. */
enum class WidgetSize(val w: Float, val h: Float) {
    Small(170f, 170f),
    Medium(360f, 170f),
    Large(360f, 360f);

    companion object {
        /** Nearest designed layout for the widget's real size. */
        fun forSize(wDp: Float, hDp: Float): WidgetSize = when {
            wDp < 250f -> Small
            hDp < 250f -> Medium
            else -> Large
        }
    }
}

enum class WidgetMode { Playing, Paused, Empty }

enum class Control(val vinylIcon: String, val labelRes: Int) {
    Previous(com.retroplayer.feature.player.IconPaths.SKIP_PREVIOUS, R.string.key_rew),
    PlayPause(com.retroplayer.feature.player.IconPaths.PLAY, R.string.key_play),
    Next(com.retroplayer.feature.player.IconPaths.SKIP_NEXT, R.string.key_ff),
    Play(com.retroplayer.feature.player.IconPaths.PLAY, R.string.key_play),
    Stop(com.retroplayer.feature.player.IconPaths.STOP, R.string.key_stop),
}

data class DpRect(val x: Float, val y: Float, val w: Float, val h: Float)

/** A control's face in widget dp, plus the transparent margin baked around it for shadows. */
data class ControlSpot(val control: Control, val face: DpRect, val margin: Float)

/**
 * Positions at the design size, stretched to the real widget size:
 * positions scale per axis and the object scales uniformly. Controls and text shrink with
 * the widget on smaller screens (the Fold cover screen), down to [MIN_UI_SCALE], and are
 * kept inside the widget's edges. Every coordinate below is in the real widget's dp.
 */
class WidgetLayout(
    val style: PlayerStyle,
    val size: WidgetSize,
    val wDp: Float,
    val hDp: Float,
    val mode: WidgetMode,
) {
    private val sx = wDp / size.w
    private val sy = hDp / size.h
    private val s = min(sx, sy)
    private fun x(v: Float) = v * sx
    private fun y(v: Float) = v * sy

    /** Scale for controls and text: never larger than designed, never too small to tap or read. */
    val uiScale: Float = s.coerceIn(MIN_UI_SCALE, 1f)
    private fun u(v: Float) = v * uiScale

    /** Keeps a span of [length] starting at [start] inside 0..[limit] with [inset] padding. */
    private fun fit(start: Float, length: Float, limit: Float, inset: Float): Float =
        start.coerceAtMost(limit - inset - length).coerceAtLeast(inset)

    /** Vinyl knob row (Medium / Large): sizes, total width and the Medium row's left edge. */
    private val side = u(48f)
    private val play = u(52f)
    private val gap = u(8f)
    private val rowW = side + gap + play + gap + side
    private val mediumRowX = fit(x(176f), rowW, wDp, EDGE)

    companion object {
        /** Knobs stay at least ~40 dp across, text at least ~13 sp. */
        const val MIN_UI_SCALE = 0.82f
        private const val EDGE = 12f
        private const val MIN_BUTTON_W = 150f
    }
    private val empty = mode == WidgetMode.Empty
    private val vinyl = style == PlayerStyle.Vinyl

    /** v1.2 themes: their own placement (15.6); null for Vinyl / Cassette. */
    val retro: RetroPlacement? = if (style.isClassic) null else retroPlacement()

    /** Object placement: x, y, width (height follows the object's aspect). */
    val obj: Triple<Float, Float, Float> = when {
        vinyl && empty && size == WidgetSize.Small -> Triple(x(30f), y(0f), 110f * s)
        vinyl -> when (size) {
            WidgetSize.Small -> Triple(x(4f), y(-2f), 150f * s)
            WidgetSize.Medium -> Triple(x(4f), y(-4f), 170f * s)
            WidgetSize.Large -> Triple(x(14f), y(-4f), 310f * s)
        }
        else -> when (size) {
            WidgetSize.Small -> Triple(x(0f), y(2f), 170f * s)
            WidgetSize.Medium -> Triple(x(0f), y(-2f), 226f * s)
            WidgetSize.Large -> Triple(x(0f), y(-4f), 380f * s)
        }
    }

    /** Title / artist column: left, top, right inset. Null = no text at this size. */
    val text: DpRect? = if (retro != null) retro.text else when (size) {
        WidgetSize.Small -> null
        WidgetSize.Medium -> if (vinyl) DpRect(mediumRowX + 4f, y(20f), wDp - mediumRowX - 4f - 14f, 0f)
        else DpRect(x(216f), y(22f), wDp - x(216f) - 14f, 0f)
        WidgetSize.Large -> if (vinyl) DpRect(x(22f), y(270f), if (empty) x(150f) else x(150f), 0f)
        else DpRect(x(22f), y(180f), wDp - x(22f) - 60f, 0f)
    }

    /** Progress bar (Large only, not when empty). */
    val progress: DpRect? = if (retro != null) null else if (size == WidgetSize.Large && !empty) {
        if (vinyl) DpRect(x(22f), y(338f), wDp - x(22f) - x(22f), 4f)
        else DpRect(x(22f), y(232f), wDp - x(22f) - x(22f), 4f)
    } else null

    /** Cassette indicator light centre and diameter. */
    val indicator: Triple<Float, Float, Float>? = if (vinyl || retro != null) null else when (size) {
        WidgetSize.Small -> Triple(x(146f) + 5f, y(84f) + 5f, 10f)
        WidgetSize.Medium -> Triple(x(218f) + 5f, y(80f) + 5f, 10f)
        WidgetSize.Large -> Triple(x(324f) + 5f, y(190f) + 5f, 10f)
    }

    /** "Open Spotify" button in the empty state. */
    val openButton: DpRect? = if (!empty) null else if (retro != null) retro.openButton else when (size) {
        WidgetSize.Small -> DpRect(12f, y(if (vinyl) 110f else 104f), wDp - 24f, 48f)
        // At least wide enough for "Open Spotify" on one line; grows left when the text column is narrow.
        WidgetSize.Medium -> text!!.let {
            val bw = maxOf(it.w, MIN_BUTTON_W).coerceAtMost(wDp - 2 * EDGE)
            DpRect(wDp - 14f - bw, hDp - 48f - 14f, bw, 48f)
        }
        WidgetSize.Large -> if (vinyl) DpRect(x(190f), y(282f), wDp - x(190f) - 16f, 48f)
        else DpRect(x(80f), y(280f), wDp - x(80f) - x(80f), 48f)
    }

    /** Cassette key well. */
    val well: DpRect? = if (vinyl || empty || retro != null) null else {
        val wellH = u(if (size == WidgetSize.Large) 72f else 48f) + 12f
        when (size) {
            WidgetSize.Small -> DpRect(12f, fit(y(98f), wellH, hDp, 8f), wDp - 24f, wellH)
            WidgetSize.Medium -> DpRect(12f, fit(y(104f), wellH, hDp, 8f), wDp - 24f, wellH)
            WidgetSize.Large -> DpRect(14f, fit(y(250f), wellH, hDp, 10f), wDp - 28f, wellH)
        }
    }

    val controls: List<ControlSpot> = when {
        empty -> emptyList()
        retro != null -> retro.controls
        vinyl -> vinylControls()
        else -> cassetteKeys()
    }

    private fun vinylControls(): List<ControlSpot> {
        val m = 8f
        fun knob(c: Control, x: Float, y: Float, d: Float) = ControlSpot(c, DpRect(x, y, d, d), m)
        return when (size) {
            WidgetSize.Small -> listOf(
                knob(Control.PlayPause, fit(x(110f), play, wDp, m), fit(y(110f), play, hDp, m), play),
            )
            WidgetSize.Medium, WidgetSize.Large -> {
                val startX = if (size == WidgetSize.Medium) mediumRowX else fit(wDp - 16f - rowW, rowW, wDp, EDGE)
                val top = fit(if (size == WidgetSize.Medium) y(104f) else y(266f), play, hDp, EDGE)
                val dy = (play - side) / 2f
                listOf(
                    knob(Control.Previous, startX, top + dy, side),
                    knob(Control.PlayPause, startX + side + gap, top, play),
                    knob(Control.Next, startX + side + gap + play + gap, top + dy, side),
                )
            }
        }
    }

    private fun cassetteKeys(): List<ControlSpot> {
        val w = well!!
        val keys = if (size == WidgetSize.Small) {
            listOf(Control.Play, Control.Stop)
        } else {
            listOf(Control.Previous, Control.Play, Control.Stop, Control.Next)
        }
        val gap = 6f
        val kw = (w.w - 12f - gap * (keys.size - 1)) / keys.size
        val kh = w.h - 12f
        return keys.mapIndexed { i, c ->
            ControlSpot(c, DpRect(w.x + 6f + i * (kw + gap), w.y + 6f, kw, kh), margin = 8f)
        }
    }
}

/**
 * Where a v1.2 theme puts things on its widget (DESIGN.md 15.6), in real widget dp.
 * [hero] is the frozen hero frame; [lamp] a status lamp drawn on the chassis.
 */
data class RetroPlacement(
    val hero: DpRect,
    val lamp: DpRect?,
    val text: DpRect?,
    val controls: List<ControlSpot>,
    val openButton: DpRect,
)

/** Square-ish mechanical buttons carry this much transparent margin for their shadow. */
const val RETRO_BUTTON_MARGIN = 8f

private fun WidgetLayout.retroPlacement(): RetroPlacement = when (style) {
    PlayerStyle.StudioScope -> scopePlacement()
    PlayerStyle.HifiReceiver -> hifiPlacement()
    PlayerStyle.PortableCd -> cdPlacement()
    PlayerStyle.ReelToReel -> reelPlacement()
    PlayerStyle.Boombox -> boomPlacement()
    PlayerStyle.DesktopSkin -> skinPlacement()
    PlayerStyle.SynthDrum -> synthPlacement()
    PlayerStyle.PocketHandheld -> handheldPlacement()
    PlayerStyle.Jukebox -> jukePlacement()
    PlayerStyle.ValveRadio -> radioPlacement()
    PlayerStyle.MusicBox -> boxPlacement()
    else -> scopePlacement()
}

/** Studio Scope: scope window, SIGNAL lamp, title / artist, prev / play / next. */
private fun WidgetLayout.scopePlacement(): RetroPlacement {
    val sx = wDp / size.w
    val sy = hDp / size.h
    fun x(v: Float) = v * sx
    fun y(v: Float) = v * sy
    val u = uiScale
    val m = RETRO_BUTTON_MARGIN
    val play = 52f * u
    val side = 48f * u
    val gap = 6f * u
    fun spot(c: Control, x: Float, y: Float, w: Float, h: Float) = ControlSpot(c, DpRect(x, y, w, h), m)
    return when (size) {
        WidgetSize.Small -> RetroPlacement(
            hero = DpRect(x(8f), y(8f), wDp - x(8f) * 2, y(100f)),
            lamp = DpRect(x(12f), hDp - 12f - 28f * u, 64f * u, 28f * u),
            text = null,
            controls = listOf(spot(Control.PlayPause, wDp - 10f - play, hDp - 10f - play, play, play)),
            openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
        )
        WidgetSize.Medium -> {
            val heroW = minOf(x(176f), wDp * 0.5f)
            val colX = 8f + heroW + 12f
            val rowW = side + gap + play + gap + side
            val rowX = (wDp - 10f - rowW).coerceAtLeast(colX)
            val top = hDp - 10f - play
            RetroPlacement(
                hero = DpRect(8f, 8f, heroW, hDp - 16f),
                lamp = DpRect(colX, top - 12f - 24f * u, 64f * u, 24f * u),
                text = DpRect(colX, y(14f), wDp - colX - 12f, 0f),
                controls = listOf(
                    spot(Control.Previous, rowX, top + (play - side) / 2, side, side),
                    spot(Control.PlayPause, rowX + side + gap, top, play, play),
                    spot(Control.Next, rowX + side + gap + play + gap, top + (play - side) / 2, side, side),
                ),
                openButton = DpRect(colX, hDp - 48f - 12f, wDp - colX - 12f, 48f),
            )
        }
        WidgetSize.Large -> {
            val bw = (wDp - 20f - 2 * 8f) / 3
            val bh = 56f * u
            val by = hDp - 10f - bh
            RetroPlacement(
                hero = DpRect(10f, 10f, wDp - 20f, y(200f)),
                lamp = DpRect(wDp - 16f - 72f * u, y(226f), 72f * u, 28f * u),
                text = DpRect(16f, y(222f), wDp - 16f - 72f * u - 28f, 0f),
                controls = listOf(
                    spot(Control.Previous, 10f, by, bw, bh),
                    spot(Control.PlayPause, 10f + bw + 8f, by, bw, bh),
                    spot(Control.Next, 10f + 2 * (bw + 8f), by, bw, bh),
                ),
                openButton = DpRect(x(80f), y(280f), wDp - 2 * x(80f), 48f),
            )
        }
    }
}

/** Extra rects a theme draws on its chassis (e.g. Hi-Fi VU meters), in real widget dp. */
val WidgetLayout.hifiMeters: List<DpRect>
    get() = if (style != PlayerStyle.HifiReceiver || size != WidgetSize.Large) emptyList() else {
        val sy = hDp / size.h
        val mw = (wDp - 40f - 12f) / 2
        val mh = minOf(mw * 0.7f, 110f * sy)
        listOf(DpRect(20f, 14f + 130f * sy + 10f, mw, mh), DpRect(20f + mw + 12f, 14f + 130f * sy + 10f, mw, mh))
    }

/** Hi-Fi Receiver: dial on a brushed panel between wood cheeks; title lives on the dial. */
private fun WidgetLayout.hifiPlacement(): RetroPlacement {
    val sx = wDp / size.w
    val sy = hDp / size.h
    fun x(v: Float) = v * sx
    fun y(v: Float) = v * sy
    val u = uiScale
    val m = RETRO_BUTTON_MARGIN
    val play = 52f * u
    val side = 48f * u
    val gap = 6f * u
    fun spot(c: Control, x: Float, y: Float, w: Float, h: Float) = ControlSpot(c, DpRect(x, y, w, h), m)
    return when (size) {
        WidgetSize.Small -> RetroPlacement(
            hero = DpRect(14f, 10f, wDp - 28f, y(98f)),
            lamp = null,
            text = null,
            controls = listOf(spot(Control.PlayPause, wDp - 14f - play, hDp - 10f - play, play, play)),
            openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
        )
        WidgetSize.Medium -> {
            val colW = maxOf(side * 2 + gap, play) + 8f
            val colX = wDp - 14f - colW
            val dialW = colX - 14f - 10f
            RetroPlacement(
                hero = DpRect(14f, 10f, dialW, hDp - 20f),
                lamp = null,
                text = null,
                controls = listOf(
                    spot(Control.PlayPause, colX + (colW - play) / 2, 12f, play, play),
                    spot(Control.Previous, colX + (colW - (2 * side + gap)) / 2, hDp - 12f - side, side, side),
                    spot(Control.Next, colX + (colW - (2 * side + gap)) / 2 + side + gap, hDp - 12f - side, side, side),
                ),
                openButton = DpRect(14f, hDp - 12f - 48f, wDp - 28f, 48f),
            )
        }
        WidgetSize.Large -> {
            val bw = (wDp - 40f - 2 * 8f) / 3
            val bh = 56f * u
            val by = hDp - 12f - bh
            RetroPlacement(
                hero = DpRect(20f, 14f, wDp - 40f, y(130f)),
                lamp = null,
                text = null,
                controls = listOf(
                    spot(Control.Previous, 20f, by, bw, bh),
                    spot(Control.PlayPause, 20f + bw + 8f, by, bw, bh),
                    spot(Control.Next, 20f + 2 * (bw + 8f), by, bw, bh),
                ),
                openButton = DpRect(x(80f), y(280f), wDp - 2 * x(80f), 48f),
            )
        }
    }
}

/** Portable CD: where the spinning disc sits (Medium and Large), in real widget dp. */
val WidgetLayout.cdDisc: DpRect?
    get() = if (style != PlayerStyle.PortableCd) null else when (size) {
        WidgetSize.Small -> null
        WidgetSize.Medium -> { val d = minOf(hDp - 20f, wDp * 0.42f); DpRect(10f, (hDp - d) / 2, d, d) }
        WidgetSize.Large -> { val d = minOf(180f * hDp / size.h, wDp - 40f); DpRect((wDp - d) / 2, 10f, d, d) }
    }

/** Portable CD: the LCD is the hero; round rim buttons. */
private fun WidgetLayout.cdPlacement(): RetroPlacement {
    val sy = hDp / size.h
    fun y(v: Float) = v * sy
    val u = uiScale
    val m = RETRO_BUTTON_MARGIN
    val play = 52f * u
    val side = 48f * u
    val gap = 8f * u
    fun spot(c: Control, x: Float, y: Float, d: Float) = ControlSpot(c, DpRect(x, y, d, d), m)
    fun row(x0: Float, w: Float, top: Float): List<ControlSpot> {
        val rowW = side + gap + play + gap + side
        val x = x0 + (w - rowW) / 2
        return listOf(
            spot(Control.Previous, x, top + (play - side) / 2, side),
            spot(Control.PlayPause, x + side + gap, top, play),
            spot(Control.Next, x + side + gap + play + gap, top + (play - side) / 2, side),
        )
    }
    return when (size) {
        WidgetSize.Small -> RetroPlacement(
            hero = DpRect(8f, 8f, wDp - 16f, y(96f)),
            lamp = null,
            text = null,
            controls = listOf(spot(Control.PlayPause, wDp - 10f - play, hDp - 10f - play, play)),
            openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
        )
        WidgetSize.Medium -> {
            val disc = cdDisc!!
            val lx = disc.x + disc.w + 10f
            val lw = wDp - lx - 10f
            RetroPlacement(
                hero = DpRect(lx, 10f, lw, minOf(92f * u, hDp - 20f - play - 6f)),
                lamp = null,
                text = null,
                controls = row(lx, lw, hDp - 10f - play),
                openButton = DpRect(lx, hDp - 12f - 48f, lw, 48f),
            )
        }
        WidgetSize.Large -> {
            val disc = cdDisc!!
            val lcdTop = disc.y + disc.h + 10f
            RetroPlacement(
                hero = DpRect(10f, lcdTop, wDp - 20f, minOf(96f * u, hDp - lcdTop - play - 20f)),
                lamp = null,
                text = null,
                controls = row(10f, wDp - 20f, hDp - 10f - play),
                openButton = DpRect(wDp * 0.22f, hDp - 12f - 48f, wDp * 0.56f, 48f),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// v1.3 (DESIGN.md 16.6)

/** Shared button sizes and helpers for the v1.3 placements. */
private class V13Kit(l: WidgetLayout) {
    val sx = l.wDp / l.size.w
    val sy = l.hDp / l.size.h
    val u = l.uiScale
    val m = RETRO_BUTTON_MARGIN
    val play = 52f * u
    val side = 48f * u
    val gap = 6f * u
    fun x(v: Float) = v * sx
    fun y(v: Float) = v * sy
    fun spot(c: Control, x: Float, y: Float, w: Float, h: Float) = ControlSpot(c, DpRect(x, y, w, h), m)

    /** prev / play / next, right-aligned from [colX] to [right], bottoms at [bottom]. */
    fun row(colX: Float, right: Float, bottom: Float, h: Float = play, sideH: Float = side): List<ControlSpot> {
        val rowW = side + gap + play + gap + side
        val x = (right - rowW).coerceAtLeast(colX)
        val top = bottom - h
        return listOf(
            spot(Control.Previous, x, top + (h - sideH) / 2, side, sideH),
            spot(Control.PlayPause, x + side + gap, top, play, h),
            spot(Control.Next, x + side + gap + play + gap, top + (h - sideH) / 2, side, sideH),
        )
    }

    /** Three equal buttons along the bottom between [left] and [right]. */
    fun bottomRow(left: Float, right: Float, bottom: Float, h: Float): List<ControlSpot> {
        val bw = (right - left - 2 * 8f) / 3
        val top = bottom - h
        return listOf(
            spot(Control.Previous, left, top, bw, h),
            spot(Control.PlayPause, left + bw + 8f, top, bw, h),
            spot(Control.Next, left + 2 * (bw + 8f), top, bw, h),
        )
    }
}

/** Reel-to-Reel: the deck is the hero; square mechanical buttons. */
private fun WidgetLayout.reelPlacement(): RetroPlacement {
    val k = V13Kit(this)
    return when (size) {
        WidgetSize.Small -> {
            val dw = wDp - 16f
            val dh = minOf(dw * 0.65f, hDp - 16f - k.play * 0.5f)
            RetroPlacement(
                hero = DpRect(8f + (dw - dh / 0.65f) / 2, 8f, dh / 0.65f, dh),
                lamp = null,
                text = null,
                controls = listOf(k.spot(Control.PlayPause, wDp - 10f - k.play, hDp - 10f - k.play, k.play, k.play)),
                openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
            )
        }
        WidgetSize.Medium -> {
            val dw = minOf(k.x(180f), wDp * 0.5f, (hDp - 16f) / 0.65f)
            val dh = dw * 0.65f
            val colX = 8f + dw + 12f
            RetroPlacement(
                hero = DpRect(8f, (hDp - dh) / 2, dw, dh),
                lamp = null,
                text = DpRect(colX, k.y(16f), wDp - colX - 12f, 0f),
                controls = k.row(colX, wDp - 10f, hDp - 10f),
                openButton = DpRect(colX, hDp - 12f - 48f, wDp - colX - 12f, 48f),
            )
        }
        WidgetSize.Large -> {
            val bh = 52f * k.u
            val maxH = hDp - 8f - 10f - bh - 64f * k.u
            val dw = minOf(wDp - 16f, maxH / 0.65f)
            val dh = dw * 0.65f
            RetroPlacement(
                hero = DpRect((wDp - dw) / 2, 8f, dw, dh),
                lamp = null,
                text = DpRect(16f, 8f + dh + 10f, wDp - 32f, 0f),
                controls = k.bottomRow(10f, wDp - 10f, hDp - 10f, bh),
                openButton = DpRect(k.x(80f), hDp - 12f - 48f, wDp - 2 * k.x(80f), 48f),
            )
        }
    }
}

/** Boombox: one speaker / the EQ between two speakers / the whole boombox; key-shaped buttons. */
private fun WidgetLayout.boomPlacement(): RetroPlacement {
    val k = V13Kit(this)
    return when (size) {
        WidgetSize.Small -> {
            val d = minOf(k.x(110f), k.y(110f))
            RetroPlacement(
                hero = DpRect(10f, 10f, d, d),
                lamp = null,
                text = null,
                controls = listOf(k.spot(Control.PlayPause, wDp - 10f - k.play, hDp - 10f - k.play, k.play, k.play)),
                openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
            )
        }
        WidgetSize.Medium -> {
            val eq = boomEq!!
            RetroPlacement(
                hero = eq,
                lamp = null,
                text = null,
                controls = listOf(k.spot(Control.PlayPause, eq.x + (eq.w - k.play) / 2, (eq.y + eq.h + 8f).coerceAtMost(hDp - 8f - k.play), k.play, k.play)),
                openButton = DpRect(eq.x - 20f, hDp - 12f - 48f, eq.w + 40f, 48f),
            )
        }
        WidgetSize.Large -> {
            val bh = 52f * k.u
            val eq = boomEq!!
            val maxH = eq.y - 8f - 8f - 40f * k.u
            val h = minOf((wDp - 16f) * 460f / 900f, maxH)
            val w = h * 900f / 460f
            RetroPlacement(
                hero = DpRect((wDp - w) / 2, 8f, w, h),
                lamp = null,
                text = DpRect(16f, 8f + h + 6f, wDp - 32f, 0f),
                controls = k.bottomRow(10f, wDp - 10f, hDp - 10f, bh),
                openButton = DpRect(k.x(80f), hDp - 12f - 48f, wDp - 2 * k.x(80f), 48f),
            )
        }
    }
}

/** Boombox speakers on the widget chassis (Small: the hero; Medium: either side of the EQ). */
val WidgetLayout.boomSpeakers: List<DpRect>
    get() = if (style != PlayerStyle.Boombox) emptyList() else when (size) {
        WidgetSize.Small -> listOfNotNull(retro?.hero)
        WidgetSize.Medium -> {
            val d = minOf(110f * hDp / size.h, hDp - 30f, wDp * 0.3f)
            val top = (hDp - d) / 2
            listOf(DpRect(10f, top, d, d), DpRect(wDp - 10f - d, top, d, d))
        }
        WidgetSize.Large -> emptyList()
    }

/** Boombox EQ on the widget (Medium: between the speakers; Large: above the buttons). */
val WidgetLayout.boomEq: DpRect?
    get() = if (style != PlayerStyle.Boombox) null else when (size) {
        WidgetSize.Small -> null
        WidgetSize.Medium -> {
            val d = minOf(110f * hDp / size.h, hDp - 30f, wDp * 0.3f)
            val x = 10f + d + 8f
            val w = wDp - 2 * x
            val h = minOf(60f * hDp / size.h, hDp - 30f - 52f * uiScale)
            DpRect(x, (hDp - d) / 2, w, h)
        }
        WidgetSize.Large -> {
            val bh = 52f * uiScale
            val h = 56f * minOf(1f, hDp / size.h)
            DpRect(8f, hDp - 10f - bh - 8f - h, wDp - 16f, h)
        }
    }

/** Desktop Skin: a mini window (Small, Medium) or the whole player window (Large). */
private fun WidgetLayout.skinPlacement(): RetroPlacement {
    val k = V13Kit(this)
    val bh = 48f * k.u
    return when (size) {
        WidgetSize.Small -> RetroPlacement(
            hero = DpRect(8f, 8f, wDp - 16f, minOf(k.y(100f), hDp - 16f - bh - 6f)),
            lamp = null,
            text = null,
            controls = listOf(k.spot(Control.PlayPause, wDp - 10f - k.play, hDp - 10f - bh, k.play, bh)),
            openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
        )
        WidgetSize.Medium -> RetroPlacement(
            hero = DpRect(8f, 8f, wDp - 16f, minOf(k.y(96f), hDp - 16f - bh - 8f)),
            lamp = null,
            text = null,
            controls = k.bottomRow(8f, wDp - 8f, hDp - 8f, bh),
            openButton = DpRect(wDp * 0.2f, hDp - 12f - 48f, wDp * 0.6f, 48f),
        )
        WidgetSize.Large -> {
            val inset = 8f + 3f + 6f
            RetroPlacement(
                hero = DpRect(8f, 8f, wDp - 16f, hDp - 16f),
                lamp = null,
                text = null,
                controls = k.bottomRow(inset, wDp - inset, hDp - inset, bh),
                openButton = DpRect(k.x(80f), hDp - inset - 48f, wDp - 2 * k.x(80f), 48f),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// v1.4 (DESIGN.md 17.6)

/** The parts of a v1.4 widget beside its hero, in real widget dp. */
data class V14Parts(
    val grid: DpRect? = null,
    val display: DpRect? = null,
    val row: DpRect? = null,
    val knobs: DpRect? = null,
    val screen: DpRect? = null,
    val plate: DpRect? = null,
    val cross: DpRect? = null,
    val ab: DpRect? = null,
    val dome: DpRect? = null,
    val arcs: Boolean = false,
    val tubes: List<DpRect> = emptyList(),
    val strip: DpRect? = null,
)

val WidgetLayout.v14: V14Parts
    get() = when (style) {
        PlayerStyle.SynthDrum -> synthParts()
        PlayerStyle.PocketHandheld -> handheldParts()
        PlayerStyle.Jukebox -> jukeParts()
        else -> V14Parts()
    }

private fun DpRect.inflate(d: Float) = DpRect(x - d, y - d, w + 2 * d, h + 2 * d)

/** Synth: 4 x 4 grid (Small), display over a 16-step row (Medium), display, row and knobs (Large). */
private fun WidgetLayout.synthParts(): V14Parts {
    val k = V13Kit(this)
    val rowW = wDp - 16f
    val s = rowW / 18.7f
    return when (size) {
        WidgetSize.Small -> {
            val d = minOf(k.x(104f), hDp - 12f - 48f - 16f, wDp - 24f)
            V14Parts(grid = DpRect(12f, 12f, d, d))
        }
        WidgetSize.Medium -> {
            // Display and step row as one group, centred vertically.
            val dh = minOf(80f * minOf(1f, hDp / size.h) * 1.15f, hDp - 30f - s)
            val top = ((hDp - (dh + 12f + s)) / 2).coerceAtLeast(8f)
            V14Parts(display = DpRect(10f, top, k.x(186f), dh), row = DpRect(8f, top + dh + 12f, rowW, s))
        }
        WidgetSize.Large -> {
            val dh = k.y(110f)
            val rowY = 8f + dh + 10f
            val knobsY = rowY + s + 8f
            val knobsH = (hDp - 10f - 52f * k.u - 8f) - knobsY
            V14Parts(display = DpRect(8f, 8f, rowW, dh), row = DpRect(8f, rowY, rowW, s), knobs = DpRect(8f, knobsY, rowW, knobsH.coerceAtLeast(0f)))
        }
    }
}

private fun WidgetLayout.synthPlacement(): RetroPlacement {
    val k = V13Kit(this)
    val p = synthParts()
    return when (size) {
        WidgetSize.Small -> {
            val startW = 64f * k.u
            RetroPlacement(
                hero = p.grid!!, lamp = null, text = null,
                controls = listOf(k.spot(Control.PlayPause, wDp - 10f - startW, hDp - 10f - k.play, startW, k.play)),
                openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
            )
        }
        WidgetSize.Medium -> {
            val d = p.display!!
            val colX = d.x + d.w + 10f
            RetroPlacement(
                hero = d, lamp = null, text = null,
                controls = fittedRow(k, colX, wDp - 10f, d.y + d.h / 2),
                openButton = DpRect(colX, d.y + (d.h - 48f) / 2, wDp - colX - 10f, 48f),
            )
        }
        WidgetSize.Large -> RetroPlacement(
            hero = p.display!!, lamp = null, text = null,
            controls = k.bottomRow(10f, wDp - 10f, hDp - 10f, 52f * k.u),
            openButton = DpRect(k.x(80f), hDp - 12f - 48f, wDp - 2 * k.x(80f), 48f),
        )
    }
}

/** Handheld: the pixel screen on its face plate; cross pad (Medium, Large), A / B well (Large). */
private fun WidgetLayout.handheldParts(): V14Parts {
    val k = V13Kit(this)
    return when (size) {
        WidgetSize.Small -> {
            val screen = DpRect(14f, 12f, wDp - 28f, minOf(k.y(96f), hDp - 12f - k.play - 16f))
            V14Parts(screen = screen, plate = screen.inflate(6f))
        }
        WidgetSize.Medium -> {
            val sh = minOf(k.y(142f), hDp - 28f)
            val sw = minOf(k.x(176f), sh / 0.8f)
            val screen = DpRect(14f, (hDp - sh) / 2, sw, sh)
            val d = minOf(94f * k.u, hDp - 40f)
            val aX = wDp - 12f - k.play
            val cx = minOf(screen.x + sw + 16f, aX - 8f - d)
            V14Parts(screen = screen, plate = screen.inflate(7f), cross = DpRect(cx, (hDp - d) / 2, d, d))
        }
        WidgetSize.Large -> {
            val sw = wDp - 36f
            val sh = minOf(k.y(216f), sw * 0.67f)
            val screen = DpRect(18f, 16f, sw, sh)
            val below = hDp - (16f + sh + 14f) - 12f
            val d = minOf(100f * k.u, below)
            val crossY = 16f + sh + 14f + (below - d) / 2
            val wellW = 150f * k.u
            val wellH = 70f * k.u
            V14Parts(
                screen = screen, plate = screen.inflate(8f),
                cross = DpRect(28f, crossY, d, d),
                ab = DpRect(wDp - 28f - wellW, crossY + (d - wellH) / 2, wellW, wellH),
            )
        }
    }
}

/** Cross-pad arms as the previous / next controls (the pad itself is on the background). */
private fun crossArms(c: DpRect, m: Float): List<ControlSpot> {
    val armW = c.w * 0.4f
    val armH = c.h * 0.36f
    val y = c.y + (c.h - armH) / 2
    return listOf(
        ControlSpot(Control.Previous, DpRect(c.x, y, armW, armH), m),
        ControlSpot(Control.Next, DpRect(c.x + c.w - armW, y, armW, armH), m),
    )
}

private fun WidgetLayout.handheldPlacement(): RetroPlacement {
    val k = V13Kit(this)
    val p = handheldParts()
    return when (size) {
        WidgetSize.Small -> RetroPlacement(
            hero = p.screen!!, lamp = null, text = null,
            controls = listOf(k.spot(Control.PlayPause, wDp - 10f - k.play, hDp - 10f - k.play, k.play, k.play)),
            openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
        )
        WidgetSize.Medium -> {
            val c = p.cross!!
            RetroPlacement(
                hero = p.screen!!, lamp = null, text = null,
                controls = crossArms(c, k.m) + k.spot(Control.PlayPause, wDp - 12f - k.play, (hDp - k.play) / 2, k.play, k.play),
                openButton = DpRect(c.x, (hDp - 48f) / 2, wDp - c.x - 12f, 48f),
            )
        }
        WidgetSize.Large -> {
            val ab = p.ab!!
            val d = ab.h * 0.78f
            val gap = (ab.w - 2 * d) / 3
            RetroPlacement(
                hero = p.screen!!, lamp = null, text = null,
                controls = crossArms(p.cross!!, k.m) + k.spot(Control.PlayPause, ab.x + gap * 2 + d, ab.y + (ab.h - d) / 2, d, d),
                openButton = DpRect(k.x(80f), hDp - 12f - 48f, wDp - 2 * k.x(80f), 48f),
            )
        }
    }
}

/** Jukebox: dome (Small); dome under neon arcs + title (Medium); arcs, tubes, dome and strip (Large). */
private fun WidgetLayout.jukeParts(): V14Parts {
    val k = V13Kit(this)
    return when (size) {
        WidgetSize.Small -> {
            val dw = minOf(wDp - 16f, (hDp - 10f - k.play - 18f) / 0.633f)
            V14Parts(dome = DpRect((wDp - dw) / 2, 10f, dw, dw * 0.633f))
        }
        WidgetSize.Medium -> {
            val dw = minOf(k.x(150f), (hDp - 44f) / 0.633f)
            // Leave room on the left for the neon arcs (they reach about 12% of the dome width out).
            V14Parts(dome = DpRect(dw * 0.16f + 6f, hDp - 14f - dw * 0.633f, dw, dw * 0.633f), arcs = true)
        }
        WidgetSize.Large -> {
            val s = minOf(wDp / size.w, hDp / size.h)
            val dw = 250f * s
            val dome = DpRect((wDp - dw) / 2, 34f * s, dw, dw * 0.633f)
            val bh = 52f * k.u
            val stripTop = dome.y + dome.h + 10f
            val stripH = (hDp - 10f - bh - 10f) - stripTop
            val strip = DpRect(k.x(36f), stripTop, wDp - 2 * k.x(36f), stripH.coerceAtLeast(40f))
            val tubeTop = dome.y + dome.w * 0.35f
            val tubeH = strip.y + strip.h - tubeTop
            V14Parts(
                dome = dome, arcs = true, strip = strip,
                tubes = listOf(DpRect(10f, tubeTop, 16f, tubeH), DpRect(wDp - 26f, tubeTop, 16f, tubeH)),
            )
        }
    }
}

private fun WidgetLayout.jukePlacement(): RetroPlacement {
    val k = V13Kit(this)
    val d = jukeParts().dome!!
    return when (size) {
        WidgetSize.Small -> {
            val bw = 64f * k.u
            RetroPlacement(
                hero = d, lamp = null, text = null,
                controls = listOf(k.spot(Control.PlayPause, (wDp - bw) / 2, hDp - 10f - k.play, bw, k.play)),
                openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
            )
        }
        WidgetSize.Medium -> {
            val colX = d.x + d.w * 1.16f + 10f
            val avail = wDp - 12f - colX
            val f = minOf(1f, avail / (k.side * 2 + k.play + k.gap * 2))
            val side = k.side * f
            val play = k.play * f
            val gap = k.gap * f
            val top = hDp - 12f - play
            RetroPlacement(
                hero = d, lamp = null,
                text = DpRect(colX, k.y(18f), wDp - colX - 12f, 0f),
                controls = listOf(
                    k.spot(Control.Previous, colX, top + (play - side) / 2, side, side),
                    k.spot(Control.PlayPause, colX + side + gap, top, play, play),
                    k.spot(Control.Next, colX + side + gap + play + gap, top + (play - side) / 2, side, side),
                ),
                openButton = DpRect(colX, hDp - 12f - 48f, wDp - colX - 12f, 48f),
            )
        }
        WidgetSize.Large -> RetroPlacement(
            hero = d, lamp = null, text = null,
            controls = k.bottomRow(k.x(36f), wDp - k.x(36f), hDp - 10f, 52f * k.u),
            openButton = DpRect(k.x(80f), hDp - 12f - 48f, wDp - 2 * k.x(80f), 48f),
        )
    }
}

/** prev / play / next centred on [centerY] between [left] and [right], shrunk to fit if needed. */
private fun fittedRow(k: V13Kit, left: Float, right: Float, centerY: Float): List<ControlSpot> {
    val f = minOf(1f, (right - left) / (k.side * 2 + k.play + k.gap * 2))
    val side = k.side * f
    val play = k.play * f
    val gap = k.gap * f
    val x = right - (side * 2 + play + gap * 2)
    return listOf(
        k.spot(Control.Previous, x, centerY - side / 2, side, side),
        k.spot(Control.PlayPause, x + side + gap, centerY - play / 2, play, play),
        k.spot(Control.Next, x + side + gap + play + gap, centerY - side / 2, side, side),
    )
}

// ---------------------------------------------------------------------------------------------
// v1.5 (DESIGN.md 18.5)

/** The parts of a v1.5 widget, in real widget dp. */
data class V15Parts(
    val dial: DpRect? = null,
    val plaque: DpRect? = null,
    val mech: DpRect? = null,
    /** Cream tune card behind the title column (Music Box). */
    val card: DpRect? = null,
)

val WidgetLayout.v15: V15Parts
    get() = when (style) {
        PlayerStyle.ValveRadio -> radioParts()
        PlayerStyle.MusicBox -> boxParts()
        else -> V15Parts()
    }

private const val MECH_ASPECT = 260f / 440f

/** Valve Radio: dial (Small), dial + title column (Medium), dial over the grille plaque (Large). */
private fun WidgetLayout.radioParts(): V15Parts {
    val k = V13Kit(this)
    val s = minOf(wDp / size.w, hDp / size.h)
    val empty = mode == WidgetMode.Empty
    return when (size) {
        WidgetSize.Small -> {
            var d = minOf(116f * s, hDp - 24f, wDp - 24f)
            if (empty) d = minOf(d, hDp - 12f - 48f - 16f - 10f)
            val x = if (empty) (wDp - d) / 2 else 12f
            V15Parts(dial = DpRect(x, if (empty) 10f else 12f, d, d))
        }
        WidgetSize.Medium -> {
            val d = minOf(154f * s, hDp - 16f)
            V15Parts(dial = DpRect(8f, (hDp - d) / 2, d, d))
        }
        WidgetSize.Large -> {
            val knobsTop = hDp - 8f - (if (empty) 48f else k.play)
            val ph = 58f * s
            val plaqueTop = knobsTop - 8f - ph
            val d = minOf(220f * s, plaqueTop - 12f, wDp - 16f)
            V15Parts(dial = DpRect((wDp - d) / 2, ((plaqueTop - d) / 2).coerceAtLeast(6f), d, d), plaque = DpRect(16f, plaqueTop, wDp - 32f, ph))
        }
    }
}

private fun WidgetLayout.radioPlacement(): RetroPlacement {
    val k = V13Kit(this)
    val p = radioParts()
    val d = p.dial!!
    return when (size) {
        WidgetSize.Small -> RetroPlacement(
            hero = d, lamp = null, text = null,
            controls = listOf(k.spot(Control.PlayPause, wDp - 10f - k.play, hDp - 10f - k.play, k.play, k.play)),
            openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
        )
        WidgetSize.Medium -> {
            val colX = d.x + d.w + 14f
            RetroPlacement(
                hero = d, lamp = null,
                text = DpRect(colX, k.y(16f), wDp - colX - 12f, 0f),
                controls = fittedRow(k, colX, wDp - 12f, hDp - 12f - k.play / 2),
                openButton = DpRect(colX, hDp - 12f - 48f, wDp - colX - 12f, 48f),
            )
        }
        WidgetSize.Large -> {
            val gap = 18f * k.u
            val rowW = k.side * 2 + k.play + gap * 2
            val x = (wDp - rowW) / 2
            val top = hDp - 8f - k.play
            RetroPlacement(
                hero = d, lamp = null, text = null,
                controls = listOf(
                    k.spot(Control.Previous, x, top + (k.play - k.side) / 2, k.side, k.side),
                    k.spot(Control.PlayPause, x + k.side + gap, top, k.play, k.play),
                    k.spot(Control.Next, x + k.side + gap + k.play + gap, top + (k.play - k.side) / 2, k.side, k.side),
                ),
                openButton = DpRect(k.x(80f), hDp - 10f - 48f, wDp - 2 * k.x(80f), 48f),
            )
        }
    }
}

/** Music Box: the mechanism (all sizes); title on a tune card (Medium, Large). */
private fun WidgetLayout.boxParts(): V15Parts {
    val k = V13Kit(this)
    val s = minOf(wDp / size.w, hDp / size.h)
    return when (size) {
        WidgetSize.Small -> {
            val mw = minOf(162f * s, wDp - 8f, (hDp - 6f - 8f - maxOf(k.play, 48f) - 10f) / MECH_ASPECT)
            // Mechanism over the play button, centred as a group.
            val mh = mw * MECH_ASPECT
            val top = ((hDp - (mh + 10f + k.play)) / 2).coerceAtLeast(6f)
            V15Parts(mech = DpRect((wDp - mw) / 2, top, mw, mh))
        }
        WidgetSize.Medium -> {
            val mw = minOf(192f * s, (hDp - 16f) / MECH_ASPECT, wDp * 0.56f)
            val mh = mw * MECH_ASPECT
            val colX = 6f + mw + 10f
            V15Parts(
                mech = DpRect(6f, (hDp - mh) / 2, mw, mh),
                card = (hDp - 12f - k.play - 8f - 10f).let { room -> val ch = minOf(room, 82f * k.u); DpRect(colX, 10f + (room - ch) / 2, wDp - colX - 8f, ch) },
            )
        }
        WidgetSize.Large -> {
            // Mechanism and tune card as one group, centred above the buttons.
            val above = hDp - 10f - k.play - 8f
            val cardH = 76f * k.u
            val mw = minOf(352f * s, wDp - 8f, (above - 12f - cardH - 8f) / MECH_ASPECT)
            val mh = mw * MECH_ASPECT
            val top = ((above - (mh + 8f + cardH)) / 2).coerceAtLeast(6f)
            V15Parts(
                mech = DpRect((wDp - mw) / 2, top, mw, mh),
                card = DpRect(14f, top + mh + 8f, wDp - 28f, cardH),
            )
        }
    }
}

private fun WidgetLayout.boxPlacement(): RetroPlacement {
    val k = V13Kit(this)
    val p = boxParts()
    return when (size) {
        WidgetSize.Small -> {
            val bw = 80f * k.u
            RetroPlacement(
                hero = p.mech!!, lamp = null, text = null,
                controls = listOf(p.mech!!.let { m -> k.spot(Control.PlayPause, (wDp - bw) / 2, minOf(m.y + m.h + 10f, hDp - 8f - k.play), bw, k.play) }),
                openButton = DpRect(12f, hDp - 12f - 48f, wDp - 24f, 48f),
            )
        }
        WidgetSize.Medium -> {
            val c = p.card!!
            RetroPlacement(
                hero = p.mech!!, lamp = null,
                text = DpRect(c.x + 10f, c.y + 8f, c.w - 20f, 0f),
                controls = fittedRow(k, c.x, wDp - 8f, hDp - 10f - k.play / 2),
                openButton = DpRect(c.x, hDp - 10f - 48f, wDp - c.x - 8f, 48f),
            )
        }
        WidgetSize.Large -> {
            val c = p.card!!
            RetroPlacement(
                hero = p.mech!!, lamp = null,
                text = DpRect(c.x + 12f, c.y + 8f, c.w - 24f, 0f),
                controls = k.bottomRow(14f, wDp - 14f, hDp - 10f, k.play),
                openButton = DpRect(k.x(80f), hDp - 10f - 48f, wDp - 2 * k.x(80f), 48f),
            )
        }
    }
}
