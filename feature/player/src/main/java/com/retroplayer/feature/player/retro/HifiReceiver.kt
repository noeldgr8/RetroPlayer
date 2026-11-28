package com.retroplayer.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.HifiTokens
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.ThemeOptions
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Hi-Fi Receiver (DESIGN.md 15.3): a 1970s receiver whose glowing tuning dial doubles as the
 * progress bar, with two VU meters on the Pseudo-Audio Engine and a TUNING knob for seeking.
 */

private val NeedleEasing = CubicBezierEasing(0.3f, 0.7f, 0.2f, 1f)
private const val NEEDLE_SWEEP_MS = 450
private const val SHIMMER_MS = 500
private const val PAUSED_DIAL_OVERLAY = 0.6f
private const val IDLE_DIAL_OVERLAY = 0.78f
private const val REDUCED_METER_LEVEL = 0.6f

/** Condensed system face for dial text (stands in for Barlow Condensed; no bundled fonts). */
private val Condensed = FontFamily(Typeface(android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.NORMAL)))
private val CondensedLight = android.graphics.Typeface.create("sans-serif-condensed-light", android.graphics.Typeface.NORMAL)
private val CondensedBold = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)

internal object HifiReceiverRenderer : ThemeRenderer {
    /** Hero = the receiver plate with dial and meters (as on the picker card and share card). */
    override val heroAspect = 0.62f
    override val shareStory = HeroSlot(24f, 150f, 492f)
    override val sharePost = HeroSlot(16f, 150f, 316f)
    override val shareStoryInfoY = 620f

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
        when (layout) {
            PlayerLayout.InnerPortrait -> HifiInnerPortrait(state, actions, audio, motion.animate)
            PlayerLayout.InnerLandscape -> HifiInnerLandscape(state, actions, audio, motion.animate)
            PlayerLayout.Tabletop -> HifiTabletop(state, actions, audio, motion.animate, hinge)
            PlayerLayout.CoverLandscape -> HifiCoverLandscape(state, actions, audio, motion.animate)
            PlayerLayout.Minimal -> HifiSplit(state, actions, audio, motion.animate)
            else -> HifiCover(state, actions, audio, motion.animate)
        }
    }

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = state ?: SampleHifiState
        val status = when {
            state != null && state.isIdle -> state.status
            playing -> PlaybackStatus.Playing
            else -> PlaybackStatus.Paused
        }
        val shown = s.copy(status = status, isPlaying = status == PlaybackStatus.Playing)
        val audio = rememberPseudoAudio(s.trackKey, status, motion.animate)
        ReceiverPlate(modifier.width(width).height(width * heroAspect), cheek = (width.value * 0.045f).coerceIn(8f, 22f).dp) {
            HifiDial(shown, motion.animate, Modifier.fillMaxWidth().weight(0.46f), compact = width < 260.dp)
            Row(Modifier.fillMaxWidth().weight(0.54f).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HifiMeter(shown, audio, motion.animate, left = true, Modifier.weight(1f).fillMaxHeight())
                HifiMeter(shown, audio, motion.animate, left = false, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

private val SampleHifiState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 78_000, durationMs = 222_000, trackKey = "hifi-receiver-sample",
)

private val TopAndSides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal

@Composable
private fun hifiTokens(): HifiTokens = LocalRetroStyle.current.tokens as HifiTokens

// ---------------------------------------------------------------------------------------------
// Receiver plate: wood cheeks around a brushed panel

@Composable
fun ReceiverPlate(modifier: Modifier = Modifier, cheek: Dp = 16.dp, padding: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) {
    val t = hifiTokens()
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier
            .shadow(if (t.isDark) 12.dp else 8.dp, shape)
            .clip(shape)
            .drawBehind { drawReceiverPlate(t, cheek.toPx()) }
            .padding(start = cheek + padding, end = cheek + padding, top = padding, bottom = padding),
        content = content,
    )
}

/** Wood cheeks (grain stripes) and the brushed panel between them. */
fun DrawScope.drawReceiverPlate(t: HifiTokens, cheek: Float) {
    drawRect(t.wood)
    var x = 0f
    var i = 0
    while (x < size.width) {
        if (x < cheek || x > size.width - cheek) {
            drawLine(t.woodGrain, Offset(x, 0f), Offset(x + (if (i % 3 == 0) 2f else -1f), size.height), if (i % 4 == 0) 1.6f else 0.8f)
        }
        x += 3.5f + (i % 3)
        i++
    }
    val panel = Rect(cheek, 0f, size.width - cheek, size.height)
    drawRect(Brush.verticalGradient(t.panel, startY = 0f, endY = size.height), panel.topLeft, panel.size)
    // Fine vertical brushing.
    var bx = panel.left
    var j = 0
    while (bx < panel.right) {
        drawLine(t.brushing.copy(alpha = t.brushing.alpha * (0.4f + 0.6f * ((j * 37) % 11) / 10f)), Offset(bx, 0f), Offset(bx, size.height), 1f)
        bx += 2f
        j++
    }
    drawLine(Color.Black.copy(alpha = 0.25f), Offset(panel.left, 0f), Offset(panel.left, size.height), 1.5f)
    drawLine(Color.Black.copy(alpha = 0.25f), Offset(panel.right, 0f), Offset(panel.right, size.height), 1.5f)
}

// ---------------------------------------------------------------------------------------------
// Tuning dial

/**
 * The dial: minute scale, title and artist on the glass, station art, needle at the current
 * progress. Track changes sweep the needle back (450 ms) with a short shimmer. Drag to seek.
 */
@Composable
fun HifiDial(
    state: PlayerUiState,
    animate: Boolean,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
    compact: Boolean = false,
) {
    val t = hifiTokens()
    val options = LocalRetroStyle.current.options
    val idle = state.isIdle
    val buffering = state.status == PlaybackStatus.Buffering
    val paused = state.status == PlaybackStatus.Paused

    // Reduced motion: the needle moves in 10-second steps.
    val stepped = if (animate || state.durationMs <= 0) state.progress else {
        val step = 10_000L
        ((state.positionMs / step) * step).toFloat() / state.durationMs
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val needle by animateFloatAsState(
        targetValue = drag ?: if (idle) 0f else stepped,
        animationSpec = if (animate && drag == null) tween(NEEDLE_SWEEP_MS, easing = NeedleEasing) else tween(0),
        label = "needle",
    )

    // Warm-up flicker on play (0.6 -> 1 with one dip, ~300 ms); shimmer on track change.
    val glow = remember { Animatable(if (state.status == PlaybackStatus.Playing) 1f else 0.6f) }
    LaunchedEffect(state.status, animate) {
        if (state.status == PlaybackStatus.Playing && animate) {
            glow.snapTo(0.6f)
            glow.animateTo(1f, keyframes { durationMillis = 300; 0.95f at 90; 0.7f at 150; 1f at 300 })
        } else glow.snapTo(1f)
    }
    val shimmer = remember { Animatable(0f) }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (!animate) return@LaunchedEffect
        shimmer.snapTo(1f)
        shimmer.animateTo(0f, tween(SHIMMER_MS))
    }

    val noStation = stringResource(R.string.hifi_no_station)
    val tuning = stringResource(R.string.hifi_tuning)
    val title = when {
        idle -> noStation
        buffering -> tuning
        else -> state.title
    }
    val artist = if (idle || buffering) "" else state.artist.uppercase()

    Canvas(
        modifier
            .clearAndSetSemantics { }
            .then(
                if (onSeek != null && state.canSeek && state.durationMs > 0 && !idle) {
                    Modifier.pointerInput(state.durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> drag = dialFraction(o.x, size.width.toFloat()) },
                            onDragEnd = { drag?.let { onSeek((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, _ -> drag = dialFraction(change.position.x, size.width.toFloat()) }
                    }
                } else Modifier,
            ),
    ) {
        drawHifiDial(
            t, options,
            title = title,
            artist = artist,
            art = if (idle) null else state.art,
            durationMs = state.durationMs,
            needle = needle,
            overlay = when {
                idle -> IDLE_DIAL_OVERLAY
                paused -> PAUSED_DIAL_OVERLAY
                else -> (1f - glow.value) * 0.6f
            },
            shimmer = if (buffering) 1f else shimmer.value,
            shimmerPhase = if (animate) (System.nanoTime() / 40_000_000L % 5).toFloat() else 0f,
            compact = compact,
        )
    }
}

/** Scale spans x 22 .. width - 56 (in dp, at density). */
private fun dialFraction(x: Float, width: Float): Float {
    val d = width / 400f
    val left = 22f * d
    val right = width - 56f * d
    return ((x - left) / (right - left)).coerceIn(0f, 1f)
}

/** The dial at the full DrawScope size. Shared with widgets and share cards. */
fun DrawScope.drawHifiDial(
    t: HifiTokens,
    options: ThemeOptions,
    title: String,
    artist: String,
    art: ImageBitmap?,
    durationMs: Long,
    needle: Float,
    overlay: Float,
    shimmer: Float = 0f,
    shimmerPhase: Float = 0f,
    compact: Boolean = false,
) {
    val dp = density
    val frame = 6 * dp
    // Frame
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.55f else 0.35f), cornerRadius = CornerRadius(10 * dp))
    val glass = Rect(frame, frame, size.width - frame, size.height - frame)
    val glassR = 6 * dp
    clipPath(roundRectPath(glass, glassR)) {
        val stops = t.dialGlass(options)
        drawRect(Brush.radialGradient(stops, center = glass.center, radius = max(glass.width, glass.height) * 0.75f), glass.topLeft, glass.size)
        val ink = t.dialInk(options)
        val titleInk = t.dialTitle(options)
        // Scale: baseline 30 dp above the bottom; minor ticks every 15 s, major every minute.
        val left = glass.left + 22 * dp - frame
        val right = glass.right - 56 * dp + frame
        val base = glass.bottom - 30 * dp * min(1f, glass.height / (110 * dp))
        drawLine(ink.copy(alpha = 0.7f), Offset(left, base), Offset(right, base), 1.2f * dp)
        val minutes = (durationMs / 60_000f).takeIf { it > 0f } ?: 4f
        val ticks = (minutes * 4).toInt()
        for (k in 0..ticks) {
            val x = left + (right - left) * (k / 4f) / minutes
            val major = k % 4 == 0
            drawLine(ink.copy(alpha = if (major) 0.9f else 0.55f), Offset(x, base), Offset(x, base - (if (major) 12 else 6) * dp), (if (major) 1.4f else 1f) * dp)
            if (major && !compact) {
                drawDialText((k / 4).toString(), x, base + 15 * dp, 15 * dp, ink, CondensedBold, center = true, glow = t.isDark)
            }
        }
        if (!compact) drawDialText("MIN", right + 8 * dp, base + 4 * dp, 11 * dp, ink.copy(alpha = 0.8f), CondensedBold, tracking = 0.15f, glow = t.isDark)

        // Station art (unaltered), top-right.
        val thumb = (0.36f * glass.height).coerceIn(28 * dp, 48 * dp)
        val artRect = Rect(glass.right - 12 * dp - thumb, glass.top + 10 * dp, glass.right - 12 * dp, glass.top + 10 * dp + thumb)
        if (art != null) {
            drawRoundRect(ink.copy(alpha = 0.35f), artRect.topLeft - Offset(3 * dp, 3 * dp), Size(artRect.width + 6 * dp, artRect.height + 6 * dp), CornerRadius(5 * dp))
            clipPath(roundRectPath(artRect, 3 * dp)) {
                drawImage(art, dstOffset = androidx.compose.ui.unit.IntOffset(artRect.left.toInt(), artRect.top.toInt()), dstSize = IntSize(artRect.width.toInt(), artRect.height.toInt()))
            }
        }
        // Title (light condensed, ~0.26 x glass height) and artist caps.
        val textLeft = glass.left + 16 * dp
        val maxTextW = artRect.left - 10 * dp - textLeft
        // 0.26 x glass height, stepping down (to 18 dp) before the title has to ellipsize.
        var titleSize = (0.26f * glass.height).coerceIn(18 * dp, 40 * dp)
        val probe = android.graphics.Paint().apply { typeface = CondensedLight }
        while (titleSize > 18 * dp) {
            probe.textSize = titleSize
            if (probe.measureText(title) <= maxTextW) break
            titleSize -= 1 * dp
        }
        val titleY = glass.top + 10 * dp + titleSize * 0.9f
        drawDialText(ellipsize(title, titleSize, maxTextW, CondensedLight), textLeft, titleY, titleSize, titleInk, CondensedLight, glow = t.isDark)
        if (artist.isNotBlank() && glass.height > 90 * dp) {
            drawDialText(ellipsize(artist, 14 * dp, maxTextW, CondensedBold, 0.16f), textLeft, titleY + 18 * dp, 14 * dp, titleInk.copy(alpha = 0.8f), CondensedBold, tracking = 0.16f, glow = t.isDark)
        }

        // Needle: 3 dp, glow, full height minus 8.
        val nx = left + (right - left) * needle.coerceIn(0f, 1f)
        drawLine(t.needle.copy(alpha = 0.28f), Offset(nx, glass.top + 4 * dp), Offset(nx, glass.bottom - 4 * dp), 9 * dp, StrokeCap.Round)
        drawLine(t.needle, Offset(nx, glass.top + 4 * dp), Offset(nx, glass.bottom - 4 * dp), 3 * dp, StrokeCap.Round)

        // Buffering / track change shimmer: 1 dp white lines every 4 dp, jittering.
        if (shimmer > 0f) {
            var y = glass.top + shimmerPhase * dp
            while (y < glass.bottom) {
                drawLine(Color.White.copy(alpha = 0.22f * shimmer), Offset(glass.left, y), Offset(glass.right, y), 1 * dp)
                y += 4 * dp
            }
        }
        // Top gloss, then the paused / idle dimming.
        drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.16f), 0.45f to Color.Transparent, startY = glass.top, endY = glass.bottom), glass.topLeft, glass.size)
        if (overlay > 0f) drawRect(Color.Black.copy(alpha = overlay), glass.topLeft, glass.size)
    }
}

