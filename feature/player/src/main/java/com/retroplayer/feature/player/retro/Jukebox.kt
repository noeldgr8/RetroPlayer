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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.retroplayer.core.theme.JukeboxTokens
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Jukebox (DESIGN.md 17.4): an original 1950s-style arched cabinet. Three neon arcs drift
 * through their colours over the song, bubble tubes rise with the engine's energy, and the dome
 * holds a spinning record with the album art as its label. Next / previous swaps the record.
 */

private const val JUKE_RPM = 33f
private const val SWAP_MS = 900
private const val SWAP_REDUCED_MS = 200
private const val NEON_DIM_MS = 600
private const val BUFFER_RATE = 0.1f

private val CoastEasing = CubicBezierEasing(0.2f, 0.6f, 0.4f, 1f)

/** Stands in for Pacifico ("Now Playing") and Courier Prime 700 (title cards); device fonts only. */
private val ScriptFont: FontFamily = FontFamily.Cursive
private val TypewriterFont: FontFamily = FontFamily.Monospace
private val ScriptFace = android.graphics.Typeface.create("cursive", android.graphics.Typeface.BOLD)
private val TypeFace = android.graphics.Typeface.create(android.graphics.Typeface.MONOSPACE, android.graphics.Typeface.BOLD)

internal object JukeboxRenderer : ThemeRenderer {
    override val heroAspect = 190f / 300f
    override val shareStory = HeroSlot(120f, 120f, 300f, 300f * 620f / 400f)
    override val sharePost = HeroSlot(16f, 170f, 312f)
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
        val m = rememberJukeMotion(state, audio, motion.animate)
        val s = JukeScreen(state, actions, m, motion.animate)
        when (layout) {
            PlayerLayout.InnerPortrait -> s.Portrait()
            PlayerLayout.InnerLandscape -> s.Landscape()
            PlayerLayout.Tabletop -> s.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> s.CoverLandscape()
            PlayerLayout.Minimal -> s.Split()
            else -> s.Cover()
        }
    }

    /** The dome (picker, post card); the cabinet without buttons in taller slots (story card). */
    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleJukeState)
        val audio = rememberPseudoAudio(s.trackKey, s.status, motion.animate)
        val m = rememberJukeMotion(s, audio, motion.animate)
        BoxWithConstraints(modifier.width(width).height(width * heroAspect)) {
            if (maxHeight > maxWidth) {
                JukeCabinet(s, null, m, motion.animate, Modifier.fillMaxSize(), buttons = false)
            } else {
                JukeDome(s, m, motion.animate, Modifier.fillMaxSize())
            }
        }
    }
}

private val SampleJukeState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 70_000, durationMs = 190_000, trackKey = "jukebox-sample",
)

@Composable
private fun jukeTokens(): JukeboxTokens = LocalRetroStyle.current.tokens as JukeboxTokens

/** Arc [i]'s neon colour: each arc drifts once through the three colours over the track, a third apart. */
fun neonAt(t: JukeboxTokens, i: Int, progress: Float): Color {
    val phase = ((progress + i / 3f) % 1f + 1f) % 1f * 3f
    val k = floor(phase).toInt() % 3
    return lerp(t.neon[k], t.neon[(k + 1) % 3], phase - floor(phase))
}

// ---------------------------------------------------------------------------------------------
// Motion: record spin, bubbles, neon, record change

@Stable
class JukeMotion {
    var recordAngle by mutableFloatStateOf(0f)
    /** Accumulates energy x seconds, so bubbles slow and stop on pause. */
    var bubblePhase by mutableFloatStateOf(0f)
    /** Record change 0..1 (1 = settled). */
    var swap by mutableFloatStateOf(1f)
    var reduced by mutableStateOf(false)
    /** Label art before / after the change. */
    var oldArt by mutableStateOf<ImageBitmap?>(null)
    /** Neon brightness 0 (dim) .. 1 (lit), 600 ms transitions. */
    var lit by mutableFloatStateOf(0f)
    var energy by mutableFloatStateOf(0f)
}

@Composable
fun rememberJukeMotion(state: PlayerUiState, audio: PseudoAudio, animate: Boolean): JukeMotion {
    val m = remember { JukeMotion() }
    m.reduced = !animate
    val lit by animateFloatAsState(
        if (state.status == PlaybackStatus.Playing) 1f else 0f,
        tween(if (animate) NEON_DIM_MS else 0), label = "neon",
    )
    m.lit = lit
    val speed = remember { Animatable(0f) }
    val base = when (state.status) {
        PlaybackStatus.Playing -> 1f
        PlaybackStatus.Buffering -> BUFFER_RATE
        else -> 0f
    }
    LaunchedEffect(base, animate) {
        if (!animate) {
            speed.snapTo(0f)
            return@LaunchedEffect
        }
        val rising = base > speed.value
        speed.animateTo(base, tween(if (rising) 400 else NEON_DIM_MS, easing = CoastEasing))
    }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    val lastArt = remember { ArtHolder(state.art) }
    val swap = remember { Animatable(1f) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (state.isIdle) return@LaunchedEffect
        m.oldArt = lastArt.art
        swap.snapTo(0f)
        swap.animateTo(1f, tween(if (animate) SWAP_MS else SWAP_REDUCED_MS, easing = LinearEasing)) { m.swap = value }
        m.swap = 1f
    }
    if (m.swap >= 1f) lastArt.art = state.art
    val energy by rememberUpdatedState(audio.energy.value)
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                if (last >= 0) {
                    val dt = (now - last) / 1_000_000_000f
                    m.recordAngle = (m.recordAngle + dt * speed.value * JUKE_RPM / 60f * 360f) % 360f
                    m.bubblePhase += dt * energy
                    m.energy = energy
                }
                last = now
            }
        }
    }
    return m
}

// ---------------------------------------------------------------------------------------------
// Cabinet shell: arch, chrome trim, neon arcs, bubble tubes

