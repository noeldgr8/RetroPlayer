package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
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
import com.retroplayer.core.theme.RadioTokens
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Valve Radio (DESIGN.md 18.2): an original 1940s-style arched table radio. The pointer travels
 * round the dial with the song, the valves warm up slowly on play, the tuning eye opens, and the
 * station keys sweep the pointer back with a burst of static.
 */

private const val POINTER_MS = 600
private const val SHIMMER_MS = 500
private const val WARM_MS = 1000
private const val COOL_MS = 800
private const val LIGHT_MS = 600
private const val KNOB_MS = 300
private const val PAUSED_GLOW = 0.18f
private const val STEP_MS = 10_000L

private val EaseOut = CubicBezierEasing(0.2f, 0.6f, 0.3f, 1f)

/** Stand in for Limelight (dial numerals, titles) and Libre Baskerville (artists); device fonts only. */
private val DecoFont: FontFamily = FontFamily.Serif
private val BookFont: FontFamily = FontFamily.Serif
private val DecoFace = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
private val ItalicFace = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.ITALIC)

internal object RadioRenderer : ThemeRenderer {
    override val heroAspect = 1f
    override val shareStory = HeroSlot(100f, 120f, 340f, 340f * 560f / 400f)
    override val sharePost = HeroSlot(32f, 150f, 280f)
    override val shareStoryInfoY = 656f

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
        val m = rememberRadioMotion(state, audio, motion.animate)
        val s = RadioScreen(state, actions, m, motion.animate)
        when (layout) {
            PlayerLayout.InnerPortrait -> s.Portrait()
            PlayerLayout.InnerLandscape -> s.Landscape()
            PlayerLayout.Tabletop -> s.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> s.CoverLandscape()
            PlayerLayout.Minimal -> s.Split()
            else -> s.Cover()
        }
    }

    /** The dial (picker, post card); the whole cabinet without knobs in taller slots (story card). */
    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleRadioState)
        val audio = rememberPseudoAudio(s.trackKey, s.status, motion.animate)
        val m = rememberRadioMotion(s, audio, motion.animate)
        BoxWithConstraints(modifier.width(width).height(width * heroAspect)) {
            if (maxHeight > maxWidth * 1.2f) {
                RadioCabinet(s, null, m, Modifier.fillMaxSize())
            } else {
                RadioDial(s, m, Modifier.fillMaxSize())
            }
        }
    }
}

private val SampleRadioState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 77_000, durationMs = 214_000, trackKey = "valve-radio-sample",
)

@Composable
private fun radioTokens(): RadioTokens = LocalRetroStyle.current.tokens as RadioTokens

private fun mm2(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

private fun rad(deg: Float) = Math.toRadians(deg.toDouble()).toFloat()

// ---------------------------------------------------------------------------------------------
// Motion: pointer, valve warm-up, dial light, eye, static, ON / OFF knob

@Stable
class RadioMotion {
    /** Pointer 0..1 round the dial (600 ms ease-out; 10-second steps in reduced motion). */
    var pointer by mutableFloatStateOf(0f)
    /** Valve warmth 0..1: ~1 s to full on play, dim 18% on pause, cold when idle. */
    var warm by mutableFloatStateOf(0f)
    /** Dial light 0..1: lit while playing, half while tuning in. */
    var lit by mutableFloatStateOf(0f)
    /** Static over the dial after next / previous (1 -> 0 over 500 ms). */
    var shimmer by mutableFloatStateOf(0f)
    var knob by mutableFloatStateOf(-40f)
    /** Signal clock (s) and energy, for the valve and eye flicker. */
    var time by mutableFloatStateOf(0f)
    var energy by mutableFloatStateOf(0f)
    var reduced by mutableStateOf(false)

    /** A tiny filament flicker, 0 when still. */
    val flicker: Float
        get() = if (reduced) 0f else (0.035f * sin(time * 37f) + 0.025f * sin(time * 91f + 1.3f)) * energy

    /** Eye wedge in degrees: 160 closed, 20 open, with a gentle flicker while playing. */
    val wedge: Float
        get() = (160f - 140f * warm + if (reduced) 0f else 5f * sin(time * 11f) * energy).coerceIn(12f, 168f)
}

@Composable
fun rememberRadioMotion(state: PlayerUiState, audio: PseudoAudio, animate: Boolean): RadioMotion {
    val m = remember { RadioMotion() }
    m.reduced = !animate
    val idle = state.isIdle
    val stepped = if (animate || state.durationMs <= 0) state.progress else {
        ((state.positionMs / STEP_MS) * STEP_MS).toFloat() / state.durationMs
    }
    val pointer by animateFloatAsState(
        if (idle) 0f else stepped,
        if (animate) tween(POINTER_MS, easing = EaseOut) else tween(0), label = "pointer",
    )
    m.pointer = pointer
    val warmTarget = when (state.status) {
        PlaybackStatus.Playing -> 1f
        PlaybackStatus.Buffering -> 0.6f
        PlaybackStatus.Paused -> PAUSED_GLOW
        else -> 0f
    }
    val warm = remember { Animatable(warmTarget) }
    LaunchedEffect(warmTarget, animate) {
        if (!animate) {
            warm.snapTo(warmTarget)
        } else {
            val rising = warmTarget > warm.value
            warm.animateTo(warmTarget, tween(if (rising) WARM_MS else COOL_MS, easing = LinearEasing))
        }
    }
    m.warm = warm.value
    val lit by animateFloatAsState(
        when (state.status) {
            PlaybackStatus.Playing -> 1f
            PlaybackStatus.Buffering -> 0.5f
            else -> 0f
        },
        tween(if (animate) LIGHT_MS else 0), label = "dial-light",
    )
    m.lit = lit
    val on = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    val knob by animateFloatAsState(if (on) 40f else -40f, tween(if (animate) KNOB_MS else 0), label = "on-off")
    m.knob = knob
    val shimmer = remember { Animatable(0f) }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (!animate || idle) return@LaunchedEffect
        shimmer.snapTo(1f)
        shimmer.animateTo(0f, tween(SHIMMER_MS, easing = LinearEasing)) { m.shimmer = value }
        m.shimmer = 0f
    }
    m.time = audio.time.value
    m.energy = audio.energy.value
    return m
}

