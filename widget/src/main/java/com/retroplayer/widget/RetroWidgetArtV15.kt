package com.retroplayer.widget

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import com.retroplayer.core.theme.MusicBoxTokens
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.RadioTokens
import com.retroplayer.feature.player.BoxWords
import com.retroplayer.feature.player.IconPaths
import com.retroplayer.feature.player.R
import com.retroplayer.feature.player.RadioWords
import com.retroplayer.feature.player.drawBakeliteKnob
import com.retroplayer.feature.player.drawBrassButton
import com.retroplayer.feature.player.drawMusicBoxMechStill
import com.retroplayer.feature.player.drawRadioDialStill
import com.retroplayer.feature.player.drawRadioPlaqueStill
import com.retroplayer.feature.player.drawRadioWoodPanel
import com.retroplayer.feature.player.drawTuneCardPanel
import com.retroplayer.feature.player.drawWalnutPanel

/*
 * v1.5 widget art (DESIGN.md 18.5): Valve Radio dial and plaque on wood, Music Box mechanism on
 * walnut. Same drawing code as the app, frozen on a "playing" frame.
 */

private inline fun DrawScope.into(r: DpRect, block: DrawScope.() -> Unit) =
    inset(r.x, r.y, size.width - r.x - r.w, size.height - r.y - r.h, block)

private fun WidgetLayout.status(): PlaybackStatus = when (mode) {
    WidgetMode.Playing -> PlaybackStatus.Playing
    WidgetMode.Paused -> PlaybackStatus.Paused
    WidgetMode.Empty -> PlaybackStatus.Idle
}

internal fun DrawScope.drawRadioWidget(
    layout: WidgetLayout, t: RadioTokens, progress: Float, title: String, artist: String,
    durationMs: Long, art: ImageBitmap?, trackNumber: Int?, str: (Int) -> String,
) {
    drawRadioWoodPanel(t)
    val p = layout.v15
    val status = layout.status()
    val empty = layout.mode == WidgetMode.Empty
    val words = RadioWords(
        str(R.string.radio_medium_wave), str(R.string.radio_station), str(R.string.radio_tuning),
        str(R.string.radio_off_air), str(R.string.radio_tuning_in), str(R.string.radio_nothing_playing),
    )
    p.dial?.let { into(it) { drawRadioDialStill(t, art, progress, status, words, (progress * durationMs).toLong(), trackNumber) } }
    p.plaque?.let { into(it) { drawRadioPlaqueStill(t, if (empty) words.nothingPlaying else title, if (empty) "" else artist) } }
}

internal fun DrawScope.drawBoxWidget(
    layout: WidgetLayout, t: MusicBoxTokens, trackKey: String?, progress: Float, durationMs: Long, str: (Int) -> String,
) {
    drawWalnutPanel(t)
    val p = layout.v15
    val words = BoxWords(
        str(R.string.mb_tune_card), str(R.string.mb_winding), str(R.string.mb_wind_me),
        str(R.string.mb_governor), str(R.string.mb_spring),
        str(R.string.mb_playing), str(R.string.mb_stop), str(R.string.mb_stopped),
    )
    p.card?.let { into(it) { drawTuneCardPanel(t) } }
    p.mech?.let { into(it) { drawMusicBoxMechStill(t, trackKey, progress, durationMs, layout.status(), words) } }
}

/** v1.5 control bitmaps: bakelite knobs with an ivory icon; brass push plates. */
internal fun DrawScope.drawV15Control(tokens: Any, control: Control, m: Float, pressed: Boolean, playing: Boolean) {
    when (tokens) {
        is RadioTokens -> inset(m, m, m, m) {
            drawBakeliteKnob(tokens, 0f, v15Icon(control, playing))
            if (pressed && control == Control.PlayPause) {
                drawCircle(tokens.valveGlow.copy(alpha = 0.85f), size.minDimension / 2 - 1.5f, center, style = Stroke(2.5f))
            }
        }
        is MusicBoxTokens -> inset(m, m, m, m) {
            drawBrassButton(tokens, v15Icon(control, playing), "", if (pressed) 1f else 0f, latched = pressed && control == Control.PlayPause)
        }
    }
}

private fun v15Icon(c: Control, playing: Boolean) = when (c) {
    Control.PlayPause -> if (playing) IconPaths.PAUSE else IconPaths.PLAY
    Control.Previous -> IconPaths.SKIP_PREVIOUS
    Control.Next -> IconPaths.SKIP_NEXT
    Control.Play -> IconPaths.PLAY
    Control.Stop -> IconPaths.STOP
}