fun jukeShellPath(size: Size, arch: Boolean, corner: Float): Path = Path().apply {
    val w = size.width
    val h = size.height
    if (!arch) {
        addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(Offset.Zero, size), CornerRadius(corner)))
        return@apply
    }
    val r = min(w / 2, h)
    moveTo(0f, r)
    arcTo(Rect(w / 2 - r, 0f, w / 2 + r, 2 * r), 180f, 180f, false)
    lineTo(w, h - corner)
    quadraticTo(w, h, w - corner, h)
    lineTo(corner, h)
    quadraticTo(0f, h, 0f, h - corner)
    close()
}

/**
 * The cabinet at the full DrawScope size. [k] is px per base unit (cabinet base is 400 wide);
 * [arcsBottom] (px) is where the neon arcs' legs end; [tubes] are bubble-tube rects in px.
 */
fun DrawScope.drawJukeShell(
    t: JukeboxTokens,
    arch: Boolean,
    k: Float,
    progress: Float,
    lit: Float,
    arcsBottom: Float? = null,
    tubes: List<Rect> = emptyList(),
    bubblePhase: Float = 0f,
    bubbles: Boolean = false,
) {
    val corner = 18f * k
    val path = jukeShellPath(size, arch, corner)
    translate(0f, 6f * k) { drawPath(path, Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.18f)) }
    drawPath(path, Brush.verticalGradient(t.cabinet))
    drawPath(path, Brush.horizontalGradient(t.chrome), style = Stroke(5f * k))
    // Inner trim line.
    val inset = 9f * k
    val inner = jukeShellPath(Size(size.width - 2 * inset, size.height - 2 * inset), arch, corner * 0.6f)
    translate(inset, inset) { drawPath(inner, t.trim, style = Stroke(1.5f * k)) }
    // Neon arcs (inset 14 / 26 / 38, 5 dp tubes).
    if (arcsBottom != null && arch) {
        val r0 = min(size.width / 2, size.height)
        for (i in 0..2) {
            val ins = (14f + 12f * i) * k
            val r = r0 - ins
            val c = Offset(size.width / 2, r0)
            val arc = Path().apply {
                moveTo(c.x - r, max(arcsBottom, r0))
                lineTo(c.x - r, r0)
                arcTo(Rect(c, r), 180f, 180f, false)
                lineTo(c.x + r, max(arcsBottom, r0))
            }
            drawNeon(t, arc, neonAt(t, i, progress), lit, 5f * k, k)
        }
    }
    val liquid = neonAt(t, 0, progress)
    for (tube in tubes) drawBubbleTube(t, tube, liquid, lit, bubblePhase, bubbles, k)
}

/** A neon tube: glow (when lit), coloured core and a white-hot centre line. */
fun DrawScope.drawNeon(t: JukeboxTokens, path: Path, color: Color, lit: Float, tube: Float, k: Float) {
    val glow = t.neonGlow * k
    if (lit > 0f) {
        drawPath(path, color.copy(alpha = 0.16f * lit), style = Stroke(tube + glow * 1.4f, cap = StrokeCap.Round))
        drawPath(path, color.copy(alpha = 0.3f * lit), style = Stroke(tube + glow * 0.55f, cap = StrokeCap.Round))
    }
    val a = t.neonPausedOpacity + (1f - t.neonPausedOpacity) * lit
    drawPath(path, color.copy(alpha = a), style = Stroke(tube, cap = StrokeCap.Round))
    drawPath(path, Color.White.copy(alpha = 0.55f * lit + 0.1f), style = Stroke(tube * 0.3f, cap = StrokeCap.Round))
}

/** A bubble tube: chrome caps, glass with liquid in the current neon colour, rising bubbles. */
fun DrawScope.drawBubbleTube(t: JukeboxTokens, rect: Rect, liquid: Color, lit: Float, phase: Float, bubbles: Boolean, k: Float) {
    val cap = min(rect.height * 0.07f, 22f * k)
    val glass = Rect(rect.left, rect.top + cap, rect.right, rect.bottom - cap)
    val r = CornerRadius(rect.width / 2)
    if (lit > 0f) drawRoundRect(liquid.copy(alpha = 0.18f * lit), glass.topLeft - Offset(4f * k, 4f * k), Size(glass.width + 8f * k, glass.height + 8f * k), r)
    drawRoundRect(t.tubeGlass, glass.topLeft, glass.size, r)
    val a = 0.45f + 0.4f * lit
    drawRoundRect(
        Brush.verticalGradient(listOf(liquid.copy(alpha = a * 0.7f), liquid.copy(alpha = a)), startY = glass.top, endY = glass.bottom),
        glass.topLeft, glass.size, r,
    )
    if (bubbles) {
        clipPath(roundRectPath(glass, r.x)) {
            for (i in 0 until 8) {
                val speed = (40f + 30f * ((i * 0.37f) % 1f)) * k
                val span = glass.height + 10f * k
                val y = glass.bottom + 5f * k - ((phase * speed + i * span / 8f) % span)
                val x = glass.center.x + sin(phase * 2.2f + i * 1.7f) * glass.width * 0.16f
                val br = glass.width * (0.1f + 0.05f * (i % 3))
                drawCircle(Color.White.copy(alpha = 0.22f), br, Offset(x, y))
                drawCircle(Color.White.copy(alpha = 0.6f), br, Offset(x, y), style = Stroke(max(1f, 0.8f * k)))
            }
        }
    }
    drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(glass.left + glass.width * 0.18f, glass.top + 4f * k), Size(glass.width * 0.14f, glass.height - 8f * k), CornerRadius(glass.width * 0.07f))
    for (y0 in listOf(rect.top, rect.bottom - cap)) {
        drawRoundRect(Brush.horizontalGradient(t.chrome, startX = rect.left, endX = rect.right), Offset(rect.left - 2f * k, y0), Size(rect.width + 4f * k, cap), CornerRadius(3f * k))
    }
}

