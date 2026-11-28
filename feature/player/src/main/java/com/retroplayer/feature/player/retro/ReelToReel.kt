package com.retroplayer.feature.player

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.ReelTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow

/*
 * Reel-to-Reel Deck (DESIGN.md 16.2): a brushed deck with two spoked reels whose tape packs
 * follow the song. Each reel spins at 1 / pack radius, so the emptier reel turns faster.
 * Counter, bat-handle switches REW / PLAY / STOP / FF, and two VU meters.
 */

private const val REEL_REV_SEC = 2.4f // seconds per turn at rate 1 (45 / r == 1)
private const val REEL_RATE_K = 45f
private const val REEL_PLAY_RAMP_MS = 400
private const val REEL_PAUSE_COAST_MS = 600
private const val REEL_FAST_MS = 600L
private const val REEL_FAST_MULT = 4f
private const val REEL_BUFFER_RATE = 0.15f
private const val COUNTER_PER_SEC = 2.4f

private val CoastEasing = CubicBezierEasing(0.2f, 0.6f, 0.4f, 1f)

private val CondBold = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)
private val CondMedium = android.graphics.Typeface.create("sans-serif-condensed-medium", android.graphics.Typeface.NORMAL)
/** Stands in for IBM Plex Sans Condensed 700 (device fonts only). */
private val ReelTitleFont = FontFamily(Typeface(CondBold))

internal object ReelToReelRenderer : ThemeRenderer {
    override val heroAspect = 260f / 400f
    override val shareStory = HeroSlot(40f, 150f, 460f)
    override val sharePost = HeroSlot(20f, 172f, 304f)
    override val shareStoryInfoY = 650f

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
        val reels = rememberReelMotion(state, motion.animate)
        val r = ReelScreen(state, actions, audio, reels, motion.animate)
        when (layout) {
            PlayerLayout.InnerPortrait -> r.Portrait()
            PlayerLayout.InnerLandscape -> r.Landscape()
            PlayerLayout.Tabletop -> r.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> r.CoverLandscape()
            PlayerLayout.Minimal -> r.Split()
            else -> r.Cover()
        }
    }

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleReelState)
        val reels = rememberReelMotion(s, motion.animate)
        ReelDeck(s, reels, modifier.width(width).height(width * heroAspect))
    }

    @Composable
    override fun ShareExtras(state: PlayerUiState, story: Boolean, d: (Float) -> Dp) {
        if (!story) return
        val t = reelTokens()
        val signal = PseudoSignal.frozen(state.trackKey)
        val time = PseudoSignal.frozenTime(state.trackKey)
        for (i in 0..1) {
            Canvas(Modifier.offset(d(40f + i * 248f), d(470f)).size(d(212f), d(148f))) {
                drawVuMeter(t.vuPalette(), signal.band(if (i == 0) 0.4f else 1.7f, time), if (i == 0) "L" else "R")
            }
        }
    }
}

private val SampleReelState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 96_000, durationMs = 236_000, trackKey = "reel-to-reel-sample",
)

/** The hero's status: the given state's idle look, or playing / paused as asked. */
internal fun heroState(state: PlayerUiState?, playing: Boolean, sample: PlayerUiState): PlayerUiState {
    val s = state ?: sample
    if (s.isIdle) return s
    val status = if (playing) PlaybackStatus.Playing else PlaybackStatus.Paused
    return s.copy(status = status, isPlaying = playing)
}

@Composable
private fun reelTokens(): ReelTokens = LocalRetroStyle.current.tokens as ReelTokens

/** Meter faces: cream (light) or backlit amber (dark), needle doubling as the red zone. */
fun ReelTokens.vuPalette() = VuPalette(meterFace, meterInk, needle, needle, dark = isDark, glow = false)

private fun packDiameter(fill: Float) = 60f + 100f * fill.coerceIn(0f, 1f)

// ---------------------------------------------------------------------------------------------
// Reel motion: angle per reel, FF / REW bursts, counter overshoot while winding

@Stable
class ReelMotion {
    var angleL by mutableFloatStateOf(0f)
    var angleR by mutableFloatStateOf(0f)
    /** Extra counter units wound on during an FF / REW burst. */
    var counterExtra by mutableFloatStateOf(0f)
    /** Track position advanced every frame between the 4 Hz position updates (-1: not running). */
    var tapeMs by mutableFloatStateOf(-1f)
    /** -1 (REW), +1 (FF) while a burst runs, else 0. */
    var fastSign by mutableIntStateOf(0)
    internal var lastFastAt = 0L

