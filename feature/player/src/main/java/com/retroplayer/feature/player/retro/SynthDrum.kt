package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.SynthTokens
import kotlinx.coroutines.delay
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/*
 * Synth / Drum Machine (DESIGN.md 17.2): an original step-sequencer panel, "RP-16 STEP
 * MACHINE". 16 step caps fill by sixteenths of the song, a chase LED runs at 4 steps a second,
 * a dot-matrix display shows the track, and decorative knobs follow the engine.
 */

private const val STEPS = 16
private const val CHASE_MS = 250L
private const val FLASH_MS = 200
private const val NEXT_PATTERN_MS = 900L
private const val BLINK_MS = 250L

private val SynthPatterns = listOf(
    intArrayOf(0, 4, 7, 10, 12),
    intArrayOf(0, 3, 6, 8, 11, 14),
    intArrayOf(0, 2, 5, 9, 12, 13),
)

private val NarrowBold = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD)

/** Stands in for Archivo Narrow 700 (device fonts only). */
private val SynthLabelFont = FontFamily(Typeface(NarrowBold))

/** Row of 16: cap size is width / 18.7 and the step numbers add 55% under the caps. */
const val SYNTH_ROW_ASPECT = 1.55f / 18.7f

/** The track's pattern (0..2), seeded so a song always shows the same one. */
fun synthPatternIndex(trackKey: String?): Int =
    ((PseudoSignal.seedFor(trackKey) - 1f) * 997f).toInt().mod(SynthPatterns.size)

fun synthPattern(trackKey: String?): IntArray = SynthPatterns[synthPatternIndex(trackKey)]

internal object SynthRenderer : ThemeRenderer {
    override val heroAspect = 0.42f
    override val thumbAspect = 1f
    override val shareStory = HeroSlot(40f, 130f, 460f, 490f)
    override val sharePost = HeroSlot(16f, 105f, 312f, 330f)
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
        val chase = rememberSynthChase(state, motion.animate)
        val s = SynthScreen(state, actions, audio, chase, motion.animate)
        when (layout) {
            PlayerLayout.InnerPortrait -> s.Portrait()
            PlayerLayout.InnerLandscape -> s.Landscape()
            PlayerLayout.Tabletop -> s.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> s.CoverLandscape()
            PlayerLayout.Minimal -> s.Split()
            else -> s.Cover()
        }
    }

    /** Picker: display over a row of 16. Share cards (taller slots): display over the 4 x 4 grid. */
    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleSynthState)
        val chase = rememberSynthChase(s, motion.animate)
        BoxWithConstraints(modifier.width(width).height(width * heroAspect)) {
            if (maxHeight > maxWidth * 0.8f) {
                ArtBoard(460f, 490f) {
                    Box(Modifier.areaSized(0f, 0f, 460f, 490f).synthPanel(synthTokens(), u(22f)))
                    SynthDisplay(s, chase, Modifier.areaSized(20f, 20f, 420f, 140f))
                    SynthSteps(s, chase, grid = true, motion.animate, Modifier.slot(90f, 184f, 280f, 280f))
                }
            } else {
                ArtBoard(400f, 168f) {
                    Box(Modifier.areaSized(0f, 0f, 400f, 168f).synthPanel(synthTokens(), u(16f)))
                    SynthDisplay(s, chase, Modifier.areaSized(50f, 12f, 300f, 84f))
                    SynthSteps(s, chase, grid = false, motion.animate, Modifier.slot(10f, 108f, 380f, 380f * SYNTH_ROW_ASPECT))
                }
            }
        }
    }

    /** Picker card: the 4 x 4 step grid on a scrap of panel. */
    @Composable
    override fun Thumb(width: Dp, motion: PlayerMotion, modifier: Modifier) {
        val chase = remember { SynthChase() }
        Box(modifier.size(width).synthPanel(synthTokens(), width * 0.12f, lip = false)) {
            SynthSteps(SampleSynthState, chase, grid = true, animate = false, Modifier.fillMaxSize().padding(width * 0.09f))
        }
    }
}

private val SampleSynthState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 101_000, durationMs = 222_000, trackKey = "synth-sample",
)

@Composable
private fun synthTokens(): SynthTokens = LocalRetroStyle.current.tokens as SynthTokens

// ---------------------------------------------------------------------------------------------
// Chase, flash and blink

@Stable
class SynthChase {
    /** The white-hot step (0..15). Stays put while paused. */
    var step by mutableIntStateOf(0)

    /** All LEDs flash once on next / previous (1 -> 0 over 200 ms). */
    val flash = Animatable(0f)