/** Shell spec in a layout's design units: the shell's own size, arcs' leg end, tube rects (shell-relative). */
private class ShellSpec(val w: Float, val h: Float, val arch: Boolean = true, val arcsBottom: Float? = 0f, val tubes: List<Rect> = emptyList())

@Composable
private fun JukeShell(spec: ShellSpec, state: PlayerUiState, m: JukeMotion, animate: Boolean, modifier: Modifier) {
    val t = jukeTokens()
    val progress = state.progress
    val bubbles = animate && !state.isIdle
    Canvas(modifier.clearAndSetSemantics { }) {
        val kx = size.width / spec.w
        val ky = size.height / spec.h
        val k = min(kx, ky)
        drawJukeShell(
            t, spec.arch, k, progress, m.lit,
            arcsBottom = spec.arcsBottom?.let { it * ky },
            tubes = spec.tubes.map { Rect(it.left * kx, it.top * ky, it.right * kx, it.bottom * ky) },
            bubblePhase = m.bubblePhase,
            bubbles = bubbles,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Dome (base 300 x 190): record on a platter, label art, selector arm, record stack

/**
 * The dome at the full DrawScope size. [swap] 0..1 drives the record change: a = s < .5 ? 2s :
 * 2(1 - s); record translate(120a, -34a) scale(1 - .4a); arm -150 + 40a deg; label swaps at .5.
 * With [reduced] the change is a cross-fade between [oldArt] and [art] and the arm stays still.
 */
fun DrawScope.drawJukeDome(
    t: JukeboxTokens,
    art: ImageBitmap?,
    oldArt: ImageBitmap?,
    angle: Float,
    swap: Float,
    reduced: Boolean,
    idle: Boolean,
    neon: Color,
    lit: Float,
    pickText: String,
) {
    val k = min(size.width / 300f, size.height / 190f)
    val o = Offset((size.width - 300f * k) / 2, (size.height - 190f * k) / 2)
    fun p(x: Float, y: Float) = Offset(o.x + x * k, o.y + y * k)
    translate(o.x, o.y) {
        val frame = jukeShellPath(Size(300f * k, 190f * k), true, 8f * k)
        drawPath(frame, Brush.horizontalGradient(t.chrome, startX = 0f, endX = 300f * k))
        val ins = 8f * k
        val interior = jukeShellPath(Size(300f * k - 2 * ins, 190f * k - 2 * ins), true, 5f * k)
        translate(ins, ins) {
            drawPath(interior, Brush.radialGradient(t.domeInterior, center = Offset(142f * k, 120f * k), radius = 170f * k))
        }
        translate(ins, ins) {
            clipPath(interior) {
                translate(-ins, -ins) {
                    if (lit > 0f) {
                        drawRect(
                            Brush.verticalGradient(listOf(Color.Transparent, neon.copy(alpha = 0.22f * lit)), startY = 100f * k, endY = 190f * k),
                            Offset(0f, 100f * k), Size(300f * k, 90f * k),
                        )
                    }
                    // Record stack (edge-on) at the right.
                    for (j in 0 until 8) {
                        val y = (98f + j * 9f) * k
                        drawOval(Color.Black.copy(alpha = 0.5f), Offset(222f * k, y + 1.5f * k), Size(62f * k, 8f * k))
                        drawOval(t.record, Offset(222f * k, y), Size(62f * k, 8f * k))
                        drawOval(Color.White.copy(alpha = 0.12f), Offset(222f * k, y), Size(62f * k, 8f * k), style = Stroke(0.8f * k))
                    }
                    drawRect(Brush.horizontalGradient(t.chrome), Offset(250f * k, 90f * k), Size(5f * k, 90f * k))
                    // Platter.
                    val c = Offset(125f * k, 115f * k)
                    drawCircle(Color.Black.copy(alpha = 0.45f), 80f * k, c + Offset(0f, 3f * k))
                    drawCircle(Brush.radialGradient(listOf(Color(0xFF6A6E74), Color(0xFF2A2C30)), center = c, radius = 80f * k), 79f * k, c)
                    if (!idle) {
                        val s = swap.coerceIn(0f, 1f)
                        val a = if (reduced || s >= 1f) 0f else if (s < 0.5f) 2 * s else 2 * (1 - s)
                        withTransform({
                            translate(120f * a * k, -34f * a * k)
                            scale(1f - 0.4f * a, 1f - 0.4f * a, c)
                        }) {
                            drawRecord(t, c, 75f * k, angle, if (reduced) art else if (s < 0.5f) oldArt else art, k, 1f)
                            if (reduced && s < 1f) drawRecordLabel(c, 27f * k, angle, oldArt, 1f - s)
                        }
                        // Selector arm from the pivot at the bottom right.
                        val armAngle = -150f + 40f * a
                        val pivot = p(262f, 172f) - o
                        rotate(armAngle, pivot) {
                            drawLine(Color.Black.copy(alpha = 0.4f), pivot + Offset(0f, 2f * k), pivot + Offset(96f * k, 2f * k), 5f * k, StrokeCap.Round)
                            drawLine(Brush.verticalGradient(t.chrome, startY = pivot.y - 3f * k, endY = pivot.y + 3f * k), pivot, pivot + Offset(96f * k, 0f), 4.5f * k, StrokeCap.Round)
                            drawRoundRect(Brush.verticalGradient(t.chrome), pivot + Offset(88f * k, -5f * k), Size(16f * k, 10f * k), CornerRadius(2f * k))
                        }
                        drawCircle(Brush.radialGradient(t.chrome, center = pivot - Offset(3f * k, 3f * k), radius = 14f * k), 10f * k, pivot)
                    } else {
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = neon.toArgb()
                            textSize = 28f * k
                            typeface = ScriptFace
                            textAlign = android.graphics.Paint.Align.CENTER
                            setShadowLayer(8f * k, 0f, 0f, neon.copy(alpha = 0.8f).toArgb())
                        }
                        drawContext.canvas.nativeCanvas.drawText(pickText, 125f * k, 124f * k, paint)
                    }
                }
            }
        }
        // Glass gloss.
        drawPath(
            interior.let { Path().apply { addPath(it, Offset(ins, ins)) } },
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent), start = Offset(0f, 0f), end = Offset(160f * k, 130f * k)),
        )
    }
}