    fun fast(sign: Int) {
        lastFastAt = SystemClock.uptimeMillis()
        fastSign = sign
    }
}

@Composable
fun rememberReelMotion(state: PlayerUiState, animate: Boolean): ReelMotion {
    val m = remember { ReelMotion() }
    val speed = remember { Animatable(0f) }
    val base = when (state.status) {
        PlaybackStatus.Playing -> 1f
        PlaybackStatus.Buffering -> REEL_BUFFER_RATE
        else -> 0f
    }
    // A track change made elsewhere (notification, headset) winds forward too.
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (animate && !state.isIdle && SystemClock.uptimeMillis() - m.lastFastAt > 1500) m.fast(1)
    }
    LaunchedEffect(base, m.fastSign, animate) {
        if (!animate) {
            speed.snapTo(0f)
            m.counterExtra = 0f
            m.tapeMs = -1f
            if (m.fastSign != 0) m.fastSign = 0
            return@LaunchedEffect
        }
        if (m.fastSign != 0) {
            speed.animateTo(REEL_FAST_MULT * m.fastSign, tween(120))
            delay(REEL_FAST_MS - 120)
            m.fastSign = 0
        } else {
            m.counterExtra = 0f
            val rising = abs(base) > abs(speed.value)
            speed.animateTo(base, tween(if (rising) REEL_PLAY_RAMP_MS else REEL_PAUSE_COAST_MS, easing = CoastEasing))
        }
    }
    val progress by rememberUpdatedState(state.progress)
    val positionMs by rememberUpdatedState(state.positionMs)
    val running by rememberUpdatedState(state.status == PlaybackStatus.Playing)
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                val v = speed.value
                val dt = if (last >= 0) (now - last) / 1_000_000_000f else 0f
                // Smooth tape position for the counter: runs on the frame clock, and resyncs on
                // seeks and track changes (when it drifts more than 0.7 s from the reported one).
                val reported = positionMs.toFloat()
                m.tapeMs = when {
                    m.tapeMs < 0f || abs(m.tapeMs - reported) > 700f -> reported
                    running -> m.tapeMs + dt * 1000f
                    else -> m.tapeMs
                }
                if (last >= 0 && v != 0f) {
                    val p = progress
                    val rL = packDiameter(1 - p) / 2
                    val rR = packDiameter(p) / 2
                    val turns = v * dt / REEL_REV_SEC * REEL_RATE_K
                    m.angleL = (m.angleL + turns / rL * 360f) % 360f
                    m.angleR = (m.angleR + turns / rR * 360f) % 360f
                    if (abs(v) > 1.5f) m.counterExtra += v * dt * 30f
                }
                last = now
            }
        }
    }
    return m
}

// ---------------------------------------------------------------------------------------------
// The deck (base 400 x 260)

/** The deck with live reels. Drag along it to scrub the tape (seek on release). */
@Composable
fun ReelDeck(state: PlayerUiState, reels: ReelMotion, modifier: Modifier = Modifier, onSeek: ((Long) -> Unit)? = null) {
    val t = reelTokens()
    var drag by remember { mutableStateOf<Float?>(null) }
    val loaded = !state.isIdle
    val canSeek = onSeek != null && loaded && state.canSeek && state.durationMs > 0
    val desc = stringResource(R.string.reel_deck_desc)
    Canvas(
        modifier
            .then(if (canSeek) Modifier.semantics { contentDescription = desc } else Modifier.clearAndSetSemantics { })
            .then(
                if (canSeek) {
                    Modifier.pointerInput(state.durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { drag = state.progress },
                            onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, dx ->
                            change.consume()
                            drag = ((drag ?: state.progress) + dx / size.width).coerceIn(0f, 1f)
                        }
                    }
                } else Modifier,
            ),
    ) {
        drawReelDeck(
            t,
            progress = drag ?: state.progress,
            angleL = reels.angleL,
            angleR = reels.angleR,
            art = if (loaded) state.art else null,
            loaded = loaded,
            dashed = state.status == PlaybackStatus.Buffering,
        )
    }
}