    /** "NEXT PATTERN" on the display after a track change. */
    var nextPattern by mutableStateOf(false)

    /** 2 Hz blink for STOP (paused) and the pattern LEDs (buffering). */
    var blink by mutableStateOf(true)
}

@Composable
fun rememberSynthChase(state: PlayerUiState, animate: Boolean): SynthChase {
    val c = remember { SynthChase() }
    val playing = state.status == PlaybackStatus.Playing
    LaunchedEffect(playing, animate) {
        if (!playing || !animate) return@LaunchedEffect
        while (true) {
            delay(CHASE_MS)
            c.step = (c.step + 1) % STEPS
        }
    }
    val blinking = state.status == PlaybackStatus.Paused || state.status == PlaybackStatus.Buffering
    LaunchedEffect(blinking, animate) {
        c.blink = true
        if (!blinking || !animate) return@LaunchedEffect
        while (true) {
            delay(BLINK_MS)
            c.blink = !c.blink
        }
    }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (state.isIdle) return@LaunchedEffect
        c.step = 0
        c.nextPattern = true
        if (animate) {
            c.flash.snapTo(1f)
            c.flash.animateTo(0f, tween(FLASH_MS))
        }
        delay(NEXT_PATTERN_MS)
        c.nextPattern = false
    }
    return c
}

// ---------------------------------------------------------------------------------------------
// Step caps

enum class StepLed { Off, Pattern, Chase }

/** How much of step [i] is filled at [progress] (the current step fills partially). */
fun stepFill(progress: Float, i: Int): Float = (progress * STEPS - i).coerceIn(0f, 1f)

/** One step cap at the full DrawScope size (square). Shared with widgets. */
fun DrawScope.drawSynthCap(t: SynthTokens, index: Int, fill: Float, led: StepLed, flash: Float = 0f) {
    val s = size.minDimension
    val group = (index / 4).coerceIn(0, 3)
    val cap = t.caps[group]
    val dim = t.capsDim[group]
    val r = CornerRadius(s * 0.14f)
    val lip = s * 0.08f
    val face = Rect(0f, 0f, size.width, size.height - lip)
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.2f), Offset(0f, lip + s * 0.03f), Size(size.width, size.height - lip), r)
    drawRoundRect(lerp(if (fill >= 1f) cap else dim, Color.Black, 0.3f), Offset(0f, lip), Size(size.width, size.height - lip), r)
    clipPath(roundRectPath(face, r.x)) {
        drawRect(dim, face.topLeft, face.size)
        if (fill > 0f) {
            val fh = face.height * fill
            drawRect(cap, Offset(0f, face.bottom - fh), Size(face.width, fh))
        }
        if (led == StepLed.Chase) drawRect(Color.White.copy(alpha = 0.12f), face.topLeft, face.size)
        drawRect(
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.Transparent), startY = 0f, endY = face.height * 0.45f),
            face.topLeft, face.size,
        )
    }
    drawRoundRect(Color.Black.copy(alpha = 0.12f), face.topLeft, face.size, r, style = Stroke(max(1f, s * 0.012f)))
    // LED at the top centre: d = 14% of the cap, at least 6 dp.
    val d = max(6.dp.toPx(), s * 0.14f)
    val c = Offset(size.width / 2, face.height * 0.1f + d / 2 + s * 0.04f)
    drawCircle(Color.Black.copy(alpha = 0.22f), d / 2 + max(1f, d * 0.14f), c)
    when (led) {
        StepLed.Off -> drawCircle(t.ledOff, d / 2, c)
        StepLed.Pattern -> {
            // Lit at 55%: the cap colour, lifted towards white, with a small glow.
            val lc = lerp(lerp(cap, Color.Black, 0.1f), Color.White, 0.3f)
            drawCircle(lc.copy(alpha = 0.45f), d * 0.95f, c)
            drawCircle(lc, d / 2, c)
            drawCircle(Color.White.copy(alpha = 0.55f), d * 0.2f, c - Offset(d * 0.12f, d * 0.12f))
        }
        StepLed.Chase -> {
            val halo = t.halo.dp.toPx()
            drawCircle(
                Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0f)), center = c, radius = d / 2 + halo),
                d / 2 + halo, c,
            )
            drawCircle(t.ledOn, d / 2, c)
        }
    }
    if (flash > 0f) drawCircle(Color.White.copy(alpha = flash), d / 2, c)
}

