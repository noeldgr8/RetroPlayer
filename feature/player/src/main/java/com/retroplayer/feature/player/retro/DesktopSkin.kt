package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.SkinTokens
import com.retroplayer.core.theme.ThemeOptions
import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

/*
 * Desktop Player Skin (DESIGN.md 16.4): late-90s desktop media player windows on a dotted
 * desktop. An original design: no real product's layout, logo or name. Pixel text is drawn
 * in code (stands in for VT323; device fonts only), falling back to the system monospace
 * face for characters the pixel font does not have.
 */

private const val MARQUEE_DP_PER_SEC = 60f
private const val PAUSE_BLINK_MS = 500L
private const val SPECTRUM_BARS = 16
private const val PEAK_FALL_PER_SEC = 0.55f
private const val TITLE_BAR = 28

internal object DesktopSkinRenderer : ThemeRenderer {
    /** Picker hero = the display window (380 x 180); share cards ask for the player window. */
    override val heroAspect = 180f / 380f
    override val shareStory = HeroSlot(50f, 130f, 440f, height = 460f)
    override val sharePost = HeroSlot(24f, 110f, 300f, height = 340f)
    override val shareStoryInfoY = 640f

    @Composable
    override fun Player(
        layout: PlayerLayout,
        state: PlayerUiState,
        actions: PlayerActions,
        motion: PlayerMotion,
        hinge: HingeBand?,
        thumbRight: Boolean,
    ) {
        val audio = rememberPseudoAudio(state.trackKey, state.status, motion.animate)
        val s = SkinScreen(state, actions, audio, motion.animate)
        Desktop {
            when (layout) {
                PlayerLayout.InnerPortrait -> s.Portrait()
                PlayerLayout.InnerLandscape -> s.Landscape()
                PlayerLayout.Tabletop -> s.Tabletop(hinge)
                PlayerLayout.CoverLandscape -> s.CoverLandscape()
                PlayerLayout.Minimal -> s.Split()
                else -> s.Cover()
            }
        }
    }

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleSkinState)
        val audio = rememberPseudoAudio(s.trackKey, s.status, motion.animate)
        BoxWithConstraints(modifier.width(width)) {
            val tall = maxHeight != Dp.Infinity && maxHeight > maxWidth * 0.8f
            if (tall) {
                PlayerWindow(s, null, audio, motion.animate, Modifier.fillMaxSize(), thumb = false)
            } else {
                DisplayWindow(s, audio, motion.animate, Modifier.width(width).height(width * heroAspect))
            }
        }
    }
}

private val SampleSkinState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 83_000, durationMs = 241_000, trackKey = "desktop-skin-sample",
)

@Composable
private fun skinTokens(): SkinTokens = LocalRetroStyle.current.tokens as SkinTokens

@Composable
private fun skinOptions(): ThemeOptions = LocalRetroStyle.current.options

/** System sans for window titles (title bars used the OS UI face). */
private val TitleTypeface = android.graphics.Typeface.create(android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD)

// ---------------------------------------------------------------------------------------------
// Pixel font (5 x 7) drawn in code