private fun DrawScope.drawDialText(
    text: String, x: Float, y: Float, sizePx: Float, color: Color,
    typeface: android.graphics.Typeface, center: Boolean = false, tracking: Float = 0f, glow: Boolean = false,
) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = sizePx
        this.typeface = typeface
        letterSpacing = tracking
        textAlign = if (center) android.graphics.Paint.Align.CENTER else android.graphics.Paint.Align.LEFT
        if (glow) setShadowLayer(8 * density, 0f, 0f, color.copy(alpha = 0.7f).toArgb())
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

private fun ellipsize(text: String, sizePx: Float, maxW: Float, typeface: android.graphics.Typeface, tracking: Float = 0f): String {
    if (maxW <= 0f) return ""
    val paint = android.graphics.Paint().apply { textSize = sizePx; this.typeface = typeface; letterSpacing = tracking }
    if (paint.measureText(text) <= maxW) return text
    var end = text.length
    while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxW) end--
    return text.substring(0, end).trimEnd() + "…"
}

// ---------------------------------------------------------------------------------------------
// VU meter

/** Colours for a VU meter face (Hi-Fi Receiver, Reel-to-Reel). */
class VuPalette(val face: List<Color>, val ink: Color, val red: Color, val needle: Color, val dark: Boolean, val glow: Boolean = dark)