// ---------------------------------------------------------------------------------------------
// Dial (base 300): brass bezel, ivory or backlit face, ticks, numerals, art inset, pointer

private val Numerals = listOf("55", "60", "70", "80", "100", "120", "140", "160", "170")

/**
 * The dial at the full DrawScope size (square). [pointer] 0..1 sets the angle -135 + 270 p;
 * [lit] warms the face, [overlay] dims it (paused / idle), [shimmer] lays static over it.
 * [art] sits unaltered in the centre; null shows a plain bakelite boss.
 */
fun DrawScope.drawRadioDial(
    t: RadioTokens,
    art: ImageBitmap?,
    pointer: Float,
    lit: Float,
    overlay: Float,
    shimmer: Float,
    shimmerPhase: Float,
    band: String,
    station: String,
) {
    val k = size.minDimension / 300f
    val c = center
    fun at(deg: Float, r: Float) = Offset(c.x + sin(rad(deg)) * r * k, c.y - cos(rad(deg)) * r * k)
    // Bezel.
    drawCircle(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.25f), 150f * k, c + Offset(0f, 4f * k))
    val (bd, bl) = t.bezel[0] to t.bezel[1]
    drawCircle(Brush.sweepGradient(listOf(bl, bd, bl, bd, bl), c), 150f * k, c)
    drawCircle(Brush.sweepGradient(listOf(bd, bl, bd, bl, bd), c), 141f * k, c)
    val faceR = 138f * k
    // Face.
    drawCircle(Brush.radialGradient(if (t.dialFace.size > 1) t.dialFace else t.dialFace + t.dialFace, c, faceR), faceR, c)
    t.dialLitGlow?.let { g ->
        if (lit > 0f) drawCircle(Brush.radialGradient(listOf(g.copy(alpha = g.alpha * lit), g.copy(alpha = g.alpha * lit * 0.35f), Color.Transparent), c, faceR), faceR, c)
    }
    if (t.isDark && lit > 0f) {
        // The backlight brightens towards the centre while playing.
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.16f * lit), Color.Transparent), c, faceR * 0.8f), faceR, c)
    }
    // Scale: arc, 41 ticks (every 5th long), numerals.
    val ink = t.numerals
    drawArc(ink.copy(alpha = 0.55f), -225f, 270f, false, c - Offset(131f * k, 131f * k), Size(262f * k, 262f * k), style = Stroke(1.2f * k))
    for (i in 0..40) {
        val deg = -135f + 270f * i / 40
        val long = i % 5 == 0
        drawLine(ink, at(deg, if (long) 114f else 121f), at(deg, 130f), if (long) 2.4f * k else 1.2f * k, StrokeCap.Round)
    }
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.toArgb()
        typeface = DecoFace
        textSize = 17f * k
        textAlign = android.graphics.Paint.Align.CENTER
    }
    val canvas = drawContext.canvas.nativeCanvas
    Numerals.forEachIndexed { i, n ->
        val p = at(-135f + 270f * i / 8, 100f)
        canvas.drawText(n, p.x, p.y + paint.textSize * 0.36f, paint)
    }
    paint.textSize = 10f * k
    paint.letterSpacing = 0.22f
    canvas.drawText(band, c.x, c.y - 54f * k, paint)
    paint.letterSpacing = 0f
    paint.typeface = ItalicFace
    paint.textSize = 13f * k
    canvas.drawText(fitText(station, paint, 132f * k), c.x, c.y + 66f * k, paint)
    // Dimmed backlight (paused) or dark dial (idle).
    if (overlay > 0f) drawCircle(Color.Black.copy(alpha = overlay), faceR, c)
    // Static after a station change.
    if (shimmer > 0f) {
        clipPath(Path().apply { addOval(Rect(c, faceR)) }) {
            var y = c.y - faceR + shimmerPhase * k
            var i = 0
            while (y < c.y + faceR) {
                val a = if (i % 3 == 0) 0.32f else 0.16f
                drawLine(Color.White.copy(alpha = a * shimmer), Offset(c.x - faceR, y), Offset(c.x + faceR, y), 1.2f * k)
                y += 4f * k
                i++
            }
            for (j in 0 until 40) {
                val a = ((j * 73 + shimmerPhase.toInt() * 31) % 360).toFloat()
                val r = ((j * 37 + shimmerPhase.toInt() * 17) % 130).toFloat()
                drawCircle(Color.White.copy(alpha = 0.5f * shimmer), 1.4f * k, at(a, r))
            }
        }
    }
    // Pointer (4 x 120 from the centre), under the centre medallion.
    rotate(-135f + 270f * pointer.coerceIn(0f, 1f), c) {
        drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(c.x - 2f * k + 2f * k, c.y - 120f * k + 2f * k), Size(4f * k, 120f * k), CornerRadius(2f * k))
        drawRoundRect(t.pointer, Offset(c.x - 2f * k, c.y - 120f * k), Size(4f * k, 120f * k), CornerRadius(2f * k))
    }
    // Centre: album art unaltered (d 78) in a thin brass ring, or a bakelite boss.
    drawCircle(Brush.sweepGradient(listOf(bl, bd, bl, bd, bl), c), 43f * k, c)
    if (art != null) {
        clipPath(Path().apply { addOval(Rect(c, 39f * k)) }) {
            drawImage(art, dstOffset = IntOffset((c.x - 39f * k).toInt(), (c.y - 39f * k).toInt()), dstSize = IntSize((78f * k).toInt() + 1, (78f * k).toInt() + 1))
        }
    } else {
        drawCircle(Brush.radialGradient(listOf(lerp(t.bakelite, Color.White, 0.25f), t.bakelite), c - Offset(10f * k, 12f * k), 46f * k), 39f * k, c)
        drawCircle(Brush.radialGradient(listOf(bl, bd), c - Offset(2f * k, 2f * k), 9f * k), 7f * k, c)
    }
    // Glass sheen.
    drawArc(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), start = c - Offset(faceR, faceR), end = c),
        200f, 110f, false, c - Offset(faceR * 0.88f, faceR * 0.88f), Size(faceR * 1.76f, faceR * 1.76f), style = Stroke(10f * k, cap = StrokeCap.Round),
    )
}