private fun DrawScope.drawRecord(t: JukeboxTokens, c: Offset, r: Float, angle: Float, art: ImageBitmap?, k: Float, alpha: Float) {
    drawCircle(t.record.copy(alpha = alpha), r, c)
    var rr = r - 3f * k
    while (rr > r * 0.42f) {
        drawCircle(Color.White.copy(alpha = 0.045f * alpha), rr, c, style = Stroke(0.7f * k))
        rr -= 3.2f * k
    }
    // Fixed sheen (the light does not turn with the record).
    drawArc(Color.White.copy(alpha = 0.08f * alpha), -60f, 50f, true, c - Offset(r, r), Size(2 * r, 2 * r))
    drawArc(Color.White.copy(alpha = 0.05f * alpha), 120f, 50f, true, c - Offset(r, r), Size(2 * r, 2 * r))
    drawRecordLabel(c, 27f * k, angle, art, alpha)
    drawCircle(Color(0xFFD9D9D9), 2.4f * k, c)
}

private fun DrawScope.drawRecordLabel(c: Offset, r: Float, angle: Float, art: ImageBitmap?, alpha: Float) {
    rotate(angle, c) {
        clipPath(Path().apply { addOval(Rect(c, r)) }) {
            if (art != null) {
                drawImage(art, dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()), dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()), alpha = alpha)
            } else {
                drawCircle(Color(0xFFB3262E).copy(alpha = alpha), r, c)
                drawLine(Color.White.copy(alpha = 0.6f * alpha), c - Offset(r * 0.6f, 0f), c + Offset(r * 0.6f, 0f), r * 0.08f)
            }
        }
    }
}