fun HifiTokens.vuPalette(o: ThemeOptions) = VuPalette(meterFace(o), meterInk(o), meterRed, meterRed, isDark)

@Composable
fun HifiMeter(state: PlayerUiState, audio: PseudoAudio, animate: Boolean, left: Boolean, modifier: Modifier = Modifier) {
    VuMeter(state, audio, animate, left, hifiTokens().vuPalette(LocalRetroStyle.current.options), modifier)
}

/** A VU meter on the Pseudo-Audio Engine, in any [palette]. */
@Composable
fun VuMeter(state: PlayerUiState, audio: PseudoAudio, animate: Boolean, left: Boolean, palette: VuPalette, modifier: Modifier = Modifier) {
    val playing = state.status == PlaybackStatus.Playing
    // Smoothed needle (120 ms) and falling to rest when not playing.
    val rest by animateFloatAsState(if (playing) 1f else 0f, tween(if (animate) 600 else 0), label = "meterWake")
    // drawVuMeter fits the 200 x 140 face inside whatever size it gets (no overflow).
    Canvas(modifier.clearAndSetSemantics { }) {
        val level = when {
            !playing && rest == 0f -> 0f
            !animate -> REDUCED_METER_LEVEL * rest
            else -> audio.band(if (left) 0.4f else 1.7f, audio.time.value) * rest
        }
        drawVuMeter(palette, level, if (left) "L" else "R")
    }
}