/** Dial overlay for a status: dimmed backlight when paused (dark), a dark dial when idle. */
fun radioDialOverlay(t: RadioTokens, status: PlaybackStatus, lit: Float): Float = when (status) {
    PlaybackStatus.Idle, PlaybackStatus.PermissionMissing -> if (t.isDark) 0.62f else 0.16f
    else -> t.dialPausedOverlay * (1f - lit)
}

private fun stationLine(state: PlayerUiState, words: RadioWords, positionMs: Long): String = when {
    state.isIdle -> words.offAir
    state.status == PlaybackStatus.Buffering -> words.tuning
    else -> words.station.format(state.trackNumber ?: 1, mm2(positionMs))
}

/** Dial and plaque words (resolved strings, so the widget can draw them too). */
class RadioWords(
    val band: String,
    /** "Station %1$d · %2$s". */
    val station: String,
    val tuning: String,
    val offAir: String,
    val tuningIn: String,
    val nothingPlaying: String,
)

@Composable
private fun radioWords() = RadioWords(
    stringResource(R.string.radio_medium_wave),
    stringResource(R.string.radio_station),
    stringResource(R.string.radio_tuning),
    stringResource(R.string.radio_off_air),
    stringResource(R.string.radio_tuning_in),
    stringResource(R.string.radio_nothing_playing),
)