@Composable
private fun JukeDome(state: PlayerUiState, m: JukeMotion, animate: Boolean, modifier: Modifier = Modifier) {
    val t = jukeTokens()
    val pick = stringResource(R.string.juke_pick_record)
    val desc = if (state.isIdle) pick else stringResource(R.string.juke_dome_desc, state.album.ifBlank { state.title })
    val openArt = rememberArtSheet(state)
    Canvas(
        modifier
            .semantics { contentDescription = desc }
            // No art (picker samples, idle): no click target, so taps reach whatever is behind.
            .then(if (state.art != null && !state.isIdle) Modifier.clickable(interactionSource = null, indication = null, onClick = openArt) else Modifier),
    ) {
        drawJukeDome(
            t, state.art, m.oldArt, m.recordAngle, m.swap, reduced = !animate, idle = state.isIdle,
            neon = neonAt(t, 0, state.progress), lit = m.lit, pickText = pick,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Now Playing strip, title cards, selector buttons, grille

private fun mmss(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
private fun JukeStrip(state: PlayerUiState, m: JukeMotion, modifier: Modifier = Modifier, onSeek: ((Long) -> Unit)? = null) {
    val t = jukeTokens()
    val neon = neonAt(t, 0, state.progress)
    val openArt = rememberArtSheet(state)
    val label = stringResource(
        when {
            state.isIdle -> R.string.juke_nothing_playing
            state.status == PlaybackStatus.Buffering || m.swap < 1f -> R.string.juke_changing
            state.status == PlaybackStatus.Paused -> R.string.juke_paused
            else -> R.string.juke_now_playing
        },
    )
    var drag by remember { mutableStateOf<Float?>(null) }
    val canSeek = onSeek != null && !state.isIdle && state.canSeek && state.durationMs > 0
    val view = LocalView.current
    BoxWithConstraints(
        modifier.drawBehind {
            val r = CornerRadius(min(size.height * 0.14f, 14.dp.toPx()))
            drawRoundRect(Color.Black.copy(alpha = 0.22f), Offset(0f, 3.dp.toPx()), size, r)
            drawRoundRect(Brush.horizontalGradient(t.chrome), size = size, cornerRadius = r)
            val ins = max(3.dp.toPx(), size.height * 0.04f)
            drawRoundRect(t.strip, Offset(ins, ins), Size(size.width - 2 * ins, size.height - 2 * ins), CornerRadius(r.x * 0.7f))
        },
    ) {
        val h = maxHeight
        // Type and art follow the strip height, capped by its width so long strips stay balanced.
        val k = minOf(maxHeight, maxWidth * 0.34f)
        val artMax = maxWidth * 0.24f
        val pad = h * 0.1f
        val railH = maxOf(h * 0.16f, 14.dp)
        Row(Modifier.fillMaxSize().padding(start = pad, end = pad, top = pad, bottom = railH + pad * 0.4f), verticalAlignment = Alignment.CenterVertically) {
            val art = state.art
            if (!state.isIdle) {
                Box(
                    Modifier.size(minOf(h - pad * 2 - railH, artMax)).clip(RoundedCornerShape(3.dp)).background(t.stripSub.copy(alpha = 0.15f))
                        .clickable(enabled = art != null, onClick = openArt),
                ) {
                    if (art != null) Image(art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                }
                Spacer(Modifier.width(pad))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                val playing = state.status == PlaybackStatus.Playing
                Text(
                    label,
                    style = TextStyle(
                        fontFamily = ScriptFont, fontWeight = FontWeight.Bold, fontSize = (k.value * 0.19f).coerceIn(14f, 30f).sp,
                        shadow = if (playing) Shadow(neon.copy(alpha = 0.8f), blurRadius = 10f) else null,
                    ),
                    color = lerp(lerp(neon, Color.Black, 0.32f), t.stripSub, if (playing) 0f else 0.35f),
                    maxLines = 1,
                )
                val title = if (state.isIdle) stringResource(R.string.retro_idle_body) else state.title.uppercase()
                Text(
                    title,
                    style = TextStyle(fontFamily = TypewriterFont, fontWeight = FontWeight.Bold, fontSize = (k.value * (if (state.isIdle) 0.11f else 0.145f)).coerceIn(11f, 24f).sp, letterSpacing = 0.02.em),
                    color = if (state.isIdle) t.stripSub else t.stripType,
                    maxLines = if (state.isIdle) 2 else 1, overflow = TextOverflow.Ellipsis,
                )
                if (!state.isIdle) {
                    Row {
                        Text(
                            state.artist, style = TextStyle(fontFamily = TypewriterFont, fontSize = (k.value * 0.11f).coerceIn(10f, 17f).sp),
                            color = t.stripSub, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Text(
                            mmss(((drag ?: state.progress) * state.durationMs).toLong()) + " / " + mmss(state.durationMs),
                            style = TextStyle(fontFamily = TypewriterFont, fontSize = (k.value * 0.11f).coerceIn(10f, 17f).sp),
                            color = t.stripSub, maxLines = 1, modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        }
        // Chrome progress rail with a neon fill and a chrome knob; a 48 dp touch strip over it.
        val shown = drag ?: state.progress
        val seekDesc = stringResource(R.string.juke_seek_desc)
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxOf(48.dp, railH)).offset(y = (maxOf(48.dp, railH) - railH) / 2 - pad * 0.3f)
                .then(
                    if (canSeek) {
                        Modifier
                            .semantics {
                                contentDescription = seekDesc
                                progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                                setProgress { v -> onSeek?.invoke((v.coerceIn(0f, 1f) * state.durationMs).toLong()); true }
                            }
                            .pointerInput(state.durationMs) {
                                detectTapGestures { pos ->
                                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                    onSeek?.invoke((railFraction(pos.x, size.width.toFloat(), pad.toPx()) * state.durationMs).toLong())
                                }
                            }
                            .pointerInput(state.durationMs) {
                                detectHorizontalDragGestures(
                                    onDragStart = { drag = railFraction(it.x, size.width.toFloat(), pad.toPx()) },
                                    onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                                    onDragCancel = { drag = null },
                                ) { change, _ ->
                                    change.consume()
                                    drag = railFraction(change.position.x, size.width.toFloat(), pad.toPx())
                                }
                            }
                    } else Modifier.clearAndSetSemantics { },
                ),
        ) {
            Canvas(Modifier.align(Alignment.Center).fillMaxWidth().height(railH).padding(horizontal = pad)) {
                drawJukeRail(t, if (state.isIdle) 0f else shown, neon, m.lit)
            }
        }
    }
}

private fun railFraction(x: Float, w: Float, pad: Float) = ((x - pad) / (w - 2 * pad)).coerceIn(0f, 1f)

/** The chrome rail: groove, neon fill to [progress], chrome knob. */
fun DrawScope.drawJukeRail(t: JukeboxTokens, progress: Float, neon: Color, lit: Float) {
    val h = size.height * 0.36f
    val y = (size.height - h) / 2
    val r = CornerRadius(h / 2)
    drawRoundRect(Brush.verticalGradient(t.chrome, startY = y, endY = y + h), Offset(0f, y), Size(size.width, h), r)
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(1f, y + 1f), Size(size.width - 2f, h - 2f), r)
    val fw = size.width * progress.coerceIn(0f, 1f)
    if (lit > 0f) drawRoundRect(neon.copy(alpha = 0.3f * lit), Offset(0f, y - h * 0.4f), Size(fw, h * 1.8f), r)
    drawRoundRect(neon, Offset(1f, y + 1f), Size(max(0f, fw - 2f), h - 2f), r)
    val kc = Offset(fw.coerceIn(size.height / 2, size.width - size.height / 2), size.height / 2)
    drawCircle(Color.Black.copy(alpha = 0.3f), size.height * 0.46f, kc + Offset(0f, 1.5f))
    drawCircle(Brush.radialGradient(t.chrome, center = kc - Offset(size.height * 0.12f, size.height * 0.15f), radius = size.height * 0.6f), size.height * 0.44f, kc)
}

/** Typewriter title cards: the current track first (neon ring), then the record crate. */
@Composable
private fun JukeCards(state: PlayerUiState, cols: Int, rows: Int, modifier: Modifier = Modifier) {
    val t = jukeTokens()
    val neon = neonAt(t, 0, state.progress)
    val entries = buildList {
        if (!state.isIdle) add(PlaylistRow(state.title, state.artist))
        addAll(state.playlist.filter { it.title != state.title || it.artist != state.artist })
    }.take(cols * rows)
    BoxWithConstraints(modifier.clearAndSetSemantics { }) {
        val gap = 8.dp
        val cw = (maxWidth - gap * (cols - 1)) / cols
        val ch = (maxHeight - gap * (rows - 1)) / rows
        for (i in 0 until cols * rows) {
            val col = i % cols
            val row = i / cols
            val e = entries.getOrNull(i)
            val code = "${'A' + i / 2}${i % 2 + 1}"
            val current = i == 0 && !state.isIdle
            Box(
                Modifier.offset((cw + gap) * col, (ch + gap) * row).size(cw, ch)
                    .then(if (current) Modifier.border(2.dp, neon, RoundedCornerShape(4.dp)) else Modifier)
                    .padding(if (current) 2.dp else 0.dp)
                    .drawBehind { drawJukeCard(t, code, e?.title.orEmpty(), e?.artist.orEmpty()) },
            )
        }
    }
}

/** One typewriter card at the full DrawScope size. Shared with widgets. */
fun DrawScope.drawJukeCard(t: JukeboxTokens, code: String, title: String, artist: String) {
    drawRoundRect(Color.Black.copy(alpha = 0.18f), Offset(0f, 1.5f), size, CornerRadius(3.dp.toPx()))
    drawRoundRect(t.strip, size = size, cornerRadius = CornerRadius(3.dp.toPx()))
    val rule = max(1.5f, size.height * 0.05f)
    drawRect(t.cardRule, Offset(0f, size.height * 0.1f), Size(size.width, rule))
    drawRect(t.cardRule, Offset(0f, size.height * 0.9f - rule), Size(size.width, rule))
    val pad = size.height * 0.16f
    val big = min(size.height * 0.27f, 15.dp.toPx())
    val small = min(size.height * 0.21f, 12.dp.toPx())
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = TypeFace
        textSize = big
        color = t.stripType.toArgb()
    }
    val codeW = paint.measureText("B2 ")
    drawContext.canvas.nativeCanvas.drawText(code, pad * 0.6f, size.height * 0.5f + big * 0.35f - (if (artist.isNotBlank()) small * 0.45f else 0f), paint)
    if (title.isNotBlank()) {
        val x = pad * 0.6f + codeW
        val maxW = size.width - x - pad * 0.5f
        drawContext.canvas.nativeCanvas.drawText(fitText(title.uppercase(), paint, maxW), x, size.height * 0.5f + big * 0.35f - (if (artist.isNotBlank()) small * 0.45f else 0f), paint)
        if (artist.isNotBlank()) {
            paint.textSize = small
            paint.typeface = android.graphics.Typeface.MONOSPACE
            paint.color = t.stripSub.toArgb()
            drawContext.canvas.nativeCanvas.drawText(fitText(artist, paint, maxW), x, size.height * 0.5f + big * 0.35f + small * 0.75f, paint)
        }
    }
}

/** A chunky chrome selector button at the full DrawScope size; [ring] latches it with a neon ring. */
fun DrawScope.drawChromeButton(t: JukeboxTokens, icon: String, down: Float, ring: Color?, alpha: Float = 1f) {
    val r = CornerRadius(size.height * 0.3f)
    val lip = size.height * 0.1f
    val faceH = size.height - lip
    val dy = lip * 0.7f * down
    drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(0f, lip + 2.dp.toPx()), Size(size.width, faceH), r)
    drawRoundRect(lerp(t.chrome.last(), Color.Black, 0.35f), Offset(0f, lip), Size(size.width, faceH), r)
    drawRoundRect(Brush.horizontalGradient(t.chrome), Offset(0f, dy), Size(size.width, faceH), r, alpha = alpha)
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), startY = dy, endY = dy + faceH * 0.5f), Offset(0f, dy), Size(size.width, faceH), r)
    if (ring != null) {
        drawRoundRect(ring.copy(alpha = 0.35f), Offset(-3.dp.toPx(), dy - 3.dp.toPx()), Size(size.width + 6.dp.toPx(), faceH + 6.dp.toPx()), CornerRadius(r.x + 3.dp.toPx()), style = Stroke(4.dp.toPx()))
        drawRoundRect(ring, Offset(0f, dy), Size(size.width, faceH), r, style = Stroke(2.5.dp.toPx()))
    }
    val s = min(faceH * 0.5f, size.width * 0.4f)
    drawIcon(icon, Offset((size.width - s) / 2, dy + (faceH - s) / 2), s, Color(0xFF2A2328).copy(alpha = alpha))
}

@Composable
private fun ChromeButton(icon: String, description: String, onClick: () -> Unit, modifier: Modifier, ring: Color? = null, enabled: Boolean = true) {
    val t = jukeTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed || ring != null) 1f else 0f, tween(90), label = "chrome")
    val view = LocalView.current
    Canvas(
        modifier
            .semantics { contentDescription = description; if (ring != null) stateDescription = "On" }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            },
    ) { drawChromeButton(t, icon, down, ring, alpha = if (enabled) 1f else 0.5f) }
}