private val Glyphs: Map<Char, IntArray> = buildMap {
    fun g(c: Char, vararg rows: Int) = put(c, rows)
    g('0', 0b01110, 0b10001, 0b10011, 0b10101, 0b11001, 0b10001, 0b01110)
    g('1', 0b00100, 0b01100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110)
    g('2', 0b01110, 0b10001, 0b00001, 0b00010, 0b00100, 0b01000, 0b11111)
    g('3', 0b11111, 0b00010, 0b00100, 0b00010, 0b00001, 0b10001, 0b01110)
    g('4', 0b00010, 0b00110, 0b01010, 0b10010, 0b11111, 0b00010, 0b00010)
    g('5', 0b11111, 0b10000, 0b11110, 0b00001, 0b00001, 0b10001, 0b01110)
    g('6', 0b00110, 0b01000, 0b10000, 0b11110, 0b10001, 0b10001, 0b01110)
    g('7', 0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b01000, 0b01000)
    g('8', 0b01110, 0b10001, 0b10001, 0b01110, 0b10001, 0b10001, 0b01110)
    g('9', 0b01110, 0b10001, 0b10001, 0b01111, 0b00001, 0b00010, 0b01100)
    g('A', 0b01110, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001)
    g('B', 0b11110, 0b10001, 0b10001, 0b11110, 0b10001, 0b10001, 0b11110)
    g('C', 0b01110, 0b10001, 0b10000, 0b10000, 0b10000, 0b10001, 0b01110)
    g('D', 0b11100, 0b10010, 0b10001, 0b10001, 0b10001, 0b10010, 0b11100)
    g('E', 0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b11111)
    g('F', 0b11111, 0b10000, 0b10000, 0b11110, 0b10000, 0b10000, 0b10000)
    g('G', 0b01110, 0b10001, 0b10000, 0b10111, 0b10001, 0b10001, 0b01111)
    g('H', 0b10001, 0b10001, 0b10001, 0b11111, 0b10001, 0b10001, 0b10001)
    g('I', 0b01110, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b01110)
    g('J', 0b00111, 0b00010, 0b00010, 0b00010, 0b00010, 0b10010, 0b01100)
    g('K', 0b10001, 0b10010, 0b10100, 0b11000, 0b10100, 0b10010, 0b10001)
    g('L', 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b10000, 0b11111)
    g('M', 0b10001, 0b11011, 0b10101, 0b10101, 0b10001, 0b10001, 0b10001)
    g('N', 0b10001, 0b10001, 0b11001, 0b10101, 0b10011, 0b10001, 0b10001)
    g('O', 0b01110, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110)
    g('P', 0b11110, 0b10001, 0b10001, 0b11110, 0b10000, 0b10000, 0b10000)
    g('Q', 0b01110, 0b10001, 0b10001, 0b10001, 0b10101, 0b10010, 0b01101)
    g('R', 0b11110, 0b10001, 0b10001, 0b11110, 0b10100, 0b10010, 0b10001)
    g('S', 0b01111, 0b10000, 0b10000, 0b01110, 0b00001, 0b00001, 0b11110)
    g('T', 0b11111, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00100)
    g('U', 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01110)
    g('V', 0b10001, 0b10001, 0b10001, 0b10001, 0b10001, 0b01010, 0b00100)
    g('W', 0b10001, 0b10001, 0b10001, 0b10101, 0b10101, 0b10101, 0b01010)
    g('X', 0b10001, 0b10001, 0b01010, 0b00100, 0b01010, 0b10001, 0b10001)
    g('Y', 0b10001, 0b10001, 0b10001, 0b01010, 0b00100, 0b00100, 0b00100)
    g('Z', 0b11111, 0b00001, 0b00010, 0b00100, 0b01000, 0b10000, 0b11111)
    g(':', 0b00000, 0b01100, 0b01100, 0b00000, 0b01100, 0b01100, 0b00000)
    g('-', 0b00000, 0b00000, 0b00000, 0b11111, 0b00000, 0b00000, 0b00000)
    g('.', 0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b01100, 0b01100)
    g(',', 0b00000, 0b00000, 0b00000, 0b00000, 0b01100, 0b00100, 0b01000)
    g('*', 0b00000, 0b00100, 0b10101, 0b01110, 0b10101, 0b00100, 0b00000)
    g('!', 0b00100, 0b00100, 0b00100, 0b00100, 0b00100, 0b00000, 0b00100)
    g('?', 0b01110, 0b10001, 0b00001, 0b00010, 0b00100, 0b00000, 0b00100)
    g('\'', 0b01100, 0b00100, 0b01000, 0b00000, 0b00000, 0b00000, 0b00000)
    g('"', 0b01010, 0b01010, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000)
    g('&', 0b01100, 0b10010, 0b10100, 0b01000, 0b10101, 0b10010, 0b01101)
    g('/', 0b00000, 0b00001, 0b00010, 0b00100, 0b01000, 0b10000, 0b00000)
    g('(', 0b00010, 0b00100, 0b01000, 0b01000, 0b01000, 0b00100, 0b00010)
    g(')', 0b01000, 0b00100, 0b00010, 0b00010, 0b00010, 0b00100, 0b01000)
    g('+', 0b00000, 0b00100, 0b00100, 0b11111, 0b00100, 0b00100, 0b00000)
    g('#', 0b01010, 0b01010, 0b11111, 0b01010, 0b11111, 0b01010, 0b01010)
    g('_', 0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b00000, 0b11111)
    g(' ', 0, 0, 0, 0, 0, 0, 0)
}

/** Upper-cased, accents stripped, so most Latin titles fit the pixel font. */
fun pixelForm(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").uppercase()

/** True when every character of [text] (in [pixelForm]) has a pixel glyph. */
fun pixelSupported(text: String): Boolean = pixelForm(text).all { it in Glyphs }

/** Width of [text] in pixel-font cells of [px]. */
fun pixelTextWidth(text: String, px: Float): Float = (text.length * 6 - 1).coerceAtLeast(0) * px

/**
 * Draws [text] in the pixel font with its top-left at [at]; [px] is one font pixel. Text the
 * pixel font cannot show is drawn in the system monospace face at the same height instead.
 */
fun DrawScope.drawPixelText(text: String, at: Offset, px: Float, color: Color, glow: Boolean = true, dotFrac: Float = 0.86f, round: Boolean = false): Float {
    val form = pixelForm(text)
    if (!form.all { it in Glyphs }) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            textSize = px * 8.6f
            typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
            if (glow) setShadowLayer(px * 1.6f, 0f, 0f, color.copy(alpha = 0.6f).toArgb())
        }
        drawContext.canvas.nativeCanvas.drawText(text, at.x, at.y + px * 6.9f, paint)
        return paint.measureText(text)
    }
    val dot = px * dotFrac
    var x = at.x
    for (c in form) {
        val rows = Glyphs.getValue(c)
        for (r in 0 until 7) {
            val bits = rows[r]
            if (bits == 0) continue
            for (col in 0 until 5) {
                if (bits and (1 shl (4 - col)) == 0) continue
                val o = Offset(x + col * px, at.y + r * px)
                if (glow) drawRect(color.copy(alpha = 0.22f), o - Offset(px * 0.3f, px * 0.3f), Size(dot + px * 0.6f, dot + px * 0.6f))
                if (round) drawCircle(color, dot / 2, o + Offset(dot / 2, dot / 2)) else drawRect(color, o, Size(dot, dot))
            }
        }
        x += 6 * px
    }
    return x - at.x - px
}

/** Cuts [text] to fit [maxW] at [px], ending in "..." when cut. */
fun pixelEllipsize(text: String, px: Float, maxW: Float): String {
    if (pixelTextWidth(text, px) <= maxW) return text
    val cells = ((maxW / px + 1) / 6).toInt()
    if (cells <= 3) return text.take(cells.coerceAtLeast(0))
    return text.take(cells - 3).trimEnd() + "..."
}