@Composable
private fun RadioDial(state: PlayerUiState, m: RadioMotion, modifier: Modifier = Modifier, onSeek: ((Long) -> Unit)? = null) {
    val t = radioTokens()
    val words = radioWords()
    val idle = state.isIdle
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: m.pointer
    val openArt = rememberArtSheet(state)
    val canSeek = onSeek != null && !idle && state.canSeek && state.durationMs > 0
    val desc = if (idle) words.offAir else stringResource(R.string.radio_dial_desc, state.title)
    val view = LocalView.current
    Canvas(
        modifier
            .semantics { contentDescription = desc }
            .then(
                if (state.art != null && !idle) {
                    Modifier.pointerInput(state.art) {
                        detectTapGestures { p ->
                            val r = size.width.coerceAtMost(size.height) / 300f * 43f
                            if ((p - Offset(size.width / 2f, size.height / 2f)).getDistance() <= r) openArt()
                        }
                    }
                } else Modifier,
            )
            .then(
                if (canSeek) {
                    Modifier.pointerInput(state.durationMs) {
                        var lastTick = -1L
                        fun frac(p: Offset): Float {
                            val d = p - Offset(size.width / 2f, size.height / 2f)
                            val deg = Math.toDegrees(atan2(d.x.toDouble(), -d.y.toDouble())).toFloat()
                            return ((deg + 135f) / 270f).coerceIn(0f, 1f)
                        }
                        detectDragGestures(
                            onDragStart = { drag = frac(it); lastTick = -1L },
                            onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, _ ->
                            change.consume()
                            val f = frac(change.position)
                            drag = f
                            val tick = (f * state.durationMs / STEP_MS).toLong()
                            if (tick != lastTick) {
                                if (lastTick >= 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                lastTick = tick
                            }
                        }
                    }
                } else Modifier,
            ),
    ) {
        drawRadioDial(
            t, if (idle) null else state.art, shown, m.lit,
            radioDialOverlay(t, state.status, m.lit),
            shimmer = if (state.status == PlaybackStatus.Buffering && !m.reduced) 0.5f else m.shimmer,
            shimmerPhase = if (m.reduced) 0f else (m.time * 25f) % 5f,
            band = words.band,
            station = stationLine(state, words, ((drag ?: state.progress) * state.durationMs).toLong()),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Parts: tuning eye, bakelite knobs, station keys, valves, grille with plaque

/** The tuning eye at the full DrawScope size: brass ring, green fan with a dark wedge. */
fun DrawScope.drawRadioEye(t: RadioTokens, warm: Float, wedge: Float) {
    val r = size.minDimension / 2
    val c = center
    drawCircle(Color.Black.copy(alpha = 0.3f), r, c + Offset(0f, r * 0.08f))
    drawCircle(Brush.sweepGradient(listOf(t.bezel[1], t.bezel[0], t.bezel[1], t.bezel[0], t.bezel[1]), c), r, c)
    drawCircle(Color(0xFF07100A), r * 0.8f, c)
    val fan = r * 0.74f
    val bright = 0.22f + 0.78f * warm
    if (warm > 0.05f) drawCircle(t.eye.copy(alpha = 0.25f * warm), fan * 1.06f, c)
    drawCircle(Brush.radialGradient(listOf(lerp(t.eye, Color.White, 0.35f * warm).copy(alpha = bright), t.eye.copy(alpha = bright * 0.6f)), c, fan), fan, c)
    drawArc(Color(0xFF07100A), -90f - wedge / 2, wedge, true, c - Offset(fan, fan), Size(fan * 2, fan * 2))
    drawCircle(Color(0xFF1A140E), r * 0.24f, c)
    drawCircle(Color.White.copy(alpha = 0.18f), r * 0.24f, c, style = Stroke(max(1f, r * 0.04f)))
    drawArc(Color.White.copy(alpha = 0.2f), 200f, 70f, false, c - Offset(r * 0.6f, r * 0.6f), Size(r * 1.2f, r * 1.2f), style = Stroke(r * 0.08f, cap = StrokeCap.Round))
}

/**
 * A bakelite knob with a fluted edge at the full DrawScope size. With [icon] the ivory icon is
 * engraved on the cap (widgets); otherwise an ivory pointer shows [angle].
 */
fun DrawScope.drawBakeliteKnob(t: RadioTokens, angle: Float, icon: String? = null, down: Float = 0f) {
    val r = size.minDimension / 2 * (1f - 0.04f * down)
    val c = center
    drawCircle(Color.Black.copy(alpha = 0.32f - 0.12f * down), r, c + Offset(0f, r * (0.1f - 0.05f * down)))
    val flutes = 20
    val path = Path()
    for (i in 0..360 step 3) {
        val a = rad(i.toFloat() + angle)
        val rr = r * (0.92f + 0.08f * kotlin.math.abs(cos(a * flutes / 2f)))
        val p = Offset(c.x + sin(a) * rr, c.y - cos(a) * rr)
        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
    }
    path.close()
    drawPath(path, Brush.radialGradient(listOf(lerp(t.bakelite, Color.White, 0.18f), lerp(t.bakelite, Color.Black, 0.45f)), c - Offset(r * 0.3f, r * 0.4f), r * 1.5f))
    drawCircle(Brush.radialGradient(listOf(lerp(t.bakelite, Color.White, 0.32f), t.bakelite, lerp(t.bakelite, Color.Black, 0.3f)), c - Offset(r * 0.28f, r * 0.36f), r * 1.1f), r * 0.78f, c)
    drawCircle(Color.White.copy(alpha = 0.12f), r * 0.78f, c, style = Stroke(max(1f, r * 0.03f)))
    val ivory = t.ivoryKey[0]
    if (icon != null) {
        val s = r * 0.8f
        drawIcon(icon, Offset(c.x - s / 2, c.y - s / 2), s, ivory)
    } else {
        rotate(angle, c) {
            drawLine(ivory, Offset(c.x, c.y - r * 0.18f), Offset(c.x, c.y - r * 0.72f), r * 0.13f, StrokeCap.Round)
        }
    }
}

/** An ivory bakelite station key at the full DrawScope size. */
fun DrawScope.drawIvoryKey(t: RadioTokens, icon: String, down: Float, alpha: Float = 1f) {
    val lip = size.height * 0.12f
    val faceH = size.height - lip
    val dy = lip * 0.75f * down
    val r = CornerRadius(min(size.height * 0.22f, 10f * density))
    drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(0f, lip + 2f * density), Size(size.width, faceH), r)
    drawRoundRect(lerp(t.ivoryKey[1], Color.Black, 0.35f), Offset(0f, lip), Size(size.width, faceH), r)
    drawRoundRect(Brush.verticalGradient(t.ivoryKey, startY = dy, endY = dy + faceH), Offset(0f, dy), Size(size.width, faceH), r, alpha = alpha)
    drawRoundRect(Color.White.copy(alpha = 0.5f), Offset(1f, dy + 1f), Size(size.width - 2f, faceH - 2f), r, style = Stroke(1f))
    val s = min(faceH * 0.5f, size.width * 0.42f)
    drawIcon(icon, Offset((size.width - s) / 2, dy + (faceH - s) / 2), s, t.bakelite.copy(alpha = alpha))
}

/** Three glass valves in a dark back window; [glow] 0..1 is the filament warmth. */
fun DrawScope.drawRadioValves(t: RadioTokens, glow: Float) {
    val r = CornerRadius(min(size.width, size.height) * 0.08f)
    drawRoundRect(lerp(t.woodEdge, Color.Black, 0.3f), size = size, cornerRadius = r)
    val ins = min(size.width, size.height) * 0.05f
    drawRoundRect(Color(0xFF0C0705), Offset(ins, ins), Size(size.width - 2 * ins, size.height - 2 * ins), CornerRadius(r.x * 0.7f))
    if (glow > 0f) {
        drawRoundRect(
            Brush.verticalGradient(listOf(Color.Transparent, t.valveGlow.copy(alpha = 0.22f * glow)), startY = 0f, endY = size.height),
            Offset(ins, ins), Size(size.width - 2 * ins, size.height - 2 * ins), CornerRadius(r.x * 0.7f),
        )
    }
    val g = glow.coerceIn(0f, 1f)
    val vw = size.width * 0.17f
    val vh = size.height * 0.68f
    val base = size.height - ins - size.height * 0.08f
    for ((i, fx) in listOf(0.22f, 0.5f, 0.78f).withIndex()) {
        val h = vh * (if (i == 1) 1f else 0.9f)
        val cx = size.width * fx
        val top = base - h
        // Socket.
        drawRoundRect(t.bakelite, Offset(cx - vw * 0.62f, base - 2f), Size(vw * 1.24f, size.height * 0.07f), CornerRadius(3f))
        // Halo.
        if (g > 0f) drawCircle(Brush.radialGradient(listOf(t.valveGlow.copy(alpha = 0.55f * g), Color.Transparent), Offset(cx, top + h * 0.55f), vw * 1.3f), vw * 1.3f, Offset(cx, top + h * 0.55f))
        // Plates.
        drawRect(Color(0xFF4A4642), Offset(cx - vw * 0.3f, top + h * 0.3f), Size(vw * 0.6f, h * 0.5f))
        drawRect(Color(0xFF2E2B28), Offset(cx - vw * 0.08f, top + h * 0.3f), Size(vw * 0.16f, h * 0.5f))
        // Filament.
        drawLine(lerp(Color(0xFF3A2216), t.valveGlow, g), Offset(cx, top + h * 0.34f), Offset(cx, top + h * 0.76f), max(1.5f, vw * 0.08f), StrokeCap.Round)
        if (g > 0.3f) drawLine(Color(0xFFFFE0B0).copy(alpha = (g - 0.3f) / 0.7f), Offset(cx, top + h * 0.4f), Offset(cx, top + h * 0.7f), max(1f, vw * 0.035f), StrokeCap.Round)
        // Getter flash at the top.
        drawOval(Color(0xFF8E9298).copy(alpha = 0.55f), Offset(cx - vw * 0.32f, top + h * 0.06f), Size(vw * 0.64f, h * 0.12f))
        // Glass envelope.
        val glass = Rect(cx - vw / 2, top, cx + vw / 2, base)
        drawRoundRect(Color.White.copy(alpha = 0.07f), glass.topLeft, glass.size, CornerRadius(vw / 2, vw / 2))
        drawRoundRect(Color.White.copy(alpha = 0.28f), glass.topLeft, glass.size, CornerRadius(vw / 2, vw / 2), style = Stroke(1.2f))
        drawLine(Color.White.copy(alpha = 0.3f), Offset(glass.left + vw * 0.2f, top + vw * 0.4f), Offset(glass.left + vw * 0.2f, base - h * 0.2f), max(1f, vw * 0.07f), StrokeCap.Round)
    }
}

/** The grille: woven cloth behind wooden fretwork (two full slats, four half slats). */
fun DrawScope.drawRadioGrille(t: RadioTokens, warm: Float) {
    val r = CornerRadius(min(size.height * 0.16f, 14f * density))
    drawRoundRect(t.woodEdge, size = size, cornerRadius = r)
    val f = max(4f * density, size.height * 0.05f)
    val cloth = Rect(f, f, size.width - f, size.height - f)
    drawRoundRect(t.grilleCloth, cloth.topLeft, cloth.size, CornerRadius(r.x * 0.6f))
    clipPath(roundRectPath(cloth, r.x * 0.6f)) {
        // Weave.
        val step = max(2.5f, 2.6f * density)
        val dark = Color.Black.copy(alpha = if (t.isDark) 0.22f else 0.07f)
        val light = Color.White.copy(alpha = if (t.isDark) 0.05f else 0.16f)
        var x = cloth.left
        while (x < cloth.right) {
            drawLine(dark, Offset(x, cloth.top), Offset(x, cloth.bottom), 0.8f)
            x += step
        }
        var y = cloth.top
        while (y < cloth.bottom) {
            drawLine(light, Offset(cloth.left, y), Offset(cloth.right, y), 0.8f)
            y += step
        }
        // Valve light through the cloth.
        if (warm > 0f) drawRect(Brush.radialGradient(listOf(t.valveGlow.copy(alpha = 0.22f * warm), Color.Transparent), cloth.center, cloth.width * 0.5f), cloth.topLeft, cloth.size)
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.18f), Color.Transparent, Color.Black.copy(alpha = 0.12f)), startY = cloth.top, endY = cloth.bottom), cloth.topLeft, cloth.size)
    }
    // Fretwork.
    val slat = max(5f * density, size.width * 0.032f)
    val fret = Brush.horizontalGradient(listOf(lerp(t.fret, Color.White, 0.12f), t.fret, lerp(t.fret, Color.Black, 0.25f)))
    fun bar(fx: Float, top: Float, bottom: Float) {
        val x0 = cloth.left + cloth.width * fx - slat / 2
        drawRect(Color.Black.copy(alpha = 0.25f), Offset(x0 + 2f, top), Size(slat, bottom - top))
        translate(x0, 0f) { drawRect(fret, Offset(0f, top), Size(slat, bottom - top)) }
    }
    bar(0.16f, cloth.top, cloth.bottom)
    bar(0.84f, cloth.top, cloth.bottom)
    for (fx in listOf(0.33f, 0.67f)) {
        bar(fx, cloth.top, cloth.top + cloth.height * 0.3f)
        bar(fx, cloth.bottom - cloth.height * 0.3f, cloth.bottom)
    }
}