/** The LED a step shows in [state] (shared with widgets: [chaseStep] < 0 hides the chase). */
fun stepLed(i: Int, status: PlaybackStatus, pattern: IntArray, chaseStep: Int, blinkOn: Boolean): StepLed = when (status) {
    PlaybackStatus.Idle, PlaybackStatus.PermissionMissing -> StepLed.Off
    PlaybackStatus.Buffering -> if (blinkOn && i in pattern) StepLed.Pattern else StepLed.Off
    else -> when {
        i == chaseStep -> StepLed.Chase
        i in pattern -> StepLed.Pattern
        else -> StepLed.Off
    }
}

/**
 * The 16 steps as a row (with step numbers) or a 4 x 4 grid, each row of the grid one colour
 * group. Every cap is a button ("Jump to part N of 16"); dragging across the caps scrubs.
 */
@Composable
fun SynthSteps(
    state: PlayerUiState,
    chase: SynthChase,
    grid: Boolean,
    animate: Boolean,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
) {
    val t = synthTokens()
    val pattern = synthPattern(state.trackKey)
    var drag by remember { mutableStateOf<Float?>(null) }
    val canSeek = onSeek != null && !state.isIdle && state.canSeek && state.durationMs > 0
    val filling = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Paused
    val progress = drag ?: state.progress
    val view = LocalView.current
    BoxWithConstraints(modifier) {
        val s = if (grid) maxWidth / 4.48f else maxWidth / 18.7f
        val gap = s * if (grid) 0.16f else 0.18f
        val pitch = s + gap
        val density = androidx.compose.ui.platform.LocalDensity.current
        val px = with(density) { pitch.toPx() }
        val sp = with(density) { s.toPx() }
        val wPx = with(density) { maxWidth.toPx() }
        fun fractionAt(p: Offset): Float = if (grid) {
            val col = floor(p.x / px).coerceIn(0f, 3f)
            val row = floor(p.y / px).coerceIn(0f, 3f)
            val within = ((p.x - col * px) / sp).coerceIn(0f, 1f)
            ((row * 4 + col) + within) / STEPS
        } else {
            (p.x / wPx).coerceIn(0f, 1f)
        }
        Box(
            Modifier.fillMaxSize().then(
                if (canSeek) {
                    Modifier.pointerInput(state.durationMs, grid) {
                        var lastStep = -1
                        detectDragGestures(
                            onDragStart = { drag = fractionAt(it); lastStep = -1 },
                            onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, _ ->
                            change.consume()
                            val f = fractionAt(change.position)
                            drag = f
                            val step = (f * STEPS).toInt()
                            if (step != lastStep) {
                                if (lastStep >= 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                lastStep = step
                            }
                        }
                    }
                } else Modifier,
            ),
        ) {
            val numberStyle = TextStyle(fontFamily = SynthLabelFont, fontSize = (s.value * 0.36f).coerceIn(8f, 14f).sp, color = t.labels)
            for (i in 0 until STEPS) {
                val col = if (grid) i % 4 else i
                val row = if (grid) i / 4 else 0
                val fill = if (filling) stepFill(progress, i) else 0f
                val led = stepLed(i, state.status, pattern, if (animate && filling) chase.step else -1, chase.blink)
                val desc = stringResource(R.string.synth_step_desc, i + 1)
                Box(
                    Modifier
                        .offset(pitch * col, pitch * row)
                        .size(s)
                        .semantics(mergeDescendants = true) { contentDescription = desc }
                        // Only a live seek control takes touches: a disabled clickable still swallows
                        // them, which would block the picker card behind the thumbnail.
                        .then(
                            if (canSeek) {
                                Modifier.clickable(role = Role.Button, interactionSource = null, indication = null) {
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    onSeek?.invoke((i.toFloat() / STEPS * state.durationMs).toLong())
                                }
                            } else Modifier,
                        )
                        .drawBehind { drawSynthCap(t, i, fill, led, chase.flash.value) },
                )
                if (!grid) {
                    Text(
                        "${i + 1}", style = numberStyle, textAlign = TextAlign.Center, maxLines = 1,
                        modifier = Modifier.offset(pitch * col, s * 1.1f).width(s).clearAndSetSemantics { },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Dot-matrix display

/** Words shown on the display (from resources in the app, from the context in widgets). */
class SynthWords(
    val noPattern: String,
    val startSong: String,
    val loading: String,
    val wait: String,
    val nextPattern: String,
    val play: String,
    val stop: String,
)

@Composable
fun synthWords() = SynthWords(
    stringResource(R.string.synth_no_pattern),
    stringResource(R.string.synth_start_song),
    stringResource(R.string.synth_loading),
    stringResource(R.string.synth_wait),
    stringResource(R.string.synth_next_pattern),
    stringResource(R.string.synth_play),
    stringResource(R.string.synth_stop),
)

/** The display's text: header, title, artist and the time line. */
class SynthLines(
    val topLeft: String,
    val topRight: String,
    val title: String,
    val artist: String,
    val bottomLeft: String,
    val bottomRight: String,
    /** STOP (paused) and WAIT (buffering) blink. */
    val bottomBlinks: Boolean,
)

private fun mmss(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

fun synthLines(
    w: SynthWords,
    status: PlaybackStatus,
    title: String,
    artist: String,
    trackKey: String?,
    positionMs: Long,
    durationMs: Long,
    nextPattern: Boolean = false,
): SynthLines {
    val ptn = "PTN %02d  BPM 120".format(synthPatternIndex(trackKey) + 1)
    return when (status) {
        PlaybackStatus.Idle, PlaybackStatus.PermissionMissing ->
            SynthLines("PTN --  BPM ---", "STEP --/16", w.noPattern, w.startSong, "--:-- / --:--", w.stop, bottomBlinks = false)
        PlaybackStatus.Buffering ->
            SynthLines(ptn, "STEP 01/16", w.loading, artist, "00:00 / " + mmss(durationMs), w.wait, bottomBlinks = true)
        else -> {
            val step = if (durationMs > 0) (positionMs.toFloat() / durationMs * STEPS).toInt().coerceIn(0, STEPS - 1) + 1 else 1
            val playing = status == PlaybackStatus.Playing
            SynthLines(
                ptn, "STEP %02d/16".format(step),
                if (nextPattern) w.nextPattern else title,
                if (nextPattern) title else artist,
                mmss(positionMs) + " / " + mmss(durationMs),
                if (playing) w.play else w.stop,
                bottomBlinks = !playing,
            )
        }
    }
}

/** The display at the full DrawScope size: frame, LCD glass, dot-matrix text. Shared with widgets. */
fun DrawScope.drawSynthDisplay(t: SynthTokens, l: SynthLines, blinkOn: Boolean = true) {
    val corner = min(size.height * 0.1f, 10.dp.toPx())
    drawRoundRect(t.displayFrame, size = size, cornerRadius = CornerRadius(corner))
    val fr = max(3.dp.toPx(), size.minDimension * 0.03f)
    val glass = Rect(fr, fr, size.width - fr, size.height - fr)
    drawRoundRect(Brush.verticalGradient(t.display, startY = glass.top, endY = glass.bottom), glass.topLeft, glass.size, CornerRadius(corner * 0.6f))
    drawRect(
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.2f), Color.Transparent), startY = glass.top, endY = glass.top + glass.height * 0.16f),
        glass.topLeft, Size(glass.width, glass.height * 0.16f),
    )
    val inner = Rect(glass.left + glass.width * 0.045f, glass.top + glass.height * 0.11f, glass.right - glass.width * 0.045f, glass.bottom - glass.height * 0.11f)
    // Three small lines and a title 1.7x their size; the small text fits at least 27 cells across.
    val p = min(inner.height / (7f * 4.7f + 3f * 2.2f), inner.width / (6f * 27f))
    val pt = p * 1.7f
    val gap = (inner.height - 7f * (3 * p + pt)) / 3f
    val ink = t.displayInk
    val glow = t.displayGlow
    fun text(s: String, x: Float, y: Float, px: Float) = drawPixelText(s, Offset(x, y), px, ink, glow = glow, dotFrac = 0.8f, round = true)
    fun right(s: String, y: Float, px: Float) = text(s, inner.right - pixelTextWidth(s, px), y, px)
    var y = inner.top
    text(l.topLeft, inner.left, y, p)
    right(l.topRight, y, p)
    y += 7 * p + gap
    text(pixelEllipsize(l.title, pt, inner.width), inner.left, y, pt)
    y += 7 * pt + gap
    if (l.artist.isNotBlank()) text(pixelEllipsize(l.artist, p, inner.width), inner.left, y, p)
    y = inner.bottom - 7 * p
    text(l.bottomLeft, inner.left, y, p)
    if (!l.bottomBlinks || blinkOn) right(l.bottomRight, y, p)
    // Gloss over the top half of the glass.
    drawRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = if (t.isDark) 0.05f else 0.12f), Color.Transparent), startY = glass.top, endY = glass.center.y),
        glass.topLeft, Size(glass.width, glass.height / 2),
    )
}

@Composable
private fun SynthDisplay(state: PlayerUiState, chase: SynthChase, modifier: Modifier = Modifier) {
    val t = synthTokens()
    val words = synthWords()
    val lines = synthLines(words, state.status, state.title, state.artist, state.trackKey, state.positionMs, state.durationMs, chase.nextPattern)
    val desc = if (state.isIdle) words.noPattern else listOf(state.title, state.artist).filter { it.isNotBlank() }.joinToString(", ")
    Canvas(
        modifier.semantics {
            contentDescription = desc
            liveRegion = LiveRegionMode.Polite
        },
    ) { drawSynthDisplay(t, lines, chase.blink) }
}

// ---------------------------------------------------------------------------------------------
// Knobs (decorative), transport, sticker, panel

private fun knobNames(n: Int): List<String> = when {
    n >= 6 -> listOf("TEMPO", "SWING", "ACCENT", "TONE", "DECAY", "LEVEL")
    n == 5 -> listOf("TEMPO", "SWING", "ACCENT", "TONE", "LEVEL")
    n == 4 -> listOf("TEMPO", "ACCENT", "TONE", "LEVEL")
    else -> listOf("TEMPO", "ACCENT", "LEVEL")
}

/** Engraved label in the narrow face. */
private fun DrawScope.drawNarrow(text: String, x: Float, y: Float, sizePx: Float, color: Color, center: Boolean = true, tracking: Float = 0.14f) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = sizePx
        typeface = NarrowBold
        letterSpacing = tracking
        textAlign = if (center) android.graphics.Paint.Align.CENTER else android.graphics.Paint.Align.LEFT
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

/** [count] knobs in a row with labels. Angles are seeded by the track; LEVEL follows [level]. */
fun DrawScope.drawSynthKnobs(t: SynthTokens, count: Int, seed: Float, level: Float) {
    val names = knobNames(count)
    val n = names.size
    val cell = size.width / n
    val labelH = min(size.height * 0.2f, 14.dp.toPx())
    val d = min(cell * 0.6f, size.height - labelH * 2.4f)
    for ((i, name) in names.withIndex()) {
        // Knob and label are centred together in the rect.
        val top = (size.height - (d * 1.2f + labelH * 1.6f)) / 2 + d * 0.1f
        val c = Offset(cell * (i + 0.5f), top + d / 2)
        val frac = if (name == "LEVEL") 0.05f + 0.85f * level.coerceIn(0f, 1f) else (seed * (i + 1) * 0.37f + i * 0.21f) % 1f
        val angle = -135f + 270f * frac
        for (k in 0..10) {
            rotate(-135f + 27f * k, c) {
                drawLine(t.labels.copy(alpha = 0.45f), Offset(c.x, c.y - d * 0.58f), Offset(c.x, c.y - d * 0.66f), max(1f, d * 0.025f))
            }
        }
        drawCircle(Color.Black.copy(alpha = 0.3f), d / 2, c + Offset(0f, d * 0.07f))
        drawCircle(Brush.radialGradient(listOf(lerp(t.knobCap, Color.White, 0.22f), t.knobCap), center = c - Offset(d * 0.15f, d * 0.2f), radius = d * 0.75f), d / 2, c)
        drawCircle(Color.Black.copy(alpha = 0.25f), d / 2, c, style = Stroke(max(1f, d * 0.02f)))
        val pc = when (name) {
            "LEVEL" -> t.levelPointer
            "ACCENT" -> t.accentPointer
            else -> t.knobPointer
        }
        rotate(angle, c) {
            drawLine(pc, Offset(c.x, c.y - d * 0.1f), Offset(c.x, c.y - d * 0.4f), d * 0.09f, StrokeCap.Round)
        }
        drawNarrow(name, c.x, c.y + d * 0.6f + labelH * 1.25f, labelH * 0.8f, t.labels)
    }
}

@Composable
private fun SynthKnobs(state: PlayerUiState, audio: PseudoAudio, count: Int, modifier: Modifier = Modifier) {
    val t = synthTokens()
    val seed = PseudoSignal.seedFor(state.trackKey)
    Canvas(modifier.clearAndSetSemantics { }) { drawSynthKnobs(t, count, seed, audio.energy.value) }
}

/** A transport cap at the full DrawScope size: [down] 0..1 press, optional LED lit on top. */
fun DrawScope.drawSynthKey(t: SynthTokens, face: Color, icon: String, down: Float, led: Boolean?, alpha: Float = 1f) {
    val r = CornerRadius(min(size.height * 0.2f, 12.dp.toPx()))
    val lip = size.height * 0.1f
    val dy = lip * 0.7f * down
    val faceH = size.height - lip
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.22f), Offset(0f, lip + 2.dp.toPx()), Size(size.width, faceH), r)
    drawRoundRect(lerp(face, Color.Black, 0.32f), Offset(0f, lip), Size(size.width, faceH), r)
    drawRoundRect(face.copy(alpha = alpha), Offset(0f, dy), Size(size.width, faceH), r)
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.Transparent), startY = dy, endY = dy + faceH * 0.5f),
        Offset(0f, dy), Size(size.width, faceH), r,
    )
    val s = min(faceH * 0.46f, size.width * 0.4f)
    drawIcon(icon, Offset((size.width - s) / 2, dy + (faceH - s) / 2), s, t.capInk.copy(alpha = alpha))
    if (led != null) {
        val c = Offset(size.width / 2, dy + faceH * 0.16f)
        val d = max(5.dp.toPx(), faceH * 0.1f)
        if (led) drawCircle(Color.White.copy(alpha = 0.45f), d, c)
        drawCircle(if (led) t.ledOn else t.ledOff, d / 2, c)
    }
}