// ---------------------------------------------------------------------------------------------
// Bevels, title bars, windows

/** 2 dp bevel: raised = light edge top-left, dark edge bottom-right; sunken is the reverse. */
fun DrawScope.drawBevel(t: SkinTokens, rect: Rect, raised: Boolean, width: Float = 2.dp.toPx()) {
    val hi = if (raised) t.bevelHi else t.bevelLo
    val lo = if (raised) t.bevelLo else t.bevelHi
    drawRect(hi, rect.topLeft, Size(rect.width, width))
    drawRect(hi, rect.topLeft, Size(width, rect.height))
    drawRect(lo, Offset(rect.left, rect.bottom - width), Size(rect.width, width))
    drawRect(lo, Offset(rect.right - width, rect.top), Size(width, rect.height))
}

/** Title bar with its title and the decorative minimise / maximise / close glyphs. */
fun DrawScope.drawSkinTitleBar(t: SkinTokens, rect: Rect, title: String) {
    drawRect(Brush.horizontalGradient(t.titleBar, startX = rect.left, endX = rect.right), rect.topLeft, rect.size)
    val h = rect.height
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.titleInk.toArgb()
        textSize = h * 0.46f
        typeface = TitleTypeface
    }
    val bw = h * 0.68f
    val bh = h * 0.6f
    val glyphsW = 3 * bw + 2 * h * 0.08f + h * 0.2f
    drawContext.canvas.nativeCanvas.drawText(fitText(title, paint, rect.width - glyphsW - h * 0.6f), rect.left + h * 0.3f, rect.top + h * 0.66f, paint)
    var x = rect.right - h * 0.2f - bw
    for (kind in listOf(2, 1, 0)) { // close, maximise, minimise (right to left)
        val b = Rect(x, rect.top + (h - bh) / 2, x + bw, rect.top + (h + bh) / 2)
        drawRect(t.chrome, b.topLeft, b.size)
        drawBevel(t, b, raised = true, width = max(1f, h * 0.05f))
        val ink = t.panelInk
        val s = bh * 0.42f
        val c = b.center
        val sw = max(1f, h * 0.06f)
        when (kind) {
            0 -> drawRect(ink, Offset(c.x - s / 2, c.y + s * 0.3f), Size(s, sw * 1.4f))
            1 -> {
                drawRect(ink, Offset(c.x - s / 2, c.y - s / 2), Size(s, sw * 1.6f))
                drawRect(ink, Offset(c.x - s / 2, c.y - s / 2), Size(sw, s))
                drawRect(ink, Offset(c.x + s / 2 - sw, c.y - s / 2), Size(sw, s))
                drawRect(ink, Offset(c.x - s / 2, c.y + s / 2 - sw), Size(s, sw))
            }
            else -> {
                drawLine(ink, Offset(c.x - s / 2, c.y - s / 2), Offset(c.x + s / 2, c.y + s / 2), sw * 1.3f)
                drawLine(ink, Offset(c.x + s / 2, c.y - s / 2), Offset(c.x - s / 2, c.y + s / 2), sw * 1.3f)
            }
        }
        x -= bw + h * 0.08f
    }
}

/** Dotted desktop behind the windows. */
@Composable
private fun Desktop(content: @Composable () -> Unit) {
    val t = skinTokens()
    Box(
        Modifier.fillMaxSize().drawBehind {
            val step = 8.dp.toPx()
            val r = 1.dp.toPx()
            var y = step / 2
            while (y < size.height) {
                var x = step / 2
                while (x < size.width) {
                    drawRect(t.desktopDot, Offset(x - r / 2, y - r / 2), Size(r * 1.2f, r * 1.2f))
                    x += step
                }
                y += step
            }
        },
    ) { content() }
}

/** A raised window with a title bar; [content] sits on the chrome. */
@Composable
private fun SkinWindow(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val t = skinTokens()
    BoxWithConstraints(modifier) {
        // Tiny windows (picker thumbnails, small widgets) get a slimmer bar and padding.
        val small = maxHeight < 160.dp
        val bar = if (small) (maxHeight * 0.2f).coerceAtLeast(12.dp) else TITLE_BAR.dp
        val pad = if (small) 3.dp else 6.dp
        Column(
            Modifier.fillMaxSize()
            .drawBehind {
                drawRect(Color.Black.copy(alpha = 0.28f), Offset(3.dp.toPx(), 4.dp.toPx()), size)
                drawRect(t.chrome)
                drawBevel(t, Rect(Offset.Zero, size), raised = true)
            }
                .padding(3.dp),
        ) {
            Canvas(Modifier.fillMaxWidth().height(bar).clearAndSetSemantics { }) {
                drawSkinTitleBar(t, Rect(Offset.Zero, size), title)
            }
            Column(Modifier.fillMaxWidth().weight(1f).padding(pad), verticalArrangement = Arrangement.spacedBy(pad), content = content)
        }
    }
}

/** Black sunken display panel. */
private fun Modifier.displayPanel(t: SkinTokens) = this
    .drawBehind {
        drawRect(t.display)
        drawBevel(t, Rect(Offset.Zero, size), raised = false)
    }
    .padding(2.dp)
    .clipToBounds()

// ---------------------------------------------------------------------------------------------
// Display parts: marquee, spectrum, time