/** The deck at the full DrawScope size. Shared with widgets and share cards. */
fun DrawScope.drawReelDeck(
    t: ReelTokens,
    progress: Float,
    angleL: Float,
    angleR: Float,
    art: ImageBitmap?,
    loaded: Boolean,
    dashed: Boolean = false,
) {
    val k = min(size.width / 400f, size.height / 260f)
    val o = Offset((size.width - 400f * k) / 2, (size.height - 260f * k) / 2)
    fun p(x: Float, y: Float) = Offset(o.x + x * k, o.y + y * k)
    val deck = Rect(p(0f, 0f), Size(400f * k, 260f * k))

    // Face: vertical gradient, brushed lines, inset frame, corner screws.
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.22f), deck.topLeft + Offset(0f, 4f * k), deck.size, CornerRadius(14f * k))
    clipPath(roundRectPath(deck, 14f * k)) {
        drawRect(Brush.verticalGradient(t.deckFace, startY = deck.top, endY = deck.bottom), deck.topLeft, deck.size)
        var x = deck.left
        var i = 0
        while (x < deck.right) {
            drawLine(t.brushing.copy(alpha = t.brushing.alpha * (0.35f + 0.65f * ((i * 53) % 13) / 12f)), Offset(x, deck.top), Offset(x, deck.bottom), 0.8f * k)
            x += 1.8f * k
            i++
        }
    }
    drawRoundRect(t.deckFrame.copy(alpha = 0.8f), p(3f, 3f), Size(394f * k, 254f * k), CornerRadius(11f * k), style = Stroke(1.5f * k))
    for (c in listOf(p(14f, 14f), p(386f, 14f), p(14f, 246f), p(386f, 246f))) {
        drawCircle(Brush.radialGradient(t.hub, center = c - Offset(k, k), radius = 5f * k), 3.2f * k, c)
        drawLine(Color.Black.copy(alpha = 0.35f), c - Offset(2f * k, 0f), c + Offset(2f * k, 0f), 0.8f * k)
    }

    val cL = p(100f, 110f)
    val cR = p(300f, 110f)
    val dL = packDiameter(1 - progress) * k
    val dR = packDiameter(progress) * k

    // Tape packs (behind the flanges, seen through the cut-outs).
    if (loaded) {
        drawPack(t, cL, dL / 2, k)
        drawPack(t, cR, dR / 2, k)
        // Tape path: pack bottoms round the guide rollers, past the head.
        val path = Path().apply {
            val l = cL + Offset(dL / 2 * 0.5f, dL / 2 * 0.866f)
            val r = cR + Offset(-dR / 2 * 0.5f, dR / 2 * 0.866f)
            moveTo(l.x, l.y)
            lineTo(p(143f, 234f).x, p(143f, 234f).y)
            quadraticTo(p(146f, 239f).x, p(146f, 239f).y, p(152f, 239f).x, p(152f, 239f).y)
            lineTo(p(248f, 239f).x, p(248f, 239f).y)
            quadraticTo(p(254f, 239f).x, p(254f, 239f).y, p(257f, 234f).x, p(257f, 234f).y)
            lineTo(r.x, r.y)
        }
        drawPath(
            path, t.tape,
            style = Stroke(
                2.4f * k, cap = StrokeCap.Round, join = StrokeJoin.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(7f * k, 5f * k)) else null,
            ),
        )
    }

    // Flanges (spoked, three cut-outs) and hubs; the left hub carries the art sticker.
    drawReel(t, cL, angleL, k, if (loaded) art else null)
    drawReel(t, cR, angleR, k, null)

    // Guide rollers and head block.
    for (c in listOf(p(150f, 232f), p(250f, 232f))) {
        drawCircle(Color.Black.copy(alpha = 0.25f), 7f * k, c + Offset(0f, 1.2f * k))
        drawCircle(t.roller, 6f * k, c)
        drawCircle(Color.White.copy(alpha = 0.35f), 6f * k, c, style = Stroke(0.8f * k))
        drawCircle(t.head.last(), 1.8f * k, c)
    }
    val head = Rect(p(172f, 218f), Size(56f * k, 30f * k))
    drawRoundRect(Color.Black.copy(alpha = 0.3f), head.topLeft + Offset(0f, 1.5f * k), head.size, CornerRadius(4f * k))
    drawRoundRect(Brush.verticalGradient(t.head, startY = head.top, endY = head.bottom), head.topLeft, head.size, CornerRadius(4f * k))
    drawRoundRect(Color.White.copy(alpha = 0.25f), head.topLeft + Offset(0.5f * k, 0.5f * k), Size(head.width - k, head.height - k), CornerRadius(4f * k), style = Stroke(0.8f * k))
    for (gx in listOf(184f, 200f, 216f)) {
        drawLine(Color.Black.copy(alpha = 0.55f), p(gx, 222f), p(gx, 244f), 1.2f * k)
    }
    if (loaded) drawLine(t.tape.copy(alpha = 0.9f), p(172f, 239f), p(228f, 239f), 2.4f * k)

    // Engraved labels.
    drawEngraved("7½ IPS", p(22f, 252f), 9f * k, t.label, center = false)
    drawEngraved("RETROPLAYER", p(378f, 252f), 9f * k, t.label, right = true)
}