@Composable
private fun SynthKey(
    face: Color,
    label: String,
    icon: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    led: Boolean? = null,
    enabled: Boolean = true,
    latched: Boolean = false,
) {
    val t = synthTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed || latched) 1f else 0f, tween(90), label = "key")
    val view = LocalView.current
    Column(
        modifier
            .semantics { contentDescription = description; if (latched) stateDescription = "On" }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.fillMaxWidth().weight(1f)) { drawSynthKey(t, face, icon, down, led, alpha = if (enabled) 1f else 0.5f) }
        Text(
            label,
            style = TextStyle(fontFamily = SynthLabelFont, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 0.14.em),
            color = t.labels,
            maxLines = 1,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** PREV (cream), START / STOP (teal, 44% of the row, LED lit while playing), NEXT (cream). */
@Composable
private fun SynthTransport(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier) {
    val t = synthTokens()
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    BoxWithConstraints(modifier) {
        val gap = maxWidth * 0.04f
        val big = maxWidth * 0.44f
        val side = (maxWidth - big - gap * 2) / 2
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            SynthKey(
                t.caps[3], stringResource(R.string.synth_prev), IconPaths.SKIP_PREVIOUS, stringResource(R.string.cd_previous),
                actions.onPrevious, Modifier.width(side).fillMaxHeight(), enabled = state.canPrevious,
            )
            SynthKey(
                t.caps[0], stringResource(R.string.synth_start_stop), if (playing) IconPaths.PAUSE else IconPaths.PLAY,
                stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
                if (playing) actions.onPause else actions.onPlay,
                Modifier.width(big).fillMaxHeight(), led = state.status == PlaybackStatus.Playing,
            )
            SynthKey(
                t.caps[3], stringResource(R.string.synth_next), IconPaths.SKIP_NEXT, stringResource(R.string.cd_next),
                actions.onNext, Modifier.width(side).fillMaxHeight(), enabled = state.canNext,
            )
        }
    }
}