private fun marqueeText(state: PlayerUiState, noMedia: String, buffering: String): String = when {
    state.isIdle -> noMedia
    state.status == PlaybackStatus.Buffering -> buffering
    else -> listOf(state.title, state.artist).filter { it.isNotBlank() }.joinToString(" - ").ifBlank { "RETROPLAYER" } + " ***"
}

/** Scrolls at 60 dp/s; restarts on track change; static and truncated under reduced motion. */
@Composable
private fun Marquee(state: PlayerUiState, animate: Boolean, modifier: Modifier = Modifier) {
    val t = skinTokens()
    val o = skinOptions()
    val text = marqueeText(state, stringResource(R.string.skin_no_media), stringResource(R.string.skin_buffering))
    val clock = remember(state.trackKey, text) { mutableFloatStateOf(0f) }
    LaunchedEffect(state.trackKey, text, animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (true) withFrameNanos { now ->
            if (last >= 0) clock.floatValue += (now - last) / 1_000_000_000f
            last = now
        }
    }
    Canvas(modifier.displayPanel(t).semantics { contentDescription = text }) {
        val px = min(size.height * 0.62f / 7f, 26.sp.toPx() / 8f)
        val y = (size.height - 7 * px) / 2
        val pad = 6.dp.toPx()
        drawMarquee(text, px, y, pad, t.text(o), if (animate) clock.floatValue * MARQUEE_DP_PER_SEC * density else null)
    }
}

/** Draws the marquee: scrolling by [scroll] px, or static and ellipsized when null. */
fun DrawScope.drawMarquee(text: String, px: Float, y: Float, pad: Float, color: Color, scroll: Float?) {
    if (scroll == null) {
        drawPixelText(pixelEllipsize(text, px, size.width - 2 * pad), Offset(pad, y), px, color)
        return
    }
    val w = pixelTextWidth(text, px) + 8 * px
    val start = size.width - (scroll % (w + size.width))
    clipRect {
        drawPixelText(text, Offset(start, y), px, color)
        if (start + w < size.width) drawPixelText(text, Offset(start + w + size.width, y), px, color)
    }
}

/** 16 bars with peak caps that fall slowly. Flat when idle. */
@Composable
private fun Spectrum(state: PlayerUiState, audio: PseudoAudio, animate: Boolean, modifier: Modifier = Modifier, bars: Int = SPECTRUM_BARS) {
    val t = skinTokens()
    val o = skinOptions()
    val peaks = remember(bars) { FloatArray(bars) }
    // Plain holder (not state): written while drawing.
    val lastT = remember { FloatArray(1) { -1f } }
    Canvas(modifier.displayPanel(t).clearAndSetSemantics { }) {
        val time = audio.time.value
        val levels = if (state.isIdle) FloatArray(bars) else audio.bands(bars, time).let { b -> if (b.size == bars) b else FloatArray(bars) { b[it % b.size] } }
        val dt = if (lastT[0] < 0f) 0f else (time - lastT[0]).coerceIn(0f, 0.2f)
        lastT[0] = time
        for (i in 0 until bars) {
            peaks[i] = if (!animate) levels[i] else max(levels[i], peaks[i] - PEAK_FALL_PER_SEC * dt)
        }
        drawSpectrum(t.text(o), t.peak(o), levels, peaks)
    }
}

/** Segmented bars at the full DrawScope size. Shared with widgets. */
fun DrawScope.drawSpectrum(color: Color, peak: Color, levels: FloatArray, peaks: FloatArray?) {
    val n = levels.size
    val pad = 4.dp.toPx()
    val gap = max(1.dp.toPx(), (size.width - 2 * pad) / n * 0.22f)
    val bw = ((size.width - 2 * pad) - gap * (n - 1)) / n
    val seg = (size.height / 34f).coerceIn(2.dp.toPx(), 7.dp.toPx())
    val segGap = max(1f, seg * 0.35f)
    val top = pad
    val bottom = size.height - pad
    val usable = bottom - top
    for (i in 0 until n) {
        val x = pad + i * (bw + gap)
        val h = (levels[i].coerceIn(0f, 1f) * usable)
        var y = bottom - seg
        while (y >= bottom - h - 0.5f && y >= top) {
            drawRect(color, Offset(x, y), Size(bw, seg))
            y -= seg + segGap
        }
        // Floor line so a flat spectrum still reads as bars.
        drawRect(color.copy(alpha = 0.35f), Offset(x, bottom - 1.dp.toPx()), Size(bw, 1.dp.toPx()))
        if (peaks != null) {
            val py = bottom - peaks[i].coerceIn(0f, 1f) * usable - 2f * 1.dp.toPx()
            drawRect(peak, Offset(x, py.coerceAtLeast(top)), Size(bw, 2.dp.toPx()))
        }
    }
}

private fun stateWord(state: PlayerUiState): String = when (state.status) {
    PlaybackStatus.Playing -> "PLAY"
    PlaybackStatus.Paused -> "PAUSE"
    PlaybackStatus.Buffering -> "BUFF"
    else -> "STOP"
}

private fun timeText(state: PlayerUiState): String = when {
    state.isIdle -> "--:--"
    state.status == PlaybackStatus.Buffering -> "00:00"
    else -> {
        val s = state.positionMs / 1000
        "%02d:%02d".format((s / 60).coerceAtMost(99), s % 60)
    }
}