private fun DrawScope.drawPack(t: ReelTokens, c: Offset, r: Float, k: Float) {
    drawCircle(t.pack[0], r, c)
    var rr = r - 1f * k
    var i = 0
    while (rr > 22f * k) {
        drawCircle(t.pack[1].copy(alpha = if (i % 3 == 0) 0.9f else 0.55f), rr, c, style = Stroke(0.8f * k))
        rr -= 2f * k
        i++
    }
    drawCircle(Color.Black.copy(alpha = 0.35f), r, c, style = Stroke(0.8f * k))
}

private fun DrawScope.drawReel(t: ReelTokens, c: Offset, angle: Float, k: Float, art: ImageBitmap?) {
    val rOuter = 85f * k
    val flange = Path().apply { addOval(Rect(c, rOuter)) }
    val windows = Path()
    for (i in 0..2) {
        val mid = -90f + i * 120f
        windows.arcTo(Rect(c, 74f * k), mid - 36f, 72f, forceMoveTo = true)
        windows.arcTo(Rect(c, 27f * k), mid + 36f, -72f, forceMoveTo = false)
        windows.close()
    }
    val face = Path().apply { op(flange, windows, PathOperation.Difference) }
    rotate(angle, c) {
        drawCircle(Color.Black.copy(alpha = if (t.isDark) 0.45f else 0.18f), rOuter, c + Offset(0f, 2.5f * k), style = Stroke(2f * k))
        drawPath(face, Brush.radialGradient(listOf(t.flange, t.flangeRim), center = c - Offset(20f * k, 24f * k), radius = rOuter * 1.4f))
        drawPath(windows, Color.Black.copy(alpha = 0.12f), style = Stroke(1f * k))
        drawCircle(t.flangeRim, 78f * k, c, style = Stroke(2.4f * k))
        drawCircle(Color.White.copy(alpha = if (t.isDark) 0.1f else 0.5f), rOuter - 0.6f * k, c, style = Stroke(1f * k))
        drawCircle(Color.Black.copy(alpha = 0.25f), rOuter, c, style = Stroke(0.8f * k))
        // Hub
        drawCircle(Brush.radialGradient(t.hub, center = c - Offset(5f * k, 6f * k), radius = 26f * k), 20f * k, c)
        if (art != null) {
            val r = 16f * k
            clipPath(Path().apply { addOval(Rect(c, r)) }) {
                drawImage(
                    art,
                    dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()),
                    dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
                )
            }
            drawCircle(Color.Black.copy(alpha = 0.3f), r, c, style = Stroke(0.8f * k))
        } else {
            for (i in 0..2) {
                rotate(i * 120f, c) {
                    drawRoundRect(Color.Black.copy(alpha = 0.45f), Offset(c.x - 2f * k, c.y - 15f * k), Size(4f * k, 7f * k), CornerRadius(1f * k))
                }
            }
        }
        drawCircle(Color(0xFF1A1A1A), 3.6f * k, c)
        drawCircle(Color.White.copy(alpha = 0.6f), 3.6f * k, c, style = Stroke(0.7f * k))
    }
}

private fun DrawScope.drawEngraved(text: String, at: Offset, sizePx: Float, color: Color, center: Boolean = false, right: Boolean = false) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = sizePx
        typeface = CondMedium
        letterSpacing = 0.2f
        textAlign = when {
            center -> android.graphics.Paint.Align.CENTER
            right -> android.graphics.Paint.Align.RIGHT
            else -> android.graphics.Paint.Align.LEFT
        }
    }
    drawContext.canvas.nativeCanvas.drawText(text, at.x, at.y, paint)
}