/** VU meter at the full DrawScope size (base 200 x 140). Shared with widgets and share cards. */
fun DrawScope.drawVuMeter(t: HifiTokens, options: ThemeOptions, level: Float, channel: String) =
    drawVuMeter(t.vuPalette(options), level, channel)

/** VU meter in any palette at the full DrawScope size (base 200 x 140). */
fun DrawScope.drawVuMeter(v: VuPalette, level: Float, channel: String) {
    val k = min(size.width / 200f, size.height / 140f)
    val ox = (size.width - 200f * k) / 2
    val oy = (size.height - 140f * k) / 2
    fun p(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
    val face = Rect(p(5f, 5f), p(195f, 135f))
    drawRoundRect(Color.Black.copy(alpha = if (v.dark) 0.6f else 0.3f), p(0f, 0f), Size(200f * k, 140f * k), CornerRadius(8f * k))
    drawRoundRect(
        Brush.radialGradient(v.face, center = face.center, radius = face.width * 0.7f),
        face.topLeft, face.size, CornerRadius(6f * k),
    )
    val ink = v.ink
    val pivot = p(100f, 134f)
    val r = 100f * k
    fun at(deg: Float, rad: Float): Offset {
        val a = Math.toRadians(deg.toDouble())
        return Offset(pivot.x + rad * sin(a).toFloat(), pivot.y - rad * cos(a).toFloat())
    }
    clipPath(roundRectPath(face, 6f * k)) {
        // Arc: ink from -50 to +16, red zone +16 to +50.
        drawArc(ink, -90f - 50f, 66f, false, Offset(pivot.x - r, pivot.y - r), Size(2 * r, 2 * r), style = Stroke(1.5f * k))
        drawArc(v.red, -90f + 16f, 34f, false, Offset(pivot.x - r, pivot.y - r), Size(2 * r, 2 * r), style = Stroke(5f * k))
        var a = -50f
        while (a <= 50f) {
            drawLine(if (a > 16f) v.red else ink, at(a, r), at(a, r + 6f * k), 1.2f * k)
            a += 5f
        }
        val majors = listOf(-50f to "-20", -28f to "-10", -18f to "-7", -10f to "-5", 0f to "-3", 16f to "0", 50f to "+3")
        for ((deg, label) in majors) {
            val red = deg >= 16f
            drawLine(if (red) v.red else ink, at(deg, r), at(deg, r + 12f * k), 1.8f * k)
            val lp = at(deg, r + 20f * k)
            if (lp.y > face.top + 8f * k) drawDialText(label, lp.x, lp.y + 4f * k, 13f * k, if (red) v.red else ink, CondensedBold, center = true)
        }
        drawDialText("VU", pivot.x, p(100f, 96f).y, 18f * k, ink, CondensedBold, center = true, glow = v.dark)
        drawDialText(channel, p(14f, 126f).x, p(14f, 126f).y, 13f * k, ink, CondensedBold)
        // Needle: 2 dp, length 112, angle -50 + 90 x level... the design arc spans -50..+50.
        val angle = -50f + 100f * level.coerceIn(0f, 1f) * 0.9f
        drawLine(Color.Black.copy(alpha = 0.25f), pivot + Offset(1.5f * k, 1.5f * k), at(angle, 112f * k) + Offset(1.5f * k, 1.5f * k), 2f * k, StrokeCap.Round)
        drawLine(v.needle, pivot, at(angle, 112f * k), 2f * k, StrokeCap.Round)
        drawCircle(Color.Black.copy(alpha = 0.6f), 7f * k, pivot)
    }
}

// ---------------------------------------------------------------------------------------------
// Controls: TUNING knob + PREV / PLAY-PAUSE / NEXT

private fun hifiButtonColors(t: HifiTokens, o: ThemeOptions) = MechColors(
    face = t.buttonFace, edge = t.buttonEdge, ink = t.buttonInk, pressedInk = t.buttonInk, led = t.lamp(o),
)

@Composable
private fun HifiButtons(state: PlayerUiState, actions: PlayerActions, big: Boolean, modifier: Modifier = Modifier, vertical: Boolean = false, small: Boolean = false) {
    val t = hifiTokens()
    val colors = hifiButtonColors(t, LocalRetroStyle.current.options)
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    val w = when { big -> 96.dp; small -> 60.dp; else -> 76.dp }
    val h = when { big -> 64.dp; small -> 48.dp; else -> 52.dp }
    @Composable
    fun Label(text: String) = Text(
        text,
        style = TextStyle(fontFamily = Condensed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.em),
        color = t.label,
        modifier = Modifier.padding(top = 4.dp),
    )
    val items: List<@Composable () -> Unit> = listOf(
        {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MechButton(RetroIcons.SkipPrevious, null, stringResource(R.string.cd_previous), colors, actions.onPrevious, Modifier.size(w, h), corner = 6.dp, travel = 3.dp, enabled = state.canPrevious)
                Label(stringResource(R.string.hifi_prev))
            }
        },
        {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MechButton(
                    if (playing) RetroIcons.Pause else RetroIcons.Play, null,
                    stringResource(if (playing) R.string.cd_pause else R.string.cd_play), colors,
                    if (playing) actions.onPause else actions.onPlay,
                    Modifier.size(w, h), lit = playing, ledBar = true, corner = 6.dp, travel = 3.dp,
                )
                Label(stringResource(if (playing) R.string.hifi_pause else R.string.hifi_play))
            }
        },
        {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MechButton(RetroIcons.SkipNext, null, stringResource(R.string.cd_next), colors, actions.onNext, Modifier.size(w, h), corner = 6.dp, travel = 3.dp, enabled = state.canNext)
                Label(stringResource(R.string.hifi_next))
            }
        },
    )
    if (vertical) Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) { items.forEach { it() } }
    else Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) { items.forEach { it() } }
}