/** MM:SS plus PLAY / PAUSE / STOP / BUFF and STEREO. Paused: the time blinks every 500 ms. */
@Composable
private fun TimePanel(state: PlayerUiState, animate: Boolean, modifier: Modifier = Modifier) {
    val t = skinTokens()
    val o = skinOptions()
    var blinkOn by remember { mutableStateOf(true) }
    LaunchedEffect(state.status, animate) {
        blinkOn = true
        if (state.status != PlaybackStatus.Paused || !animate) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(PAUSE_BLINK_MS)
            blinkOn = !blinkOn
        }
    }
    val time = timeText(state)
    Canvas(modifier.displayPanel(t).semantics { contentDescription = "$time ${stateWord(state)}" }) {
        drawTimePanel(t.text(o), time, stateWord(state), showTime = blinkOn)
    }
}

/** Time digits (46 sp, fitted) with the state words on the right. Shared with widgets. */
fun DrawScope.drawTimePanel(color: Color, time: String, word: String, showTime: Boolean = true) {
    val pad = 8.dp.toPx()
    val small = min(size.height * 0.16f / 7f * 1.6f, 2.2.dp.toPx())
    // Very narrow panels (picker thumbnails) show the time alone.
    val words = size.width >= 150.dp.toPx()
    val wordsW = if (words) pixelTextWidth("STEREO", small) + pad else 0f
    val px = min(46.sp.toPx() / 8f, min((size.height - 2 * pad) / 7f, (size.width - 2 * pad - wordsW) / (pixelTextWidth(time, 1f) + 1f)))
    val y = (size.height - 7 * px) / 2
    if (showTime) drawPixelText(time, Offset(pad, y), px, color)
    if (!words) return
    val wx = size.width - pad - pixelTextWidth("STEREO", small)
    drawPixelText(word, Offset(wx, y), small, color)
    drawPixelText("STEREO", Offset(wx, y + 7 * px - 7 * small), small, color.copy(alpha = 0.75f))
}

// ---------------------------------------------------------------------------------------------
// Seek groove and pixel buttons

@Composable
private fun SeekGroove(state: PlayerUiState, onSeek: ((Long) -> Unit)?, modifier: Modifier = Modifier) {
    val t = skinTokens()
    var drag by remember { mutableStateOf<Float?>(null) }
    val canSeek = onSeek != null && state.canSeek && state.durationMs > 0 && !state.isIdle
    val desc = stringResource(R.string.retro_cd_seek_knob)
    Canvas(
        modifier
            .then(if (canSeek) Modifier.semantics { contentDescription = desc } else Modifier.clearAndSetSemantics { })
            .then(
                if (canSeek) {
                    Modifier
                        .pointerInput(state.durationMs) {
                            detectTapGestures { o -> onSeek?.invoke((grooveFraction(o.x, size.width.toFloat(), density) * state.durationMs).toLong()) }
                        }
                        .pointerInput(state.durationMs) {
                            detectHorizontalDragGestures(
                                onDragStart = { o -> drag = grooveFraction(o.x, size.width.toFloat(), density) },
                                onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                                onDragCancel = { drag = null },
                            ) { change, _ ->
                                change.consume()
                                drag = grooveFraction(change.position.x, size.width.toFloat(), density)
                            }
                        }
                } else Modifier,
            ),
    ) {
        drawSeekGroove(t, drag ?: if (state.isIdle) 0f else state.progress)
    }
}

private fun grooveFraction(x: Float, w: Float, density: Float): Float {
    val thumb = 14f * density
    return ((x - thumb / 2) / (w - thumb)).coerceIn(0f, 1f)
}

/** Sunken groove with a raised thumb. Shared with widgets. */
fun DrawScope.drawSeekGroove(t: SkinTokens, progress: Float) {
    val gh = 6.dp.toPx()
    val groove = Rect(0f, (size.height - gh) / 2, size.width, (size.height + gh) / 2)
    drawRect(t.groove, groove.topLeft, groove.size)
    drawBevel(t, groove, raised = false, width = 1.5f.dp.toPx())
    val tw = 14.dp.toPx()
    val th = min(size.height, 22.dp.toPx())
    val x = (size.width - tw) * progress.coerceIn(0f, 1f)
    val thumb = Rect(x, (size.height - th) / 2, x + tw, (size.height + th) / 2)
    drawRect(t.chrome, thumb.topLeft, thumb.size)
    drawBevel(t, thumb, raised = true)
}

enum class PixelIcon { Prev, Play, Pause, Stop, Next }

/** Crisp pixel icon on a 9 x 9 grid inside [rect]. */
fun DrawScope.drawPixelIcon(icon: PixelIcon, rect: Rect, color: Color) {
    val p = floor1(min(rect.width, rect.height) / 9f)
    val o = Offset(rect.center.x - 4.5f * p, rect.center.y - 4.5f * p)
    fun px(c: Int, r: Int, w: Int = 1, h: Int = 1) = drawRect(color, o + Offset(c * p, r * p), Size(w * p, h * p))
    when (icon) {
        PixelIcon.Play -> for (r in 0..8) { val w = if (r <= 4) r + 1 else 9 - r; px(2, r, w) }
        PixelIcon.Pause -> { px(1, 0, 3, 9); px(5, 0, 3, 9) }
        PixelIcon.Stop -> px(1, 1, 7, 7)
        PixelIcon.Prev -> { px(0, 0, 2, 9); for (r in 0..8) { val w = if (r <= 4) r + 1 else 9 - r; px(8 - w + 1, r, w) } }
        PixelIcon.Next -> { px(7, 0, 2, 9); for (r in 0..8) { val w = if (r <= 4) r + 1 else 9 - r; px(1, r, w) } }
    }
}

private fun floor1(v: Float) = max(1f, kotlin.math.floor(v))