/** PREV, PLAY / PAUSE (wider; neon ring while playing), NEXT. */
@Composable
private fun JukeButtons(state: PlayerUiState, actions: PlayerActions?, modifier: Modifier = Modifier) {
    val t = jukeTokens()
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    BoxWithConstraints(modifier) {
        val gap = maxWidth * 0.04f
        val big = maxWidth * 0.4f
        val side = (maxWidth - big - gap * 2) / 2
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            ChromeButton(IconPaths.SKIP_PREVIOUS, stringResource(R.string.cd_previous), { actions?.onPrevious?.invoke() }, Modifier.width(side).fillMaxHeight(), enabled = actions != null && state.canPrevious)
            ChromeButton(
                if (playing) IconPaths.PAUSE else IconPaths.PLAY, stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
                { if (playing) actions?.onPause?.invoke() else actions?.onPlay?.invoke() },
                Modifier.width(big).fillMaxHeight(), ring = if (playing) neonAt(t, 0, state.progress) else null, enabled = actions != null,
            )
            ChromeButton(IconPaths.SKIP_NEXT, stringResource(R.string.cd_next), { actions?.onNext?.invoke() }, Modifier.width(side).fillMaxHeight(), enabled = actions != null && state.canNext)
        }
    }
}

/** Chrome grille with horizontal bars and a glowing chrome badge. */
fun DrawScope.drawJukeGrille(t: JukeboxTokens, neon: Color, lit: Float) {
    val r = CornerRadius(min(size.height * 0.25f, 12.dp.toPx()))
    drawRoundRect(Brush.horizontalGradient(t.chrome), size = size, cornerRadius = r)
    val ins = max(3.dp.toPx(), size.height * 0.08f)
    val inner = Rect(ins, ins, size.width - ins, size.height - ins)
    drawRoundRect(Color.Black.copy(alpha = 0.55f), inner.topLeft, inner.size, CornerRadius(r.x * 0.6f))
    val bars = 6
    for (i in 0 until bars) {
        val y = inner.top + inner.height * (i + 0.5f) / bars
        drawLine(t.grille, Offset(inner.left + 3f, y), Offset(inner.right - 3f, y), inner.height / bars * 0.45f, StrokeCap.Round)
    }
    val bw = min(size.width * 0.28f, size.height * 1.6f)
    val bh = size.height * 0.62f
    val bc = center
    if (lit > 0f) drawOval(neon.copy(alpha = 0.35f * lit), bc - Offset(bw * 0.62f, bh * 0.66f), Size(bw * 1.24f, bh * 1.32f))
    drawOval(Brush.verticalGradient(t.chrome, startY = bc.y - bh / 2, endY = bc.y + bh / 2), bc - Offset(bw / 2, bh / 2), Size(bw, bh))
    drawOval(neon.copy(alpha = 0.5f + 0.5f * lit), bc - Offset(bw / 2, bh / 2), Size(bw, bh), style = Stroke(max(1.5f, bh * 0.06f)))
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = Color(0xFF5A1A24).toArgb()
        textSize = bh * 0.5f
        typeface = ScriptFace
        textAlign = android.graphics.Paint.Align.CENTER
    }
    drawContext.canvas.nativeCanvas.drawText("RP", bc.x, bc.y + bh * 0.18f, paint)
}