@Composable
private fun TuningKnob(state: PlayerUiState, actions: PlayerActions, size: Dp) {
    val t = hifiTokens()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RetroKnob(
            value = state.progress,
            cap = t.knob,
            indicator = if (t.isDark) t.lamp(LocalRetroStyle.current.options) else t.needle,
            knurl = t.knurl,
            sweep = 140f,
            indicatorWidth = 6.dp,
            modifier = Modifier.size(size),
            description = stringResource(R.string.retro_cd_seek_knob),
            durationMs = state.durationMs,
            onValueCommit = if (state.canSeek && state.durationMs > 0 && !state.isIdle) {
                { v -> actions.onSeek((v * state.durationMs).toLong()) }
            } else null,
        )
        Text(
            stringResource(R.string.hifi_tuning_label),
            style = TextStyle(fontFamily = Condensed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.em),
            color = t.label,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

/** Controls row (knob left, buttons right) or stacked (knob above buttons); or the status (15.5). */
@Composable
private fun HifiControls(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier, stacked: Boolean = false, big: Boolean = false, knob: Dp = if (big) 120.dp else 96.dp) {
    when (state.status) {
        PlaybackStatus.Idle -> IdleControls(actions, modifier)
        PlaybackStatus.PermissionMissing -> AccessCard(stringResource(R.string.hifi_access_body), actions, modifier)
        else -> BoxWithConstraints(modifier) {
            // Knob + 3 buttons need ~344 dp in a row; shrink both on narrower plates.
            val avail = maxWidth
            val small = !big && !stacked && avail < 344.dp
            val k = if (small) minOf(knob, 72.dp) else knob
            if (stacked) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TuningKnob(state, actions, k)
                    HifiButtons(state, actions, big, small = avail < 270.dp)
                }
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    TuningKnob(state, actions, k)
                    HifiButtons(state, actions, big, small = small)
                }
            }
        }
    }
}