// ---------------------------------------------------------------------------------------------
// Counter (4 rolling drums) and bat-handle switches

/** Counter value: seconds x 2.4 plus whatever an FF / REW burst wound on. */
private fun counterValue(state: PlayerUiState, reels: ReelMotion): Float =
    if (state.isIdle) 0f else ((if (reels.tapeMs >= 0f) reels.tapeMs else state.positionMs.toFloat()) / 1000f * COUNTER_PER_SEC + reels.counterExtra).let { ((it % 10_000f) + 10_000f) % 10_000f }

@Composable
/** [value] is read while drawing, so the drums roll every frame without recomposing. */
private fun TapeCounter(value: () -> Float, described: Float, modifier: Modifier = Modifier) {
    val t = reelTokens()
    val desc = stringResource(R.string.reel_counter_desc, "%04d".format(described.toInt()))
    Canvas(modifier.semantics { contentDescription = desc }) {
        drawTapeCounter(t, value())
    }
}

fun DrawScope.drawTapeCounter(t: ReelTokens, value: Float) {
    val r = CornerRadius(8.dp.toPx())
    drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(0f, 3.dp.toPx()), size, r)
    drawRoundRect(Brush.verticalGradient(t.switchPlate), size = size, cornerRadius = r)
    drawRoundRect(t.switchEdge, size = size, cornerRadius = r, style = Stroke(1.dp.toPx()))
    val pad = size.height * 0.2f
    val win = Rect(pad, pad, size.width - pad, size.height - pad)
    drawRoundRect(t.counterDrum, win.topLeft, win.size, CornerRadius(4.dp.toPx()))
    val cw = win.width / 4
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.counterInk.toArgb()
        textSize = win.height * 0.72f
        typeface = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)
        textAlign = android.graphics.Paint.Align.CENTER
    }
    clipPath(roundRectPath(win, 4.dp.toPx())) {
        for (i in 0..3) {
            val place = 10f.pow(3 - i)
            val v = value / place
            val digit = floor(v).toInt() % 10
            // Odometer roll: a drum turns only while every drum to its right shows 9.
            val lowRest = value % place
            // Drums roll over (eased) in the last 35% of each count, so digits rest readable between.
            val raw = if (i == 3) value - floor(value) else if (lowRest >= place - 1f) lowRest - (place - 1f) else 0f
            val s = ((raw - 0.65f) / 0.35f).coerceIn(0f, 1f)
            val frac = s * s * (3f - 2f * s)
            val cx = win.left + cw * (i + 0.5f)
            val base = win.top + win.height * 0.76f
            val shift = frac * win.height
            drawContext.canvas.nativeCanvas.drawText(digit.toString(), cx, base - shift, paint)
            drawContext.canvas.nativeCanvas.drawText(((digit + 1) % 10).toString(), cx, base - shift + win.height, paint)
            if (i > 0) drawLine(Color.White.copy(alpha = 0.12f), Offset(win.left + cw * i, win.top), Offset(win.left + cw * i, win.bottom), 1.dp.toPx())
        }
        drawRect(
            Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.3f to Color.Transparent, 0.7f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f), startY = win.top, endY = win.bottom),
            win.topLeft, win.size,
        )
    }
}

/**
 * A bat-handle toggle on its own plate. Lever up = off, down = on. [momentary] switches drop
 * and lift back by themselves (REW / STOP / FF); PLAY stays down while playing.
 */
@Composable
private fun BatSwitch(
    label: String,
    description: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    lamp: Boolean? = null,
    momentary: Boolean = false,
    enabled: Boolean = true,
) {
    val t = reelTokens()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var tapped by remember { mutableStateOf(false) }
    val down = on || tapped
    val lever by animateFloatAsState(if (down) 1f else -1f, tween(140), label = "lever")
    Canvas(
        modifier
            .semantics {
                contentDescription = description
                if (!momentary) stateDescription = if (on) "On" else "Off"
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                if (momentary) {
                    tapped = true
                    scope.launch { delay(REEL_FAST_MS); tapped = false }
                }
                onClick()
            },
    ) {
        drawBatSwitch(t, label, lever, lamp, alpha = if (enabled) 1f else 0.45f)
    }
}