@Composable
private fun JukeGrille(state: PlayerUiState, m: JukeMotion, modifier: Modifier) {
    val t = jukeTokens()
    Canvas(modifier.clearAndSetSemantics { }) { drawJukeGrille(t, neonAt(t, 0, state.progress), m.lit) }
}

// ---------------------------------------------------------------------------------------------
// The whole cabinet (base 400 x 660)

private val CabinetShell = ShellSpec(400f, 660f, arcsBottom = 0f, tubes = listOf(Rect(30f, 200f, 54f, 500f), Rect(346f, 200f, 370f, 500f)))

@Composable
private fun JukeCabinet(state: PlayerUiState, actions: PlayerActions?, m: JukeMotion, animate: Boolean, modifier: Modifier, buttons: Boolean = true) {
    val h = if (buttons) 660f else 620f
    ArtBoard(400f, h, modifier) {
        JukeShell(if (buttons) CabinetShell else ShellSpec(400f, 620f, arcsBottom = 0f, tubes = CabinetShell.tubes), state, m, animate, Modifier.areaSized(0f, 0f, 400f, h))
        JukeDome(state, m, animate, Modifier.slot(50f, 60f, 300f, 190f))
        JukeStrip(state, m, Modifier.areaSized(62f, 262f, 276f, 104f), actions?.onSeek)
        JukeCards(state, 2, 2, Modifier.areaSized(62f, 378f, 276f, 90f))
        if (buttons) JukeButtons(state, actions, Modifier.areaSized(62f, 480f, 276f, 60f))
        JukeGrille(state, m, Modifier.areaSized(60f, if (buttons) 572f else 492f, 280f, 64f))
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 17.4). Board y is measured below the top bar (design y - 96).

private class JukeScreen(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val m: JukeMotion,
    val animate: Boolean,
) {
    val idle get() = state.isIdle
    val noAccess get() = state.status == PlaybackStatus.PermissionMissing

    @Composable
    fun Status(board: BoardScope, x: Float, w: Float, top: Float? = null, bottom: Float = 20f) = with(board) {
        val mod = if (top != null) Modifier.area(x, top, w) else Modifier.align(Alignment.BottomStart).area(x, 0f, w).padding(bottom = u(bottom))
        if (noAccess) AccessCard(stringResource(R.string.juke_access_body), actions, mod) else IdleControls(actions, mod)
    }

    @Composable
    fun Shell(board: BoardScope, x: Float, y: Float, w: Float, h: Float, arcsBottom: Float? = 0f, tubes: List<Rect> = emptyList(), arch: Boolean = true) = with(board) {
        JukeShell(ShellSpec(w, h, arch, arcsBottom, tubes), state, m, animate, Modifier.areaSized(x, y, w, h))
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                val tubes = listOf(Rect(18f, 110f, 40f, 410f), Rect(393f, 110f, 415f, 410f))
                if (!idle) {
                    Shell(this, 16f, 4f, 433f, 615f, arcsBottom = 302f, tubes = tubes)
                    JukeDome(state, m, animate, Modifier.slot(62f, 66f, 340f, 215f))
                    JukeStrip(state, m, Modifier.areaSized(62f, 308f, 341f, 128f), actions.onSeek)
                    JukeButtons(state, actions, Modifier.areaSized(72f, 454f, 321f, 64f))
                    JukeGrille(state, m, Modifier.areaSized(72f, 556f, 321f, 46f))
                } else {
                    Shell(this, 16f, 4f, 433f, 428f, arcsBottom = 302f, tubes = listOf(Rect(18f, 110f, 40f, 300f), Rect(393f, 110f, 415f, 300f)))
                    JukeDome(state, m, animate, Modifier.slot(62f, 66f, 340f, 215f))
                    JukeStrip(state, m, Modifier.areaSized(62f, 296f, 341f, 116f))
                    Status(this, 16f, 433f, top = 446f)
                }
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                if (!idle) {
                    JukeCabinet(state, actions, m, animate, Modifier.slot(110f, 8f, 509f, 840f))
                } else {
                    JukeCabinet(state, null, m, animate, Modifier.slot(165f, 8f, 400f, 660f))
                    Status(this, 165f, 400f, bottom = 24f)
                }
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                JukeCabinet(state, if (idle) null else actions, m, animate, Modifier.slot(24f, 8f, 370f, 610f))
                JukeStrip(state, m, Modifier.areaSized(430f, 8f, 514f, 150f), actions.onSeek)
                if (!idle) {
                    Text(
                        stringResource(R.string.juke_recently_played),
                        style = TextStyle(fontFamily = ScriptFont, fontWeight = FontWeight.Bold, fontSize = 22.sp),
                        color = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                        modifier = Modifier.area(430f, 176f, 514f),
                    )
                    JukeCards(state, 2, 5, Modifier.areaSized(430f, 220f, 514f, 312f))
                } else {
                    Status(this, 430f, 514f, top = 180f)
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
                Box(Modifier.slot(184f, 12f, 600f, 321f)) {
                    ArtBoard(600f, 321f) {
                        Shell(this, 0f, 0f, 600f, 321f, arcsBottom = 0f, tubes = listOf(Rect(26f, 120f, 50f, 300f), Rect(550f, 120f, 574f, 300f)))
                        JukeDome(state, m, animate, Modifier.slot(110f, 64f, 380f, 240f))
                    }
                }
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                Shell(this, 184f, 12f, 600f, 321f, arcsBottom = null, arch = false)
                JukeStrip(state, m, Modifier.areaSized(204f, 28f, 560f, 120f), actions.onSeek)
                if (!idle) {
                    JukeCards(state, 4, 1, Modifier.areaSized(204f, 160f, 560f, 62f))
                    JukeButtons(state, actions, Modifier.areaSized(224f, 236f, 520f, 72f))
                } else {
                    Status(this, 224f, 520f, top = 160f)
                }
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                // The arch, dome and grille scale as one group so the arch keeps its shape on wide covers.
                Box(Modifier.slot(16f, 4f, 330f, 349f)) {
                    ArtBoard(330f, 349f) {
                        Shell(this, 0f, 0f, 330f, 349f, arcsBottom = 0f, tubes = listOf(Rect(10f, 150f, 26f, 280f), Rect(304f, 150f, 320f, 280f)))
                        JukeDome(state, m, animate, Modifier.slot(47f, 66f, 236f, 150f))
                        JukeGrille(state, m, Modifier.areaSized(24f, 286f, 282f, 46f))
                    }
                }
                JukeStrip(state, m, Modifier.areaSized(362f, 4f, 357f, 120f), actions.onSeek)
                if (!idle) {
                    JukeCards(state, 3, 1, Modifier.areaSized(362f, 136f, 357f, 60f))
                    JukeButtons(state, actions, Modifier.areaSized(362f, 212f, 357f, 64f))
                } else {
                    Status(this, 362f, 357f, top = 136f)
                }
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                Shell(this, 12f, 24f, 316f, 512f, arcsBottom = 0f)
                JukeDome(state, m, animate, Modifier.slot(44f, 76f, 252f, 160f))
                if (!idle) {
                    JukeStrip(state, m, Modifier.areaSized(28f, 250f, 284f, 110f), actions.onSeek)
                    JukeButtons(state, actions, Modifier.areaSized(28f, 372f, 284f, 60f))
                    JukeGrille(state, m, Modifier.areaSized(28f, 446f, 284f, 70f))
                } else {
                    JukeStrip(state, m, Modifier.areaSized(28f, 250f, 284f, if (noAccess) 84f else 110f))
                    Status(this, 28f, 284f, bottom = 30f)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Frozen frames for widgets

/** A frozen record angle per song. */
fun jukeStillAngle(trackKey: String?): Float = PseudoSignal.seedFor(trackKey) * 83f % 360f

/** A frozen bubble phase per song (bubbles mid-rise). */
fun jukeStillBubbles(trackKey: String?): Float = 1.5f + PseudoSignal.seedFor(trackKey) * 0.9f

/** Draws the Now Playing strip without Compose text (widgets). */
fun DrawScope.drawJukeStripStill(t: JukeboxTokens, art: ImageBitmap?, label: String, title: String, artist: String, time: String, progress: Float, neon: Color, lit: Float) {
    val r = CornerRadius(min(size.height * 0.14f, 14.dp.toPx()))
    drawRoundRect(Brush.horizontalGradient(t.chrome), size = size, cornerRadius = r)
    val ins = max(3.dp.toPx(), size.height * 0.04f)
    drawRoundRect(t.strip, Offset(ins, ins), Size(size.width - 2 * ins, size.height - 2 * ins), CornerRadius(r.x * 0.7f))
    val pad = size.height * 0.1f
    val railH = max(size.height * 0.16f, 12.dp.toPx())
    val artS = size.height - pad * 2 - railH
    var x = pad
    if (art != null) {
        clipPath(roundRectPath(Rect(pad, pad, pad + artS, pad + artS), 3.dp.toPx())) {
            drawImage(art, dstOffset = IntOffset(pad.toInt(), pad.toInt()), dstSize = IntSize(artS.toInt(), artS.toInt()))
        }
        x += artS + pad
    }
    val maxW = size.width - x - pad
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        typeface = ScriptFace
        textSize = min(size.height * 0.2f, 22.dp.toPx())
        color = lerp(neon, Color.Black, 0.32f).toArgb()
        if (lit > 0f) setShadowLayer(textSize * 0.35f, 0f, 0f, neon.copy(alpha = 0.8f).toArgb())
    }
    val top = pad + artS * 0.08f
    drawContext.canvas.nativeCanvas.drawText(label, x, top + paint.textSize * 0.9f, paint)
    paint.clearShadowLayer()
    paint.typeface = TypeFace
    paint.textSize = min(size.height * 0.15f, 16.dp.toPx())
    paint.color = t.stripType.toArgb()
    drawContext.canvas.nativeCanvas.drawText(fitText(title.uppercase(), paint, maxW), x, top + size.height * 0.4f, paint)
    paint.typeface = android.graphics.Typeface.MONOSPACE
    paint.textSize = min(size.height * 0.11f, 12.dp.toPx())
    paint.color = t.stripSub.toArgb()
    val tw = paint.measureText(time)
    drawContext.canvas.nativeCanvas.drawText(fitText(artist, paint, maxW - tw - 6.dp.toPx()), x, top + size.height * 0.56f, paint)
    if (time.isNotBlank()) drawContext.canvas.nativeCanvas.drawText(time, size.width - pad - tw, top + size.height * 0.56f, paint)
    translate(pad, size.height - pad * 0.6f - railH) {
        val old = drawContext.size
        drawContext.size = Size(size.width - 2 * pad, railH)
        drawJukeRail(t, progress, neon, lit)
        drawContext.size = old
    }
}


/** The label art shown before a record change (not composition state). */
private class ArtHolder(var art: ImageBitmap?)
