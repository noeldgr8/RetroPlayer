package com.retroplayer.widget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import com.retroplayer.core.theme.HandheldTokens
import com.retroplayer.core.theme.JukeboxTokens
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.SynthTokens
import com.retroplayer.core.theme.ThemeOptions
import com.retroplayer.feature.player.HandheldWords
import com.retroplayer.feature.player.IconPaths
import com.retroplayer.feature.player.R
import com.retroplayer.feature.player.SynthWords
import com.retroplayer.feature.player.billboardShades
import com.retroplayer.feature.player.clockText
import com.retroplayer.feature.player.drawABWell
import com.retroplayer.feature.player.drawBubbleTube
import com.retroplayer.feature.player.drawChromeButton
import com.retroplayer.feature.player.drawCrossPad
import com.retroplayer.feature.player.drawFacePlate
import com.retroplayer.feature.player.drawHandheldKey
import com.retroplayer.feature.player.drawHandheldScreen
import com.retroplayer.feature.player.drawHandheldShell
import com.retroplayer.feature.player.drawJukeDome
import com.retroplayer.feature.player.drawJukeStripStill
import com.retroplayer.feature.player.drawNeon
import com.retroplayer.feature.player.drawSynthDisplay
import com.retroplayer.feature.player.drawSynthKey
import com.retroplayer.feature.player.drawSynthKnobsStill
import com.retroplayer.feature.player.drawSynthPanel
import com.retroplayer.feature.player.drawSynthStepsStill
import com.retroplayer.feature.player.handheldStill
import com.retroplayer.feature.player.jukeStillAngle
import com.retroplayer.feature.player.jukeStillBubbles
import com.retroplayer.feature.player.neonAt
import com.retroplayer.feature.player.synthLines

/*
 * v1.4 widget art (DESIGN.md 17.6): Synth panel, Pocket Handheld face plate, Jukebox cabinet.
 * Same drawing code as the app, frozen on a "playing" frame.
 */

private inline fun DrawScope.into(r: DpRect, block: DrawScope.() -> Unit) =
    inset(r.x, r.y, size.width - r.x - r.w, size.height - r.y - r.h, block)

private fun WidgetLayout.status(): PlaybackStatus = when (mode) {
    WidgetMode.Playing -> PlaybackStatus.Playing
    WidgetMode.Paused -> PlaybackStatus.Paused
    WidgetMode.Empty -> PlaybackStatus.Idle
}

internal fun DrawScope.drawSynthWidget(
    layout: WidgetLayout, t: SynthTokens, trackKey: String?, progress: Float,
    title: String, artist: String, durationMs: Long, str: (Int) -> String,
) {
    drawSynthPanel(t)
    val parts = layout.v14
    val status = layout.status()
    val shownProgress = if (status == PlaybackStatus.Idle) 0f else progress
    parts.grid?.let { into(it) { drawSynthStepsStill(t, grid = true, shownProgress, status, trackKey) } }
    parts.display?.let {
        val words = SynthWords(
            str(R.string.synth_no_pattern), str(R.string.synth_start_song), str(R.string.synth_loading),
            str(R.string.synth_wait), str(R.string.synth_next_pattern), str(R.string.synth_play), str(R.string.synth_stop),
        )
        val lines = synthLines(words, status, title, artist, trackKey, (progress * durationMs).toLong(), durationMs)
        into(it) { drawSynthDisplay(t, lines) }
    }
    parts.row?.let { into(it) { drawSynthStepsStill(t, grid = false, shownProgress, status, trackKey) } }
    parts.knobs?.takeIf { it.h > 24f }?.let { into(it) { drawSynthKnobsStill(t, 4, trackKey, if (status == PlaybackStatus.Playing) 0.8f else 0f) } }
}

internal fun DrawScope.drawHandheldWidget(
    layout: WidgetLayout, t: HandheldTokens, options: ThemeOptions, progress: Float,
    title: String, durationMs: Long, art: ImageBitmap?, str: (Int) -> String,
) {
    drawHandheldShell(t, options, 0f, 0f, 0f, 0f, shadow = false)
    val parts = layout.v14
    val playing = layout.mode == WidgetMode.Playing
    val empty = layout.mode == WidgetMode.Empty
    parts.plate?.let { into(it) { drawFacePlate(t, options, 10f, led = playing, showLed = false) } }
    parts.screen?.let {
        val words = HandheldWords(
            str(R.string.hh_paused), str(R.string.hh_a_to_play), str(R.string.hh_loading),
            str(R.string.hh_no_cart), str(R.string.hh_play_a_song), str(R.string.hh_level),
        )
        val scene = handheldStill(playing, empty, if (empty) 0f else progress, (progress * durationMs).toLong(), title, if (empty) null else billboardShades(art))
        into(it) { drawHandheldScreen(t.screen(options), scene, words) }
    }
    parts.cross?.let { into(it) { drawCrossPad(t, options, 0f, 0f) } }
    parts.ab?.let { ab ->
        into(ab) { drawABWell(t) }
        // B is printed here; A is the play / pause control bitmap.
        val d = ab.h * 0.78f
        val gap = (ab.w - 2 * d) / 3
        into(DpRect(ab.x + gap, ab.y + (ab.h - d) / 2, d, d)) { drawHandheldKey(t, options, "B", 0f, glow = false) }
    }
}