/** The plaque rectangle inside a grille of [size]. */
fun radioPlaqueRect(size: Size): Rect {
    val w = min(size.width * 0.6f, size.height * 3.4f)
    val h = size.height * 0.46f
    return Rect(Offset((size.width - w) / 2, (size.height - h) / 2), Size(w, h))
}

/** The plaque at the full DrawScope size: ivory (light) or dark, brass edge. */
fun DrawScope.drawRadioPlaque(t: RadioTokens) {
    val r = CornerRadius(min(size.height * 0.24f, 10f * density))
    drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(0f, 2f * density), size, r)
    drawRoundRect(Brush.horizontalGradient(listOf(t.bezel[0], t.bezel[1], t.bezel[0])), size = size, cornerRadius = r)
    val ins = max(2f * density, size.height * 0.06f)
    drawRoundRect(t.plaque, Offset(ins, ins), Size(size.width - 2 * ins, size.height - 2 * ins), CornerRadius(r.x * 0.7f))
}

/** Plaque with title and artist drawn natively (widgets). */
fun DrawScope.drawRadioPlaqueStill(t: RadioTokens, title: String, artist: String) {
    drawRadioPlaque(t)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.plaqueInk.toArgb()
        typeface = DecoFace
        textAlign = android.graphics.Paint.Align.CENTER
        textSize = size.height * (if (artist.isBlank()) 0.34f else 0.3f)
    }
    val maxW = size.width * 0.88f
    val canvas = drawContext.canvas.nativeCanvas
    if (artist.isBlank()) {
        canvas.drawText(fitText(title, paint, maxW), size.width / 2, size.height / 2 + paint.textSize * 0.36f, paint)
    } else {
        canvas.drawText(fitText(title, paint, maxW), size.width / 2, size.height * 0.47f, paint)
        paint.typeface = ItalicFace
        paint.textSize = size.height * 0.22f
        canvas.drawText(fitText(artist, paint, maxW), size.width / 2, size.height * 0.78f, paint)
    }
}

/** Arched (or gently arched) cabinet path; [archH] is how far down the sides the arch reaches. */
fun radioShellPath(size: Size, archH: Float, corner: Float): Path = Path().apply {
    val w = size.width
    val h = size.height
    val a = archH.coerceIn(corner, min(w / 2, h - corner))
    moveTo(0f, a)
    arcTo(Rect(0f, 0f, w, 2 * a), 180f, 180f, false)
    lineTo(w, h - corner)
    quadraticTo(w, h, w - corner, h)
    lineTo(corner, h)
    quadraticTo(0f, h, 0f, h - corner)
    close()
}