/** A plate that holds the controls (the cover's "second plate"). */
@Composable
private fun ControlsPlate(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier, stacked: Boolean = false, big: Boolean = false, knob: Dp = if (big) 120.dp else 96.dp) {
    if (state.isIdle) {
        HifiControls(state, actions, modifier)
        return
    }
    ReceiverPlate(modifier, cheek = 14.dp, padding = 14.dp) {
        HifiControls(state, actions, Modifier.fillMaxWidth(), stacked = stacked, big = big, knob = knob)
    }
}

// ---------------------------------------------------------------------------------------------
// Title block

@Composable
private fun HifiTitle(state: PlayerUiState, titleSize: Int, modifier: Modifier = Modifier, maxLines: Int = 1) {
    val kicker = stringResource(
        when (state.status) {
            PlaybackStatus.Buffering -> R.string.hifi_kicker_buffering
            PlaybackStatus.Idle -> R.string.hifi_kicker_idle
            PlaybackStatus.PermissionMissing -> R.string.scope_kicker_access
            else -> R.string.hifi_kicker_playing
        },
    )
    val body = stringResource(if (state.status == PlaybackStatus.PermissionMissing) R.string.retro_access_body else R.string.retro_idle_body)
    RetroTitleBlock(
        kicker = kicker,
        title = if (state.isIdle) stringResource(R.string.retro_nothing_playing) else state.title,
        artistLine = if (state.isIdle) body else state.artistLine,
        titleStyle = TextStyle(fontFamily = Condensed, fontWeight = FontWeight.Medium, fontSize = titleSize.sp, lineHeight = (titleSize + 4).sp),
        kickerStyle = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.em),
        artistStyle = TextStyle(fontSize = 18.sp, lineHeight = 24.sp),
        maxTitleLines = maxLines,
        modifier = modifier,
    )
}