/** A bat-handle switch plate at the full DrawScope size. [lever] -1 (up, off) .. 1 (down, on). */
fun DrawScope.drawBatSwitch(t: ReelTokens, label: String, lever: Float, lamp: Boolean?, alpha: Float = 1f) {
    val w = size.width
    val h = size.height
    val k = w / 64f
    val r = CornerRadius(8f * k)
    drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(0f, 3f * k), size, r)
    drawRoundRect(Brush.verticalGradient(t.switchPlate), size = size, cornerRadius = r)
    drawRoundRect(t.switchEdge, size = size, cornerRadius = r, style = Stroke(1f * k))
    drawRoundRect(Color.White.copy(alpha = if (t.isDark) 0.08f else 0.6f), Offset(1f * k, 1f * k), Size(w - 2f * k, h - 2f * k), r, style = Stroke(0.8f * k))
    val pivot = Offset(w / 2, h * 0.42f)
    val len = h * 0.3f
    // Collar nut
    drawCircle(Color.Black.copy(alpha = 0.3f), 10f * k, pivot + Offset(0f, 1.5f * k))
    drawCircle(Brush.radialGradient(t.lever, center = pivot - Offset(3f * k, 3f * k), radius = 14f * k), 9.5f * k, pivot)
    drawCircle(Color.Black.copy(alpha = 0.6f), 4f * k, pivot)
    // Lever: from the collar to a ball tip, longer and fatter at the tip when thrown down (towards you).
    val tip = pivot + Offset(0f, lever * len)
    val tipR = (4.4f + 1.1f * (lever + 1f) / 2f) * k
    drawLine(Color.Black.copy(alpha = 0.3f), pivot + Offset(1.5f * k, 2f * k), tip + Offset(1.5f * k, 2f * k), 5.5f * k, StrokeCap.Round)
    drawLine(Brush.horizontalGradient(t.lever, startX = pivot.x - 3f * k, endX = pivot.x + 3f * k), pivot, tip, 5f * k, StrokeCap.Round)
    drawCircle(Brush.radialGradient(t.lever, center = tip - Offset(1.6f * k, 1.6f * k), radius = tipR * 1.6f), tipR, tip)
    // Lamp (PLAY only)
    if (lamp != null) {
        val lc = Offset(w - 11f * k, 11f * k)
        if (lamp) drawCircle(t.lamp.copy(alpha = 0.35f), 7f * k, lc)
        drawCircle(if (lamp) t.lamp else t.lampOff, 3.8f * k, lc)
    }
    // Label at the bottom of the plate.
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.label.copy(alpha = t.label.alpha * alpha).toArgb()
        textSize = 10.5f * k
        typeface = CondBold
        letterSpacing = 0.2f
        textAlign = android.graphics.Paint.Align.CENTER
    }
    drawContext.canvas.nativeCanvas.drawText(label, w / 2, h - 7f * k, paint)
}

/**
 * Counter + REW / PLAY / STOP / FF. Fills its slot: the row is designed 419 (or 535 big) wide
 * with the counter, 286 without, and scales to the width it gets.
 */