/** Album art (unaltered) as a sticker: white border, slightly crooked. Tap: full art. */
@Composable
private fun SynthSticker(state: PlayerUiState, modifier: Modifier = Modifier) {
    val t = synthTokens()
    val openArt = rememberArtSheet(state)
    val rotation = (PseudoSignal.seedFor(state.trackKey) * 7.3f) % 8f - 4f
    BoxWithConstraints(modifier.rotate(rotation)) {
        val border = (maxWidth * 0.06f).coerceIn(3.dp, 6.dp)
        Box(
            Modifier.fillMaxSize().shadow(6.dp, RoundedCornerShape(2.dp)).background(Color.White, RoundedCornerShape(2.dp))
                .clickable(enabled = state.art != null, onClick = openArt)
                .padding(border),
        ) {
            val art = state.art
            if (art != null) {
                Image(art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Box(Modifier.fillMaxSize().background(t.capsDim[3]))
            }
        }
    }
}

/** The panel behind the parts: gradient face, bottom lip, optional engraved machine name. */
private fun Modifier.synthPanel(t: SynthTokens, corner: Dp, name: Boolean = false, lip: Boolean = true) = drawBehind {
    val r = CornerRadius(corner.toPx())
    val l = if (lip) 6.dp.toPx() else 0f
    val faceH = size.height - l
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.55f else 0.16f), Offset(0f, l + 5.dp.toPx()), Size(size.width, faceH), r)
    if (lip) drawRoundRect(t.lip, Offset(0f, l), Size(size.width, faceH), r)
    drawRoundRect(Brush.verticalGradient(t.panel, startY = 0f, endY = faceH), size = Size(size.width, faceH), cornerRadius = r)
    drawRoundRect(Color.White.copy(alpha = if (t.isDark) 0.06f else 0.7f), Offset(1f, 1f), Size(size.width - 2f, faceH - 2f), r, style = Stroke(1.dp.toPx()))
    if (name) drawNarrow("RP-16 STEP MACHINE", size.width / 2, faceH - 9.dp.toPx(), 10.dp.toPx(), t.labels.copy(alpha = 0.8f), tracking = 0.3f)
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 17.2). Board y is measured below the top bar (design y - 96).