/** The cabinet at the full DrawScope size: wood with grain, inlay line, dark edge, optional feet. [k] px per base unit. */
fun DrawScope.drawRadioShell(t: RadioTokens, k: Float, archH: Float, feet: Boolean = true) {
    val footH = if (feet) 10f * k else 0f
    val body = Size(size.width, size.height - footH)
    if (feet) {
        for (fx in listOf(0.12f, 0.88f)) {
            drawRoundRect(lerp(t.woodEdge, Color.Black, 0.3f), Offset(size.width * fx - 26f * k, body.height - 4f * k), Size(52f * k, footH + 4f * k), CornerRadius(4f * k))
        }
    }
    val corner = 16f * k
    val path = radioShellPath(body, archH, corner)
    translate(0f, 6f * k) { drawPath(path, Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.2f)) }
    drawPath(path, Brush.verticalGradient(t.wood, startY = 0f, endY = body.height))
    clipPath(path) {
        // Grain: long gently wavy stripes.
        var i = 0
        var x = 0f
        while (x < size.width) {
            val wv = sin(i * 1.7f) * 4f * k
            val p = Path().apply {
                moveTo(x, 0f)
                cubicTo(x + wv, body.height * 0.33f, x - wv, body.height * 0.66f, x + wv * 0.5f, body.height)
            }
            drawPath(p, t.grain, style = Stroke(if (i % 3 == 0) 2.2f * k else 0.9f * k))
            x += (7f + (i * 5 % 7)) * k
            i++
        }
        drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.Transparent, Color.Black.copy(alpha = 0.16f))), size = body)
    }
    // Inlay line.
    val inset = 10f * k
    val inner = radioShellPath(Size(body.width - 2 * inset, body.height - 2 * inset), (archH - inset).coerceAtLeast(corner), corner * 0.6f)
    translate(inset, inset) { drawPath(inner, lerp(t.wood[0], Color.White, if (t.isDark) 0.18f else 0.35f).copy(alpha = 0.8f), style = Stroke(1.4f * k)) }
    drawPath(path, t.woodEdge, style = Stroke(3f * k))
}

@Composable
private fun RadioShell(modifier: Modifier, baseW: Float, archH: Float, feet: Boolean = true) {
    val t = radioTokens()
    Canvas(modifier.clearAndSetSemantics { }) {
        val k = size.width / baseW
        drawRadioShell(t, k, archH * k, feet)
    }
}

@Composable
private fun RadioEye(m: RadioMotion, modifier: Modifier) {
    val t = radioTokens()
    Canvas(modifier.clearAndSetSemantics { }) { drawRadioEye(t, m.warm, m.wedge) }
}

@Composable
private fun RadioValves(m: RadioMotion, modifier: Modifier) {
    val t = radioTokens()
    Canvas(modifier.clearAndSetSemantics { }) { drawRadioValves(t, (m.warm * (1f + m.flicker)).coerceIn(0f, 1f)) }
}

