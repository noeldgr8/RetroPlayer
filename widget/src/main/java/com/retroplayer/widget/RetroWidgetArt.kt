package com.retroplayer.widget

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import com.retroplayer.core.audioviz.PseudoSignal
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import com.retroplayer.core.theme.CdTokens
import com.retroplayer.core.theme.HifiTokens
import com.retroplayer.core.theme.PlayerTokens
import com.retroplayer.core.theme.ScopeTokens
import com.retroplayer.core.theme.ThemeOptions
import com.retroplayer.feature.player.IconPaths
import com.retroplayer.feature.player.drawIcon
import com.retroplayer.feature.player.drawLabel
import com.retroplayer.feature.player.clockText
import com.retroplayer.feature.player.drawCdLcd
import com.retroplayer.feature.player.drawCdPlayer
import com.retroplayer.feature.player.drawHifiStill
import com.retroplayer.feature.player.drawReceiverPlate
import com.retroplayer.feature.player.drawScopeWindow

/*
 * v1.2 widget art (DESIGN.md 15.6). Everything is pre-rendered into the widget bitmaps with
 * the same drawing code as the app; the "playing" frame is frozen (energy 1, fixed time).
 */

/** Draws the chassis, the frozen hero and lamps for a v1.2 theme's widget. */
internal fun DrawScope.drawRetroWidgetBackground(
    layout: WidgetLayout,
    tokens: PlayerTokens,
    options: ThemeOptions,
    trackKey: String?,
    progress: Float,
    noSignal: String,
    signal: String,
    title: String = "",
    artist: String = "",
    art: ImageBitmap? = null,
    durationMs: Long = 0,
    noStation: String = "",
    noDisc: String = "",
    trackNumber: Int? = null,
) {
    val p = layout.retro ?: return
    when (tokens) {
        is ScopeTokens -> drawScopeWidget(layout, p, tokens, options, trackKey, progress, noSignal, signal)
        is CdTokens -> {
            val body = tokens.body(options)
            drawRect(Brush.radialGradient(body, center = Offset(size.width * 0.3f, size.height * 0.2f), radius = maxOf(size.width, size.height) * 1.1f))
            val playing = layout.mode == WidgetMode.Playing
            val empty = layout.mode == WidgetMode.Empty
            layout.cdDisc?.let { d ->
                inset(d.x, d.y, size.width - d.x - d.w, size.height - d.y - d.h) {
                    drawCdPlayer(tokens, options, if (empty) null else art, angle = 20f, discVisible = !empty)
                }
            }
            val h = p.hero
            inset(h.x, h.y, size.width - h.x - h.w, size.height - h.y - h.h) {
                drawCdLcd(
                    tokens,
                    track = if (empty) null else (trackNumber ?: 1),
                    timeText = if (empty) null else clockText((progress * durationMs).toLong()).trim(),
                    progress = if (empty) 0f else progress,
                    playLit = playing,
                    pauseLit = layout.mode == WidgetMode.Paused,
                    noDisc = if (empty) noDisc else null,
                )
            }
        }
        is HifiTokens -> {
            drawReceiverPlate(tokens, 10f)
            val h = p.hero
            drawHifiStill(
                tokens, options,
                dial = Rect(h.x, h.y, h.x + h.w, h.y + h.h),
                meters = layout.hifiMeters.map { Rect(it.x, it.y, it.x + it.w, it.y + it.h) },
                title = title, artist = artist, art = art, durationMs = durationMs, progress = progress,
                playing = layout.mode == WidgetMode.Playing, idle = layout.mode == WidgetMode.Empty,
                trackKey = trackKey, noStation = noStation,
            )
        }
        else -> Unit
    }
}

/** A widget button bitmap for a v1.2 theme (control face at [faceW] x [faceH], margin [m]). */
internal fun DrawScope.drawRetroControl(
    tokens: PlayerTokens,
    options: ThemeOptions,
    control: Control,
    faceW: Float,
    faceH: Float,
    m: Float,
    pressed: Boolean,
    playing: Boolean,
) {
    when (tokens) {
        is ScopeTokens -> drawMechButtonStill(
            face = tokens.buttonFace,
            edge = tokens.buttonEdge,
            ink = if (pressed) tokens.trace(options) else tokens.buttonInk,
            led = if (pressed) tokens.trace(options) else null,
            icon = retroIcon(control, playing),
            faceW = faceW, faceH = faceH, m = m, pressed = pressed,
        )
        is CdTokens -> drawRoundButtonStill(tokens.body(options), tokens.buttonInk, tokens.playRing, ring = control == Control.PlayPause, icon = retroIcon(control, playing), d = faceW, m = m, pressed = pressed)
        is HifiTokens -> drawMechButtonStill(
            face = tokens.buttonFace,
            edge = tokens.buttonEdge,
            ink = tokens.buttonInk,
            led = if (pressed) tokens.lamp(options) else null,
            icon = retroIcon(control, playing),
            faceW = faceW, faceH = faceH, m = m, pressed = pressed,
        )
        else -> Unit
    }
}

private fun retroIcon(c: Control, playing: Boolean) = when (c) {
    Control.PlayPause -> if (playing) IconPaths.PAUSE else IconPaths.PLAY
    Control.Previous -> IconPaths.SKIP_PREVIOUS
    Control.Next -> IconPaths.SKIP_NEXT
    Control.Play -> IconPaths.PLAY
    Control.Stop -> IconPaths.STOP
}