/** A bevelled button face at the full DrawScope size; [sunk] when active or pressed. */
fun DrawScope.drawSkinButton(t: SkinTokens, icon: PixelIcon, sunk: Boolean, activeInk: Color, ink: Color = t.panelInk) {
    drawRect(t.chrome)
    drawBevel(t, Rect(Offset.Zero, size), raised = !sunk)
    val inset = size.minDimension * 0.28f
    val shift = if (sunk) 1.dp.toPx() else 0f
    drawPixelIcon(icon, Rect(inset + shift, inset + shift, size.width - inset + shift, size.height - inset + shift), if (sunk) activeInk else ink)
}

@Composable
private fun SkinButton(icon: PixelIcon, description: String, active: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val t = skinTokens()
    val o = skinOptions()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val view = LocalView.current
    Canvas(
        modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .semantics {
                            contentDescription = description
                            if (active) stateDescription = "Active"
                        }
                        .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            onClick()
                        }
                } else Modifier.clearAndSetSemantics { },
            ),
    ) {
        // The active button takes the display colour on a black face, like a lit display key.
        if (active) {
            drawRect(t.display)
            drawBevel(t, Rect(Offset.Zero, size), raised = false)
            val inset = size.minDimension * 0.28f
            drawPixelIcon(icon, Rect(inset, inset, size.width - inset, size.height - inset), t.text(o))
        } else {
            drawSkinButton(t, icon, sunk = pressed, activeInk = t.text(o), ink = t.panelInk.copy(alpha = if (enabled) 1f else 0.4f))
        }
    }
}

@Composable
private fun SkinButtons(state: PlayerUiState, actions: PlayerActions?, modifier: Modifier = Modifier) {
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    val paused = state.status == PlaybackStatus.Paused
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val m = Modifier.weight(1f).fillMaxHeight()
        SkinButton(PixelIcon.Prev, stringResource(R.string.cd_previous), false, actions?.onPrevious, m, enabled = state.canPrevious)
        SkinButton(PixelIcon.Play, stringResource(R.string.cd_play), playing, actions?.onPlay, m)
        SkinButton(PixelIcon.Pause, stringResource(R.string.cd_pause), paused, actions?.onPause, m)
        SkinButton(PixelIcon.Stop, stringResource(R.string.skin_stop), state.isIdle, actions?.onPause, m)
        SkinButton(PixelIcon.Next, stringResource(R.string.cd_next), false, actions?.onNext, m, enabled = state.canNext)
    }
}

// ---------------------------------------------------------------------------------------------
// Windows

@Composable
private fun ArtThumb(state: PlayerUiState, modifier: Modifier) {
    val t = skinTokens()
    val openArt = rememberArtSheet(state)
    Box(modifier.displayPanel(t).clickable(enabled = state.art != null && !state.isIdle, onClick = openArt)) {
        val art = state.art
        if (art != null && !state.isIdle) {
            Image(art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** The player window: marquee, time (+ thumb), spectrum, seek, buttons. */
@Composable
private fun PlayerWindow(state: PlayerUiState, actions: PlayerActions?, audio: PseudoAudio, animate: Boolean, modifier: Modifier, thumb: Boolean) {
    SkinWindow(stringResource(R.string.skin_window_player), modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val compact = maxHeight < 300.dp
            val timeH = if (compact) 64.dp else 88.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Marquee(state, animate, Modifier.fillMaxWidth().height(if (compact) 36.dp else 44.dp))
                Row(Modifier.fillMaxWidth().height(timeH), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimePanel(state, animate, Modifier.weight(1f).fillMaxHeight())
                    if (thumb && state.art != null && !state.isIdle) ArtThumb(state, Modifier.fillMaxHeight().aspectRatio(1f))
                }
                Spectrum(state, audio, animate, Modifier.fillMaxWidth().weight(1f))
                SeekGroove(state, actions?.onSeek, Modifier.fillMaxWidth().height(26.dp))
                SkinButtons(state, actions, Modifier.fillMaxWidth().height(48.dp))
            }
        }
    }
}

/** The display window: marquee, time, spectrum. */
@Composable
private fun DisplayWindow(state: PlayerUiState, audio: PseudoAudio, animate: Boolean, modifier: Modifier) {
    SkinWindow(stringResource(R.string.skin_window_display), modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val small = maxHeight < 120.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Marquee(state, animate, Modifier.fillMaxWidth().height(if (small) 26.dp else 44.dp))
                Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TimePanel(state, animate, Modifier.weight(0.42f).fillMaxHeight())
                    Spectrum(state, audio, animate, Modifier.weight(0.58f).fillMaxHeight())
                }
            }
        }
    }
}

/** The controls window: time, seek, buttons. */
@Composable
private fun ControlsWindow(state: PlayerUiState, actions: PlayerActions, animate: Boolean, modifier: Modifier) {
    SkinWindow(stringResource(R.string.skin_window_controls), modifier) {
        TimePanel(state, animate, Modifier.fillMaxWidth().weight(1f))
        SeekGroove(state, actions.onSeek, Modifier.fillMaxWidth().height(26.dp))
        SkinButtons(state, actions, Modifier.fillMaxWidth().height(48.dp))
    }
}