/** Grille with the title / artist plaque (Compose text, so it ellipsises and scales). */
@Composable
private fun RadioGrille(state: PlayerUiState, m: RadioMotion, modifier: Modifier, plaque: Boolean = true) {
    val t = radioTokens()
    val words = radioWords()
    BoxWithConstraints(modifier.drawBehind { drawRadioGrille(t, m.warm) }) {
        if (!plaque) return@BoxWithConstraints
        val r = with(androidx.compose.ui.platform.LocalDensity.current) { radioPlaqueRect(Size(maxWidth.toPx(), maxHeight.toPx())) }
        val density = androidx.compose.ui.platform.LocalDensity.current
        val pw = with(density) { r.width.toDp() }
        val ph = with(density) { r.height.toDp() }
        val title = when {
            state.isIdle -> words.nothingPlaying
            state.status == PlaybackStatus.Buffering -> words.tuningIn
            else -> state.title
        }
        val artist = if (state.isIdle || state.status == PlaybackStatus.Buffering) "" else state.artist
        Column(
            Modifier.align(Alignment.Center).size(pw, ph).drawBehind { drawRadioPlaque(t) }.padding(horizontal = ph * 0.2f),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                style = TextStyle(fontFamily = DecoFont, fontWeight = FontWeight.Bold, fontSize = (ph.value * if (artist.isBlank()) 0.32f else 0.27f).coerceIn(11f, 30f).sp, letterSpacing = 0.02.em, textAlign = TextAlign.Center),
                color = t.plaqueInk, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (artist.isNotBlank()) {
                Text(
                    artist,
                    style = TextStyle(fontFamily = BookFont, fontStyle = FontStyle.Italic, fontSize = (ph.value * 0.2f).coerceIn(10f, 20f).sp, textAlign = TextAlign.Center),
                    color = t.plaqueInk.copy(alpha = 0.85f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** ON / OFF: the play / pause button; turns to +40 / -40 degrees. */
@Composable
private fun OnOffKnob(state: PlayerUiState, actions: PlayerActions?, m: RadioMotion, modifier: Modifier) {
    val t = radioTokens()
    val on = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    val view = LocalView.current
    val desc = stringResource(if (on) R.string.cd_pause else R.string.cd_play)
    Canvas(
        modifier
            .semantics { contentDescription = desc }
            .then(
                if (actions != null) {
                    Modifier.clickable(interactionSource = null, indication = null, role = Role.Button) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        if (on) actions.onPause() else actions.onPlay()
                    }
                } else Modifier,
            ),
    ) { drawBakeliteKnob(t, m.knob) }
}

/** TUNING: turns with progress; drag sideways over it to seek. */
@Composable
private fun TuningKnob(state: PlayerUiState, m: RadioMotion, onSeek: ((Long) -> Unit)?, modifier: Modifier) {
    val t = radioTokens()
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: m.pointer
    val canSeek = onSeek != null && !state.isIdle && state.canSeek && state.durationMs > 0
    val view = LocalView.current
    val desc = stringResource(R.string.radio_tune_desc)
    Canvas(
        modifier.then(
            if (canSeek) {
                Modifier
                    .semantics {
                        contentDescription = desc
                        progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                        setProgress { v -> onSeek?.invoke((v.coerceIn(0f, 1f) * state.durationMs).toLong()); true }
                    }
                    .pointerInput(state.durationMs) {
                        var lastTick = -1L
                        detectHorizontalDragGestures(
                            onDragStart = { drag = m.pointer; lastTick = -1L },
                            onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, dx ->
                            change.consume()
                            val f = ((drag ?: m.pointer) + dx / (size.width * 3f)).coerceIn(0f, 1f)
                            drag = f
                            val tick = (f * state.durationMs / STEP_MS).toLong()
                            if (tick != lastTick) {
                                if (lastTick >= 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                lastTick = tick
                            }
                        }
                    }
            } else Modifier.clearAndSetSemantics { },
        ),
    ) { drawBakeliteKnob(t, -135f + 270f * shown) }
}

@Composable
private fun IvoryKey(icon: String, description: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val t = radioTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed) 1f else 0f, tween(90), label = "ivory")
    val view = LocalView.current
    Canvas(
        modifier
            .semantics { contentDescription = description }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            },
    ) { drawIvoryKey(t, icon, down, alpha = if (enabled) 1f else 0.55f) }
}

/** The two station keys: previous and next. */
@Composable
private fun StationKeys(state: PlayerUiState, actions: PlayerActions?, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val gap = maxWidth * 0.08f
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            IvoryKey(IconPaths.SKIP_PREVIOUS, stringResource(R.string.cd_previous), actions != null && state.canPrevious, { actions?.onPrevious?.invoke() }, Modifier.weight(1f).fillMaxHeight())
            IvoryKey(IconPaths.SKIP_NEXT, stringResource(R.string.cd_next), actions != null && state.canNext, { actions?.onNext?.invoke() }, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/** An engraved caption under a knob. */
@Composable
private fun KnobCaption(text: String, modifier: Modifier) {
    val t = radioTokens()
    Text(
        text,
        style = TextStyle(fontFamily = DecoFont, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.2.em, textAlign = TextAlign.Center),
        color = lerp(t.wood[2], if (t.isDark) Color.White else Color.Black, 0.55f),
        maxLines = 1,
        modifier = modifier.clearAndSetSemantics { },
    )
}

// ---------------------------------------------------------------------------------------------
// The whole cabinet (base 400 x 560)

@Composable
private fun RadioCabinet(state: PlayerUiState, actions: PlayerActions?, m: RadioMotion, modifier: Modifier) {
    ArtBoard(400f, 560f, modifier) {
        RadioShell(Modifier.areaSized(0f, 0f, 400f, 560f), 400f, 200f)
        RadioDial(state, m, Modifier.slot(80f, 36f, 240f, 240f), actions?.onSeek)
        RadioEye(m, Modifier.slot(182f, 284f, 36f, 36f))
        RadioGrille(state, m, Modifier.areaSized(44f, 330f, 312f, 140f))
        OnOffKnob(state, actions, m, Modifier.slot(52f, 480f, 64f, 64f))
        StationKeys(state, actions, Modifier.areaSized(140f, 486f, 120f, 52f))
        TuningKnob(state, m, actions?.onSeek, Modifier.slot(284f, 480f, 64f, 64f))
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 18.2). Board y is measured below the top bar (design y - 96).

private class RadioScreen(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val m: RadioMotion,
    val animate: Boolean,
) {
    val idle get() = state.isIdle
    val noAccess get() = state.status == PlaybackStatus.PermissionMissing

    @Composable
    fun Status(board: BoardScope, x: Float, w: Float, top: Float? = null, bottom: Float = 20f) = with(board) {
        val mod = if (top != null) Modifier.area(x, top, w) else Modifier.align(Alignment.BottomStart).area(x, 0f, w).padding(bottom = u(bottom))
        if (noAccess) AccessCard(stringResource(R.string.radio_access_body), actions, mod) else IdleControls(actions, mod)
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                // The arch, dial and eye scale as one group so the arch keeps its shape.
                if (!idle) {
                    RadioShell(Modifier.areaSized(16f, 4f, 433f, 615f), 433f, 216f)
                    RadioDial(state, m, Modifier.slot(92f, 30f, 280f, 280f), actions.onSeek)
                    RadioEye(m, Modifier.slot(212f, 314f, 40f, 40f))
                    RadioGrille(state, m, Modifier.areaSized(44f, 362f, 377f, 126f))
                    OnOffKnob(state, actions, m, Modifier.slot(56f, 514f, 88f, 88f))
                    StationKeys(state, actions, Modifier.areaSized(172f, 530f, 121f, 58f))
                    TuningKnob(state, m, actions.onSeek, Modifier.slot(321f, 514f, 88f, 88f))
                } else {
                    RadioShell(Modifier.areaSized(16f, 4f, 433f, 440f), 433f, 216f)
                    RadioDial(state, m, Modifier.slot(92f, 30f, 280f, 280f))
                    RadioEye(m, Modifier.slot(212f, 314f, 40f, 40f))
                    RadioGrille(state, m, Modifier.areaSized(44f, 362f, 377f, 70f))
                    Status(this, 16f, 433f, top = 462f)
                }
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                if (!idle) {
                    RadioCabinet(state, actions, m, Modifier.slot(65f, 8f, 600f, 840f))
                } else {
                    RadioCabinet(state, null, m, Modifier.slot(165f, 8f, 400f, 560f))
                    Status(this, 165f, 400f, bottom = 24f)
                }
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                RadioCabinet(state, if (idle) null else actions, m, Modifier.slot(508f, 8f, 436f, 610f))
                ProgrammeCard(state, actions, Modifier.areaSized(24f, 8f, 456f, 602f))
            }
        }
    }

    @Composable
    fun Tabletop(hinge: HingeBand?) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
            val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
            ArtBoard(968f, 353f, Modifier.height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                Box(Modifier.slot(136f, 12f, 696f, 329f)) {
                    ArtBoard(696f, 329f) {
                        RadioShell(Modifier.areaSized(0f, 0f, 696f, 329f), 696f, 70f, feet = false)
                        RadioDial(state, m, Modifier.slot(40f, 20f, 288f, 288f), actions.onSeek)
                        RadioValves(m, Modifier.areaSized(356f, 30f, 300f, 180f))
                        RadioEye(m, Modifier.slot(482f, 238f, 48f, 48f))
                    }
                }
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                RadioShell(Modifier.areaSized(136f, 8f, 696f, 330f), 696f, 16f)
                RadioGrille(state, m, Modifier.areaSized(148f, 20f, 672f, 150f))
                if (!idle) {
                    OnOffKnob(state, actions, m, Modifier.slot(200f, 182f, 96f, 96f))
                    KnobCaption(stringResource(R.string.radio_on_off), Modifier.area(168f, 286f, 160f))
                    StationKeys(state, actions, Modifier.areaSized(404f, 200f, 160f, 60f))
                    TuningKnob(state, m, actions.onSeek, Modifier.slot(672f, 182f, 96f, 96f))
                    KnobCaption(stringResource(R.string.radio_tuning_cap), Modifier.area(640f, 286f, 160f))
                } else {
                    Status(this, 284f, 400f, top = 184f)
                }
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                RadioShell(Modifier.areaSized(16f, 4f, 703f, 349f), 703f, 30f, feet = false)
                RadioDial(state, m, Modifier.slot(36f, 26f, 300f, 300f), actions.onSeek)
                RadioGrille(state, m, Modifier.areaSized(356f, 36f, 347f, 170f))
                if (!idle) {
                    RadioEye(m, Modifier.slot(364f, 244f, 40f, 40f))
                    OnOffKnob(state, actions, m, Modifier.slot(418f, 222f, 84f, 84f))
                    StationKeys(state, actions, Modifier.areaSized(512f, 236f, 96f, 56f))
                    TuningKnob(state, m, actions.onSeek, Modifier.slot(618f, 222f, 84f, 84f))
                } else {
                    Status(this, 356f, 347f, top = 212f)
                }
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                RadioShell(Modifier.areaSized(12f, 24f, 316f, 512f), 316f, 158f)
                RadioDial(state, m, Modifier.slot(55f, 44f, 230f, 230f), actions.onSeek)
                RadioEye(m, Modifier.slot(154f, 282f, 32f, 32f))
                RadioGrille(state, m, Modifier.areaSized(32f, 322f, 276f, 116f))
                if (!idle) {
                    OnOffKnob(state, actions, m, Modifier.slot(32f, 448f, 72f, 72f))
                    StationKeys(state, actions, Modifier.areaSized(124f, 456f, 92f, 56f))
                    TuningKnob(state, m, actions.onSeek, Modifier.slot(236f, 448f, 72f, 72f))
                } else {
                    Status(this, 28f, 284f, bottom = 30f)
                }
            }
        }
    }
}

/** Landscape: "Tonight's programme" card with the art (unaltered), now on air and the crate listing. */
@Composable
private fun ProgrammeCard(state: PlayerUiState, actions: PlayerActions, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val openArt = rememberArtSheet(state)
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(28.dp), modifier = modifier) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text(
                stringResource(R.string.radio_programme),
                style = TextStyle(fontFamily = DecoFont, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = 0.02.em),
                color = colors.primary,
            )
            Spacer(Modifier.height(16.dp))
            if (state.isIdle) {
                Text(stringResource(R.string.radio_nothing_on_air), style = TextStyle(fontFamily = BookFont, fontStyle = FontStyle.Italic, fontSize = 18.sp), color = colors.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                if (state.status == PlaybackStatus.PermissionMissing) AccessCard(stringResource(R.string.radio_access_body), actions) else IdleControls(actions)
                return@Column
            }
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(180.dp).clip(RoundedCornerShape(8.dp)).background(colors.surfaceContainerHigh)
                        .clickable(enabled = state.art != null, onClick = openArt),
                ) {
                    state.art?.let { Image(it, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.radio_on_air), style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.16.em), color = colors.primary)
                    Spacer(Modifier.height(6.dp))
                    Text(state.title, style = TextStyle(fontFamily = DecoFont, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp), color = colors.onSurface, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(6.dp))
                    Text(state.artist, style = TextStyle(fontFamily = BookFont, fontStyle = FontStyle.Italic, fontSize = 17.sp), color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (state.album.isNotBlank()) {
                        Text(state.album, style = TextStyle(fontFamily = BookFont, fontSize = 14.sp), color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            HorizontalDivider(color = colors.outlineVariant)
            val rows = state.playlist.filter { it.title != state.title || it.artist != state.artist }.take(4)
            val times = listOf("8.20", "8.25", "8.31", "8.36")
            rows.forEachIndexed { i, r ->
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(times[i], style = TextStyle(fontFamily = DecoFont, fontWeight = FontWeight.Bold, fontSize = 15.sp), color = colors.primary, modifier = Modifier.width(52.dp))
                    Text(r.title, style = TextStyle(fontFamily = BookFont, fontSize = 15.sp), color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(r.artist, style = TextStyle(fontFamily = BookFont, fontStyle = FontStyle.Italic, fontSize = 14.sp), color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp).width(120.dp), textAlign = TextAlign.End)
                }
                if (i < rows.lastIndex) HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Frozen frames for widgets

/** Draws the dial for a widget frame: lit with the pointer at progress, dimmed when paused, dark when empty. */
fun DrawScope.drawRadioDialStill(t: RadioTokens, art: ImageBitmap?, progress: Float, status: PlaybackStatus, words: RadioWords, positionMs: Long, trackNumber: Int?) {
    val lit = if (status == PlaybackStatus.Playing) 1f else 0f
    val idle = status == PlaybackStatus.Idle || status == PlaybackStatus.PermissionMissing
    val station = when {
        idle -> words.offAir
        else -> words.station.format(trackNumber ?: 1, mm2(positionMs))
    }
    drawRadioDial(t, if (idle) null else art, if (idle) 0f else progress, lit, radioDialOverlay(t, status, lit), 0f, 0f, words.band, station)
}

/** A frozen eye wedge per song (open while playing). */
fun radioStillWedge(trackKey: String?, playing: Boolean): Float =
    if (playing) 20f + (PseudoSignal.seedFor(trackKey) * 3f) % 6f else 160f

/** A flat wood panel with grain and an inlay line (widget chassis). */
fun DrawScope.drawRadioWoodPanel(t: RadioTokens) {
    drawRect(Brush.verticalGradient(t.wood))
    var i = 0
    var x = 0f
    while (x < size.width) {
        val wv = sin(i * 1.7f) * 4f
        val p = Path().apply {
            moveTo(x, 0f)
            cubicTo(x + wv, size.height * 0.33f, x - wv, size.height * 0.66f, x + wv * 0.5f, size.height)
        }
        drawPath(p, t.grain, style = Stroke(if (i % 3 == 0) 2.2f else 0.9f))
        x += 7f + (i * 5 % 7)
        i++
    }
    drawRect(Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent, Color.Black.copy(alpha = 0.14f))))
    drawRect(lerp(t.wood[0], Color.White, if (t.isDark) 0.18f else 0.35f).copy(alpha = 0.7f), Offset(5f, 5f), Size(size.width - 10f, size.height - 10f), style = Stroke(1.2f))
}