/** Album sleeve (unaltered art), optionally leaning. Tap: full art. */
@Composable
private fun Sleeve(state: PlayerUiState, size: Dp, rotation: Float, modifier: Modifier = Modifier) {
    val openArt = rememberArtSheet(state)
    Box(
        modifier
            .size(size)
            .rotate(rotation)
            .shadow(14.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(hifiTokens().panel.last())
            .clickable(enabled = state.art != null, onClick = openArt),
    ) {
        state.art?.let {
            Image(it, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

/** Dial + two meters on one plate. */
@Composable
private fun DialAndMeters(
    state: PlayerUiState, audio: PseudoAudio, animate: Boolean, actions: PlayerActions,
    modifier: Modifier, dialWeight: Float = 0.42f, cheek: Dp = 16.dp,
) {
    ReceiverPlate(modifier, cheek = cheek) {
        HifiDial(state, animate, Modifier.fillMaxWidth().weight(dialWeight), onSeek = actions.onSeek)
        Row(Modifier.fillMaxWidth().weight(1f - dialWeight).padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
            HifiMeter(state, audio, animate, left = true, Modifier.weight(1f).fillMaxHeight())
            HifiMeter(state, audio, animate, left = false, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 15.3)

@Composable
private fun HifiCover(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Column(Modifier.weight(1f).fillMaxWidth()) {
            BoxWithConstraints(Modifier.weight(1f, fill = false).padding(horizontal = 12.dp).fillMaxWidth()) {
                val h = minOf(maxHeight, maxOf(maxWidth * 0.62f, minOf(maxWidth * 0.8f, maxHeight - 130.dp)))
                DialAndMeters(state, audio, animate, actions, Modifier.fillMaxWidth().height(h))
            }
            HifiTitle(state, 30, Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp))
        }
        ControlsPlate(state, actions, Modifier.padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 20.dp).fillMaxWidth())
    }
}

@Composable
private fun HifiInnerPortrait(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 32.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            // Upright plate: dial, meters, controls stacked.
            ReceiverPlate(Modifier.weight(0.68f).fillMaxHeight(), cheek = 18.dp) {
                HifiDial(state, animate, Modifier.fillMaxWidth().weight(0.3f), onSeek = actions.onSeek)
                Row(Modifier.fillMaxWidth().weight(0.3f).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HifiMeter(state, audio, animate, left = true, Modifier.weight(1f).fillMaxHeight())
                    HifiMeter(state, audio, animate, left = false, Modifier.weight(1f).fillMaxHeight())
                }
                Box(Modifier.fillMaxWidth().weight(0.4f), contentAlignment = Alignment.Center) {
                    HifiControls(state, actions, Modifier.fillMaxWidth(), stacked = true)
                }
            }
            Column(Modifier.weight(0.32f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Sleeve(state, 176.dp, 5f, Modifier.align(Alignment.CenterHorizontally))
            }
        }
        HifiTitle(state, 40, Modifier.padding(start = 40.dp, end = 40.dp, top = 20.dp, bottom = 32.dp), maxLines = 2)
    }
}

@Composable
private fun HifiInnerLandscape(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    val t = hifiTokens()
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Row(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            // Sleeve standing on a wood shelf, title under it.
            Column(Modifier.weight(0.24f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                    Sleeve(state, 170.dp, 0f, Modifier.padding(bottom = 14.dp))
                    Box(Modifier.fillMaxWidth().height(14.dp).background(Brush.verticalGradient(listOf(t.wood, t.wood.copy(alpha = 0.8f))), RoundedCornerShape(2.dp)))
                }
                HifiTitle(state, 26, Modifier.padding(top = 24.dp), maxLines = 2)
            }
            ReceiverPlate(Modifier.weight(0.76f).fillMaxHeight(), cheek = 22.dp) {
                HifiDial(state, animate, Modifier.fillMaxWidth().weight(0.36f), onSeek = actions.onSeek)
                Row(Modifier.fillMaxWidth().weight(0.64f).padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HifiMeter(state, audio, animate, left = true, Modifier.weight(1f).height(120.dp))
                    HifiMeter(state, audio, animate, left = false, Modifier.weight(1f).height(120.dp))
                    HifiControls(state, actions, Modifier.weight(2.2f))
                }
            }
        }
    }
}

@Composable
private fun HifiTabletop(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean, hinge: HingeBand?) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
        val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
        DialAndMeters(
            state, audio, animate, actions,
            Modifier.fillMaxWidth().height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 8.dp),
            dialWeight = 0.44f, cheek = 22.dp,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = bottom).fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(start = 40.dp, end = 32.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            HifiTitle(state, 36, Modifier.weight(1f), maxLines = 2)
            ControlsPlate(state, actions, Modifier.widthIn(max = 520.dp), big = true)
        }
    }
}