@Composable
private fun PlaylistWindow(state: PlayerUiState, modifier: Modifier) {
    val t = skinTokens()
    val o = skinOptions()
    val rows = buildList {
        if (!state.isIdle) add(PlaylistRow(state.title, state.artist))
        state.playlist.filterNot { !state.isIdle && it.title == state.title && it.artist == state.artist }.forEach { add(it) }
    }
    SkinWindow(stringResource(R.string.skin_window_playlist), modifier) {
        Column(Modifier.fillMaxWidth().weight(1f).displayPanel(t).padding(horizontal = 6.dp, vertical = 4.dp)) {
            val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 20.sp)
            rows.forEachIndexed { i, r ->
                val current = i == 0 && !state.isIdle
                Text(
                    "${i + 1}. ${r.title} - ${r.artist}",
                    style = mono,
                    color = if (current) t.display else t.text(o).copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().then(if (current) Modifier.background(t.text(o)) else Modifier).padding(horizontal = 2.dp),
                )
            }
            if (rows.isEmpty()) Text(stringResource(R.string.skin_no_media), style = mono, color = t.text(o).copy(alpha = 0.6f))
        }
        Text(
            stringResource(R.string.skin_playlist_footer),
            style = MaterialTheme.typography.labelSmall,
            color = t.panelInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtWindow(state: PlayerUiState, modifier: Modifier) {
    val t = skinTokens()
    val openArt = rememberArtSheet(state)
    SkinWindow(stringResource(R.string.skin_window_art), modifier) {
        Box(
            Modifier.fillMaxWidth().weight(1f).displayPanel(t).clickable(enabled = state.art != null && !state.isIdle, onClick = openArt),
            contentAlignment = Alignment.Center,
        ) {
            val art = state.art
            if (art != null && !state.isIdle) {
                Image(art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

/** Kicker-less title line for screen readers (the marquee carries the visible title). */
@Composable
private fun HiddenTitle(state: PlayerUiState) {
    val title = if (state.isIdle) stringResource(R.string.retro_nothing_playing) else state.title
    Spacer(Modifier.size(1.dp).semantics { heading(); contentDescription = title })
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 16.4). Board y is measured below the top bar (design y - 96).

private class SkinScreen(val state: PlayerUiState, val actions: PlayerActions, val audio: PseudoAudio, val animate: Boolean) {
    val idle get() = state.isIdle

    /** "Open Spotify" + "Choose source app", or the access card, in a stretchy slot. */
    @Composable
    fun Status(board: BoardScope, x: Float, y: Float, w: Float) = with(board) {
        Box(Modifier.area(x, y, w)) {
            if (state.status == PlaybackStatus.PermissionMissing) AccessCard(stringResource(R.string.skin_access_body), actions)
            else IdleControls(actions)
        }
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                HiddenTitle(state)
                PlayerWindow(state, actions, audio, animate, Modifier.areaSized(16f, 8f, 433f, if (idle) 430f else 610f), thumb = true)
                if (idle) Status(this, 16f, 452f, 433f)
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                HiddenTitle(state)
                PlayerWindow(state, actions, audio, animate, Modifier.areaSized(32f, 8f, 666f, 520f), thumb = true)
                if (idle) Status(this, 32f, 560f, 666f) else PlaylistWindow(state, Modifier.areaSized(32f, 548f, 666f, 290f))
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                HiddenTitle(state)
                PlayerWindow(state, actions, audio, animate, Modifier.areaSized(24f, 8f, 556f, 600f), thumb = false)
                ArtWindow(state, Modifier.areaSized(604f, 8f, 340f, 372f))
                if (idle) Status(this, 604f, 400f, 340f) else PlaylistWindow(state, Modifier.areaSized(604f, 396f, 340f, 212f))
            }
        }
    }

    @Composable
    fun Tabletop(hinge: HingeBand?) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
            val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
            ArtBoard(968f, 353f, Modifier.height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                HiddenTitle(state)
                DisplayWindow(state, audio, animate, Modifier.areaSized(32f, 28f, 904f, 304f))
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                if (idle) Status(this, 32f, 18f, 600f) else ControlsWindow(state, actions, animate, Modifier.areaSized(32f, 18f, 600f, 206f))
                ArtWindow(state, Modifier.areaSized(668f, 18f, 268f, 296f))
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                HiddenTitle(state)
                PlayerWindow(state, actions, audio, animate, Modifier.areaSized(16f, 4f, 470f, 352f), thumb = false)
                if (idle) Status(this, 502f, 4f, 217f) else ArtWindow(state, Modifier.areaSized(502f, 4f, 217f, 252f))
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                HiddenTitle(state)
                PlayerWindow(state, actions, audio, animate, Modifier.areaSized(16f, 28f, 308f, if (idle) 330f else 512f), thumb = true)
                if (idle) Status(this, 16f, 372f, 308f)
            }
        }
    }
}

/** Frozen spectrum levels for widgets and share cards. */
fun skinStillLevels(trackKey: String?, bars: Int, playing: Boolean): FloatArray =
    if (!playing) FloatArray(bars) else PseudoSignal.frozen(trackKey).bands(bars, PseudoSignal.frozenTime(trackKey)).let { b -> FloatArray(bars) { b[it % b.size] } }

/** Marquee text for widgets (static). */
fun skinMarquee(title: String, artist: String, idle: Boolean, noMedia: String): String =
    if (idle) noMedia else listOf(title, artist).filter { it.isNotBlank() }.joinToString(" - ")

/** Time text for widgets. */
fun skinTime(positionMs: Long, idle: Boolean): String = if (idle) "--:--" else {
    val s = positionMs / 1000
    "%02d:%02d".format((s / 60).coerceAtMost(99), s % 60)
}

// ---------------------------------------------------------------------------------------------
// Static drawing for widgets (DESIGN.md 16.6): static marquee, frozen spectrum

private inline fun DrawScope.inRect(r: Rect, block: DrawScope.() -> Unit) =
    inset(r.left, r.top, size.width - r.right, size.height - r.bottom, block)

/** The dotted desktop at the full DrawScope size. */
fun DrawScope.drawSkinDesktop(t: SkinTokens) {
    drawRect(t.desktop)
    val step = 8.dp.toPx()
    var y = step / 2
    while (y < size.height) {
        var x = step / 2
        while (x < size.width) {
            drawRect(t.desktopDot, Offset(x - 0.5f, y - 0.5f), Size(1.2f, 1.2f))
            x += step
        }
        y += step
    }
}

/** Raised window with its title bar; returns the content rect. */
fun DrawScope.drawSkinWindowFrame(t: SkinTokens, rect: Rect, title: String, bar: Float, pad: Float): Rect {
    drawRect(Color.Black.copy(alpha = 0.28f), rect.topLeft + Offset(3f, 4f), rect.size)
    drawRect(t.chrome, rect.topLeft, rect.size)
    drawBevel(t, rect, raised = true)
    val barRect = Rect(rect.left + 3f, rect.top + 3f, rect.right - 3f, rect.top + 3f + bar)
    drawSkinTitleBar(t, barRect, title)
    return Rect(rect.left + 3f + pad, barRect.bottom + pad, rect.right - 3f - pad, rect.bottom - 3f - pad)
}

/** Sunken black panel; returns its inner rect. */
fun DrawScope.drawSkinPanel(t: SkinTokens, rect: Rect): Rect {
    drawRect(t.display, rect.topLeft, rect.size)
    drawBevel(t, rect, raised = false)
    return Rect(rect.left + 2f, rect.top + 2f, rect.right - 2f, rect.bottom - 2f)
}

/** Mini window: title bar, static marquee, [levels] bars. */
fun DrawScope.drawSkinMiniStill(t: SkinTokens, o: ThemeOptions, rect: Rect, title: String, marquee: String, levels: FloatArray) {
    val bar = (rect.height * 0.2f).coerceIn(14f, 22f)
    val c = drawSkinWindowFrame(t, rect, title, bar, 4f)
    val mh = (c.height * 0.42f).coerceAtMost(30f)
    val m = drawSkinPanel(t, Rect(c.left, c.top, c.right, c.top + mh))
    inRect(m) {
        val px = (size.height * 0.6f / 7f)
        drawMarquee(marquee, px, (size.height - 7 * px) / 2, 4f, t.text(o), scroll = null)
    }
    val s = drawSkinPanel(t, Rect(c.left, c.top + mh + 4f, c.right, c.bottom))
    inRect(s) { drawSpectrum(t.text(o), t.peak(o), levels, levels) }
}

/** The whole player window, leaving [buttonsH] at the bottom for the widget's own buttons. */
fun DrawScope.drawSkinPlayerStill(
    t: SkinTokens, o: ThemeOptions, rect: Rect, title: String, marquee: String,
    time: String, word: String, levels: FloatArray, progress: Float,
    art: androidx.compose.ui.graphics.ImageBitmap?, buttonsH: Float,
) {
    val c = drawSkinWindowFrame(t, rect, title, 24f, 6f)
    var y = c.top
    val m = drawSkinPanel(t, Rect(c.left, y, c.right, y + 36f))
    inRect(m) {
        val px = min(size.height * 0.62f / 7f, 3f)
        drawMarquee(marquee, px, (size.height - 7 * px) / 2, 5f, t.text(o), scroll = null)
    }
    y += 36f + 6f
    val timeH = 64f
    val thumbW = if (art != null) timeH else 0f
    val tp = drawSkinPanel(t, Rect(c.left, y, c.right - (if (art != null) thumbW + 6f else 0f), y + timeH))
    inRect(tp) { drawTimePanel(t.text(o), time, word) }
    if (art != null) {
        val a = drawSkinPanel(t, Rect(c.right - thumbW, y, c.right, y + timeH))
        drawImage(
            art,
            dstOffset = androidx.compose.ui.unit.IntOffset(a.left.toInt(), a.top.toInt()),
            dstSize = androidx.compose.ui.unit.IntSize(a.width.toInt(), a.height.toInt()),
        )
    }
    y += timeH + 6f
    val seekH = 22f
    val bottom = c.bottom - buttonsH - 6f - seekH - 6f
    if (bottom > y + 20f) {
        val sp = drawSkinPanel(t, Rect(c.left, y, c.right, bottom))
        inRect(sp) { drawSpectrum(t.text(o), t.peak(o), levels, levels) }
    }
    inRect(Rect(c.left, c.bottom - buttonsH - 6f - seekH, c.right, c.bottom - buttonsH - 6f)) { drawSeekGroove(t, progress) }
}

/** A widget button: bevelled face, or the lit display style when [active]. */
fun DrawScope.drawSkinButtonStill(t: SkinTokens, o: ThemeOptions, icon: PixelIcon, active: Boolean) {
    if (active) {
        drawRect(t.display)
        drawBevel(t, Rect(Offset.Zero, size), raised = false)
        val inset = size.minDimension * 0.28f
        drawPixelIcon(icon, Rect(inset, inset, size.width - inset, size.height - inset), t.text(o))
    } else {
        drawSkinButton(t, icon, sunk = false, activeInk = t.text(o))
    }
}