/** Square-ish mechanical button: hard edge 5 dp below the face (1 dp when pressed), corner 8. */
private fun DrawScope.drawMechButtonStill(
    face: List<Color>,
    edge: Color,
    ink: Color,
    led: Color?,
    icon: String,
    faceW: Float,
    faceH: Float,
    m: Float,
    pressed: Boolean,
) {
    val travel = 4f
    val dy = if (pressed) travel else 0f
    val edgeOff = if (pressed) 1f else 5f
    val r = CornerRadius(8f)
    translate(m, m) {
        drawRoundRect(Color.Black.copy(alpha = if (pressed) 0.12f else 0.25f), Offset(0f, dy + edgeOff + 3f), Size(faceW, faceH), r)
        drawRoundRect(edge, Offset(0f, dy + edgeOff), Size(faceW, faceH), r)
        drawRoundRect(Brush.verticalGradient(face, startY = dy, endY = dy + faceH), Offset(0f, dy), Size(faceW, faceH), r)
        drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(0.5f, dy + 0.5f), Size(faceW - 1f, faceH - 1f), r, style = Stroke(1f))
        val s = minOf(faceW, faceH) * 0.46f
        drawIcon(icon, Offset((faceW - s) / 2, dy + (faceH - s) / 2), s, ink)
        if (led != null) {
            val c = Offset(faceW - 9f, dy + 9f)
            drawCircle(led.copy(alpha = 0.35f), 6f, c)
            drawCircle(led, 3.5f, c)
        }
    }
}

private fun DrawScope.drawScopeWidget(
    layout: WidgetLayout,
    p: RetroPlacement,
    t: ScopeTokens,
    options: ThemeOptions,
    trackKey: String?,
    progress: Float,
    noSignal: String,
    signal: String,
) {
    val playing = layout.mode == WidgetMode.Playing
    val empty = layout.mode == WidgetMode.Empty
    // Case-coloured chassis with 7 dp screws.
    drawRect(Brush.verticalGradient(listOf(t.case, lerpDark(t.case, if (t.isDark) 0.25f else 0.08f))))
    val sr = 3.5f
    for (c in listOf(Offset(9f, 9f), Offset(size.width - 9f, 9f), Offset(9f, size.height - 9f), Offset(size.width - 9f, size.height - 9f))) {
        drawCircle(Brush.radialGradient(t.screw, center = c - Offset(1f, 1.4f), radius = sr * 1.6f), sr, c)
    }
    // Hero: waveform frozen mid-motion while playing; flat line paused; flat + NO SIGNAL empty.
    val h = p.hero
    inset(h.x, h.y, size.width - h.x - h.w, size.height - h.y - h.h) {
        val wave = if (playing) PseudoSignal.frozen(trackKey).waveform(110, PseudoSignal.frozenTime(trackKey)) else null
        drawScopeWindow(
            t, options, wave,
            progress = progress,
            showCursor = !empty,
            ch1 = if (h.w > 200f) "CH 1" else null,
            centerLabel = if (empty) noSignal else null,
        )
    }
    // SIGNAL lamp pill.
    p.lamp?.takeIf { !empty }?.let { l ->
        val r = CornerRadius(l.h / 2)
        if (playing) drawRoundRect(t.lamp.copy(alpha = 0.25f), Offset(l.x - 3f, l.y - 3f), Size(l.w + 6f, l.h + 6f), CornerRadius(l.h / 2 + 3f))
        drawRoundRect(if (playing) t.lamp else t.lampOff, Offset(l.x, l.y), Size(l.w, l.h), r)
        drawLabel(signal, l.x + l.w / 2, l.y + l.h / 2 + l.h * 0.15f, l.h * 0.38f, if (playing) Color.White else t.lampOffInk, center = true, tracking = 0.16f)
    }
}

private fun lerpDark(c: Color, amount: Float) = Color(
    red = c.red * (1 - amount), green = c.green * (1 - amount), blue = c.blue * (1 - amount), alpha = c.alpha,
)

/** Round rim button (Portable CD): body-coloured face, 3 dp ring on play. */
private fun DrawScope.drawRoundButtonStill(
    body: List<Color>, ink: Color, ringColor: Color, ring: Boolean,
    icon: String, d: Float, m: Float, pressed: Boolean,
) {
    val c = Offset(m + d / 2, m + d / 2)
    val r = d / 2 * (if (pressed) 0.96f else 1f)
    drawCircle(Color.Black.copy(alpha = if (pressed) 0.15f else 0.28f), r, c + Offset(0f, if (pressed) 1.5f else 3f))
    drawCircle(Brush.radialGradient(body, center = c - Offset(r * 0.3f, r * 0.4f), radius = r * 1.6f), r, c)
    if (ring) drawCircle(ringColor, r - 1.5f, c, style = Stroke(3f))
    else drawCircle(Color.White.copy(alpha = 0.3f), r - 0.5f, c, style = Stroke(1f))
    val s = d * 0.4f
    drawIcon(icon, Offset(c.x - s / 2, c.y - s / 2), s, ink)
}