@Composable
private fun ReelSwitchRow(state: PlayerUiState, actions: PlayerActions, reels: ReelMotion, modifier: Modifier = Modifier, big: Boolean = false, counter: Boolean = true) {
    val keyW = if (big) 84f else 64f
    val keyH = if (big) 92f else 72f
    val gap = if (big) 12f else 10f
    val counterW = if (big) 151f else 123f
    val designW = 4 * keyW + 3 * gap + if (counter) counterW + gap else 0f
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    BoxWithConstraints(modifier) {
        val k = min(maxWidth.value / designW, maxHeight.value / keyH)
        fun d(v: Float) = (v * k).dp
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(d(gap), Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            if (counter) TapeCounter({ counterValue(state, reels) }, if (state.isIdle) 0f else state.positionMs / 1000f * COUNTER_PER_SEC, Modifier.size(d(counterW), d(keyH * 0.62f)))
            BatSwitch(
                stringResource(R.string.reel_rew), stringResource(R.string.cd_previous), on = false,
                onClick = { reels.fast(-1); actions.onPrevious() },
                modifier = Modifier.size(d(keyW), d(keyH)), momentary = true, enabled = state.canPrevious,
            )
            BatSwitch(
                stringResource(R.string.reel_play), stringResource(R.string.cd_play), on = playing,
                onClick = actions.onPlay, modifier = Modifier.size(d(keyW), d(keyH)), lamp = state.status == PlaybackStatus.Playing,
            )
            BatSwitch(
                stringResource(R.string.reel_stop), stringResource(R.string.reel_stop_desc), on = false,
                onClick = actions.onPause, modifier = Modifier.size(d(keyW), d(keyH)), momentary = true,
            )
            BatSwitch(
                stringResource(R.string.reel_ff), stringResource(R.string.cd_next), on = false,
                onClick = { reels.fast(1); actions.onNext() },
                modifier = Modifier.size(d(keyW), d(keyH)), momentary = true, enabled = state.canNext,
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Title, reel box, statuses

@Composable
private fun ReelTitle(state: PlayerUiState, size: Int, modifier: Modifier = Modifier, maxLines: Int = 1, centered: Boolean = false) {
    val kicker = stringResource(
        when (state.status) {
            PlaybackStatus.Buffering -> R.string.reel_kicker_buffering
            PlaybackStatus.Idle -> R.string.reel_kicker_idle
            PlaybackStatus.PermissionMissing -> R.string.scope_kicker_access
            else -> R.string.reel_kicker_playing
        },
    )
    val body = stringResource(if (state.status == PlaybackStatus.PermissionMissing) R.string.retro_access_body else R.string.retro_idle_body)
    RetroTitleBlock(
        kicker = kicker,
        title = if (state.isIdle) stringResource(R.string.retro_nothing_playing) else state.title,
        artistLine = if (state.isIdle) body else state.artistLine,
        titleStyle = TextStyle(fontFamily = ReelTitleFont, fontWeight = FontWeight.Bold, fontSize = size.sp, lineHeight = (size + 5).sp),
        kickerStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.em),
        artistStyle = TextStyle(fontSize = 17.sp, lineHeight = 23.sp),
        maxTitleLines = maxLines,
        centered = centered,
        modifier = modifier,
    )
}

/** Title with a small art thumb on its left (cover layout). Tap the thumb: full art. */
@Composable
private fun ReelTitleWithThumb(state: PlayerUiState, modifier: Modifier = Modifier) {
    val openArt = rememberArtSheet(state)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        val art = state.art
        if (art != null && !state.isIdle) {
            Image(
                art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).shadow(6.dp, RoundedCornerShape(4.dp)).clip(RoundedCornerShape(4.dp)).clickable(onClick = openArt),
            )
        }
        ReelTitle(state, 28, Modifier.weight(1f))
    }
}

/** The reel box: a card with the unaltered art and a printed label. Tap: full art. */
@Composable
private fun ReelBox(state: PlayerUiState, rotation: Float, modifier: Modifier = Modifier) {
    val t = reelTokens()
    val openArt = rememberArtSheet(state)
    val shape = RoundedCornerShape(4.dp)
    BoxWithConstraints(modifier.rotate(rotation)) {
        val w = maxWidth
        Column(
            Modifier.fillMaxSize().shadow(12.dp, shape).clip(shape)
                .background(Brush.verticalGradient(t.reelBox))
                .clickable(enabled = state.art != null && !state.isIdle, onClick = openArt)
                .padding(w * 0.07f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(t.reelBoxInk.copy(alpha = 0.12f))) {
                val art = state.art
                if (art != null && !state.isIdle) {
                    Image(art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
            }
            Text(
                stringResource(R.string.reel_box_label),
                style = TextStyle(fontFamily = ReelTitleFont, fontSize = (w.value * 0.075f).coerceIn(8f, 16f).sp, letterSpacing = 0.18.em),
                color = t.reelBoxInk,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = w * 0.04f),
            )
        }
    }
}

/** Design height of the reel box for a given width (art square plus label strip). */
private fun reelBoxH(w: Float) = w * 1.2f

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 16.2). Board y is measured below the top bar (design y - 96).

private class ReelScreen(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val audio: PseudoAudio,
    val reels: ReelMotion,
    val animate: Boolean,
) {
    val idle get() = state.status == PlaybackStatus.Idle
    val noAccess get() = state.status == PlaybackStatus.PermissionMissing

    @Composable
    fun Meters(board: BoardScope, x1: Float, x2: Float, y: Float, w: Float) = with(board) {
        val t = reelTokens()
        val h = w * 0.7f
        VuMeter(state, audio, animate, left = true, t.vuPalette(), Modifier.slot(x1, y, w, h))
        VuMeter(state, audio, animate, left = false, t.vuPalette(), Modifier.slot(x2, y, w, h))
    }

    /** Switches, or the idle / access status in their place (pinned to the board bottom). */
    @Composable
    fun Controls(board: BoardScope, x: Float, bottom: Float, w: Float, boardH: Float, big: Boolean = false, counter: Boolean = true) = with(board) {
        val h = if (big) 92f else 72f
        when (state.status) {
            PlaybackStatus.Idle -> IdleControls(actions, Modifier.align(Alignment.BottomStart).area(x, 0f, w).offset(y = 0.dp).padding(bottom = u(bottom)))
            PlaybackStatus.PermissionMissing -> AccessCard(stringResource(R.string.reel_access_body), actions, Modifier.align(Alignment.BottomStart).area(x, 0f, w).padding(bottom = u(bottom)))
            else -> ReelSwitchRow(state, actions, reels, Modifier.slotBottom(x, bottom, w, h, boardH), big = big, counter = counter)
        }
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                ReelDeck(state, reels, Modifier.slot(16f, 4f, 433f, 281f), actions.onSeek)
                if (!noAccess) Meters(this, 46f, 239f, 299f, 180f)
                ReelTitleWithThumb(state, Modifier.area(16f, if (noAccess) 299f else 437f, 433f))
                Controls(this, 23f, 20f, 419f, 639f)
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                ReelDeck(state, reels, Modifier.slot(32f, 14f, 520f, 338f), actions.onSeek)
                ReelBox(state, 4f, Modifier.slot(570f, 120f, 128f, reelBoxH(128f)))
                if (!noAccess) Meters(this, 105f, 375f, 378f, 250f)
                ReelTitle(state, 38, Modifier.area(40f, if (noAccess) 400f else 584f, 650f), maxLines = 2, centered = true)
                Controls(this, 97f, 40f, 535f, 872f, big = true)
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                ReelDeck(state, reels, Modifier.slot(380f, 4f, 560f, 364f), actions.onSeek)
                ReelBox(state, -2f, Modifier.slot(60f, 20f, 220f, reelBoxH(220f)))
                ReelTitle(state, 32, Modifier.area(40f, 318f, 300f), maxLines = 2)
                if (!noAccess) Meters(this, 495f, 665f, 380f, 150f)
                Controls(this, 450f, 30f, 419f, 634f)
            }
        }
    }

    @Composable
    fun Tabletop(hinge: HingeBand?) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
            val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
            ArtBoard(968f, 353f, Modifier.height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                ReelDeck(state, reels, Modifier.slot(244f, 20f, 480f, 312f), actions.onSeek)
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                if (!noAccess) Meters(this, 40f, 212f, 23f, 160f)
                ReelTitle(state, 34, Modifier.area(40f, if (noAccess) 23f else 163f, 330f), maxLines = 2)
                Controls(this, 393f, 40f, 535f, 353f, big = true)
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                ReelDeck(state, reels, Modifier.slot(16f, 8f, 380f, 247f), actions.onSeek)
                if (!idle && !noAccess) Meters(this, 412f, 570f, 8f, 148f)
                ReelTitle(state, 24, Modifier.area(412f, if (state.isIdle) 8f else 124f, 307f))
                Controls(this, if (state.isIdle) 412f else 422f, 12f, if (state.isIdle) 307f else 286f, 369f, counter = false)
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                ReelDeck(state, reels, Modifier.slot(16f, 24f, 308f, 200f), actions.onSeek)
                ReelTitle(state, 24, Modifier.area(20f, 240f, 300f))
                if (!state.isIdle) Meters(this, 17f, 175f, 330f, 148f)
                Controls(this, 27f, 16f, 286f, 560f, counter = false)
            }
        }
    }
}

/** A frozen deck for widgets: reels mid-turn, packs by progress (seeded so each song differs). */
fun DrawScope.drawReelStill(t: ReelTokens, progress: Float, art: ImageBitmap?, idle: Boolean, trackKey: String?) {
    val seed = PseudoSignal.seedFor(trackKey)
    drawReelDeck(t, if (idle) 0.5f else progress, seed * 71f % 120f, seed * 113f % 120f, if (idle) null else art, loaded = !idle)
}