private class SynthScreen(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val audio: PseudoAudio,
    val chase: SynthChase,
    val animate: Boolean,
) {
    val idle get() = state.isIdle
    val noAccess get() = state.status == PlaybackStatus.PermissionMissing

    /** The idle CTAs or the access card, at [top] or pinned [bottom] above the board edge. */
    @Composable
    fun Status(board: BoardScope, x: Float, w: Float, top: Float? = null, bottom: Float = 20f) = with(board) {
        val m = if (top != null) Modifier.area(x, top, w) else Modifier.align(Alignment.BottomStart).area(x, 0f, w).padding(bottom = u(bottom))
        if (noAccess) AccessCard(stringResource(R.string.synth_access_body), actions, m) else IdleControls(actions, m)
    }

    @Composable
    fun Panel(board: BoardScope, x: Float, y: Float, w: Float, h: Float) = with(board) {
        Box(Modifier.areaSized(x, y, w, h).synthPanel(synthTokens(), u(22f), name = !idle))
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                if (!idle) {
                    Panel(this, 16f, 4f, 433f, 615f)
                    SynthDisplay(state, chase, Modifier.areaSized(32f, 20f, 401f, 150f))
                    SynthSticker(state, Modifier.slot(34f, 200f, 84f, 84f))
                    SynthSteps(state, chase, grid = true, animate, Modifier.slot(139f, 186f, 290f, 290f), actions.onSeek)
                    SynthTransport(state, actions, Modifier.areaSized(42f, 504f, 381f, 64f))
                } else {
                    Panel(this, 16f, 4f, 433f, 420f)
                    SynthDisplay(state, chase, Modifier.areaSized(32f, 20f, 401f, 150f))
                    SynthSteps(state, chase, grid = true, animate, Modifier.slot(122f, 190f, 220f, 220f))
                    Status(this, 16f, 433f)
                }
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                Panel(this, 32f, 8f, 666f, 840f)
                SynthDisplay(state, chase, Modifier.areaSized(56f, 32f, 440f, 170f))
                if (!idle) SynthSticker(state, Modifier.slot(528f, 36f, 132f, 132f))
                SynthKnobs(state, audio, 6, Modifier.areaSized(56f, 226f, 618f, 110f))
                if (noAccess) {
                    SynthSteps(state, chase, grid = true, animate, Modifier.slot(235f, 360f, 260f, 260f))
                } else {
                    SynthSteps(state, chase, grid = true, animate, Modifier.slot(185f, 360f, 360f, 360f), actions.onSeek)
                }
                if (!idle) SynthTransport(state, actions, Modifier.areaSized(105f, 740f, 520f, 72f))
                else Status(this, 105f, 520f, bottom = 40f)
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                Panel(this, 24f, 8f, 920f, 602f)
                if (!idle) SynthSticker(state, Modifier.slot(52f, 36f, 184f, 184f))
                SynthDisplay(state, chase, Modifier.areaSized(280f, 32f, 640f, 190f))
                if (!noAccess) SynthKnobs(state, audio, 4, Modifier.areaSized(280f, 246f, 400f, 110f))
                SynthSteps(state, chase, grid = false, animate, Modifier.slot(48f, 444f, 872f, 872f * SYNTH_ROW_ASPECT), actions.onSeek)
                when {
                    !idle -> SynthTransport(state, actions, Modifier.areaSized(712f, 250f, 208f, 72f))
                    noAccess -> Status(this, 280f, 640f, top = 236f)
                    else -> Status(this, 700f, 220f, top = 236f)
                }
            }
        }
    }

    @Composable
    fun Tabletop(hinge: HingeBand?) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
            val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
            ArtBoard(968f, 353f, Modifier.height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                Box(Modifier.areaSized(24f, 16f, 920f, 317f).synthPanel(synthTokens(), u(22f)))
                if (!idle) SynthSticker(state, Modifier.slot(52f, 48f, 148f, 148f))
                SynthDisplay(state, chase, Modifier.areaSized(244f, 40f, 676f, 170f))
                SynthKnobs(state, audio, 6, Modifier.areaSized(244f, 224f, 676f, 100f))
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                Panel(this, 24f, 12f, 920f, 317f)
                SynthSteps(state, chase, grid = false, animate, Modifier.slot(48f, 39f, 872f, 872f * SYNTH_ROW_ASPECT), actions.onSeek)
                if (!idle) SynthTransport(state, actions, Modifier.areaSized(254f, 143f, 460f, 92f))
                else Status(this, 254f, 460f, top = 120f)
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                Panel(this, 16f, 4f, 703f, 349f)
                SynthDisplay(state, chase, Modifier.areaSized(32f, 20f, 340f, 170f))
                if (!idle) {
                    SynthTransport(state, actions, Modifier.areaSized(390f, 20f, 313f, 64f))
                    SynthKnobs(state, audio, 4, Modifier.areaSized(390f, 118f, 313f, 72f))
                    SynthSticker(state, Modifier.slot(641f, 288f, 46f, 46f))
                } else {
                    Status(this, 390f, 313f, top = 14f)
                }
                SynthSteps(state, chase, grid = false, animate, Modifier.slot(32f, 220f, 671f, 671f * SYNTH_ROW_ASPECT), actions.onSeek.takeUnless { idle })
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                Panel(this, 12f, 24f, 316f, 512f)
                SynthDisplay(state, chase, Modifier.areaSized(28f, 40f, 220f, 124f))
                if (!idle) SynthSticker(state, Modifier.slot(260f, 58f, 44f, 44f))
                if (noAccess) {
                    SynthSteps(state, chase, grid = true, animate, Modifier.slot(100f, 184f, 140f, 140f))
                } else {
                    SynthSteps(state, chase, grid = true, animate, Modifier.slot(50f, 184f, 240f, 240f), actions.onSeek)
                }
                if (!idle) SynthTransport(state, actions, Modifier.areaSized(28f, 446f, 284f, 56f))
                else Status(this, 28f, 284f, bottom = 30f)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Frozen frames for widgets

/** A frozen chase step for widgets and share cards (seeded so each song differs). */
fun synthStillStep(trackKey: String?): Int = (PseudoSignal.seedFor(trackKey) * 3.7f).toInt().mod(STEPS)

/** The 16 caps as a row or grid in the current DrawScope, frozen. */
fun DrawScope.drawSynthStepsStill(t: SynthTokens, grid: Boolean, progress: Float, status: PlaybackStatus, trackKey: String?) {
    val s = if (grid) size.width / 4.48f else size.width / 18.7f
    val pitch = s * if (grid) 1.16f else 1.18f
    val pattern = synthPattern(trackKey)
    val chase = if (status == PlaybackStatus.Playing) synthStillStep(trackKey) else -1
    val filling = status == PlaybackStatus.Playing || status == PlaybackStatus.Paused
    val oy = if (grid) 0f else (size.height - s) / 2
    for (i in 0 until STEPS) {
        val col = if (grid) i % 4 else i
        val row = if (grid) i / 4 else 0
        val o = Offset(pitch * col, oy + pitch * row)
        translate(o.x, o.y) {
            withCapSize(s) { drawSynthCap(t, i, if (filling) stepFill(progress, i) else 0f, stepLed(i, status, pattern, chase, true)) }
        }
    }
}

/** Runs [block] with the DrawScope size set to an [s] x [s] square at the current origin. */
private inline fun DrawScope.withCapSize(s: Float, block: DrawScope.() -> Unit) {
    val old = drawContext.size
    drawContext.size = Size(s, s)
    try { block() } finally { drawContext.size = old }
}

/** Knobs frozen at the song's seeded angles, LEVEL at [level]. */
fun DrawScope.drawSynthKnobsStill(t: SynthTokens, count: Int, trackKey: String?, level: Float) =
    drawSynthKnobs(t, count, PseudoSignal.seedFor(trackKey), level)

/** The panel background for widgets. */
fun DrawScope.drawSynthPanel(t: SynthTokens) {
    drawRect(Brush.verticalGradient(t.panel))
    drawRect(Color.White.copy(alpha = if (t.isDark) 0.05f else 0.6f), Offset(1.5f, 1.5f), Size(size.width - 3f, size.height - 3f), style = Stroke(1.dp.toPx()))
}