internal fun DrawScope.drawJukeWidget(
    layout: WidgetLayout, t: JukeboxTokens, trackKey: String?, progress: Float,
    title: String, artist: String, durationMs: Long, art: ImageBitmap?, str: (Int) -> String,
) {
    val parts = layout.v14
    val playing = layout.mode == WidgetMode.Playing
    val empty = layout.mode == WidgetMode.Empty
    val lit = if (playing) 1f else 0f
    val neon = neonAt(t, 0, progress)
    drawRect(Brush.verticalGradient(t.cabinet))
    drawRect(Brush.horizontalGradient(t.chrome), Offset(1.5f, 1.5f), Size(size.width - 3f, size.height - 3f), style = Stroke(3f))
    val dome = parts.dome ?: return
    val k = dome.w / 300f
    if (parts.arcs) {
        val c = Offset(dome.x + dome.w / 2, dome.y + dome.w / 2)
        val legEnd = dome.y + dome.h
        for (i in 0..2) {
            val r = dome.w / 2 + (8f + 7f * i) * k * 1.6f
            val path = Path().apply {
                moveTo(c.x - r, legEnd)
                lineTo(c.x - r, c.y)
                arcTo(Rect(c, r), 180f, 180f, false)
                lineTo(c.x + r, legEnd)
            }
            drawNeon(t, path, neonAt(t, i, progress), lit, 4.5f * k * 1.4f, k)
        }
    }
    for (tube in parts.tubes) {
        drawBubbleTube(t, Rect(tube.x, tube.y, tube.x + tube.w, tube.y + tube.h), neon, lit, jukeStillBubbles(trackKey), bubbles = playing, k * 1.2f)
    }
    into(dome) {
        drawJukeDome(
            t, if (empty) null else art, null, jukeStillAngle(trackKey), 1f, reduced = true, idle = empty,
            neon = neon, lit = lit, pickText = str(R.string.juke_pick_record),
        )
    }
    parts.strip?.let {
        val label = str(
            when (layout.mode) {
                WidgetMode.Playing -> R.string.juke_now_playing
                WidgetMode.Paused -> R.string.juke_paused
                WidgetMode.Empty -> R.string.juke_nothing_playing
            },
        )
        val time = if (empty) "" else clockText((progress * durationMs).toLong()).trim() + " / " + clockText(durationMs).trim()
        into(it) {
            drawJukeStripStill(
                t, if (empty) null else art, label,
                if (empty) str(R.string.retro_idle_body) else title, if (empty) "" else artist, time,
                if (empty) 0f else progress, neon, lit,
            )
        }
    }
}

/** v1.4 control bitmaps: synth caps, handheld A (the cross-pad arms are on the background), chrome keys. */
internal fun DrawScope.drawV14Control(
    tokens: Any, options: ThemeOptions, control: Control, m: Float, pressed: Boolean, playing: Boolean,
) {
    when (tokens) {
        is SynthTokens -> inset(m, m, m, m) {
            val start = control == Control.PlayPause
            drawSynthKey(tokens, if (start) tokens.caps[0] else tokens.caps[3], v14Icon(control, playing), if (pressed) 1f else 0f, led = if (start) pressed else null)
        }
        is HandheldTokens -> if (control == Control.PlayPause) inset(m, m, m, m) {
            drawHandheldKey(tokens, options, "A", if (pressed) 1f else 0f, glow = tokens.isDark && pressed)
        }
        is JukeboxTokens -> inset(m, m, m, m) {
            drawChromeButton(tokens, v14Icon(control, playing), if (pressed) 1f else 0f, ring = if (pressed && control == Control.PlayPause) tokens.neon[0] else null)
        }
    }
}

private fun v14Icon(c: Control, playing: Boolean) = when (c) {
    Control.PlayPause -> if (playing) IconPaths.PAUSE else IconPaths.PLAY
    Control.Previous -> IconPaths.SKIP_PREVIOUS
    Control.Next -> IconPaths.SKIP_NEXT
    Control.Play -> IconPaths.PLAY
    Control.Stop -> IconPaths.STOP
}