@Composable
private fun HifiCoverLandscape(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        ReceiverPlate(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), cheek = 16.dp, padding = 10.dp) {
            HifiDial(state, animate, Modifier.fillMaxWidth().weight(0.5f), onSeek = actions.onSeek)
            Row(Modifier.fillMaxWidth().weight(0.5f).padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Height-bound meters (200 x 140 face) in the cover-landscape row.
                HifiMeter(state, audio, animate, left = true, Modifier.fillMaxHeight().aspectRatio(200f / 140f))
                HifiMeter(state, audio, animate, left = false, Modifier.fillMaxHeight().aspectRatio(200f / 140f))
                Spacer(Modifier.weight(1f))
                if (state.isIdle) {
                    Box(Modifier.widthIn(max = 260.dp)) { HifiControls(state, actions) }
                } else {
                    HifiButtons(state, actions, big = false)
                }
            }
        }
    }
}

@Composable
private fun HifiSplit(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ReceiverPlate(Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(316f / 150f, matchHeightConstraintsFirst = false), cheek = 12.dp) {
            HifiDial(state, animate, Modifier.fillMaxSize(), onSeek = actions.onSeek)
        }
        HifiTitle(state, 26, Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.weight(0.001f))
        ControlsPlate(state, actions, Modifier.fillMaxWidth(), stacked = true, knob = 72.dp)
    }
}

/** Static dial and meters for widgets and share cards ("playing" frame frozen). */
fun DrawScope.drawHifiStill(
    t: HifiTokens, options: ThemeOptions, dial: Rect, meters: List<Rect>,
    title: String, artist: String, art: ImageBitmap?, durationMs: Long, progress: Float,
    playing: Boolean, idle: Boolean, trackKey: String?, noStation: String,
) {
    val signal = PseudoSignal.frozen(trackKey)
    val time = PseudoSignal.frozenTime(trackKey)
    inset(dial.left, dial.top, size.width - dial.right, size.height - dial.bottom) {
        drawHifiDial(
            t, options,
            title = if (idle) noStation else title,
            artist = if (idle) "" else artist.uppercase(),
            art = if (idle) null else art,
            durationMs = durationMs,
            needle = if (idle) 0f else progress,
            overlay = when {
                idle -> IDLE_DIAL_OVERLAY
                !playing -> PAUSED_DIAL_OVERLAY
                else -> 0f
            },
            compact = dial.height < 110 * density,
        )
    }
    meters.forEachIndexed { i, r ->
        inset(r.left, r.top, size.width - r.right, size.height - r.bottom) {
            drawVuMeter(t, options, if (playing) signal.band(if (i == 0) 0.4f else 1.7f, time) else 0f, if (i == 0) "L" else "R")
        }
    }
}
