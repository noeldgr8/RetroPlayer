package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.MusicBoxTokens
import com.retroplayer.core.theme.PlaybackStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Music Box (DESIGN.md 18.3): a wind-up cylinder music box seen straight from above, lid folded
 * back flat. Pins on the brass cylinder pluck the steel comb while the song plays; the governor
 * fan spins with the engine's energy; the winding key turns once on every new song.
 */

private const val TURNS_PER_SECOND = 0.45f
private const val BUFFER_RATE = 0.15f
private const val GOVERNOR_DEG_PER_SECOND = 700f
private const val KEY_MS = 600
private const val LEVER_MS = 300
private const val PIN_COLUMNS = 18
private const val PINS_PER_COLUMN = 3
private const val LIT_PHASE = 0.93f

/** Stand in for IM Fell English / SC; device fonts only. */
private val FellFace = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.NORMAL)
private val FellBold = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.BOLD)
private val FellItalic = android.graphics.Typeface.create(android.graphics.Typeface.SERIF, android.graphics.Typeface.ITALIC)

internal object MusicBoxRenderer : ThemeRenderer {
    override val heroAspect = 260f / 440f
    override val shareStory = HeroSlot(60f, 112f, 462f, 378f + 462f * 260f / 440f - 112f)
    override val sharePost = HeroSlot(14f, 172f, 316f)
    override val shareStoryInfoY = 676f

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
        val m = rememberBoxMotion(state, audio, motion.animate)
        val s = BoxScreen(state, actions, m)
        when (layout) {
            PlayerLayout.InnerPortrait -> s.Portrait()
            PlayerLayout.InnerLandscape -> s.Landscape()
            PlayerLayout.Tabletop -> s.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> s.CoverLandscape()
            PlayerLayout.Minimal -> s.Split()
            else -> s.Cover()
        }
    }

    /** The mechanism (picker, post card); the lid above the mechanism in taller slots (story card). */
    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleBoxState)
        val audio = rememberPseudoAudio(s.trackKey, s.status, motion.animate)
        val m = rememberBoxMotion(s, audio, motion.animate)
        BoxWithConstraints(modifier.width(width).height(width * heroAspect)) {
            if (maxHeight > maxWidth * 0.9f) {
                // Story card: lid 420 at the top, mechanism 462 below (18.6).
                ArtBoard(462f, 539f) {
                    MusicBoxLid(s, Modifier.slot(0f, 0f, 420f, 252f))
                    MusicBoxMech(s, null, m, Modifier.slot(0f, 266f, 462f, 273f))
                }
            } else {
                MusicBoxMech(s, null, m, Modifier.fillMaxSize())
            }
        }
    }
}

private val SampleBoxState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 77_000, durationMs = 201_000, trackKey = "music-box-sample",
)

@Composable
private fun boxTokens(): MusicBoxTokens = LocalRetroStyle.current.tokens as MusicBoxTokens

private fun mm2(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%02d:%02d".format(s / 60, s % 60)
}

private fun frac(v: Float) = v - floor(v)

// ---------------------------------------------------------------------------------------------
// Motion: cylinder turns, governor, lever, winding key

@Stable
class BoxMotion {
    /** Cylinder turns, accumulated (0.45 turns/s x energy). */
    var turns by mutableFloatStateOf(0f)
    var governor by mutableFloatStateOf(0f)
    /** Stop lever 0 (stop) .. 1 (playing). */
    var lever by mutableFloatStateOf(0f)
    /** Winding key turn 0..1 (1 = at rest). */
    var key by mutableFloatStateOf(1f)
    var reduced by mutableStateOf(false)
    var playing by mutableStateOf(false)
}

@Composable
fun rememberBoxMotion(state: PlayerUiState, audio: PseudoAudio, animate: Boolean): BoxMotion {
    val m = remember { BoxMotion() }
    m.reduced = !animate
    m.playing = state.status == PlaybackStatus.Playing
    val on = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    val lever by animateFloatAsState(if (on) 1f else 0f, tween(if (animate) LEVER_MS else 0), label = "lever")
    m.lever = lever
    val key = remember { Animatable(1f) }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (!animate || state.isIdle) return@LaunchedEffect
        key.snapTo(0f)
        key.animateTo(1f, tween(KEY_MS, easing = LinearEasing)) { m.key = value }
        m.key = 1f
    }
    val energy by rememberUpdatedState(audio.energy.value)
    val buffering by rememberUpdatedState(state.status == PlaybackStatus.Buffering)
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                if (last >= 0) {
                    val dt = (now - last) / 1_000_000_000f
                    val e = if (buffering) BUFFER_RATE else energy
                    m.turns += dt * TURNS_PER_SECOND * e
                    m.governor = (m.governor + dt * GOVERNOR_DEG_PER_SECOND * e) % 360f
                }
                last = now
            }
        }
    }
    return m
}

// ---------------------------------------------------------------------------------------------
// Walnut, velvet and brass helpers

/** Walnut frame with dark edge and grain, velvet lining inset 14 with gold piping. [k] px per unit. */
private fun DrawScope.drawWalnutBox(t: MusicBoxTokens, box: Rect, k: Float) {
    val r = 18f * k
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.22f), box.topLeft + Offset(0f, 5f * k), box.size, CornerRadius(r))
    drawRoundRect(t.walnut, box.topLeft, box.size, CornerRadius(r))
    clipPath(roundRectPath(box, r)) {
        var y = box.top
        var i = 0
        while (y < box.bottom) {
            val p = Path().apply {
                moveTo(box.left, y)
                val wv = sin(i * 2.3f) * 3f * k
                cubicTo(box.left + box.width * 0.3f, y + wv, box.left + box.width * 0.7f, y - wv, box.right, y + wv * 0.4f)
            }
            drawPath(p, t.grain, style = Stroke(if (i % 3 == 0) 2f * k else 0.8f * k))
            y += (5f + (i * 7 % 5)) * k
            i++
        }
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f), Color.Transparent, Color.Black.copy(alpha = 0.18f)), startY = box.top, endY = box.bottom), box.topLeft, box.size)
    }
    drawRoundRect(t.woodEdge, box.topLeft + Offset(1.5f * k, 1.5f * k), Size(box.width - 3f * k, box.height - 3f * k), CornerRadius(r), style = Stroke(3f * k))
    val v = Rect(box.left + 14f * k, box.top + 14f * k, box.right - 14f * k, box.bottom - 14f * k)
    drawRoundRect(t.velvet, v.topLeft, v.size, CornerRadius(8f * k))
    drawRoundRect(
        Brush.radialGradient(listOf(lerp(t.velvet, Color.White, 0.14f), t.velvet, lerp(t.velvet, Color.Black, 0.35f)), v.center, max(v.width, v.height) * 0.7f),
        v.topLeft, v.size, CornerRadius(8f * k),
    )
    drawRoundRect(t.piping, v.topLeft, v.size, CornerRadius(8f * k), style = Stroke(2.5f * k))
    drawRoundRect(t.piping.copy(alpha = 0.55f), v.topLeft + Offset(6f * k, 6f * k), Size(v.width - 12f * k, v.height - 12f * k), CornerRadius(5f * k), style = Stroke(1f * k))
}

private fun brassV(t: MusicBoxTokens, top: Float, bottom: Float) =
    Brush.verticalGradient(listOf(t.brass[0], t.brass[1], t.brass[2]), startY = top, endY = bottom)

private fun brassH(t: MusicBoxTokens, left: Float, right: Float) =
    Brush.horizontalGradient(listOf(t.brass[2], t.brass[0], t.brass[1], t.brass[3]), startX = left, endX = right)

private fun DrawScope.screw(t: MusicBoxTokens, c: Offset, r: Float) {
    drawCircle(Brush.radialGradient(listOf(t.steel[0], t.steel[2]), c - Offset(r * 0.3f, r * 0.3f), r * 1.4f), r, c)
    drawLine(t.steel[2], c - Offset(r * 0.7f, r * 0.2f), c + Offset(r * 0.7f, r * 0.2f), r * 0.3f)
}

// ---------------------------------------------------------------------------------------------
// Lid (base 400 x 240): picture frame with the art, Tune Card

/** Tune card words (resolved, so the widget and share card can draw them). */
class BoxWords(
    val tuneCard: String,
    val winding: String,
    val windMe: String,
    val governor: String,
    val spring: String,
    val playing: String,
    val stop: String,
    val stopped: String,
)

@Composable
private fun boxWords() = BoxWords(
    stringResource(R.string.mb_tune_card), stringResource(R.string.mb_winding), stringResource(R.string.mb_wind_me),
    stringResource(R.string.mb_governor), stringResource(R.string.mb_spring),
    stringResource(R.string.mb_playing), stringResource(R.string.mb_stop), stringResource(R.string.mb_stopped),
)

/**
 * The lid at the full DrawScope size. [rows] are the tune card's four rows (current song first);
 * [footer] the italic line; [art] null shows plain velvet in the frame.
 */
fun DrawScope.drawMusicBoxLid(t: MusicBoxTokens, art: ImageBitmap?, heading: String, rows: List<String>, currentFirst: Boolean, footer: String) {
    val k = min(size.width / 400f, size.height / 240f)
    val o = Offset((size.width - 400f * k) / 2, (size.height - 240f * k) / 2)
    translate(o.x, o.y) {
        drawWalnutBox(t, Rect(0f, 0f, 400f * k, 240f * k), k)
        // Gilded picture frame (172, 10 dp gold border) with the art unaltered (152).
        val f = Rect(34f * k, 34f * k, 206f * k, 206f * k)
        drawRect(Color.Black.copy(alpha = 0.35f), f.topLeft + Offset(0f, 3f * k), f.size)
        drawRect(Brush.linearGradient(listOf(t.brass[0], t.brass[2], t.brass[1], t.brass[3]), f.topLeft, f.bottomRight), f.topLeft, f.size)
        drawRect(t.brass[3].copy(alpha = 0.6f), f.topLeft + Offset(4f * k, 4f * k), Size(f.width - 8f * k, f.height - 8f * k), style = Stroke(1f * k))
        val a = Rect(44f * k, 44f * k, 196f * k, 196f * k)
        if (art != null) {
            drawImage(art, dstOffset = IntOffset(a.left.toInt(), a.top.toInt()), dstSize = IntSize(a.width.toInt() + 1, a.height.toInt() + 1))
        } else {
            drawRect(Brush.radialGradient(listOf(lerp(t.velvet, Color.White, 0.1f), lerp(t.velvet, Color.Black, 0.3f)), a.center, a.width * 0.7f), a.topLeft, a.size)
        }
        drawRect(Color.Black.copy(alpha = 0.3f), a.topLeft, a.size, style = Stroke(1f * k))
        // Tune card.
        val c = Rect(222f * k, 34f * k, 368f * k, 206f * k)
        drawRect(Color.Black.copy(alpha = 0.3f), c.topLeft + Offset(0f, 2f * k), c.size)
        drawRect(t.tuneCard, c.topLeft, c.size)
        drawRect(t.inkSoft.copy(alpha = 0.7f), c.topLeft + Offset(5f * k, 5f * k), Size(c.width - 10f * k, c.height - 10f * k), style = Stroke(1f * k))
        drawRect(t.inkSoft.copy(alpha = 0.4f), c.topLeft + Offset(8f * k, 8f * k), Size(c.width - 16f * k, c.height - 16f * k), style = Stroke(0.6f * k))
        val canvas = drawContext.canvas.nativeCanvas
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = t.ink.toArgb()
            typeface = FellBold
            textSize = 12f * k
            letterSpacing = 0.14f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText(heading.uppercase(), c.center.x, c.top + 26f * k, paint)
        drawLine(t.inkSoft.copy(alpha = 0.6f), Offset(c.left + 22f * k, c.top + 33f * k), Offset(c.right - 22f * k, c.top + 33f * k), 0.8f * k)
        paint.letterSpacing = 0f
        paint.textAlign = android.graphics.Paint.Align.LEFT
        for (i in 0 until 4) {
            val y = c.top + (52f + i * 25f) * k
            val current = i == 0 && currentFirst
            if (current) drawRect(t.piping.copy(alpha = 0.5f), Offset(c.left + 12f * k, y - 13f * k), Size(c.width - 24f * k, 18f * k))
            paint.typeface = if (current) FellBold else FellFace
            paint.textSize = 11f * k
            paint.color = (if (current) t.ink else t.inkSoft).toArgb()
            val text = rows.getOrNull(i)?.let { "${i + 1}. $it" } ?: ""
            canvas.drawText(fitText(text, paint, c.width - 32f * k), c.left + 16f * k, y, paint)
            drawLine(t.inkSoft.copy(alpha = 0.25f), Offset(c.left + 14f * k, y + 6f * k), Offset(c.right - 14f * k, y + 6f * k), 0.6f * k)
        }
        paint.typeface = FellItalic
        paint.textSize = 10.5f * k
        paint.color = t.inkSoft.toArgb()
        paint.textAlign = android.graphics.Paint.Align.CENTER
        canvas.drawText(fitText(footer, paint, c.width - 24f * k), c.center.x, c.bottom - 14f * k, paint)
    }
}

private fun tuneRows(state: PlayerUiState): List<String> = buildList {
    if (!state.isIdle) add(state.title)
    addAll(state.playlist.filter { it.title != state.title || it.artist != state.artist }.map { it.title })
}.take(4)

@Composable
private fun MusicBoxLid(state: PlayerUiState, modifier: Modifier) {
    val t = boxTokens()
    val words = boxWords()
    val openArt = rememberArtSheet(state)
    val footer = when {
        state.isIdle -> words.windMe
        state.status == PlaybackStatus.Buffering -> words.winding
        else -> listOf(state.artist, mm2(state.positionMs)).filter { it.isNotBlank() }.joinToString(" · ")
    }
    val desc = if (state.isIdle) words.windMe else stringResource(R.string.mb_lid_desc, state.title)
    Canvas(
        modifier
            .semantics { contentDescription = desc }
            .then(
                if (state.art != null && !state.isIdle) {
                    Modifier.pointerInput(state.art) {
                        detectTapGestures { p ->
                            val k = min(size.width / 400f, size.height / 240f)
                            val ox = (size.width - 400f * k) / 2
                            val oy = (size.height - 240f * k) / 2
                            if (Rect(ox + 34f * k, oy + 34f * k, ox + 206f * k, oy + 206f * k).contains(p)) openArt()
                        }
                    }
                } else Modifier,
            ),
    ) {
        drawMusicBoxLid(t, if (state.isIdle) null else state.art, words.tuneCard, tuneRows(state), !state.isIdle, footer)
    }
}

// ---------------------------------------------------------------------------------------------
// Mechanism (base 440 x 260: box 400 wide + winding key)

/** Pin phase offsets for one song: 18 columns x 3 pins, seeded by the track. */
fun boxPins(trackKey: String?): FloatArray {
    val seed = PseudoSignal.seedFor(trackKey)
    return FloatArray(PIN_COLUMNS * PINS_PER_COLUMN) { n ->
        val i = n / PINS_PER_COLUMN
        val j = n % PINS_PER_COLUMN
        frac(sin((i * 7.13f + j * 3.71f + 1f) * seed * 12.9898f) * 43758.547f) * 0.33f + j / 3f
    }
}

private fun toothX(i: Int) = 75.6f + 4f + i * 12.4f

/**
 * The mechanism at the full DrawScope size. [turns] is the cylinder rotation (turns), [lit] lets
 * teeth light when plucked, [lever] 0 stop .. 1 playing, [key] 0..1 winding-key turn, [slider]
 * the tune slider position 0..1 and [time] its label.
 */
fun DrawScope.drawMusicBoxMech(
    t: MusicBoxTokens,
    pins: FloatArray,
    turns: Float,
    governor: Float,
    lit: Boolean,
    lever: Float,
    key: Float,
    slider: Float,
    time: String,
    leverLabel: String,
    words: BoxWords,
) {
    val k = min(size.width / 440f, size.height / 260f)
    val o = Offset((size.width - 440f * k) / 2, (size.height - 260f * k) / 2)
    fun p(x: Float, y: Float) = Offset(x * k, y * k)
    translate(o.x, o.y) {
        // Winding key on the right side (behind the box edge): shaft and brass bow, turning as scaleY(cos 2 pi s).
        val sy = cos(2f * PI.toFloat() * key.coerceIn(0f, 1f))
        drawRect(brassV(t, 126f * k, 134f * k), p(396f, 126f), Size(20f * k, 8f * k))
        scale(1f, if (kotlin.math.abs(sy) < 0.06f) 0.06f else sy, p(427f, 130f)) {
            val bow = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(412f * k, 98f * k, 440f * k, 162f * k), CornerRadius(13f * k)))
            }
            drawPath(bow, Color.Black.copy(alpha = 0.3f))
            drawPath(bow, brassH(t, 412f * k, 440f * k))
            drawOval(lerp(t.walnut, Color.Black, 0.4f), p(419f, 106f), Size(14f * k, 18f * k))
            drawOval(lerp(t.walnut, Color.Black, 0.4f), p(419f, 136f), Size(14f * k, 18f * k))
            drawPath(bow, t.brass[3].copy(alpha = 0.6f), style = Stroke(1f * k))
        }
        drawWalnutBox(t, Rect(0f, 0f, 400f * k, 260f * k), k)
        // Bedplate.
        drawRoundRect(Brush.verticalGradient(listOf(t.brass[2].copy(alpha = 0.55f), t.brass[3].copy(alpha = 0.7f)), startY = 40f * k, endY = 206f * k), p(56f, 40f), Size(264f * k, 164f * k), CornerRadius(6f * k))
        // Spring barrel (d 40 at (22,70)), unwinding -720 x progress.
        val sc = p(42f, 90f)
        drawCircle(Color.Black.copy(alpha = 0.3f), 20f * k, sc + Offset(0f, 2f * k))
        drawCircle(Brush.radialGradient(listOf(t.brass[0], t.brass[1], t.brass[2]), sc - Offset(5f * k, 6f * k), 26f * k), 20f * k, sc)
        rotate(-720f * slider, sc) {
            val spiral = Path()
            for (s in 0..60) {
                val a = s / 60f * 4f * PI.toFloat()
                val rr = (3f + s / 60f * 13f) * k
                val q = Offset(sc.x + cos(a) * rr, sc.y + sin(a) * rr)
                if (s == 0) spiral.moveTo(q.x, q.y) else spiral.lineTo(q.x, q.y)
            }
            drawPath(spiral, t.brass[3], style = Stroke(1.3f * k))
            drawCircle(t.brass[3], 3f * k, sc)
        }
        // Pin cylinder 230 x 66 at (70,52) with end bearings.
        val cyl = Rect(70f * k, 52f * k, 300f * k, 118f * k)
        for (bx in listOf(62f, 300f)) {
            drawRoundRect(Brush.verticalGradient(t.steel, startY = 64f * k, endY = 106f * k), p(bx, 64f), Size(8f * k, 42f * k), CornerRadius(2f * k))
        }
        drawRect(Color.Black.copy(alpha = 0.3f), cyl.topLeft + Offset(0f, 3f * k), cyl.size)
        drawRect(
            Brush.verticalGradient(listOf(t.brass[3], t.brass[1], t.brass[0], t.brass[1], t.brass[2], t.brass[3]), startY = cyl.top, endY = cyl.bottom),
            cyl.topLeft, cyl.size,
        )
        // Pins travel down the face as the cylinder turns, growing and brightening mid-face.
        val litLevel = FloatArray(PIN_COLUMNS)
        for (n in pins.indices) {
            val col = n / PINS_PER_COLUMN
            val ph = frac(pins[n] + turns)
            val y = cyl.top + (1f - cos(PI.toFloat() * ph)) / 2f * cyl.height
            val s = sin(PI.toFloat() * ph)
            val x = toothX(col) * k
            drawCircle(lerp(t.brass[3], t.steel[0], 0.4f + 0.6f * s).copy(alpha = 0.35f + 0.65f * s), (0.9f + 1.5f * s) * k, Offset(x, y))
            if (lit && ph > LIT_PHASE) litLevel[col] = max(litLevel[col], sin(PI.toFloat() * (ph - LIT_PHASE) / (1f - LIT_PHASE)))
        }
        // Steel comb: plate 240 x 30 at (66,166) with two screws; 18 teeth reaching up to the cylinder.
        for (i in 0 until PIN_COLUMNS) {
            val x = toothX(i) - 4f
            val top = 117f + i * 0.9f
            val toothRect = Rect(x * k, top * k, (x + 8f) * k, 170f * k)
            drawRect(Color.Black.copy(alpha = 0.3f), toothRect.topLeft + Offset(1.2f * k, 1.5f * k), toothRect.size)
            drawRect(Brush.horizontalGradient(listOf(t.steel[0], t.steel[1], t.steel[2]), startX = toothRect.left, endX = toothRect.right), toothRect.topLeft, toothRect.size)
            val l = litLevel[i]
            if (l > 0f) {
                val tip = Offset((x + 4f) * k, (top + 3f) * k)
                drawCircle(Brush.radialGradient(listOf(t.toothGlow.copy(alpha = t.toothGlow.alpha * l), Color.Transparent), tip, 13f * k), 13f * k, tip)
                drawRect(t.toothLit.copy(alpha = l), Offset(x * k, top * k), Size(8f * k, 10f * k))
            }
        }
        val plate = Rect(66f * k, 166f * k, 306f * k, 196f * k)
        drawRect(Color.Black.copy(alpha = 0.3f), plate.topLeft + Offset(0f, 3f * k), plate.size)
        drawRect(Brush.verticalGradient(listOf(t.steel[0], t.steel[1], t.steel[2]), startY = plate.top, endY = plate.bottom), plate.topLeft, plate.size)
        screw(t, p(84f, 181f), 5f * k)
        screw(t, p(288f, 181f), 5f * k)
        // Governor: worm screw from the cylinder and a two-blade air fan at (322,60).
        val worm = Rect(308f * k, 81f * k, 336f * k, 89f * k)
        drawRect(brassV(t, worm.top, worm.bottom), worm.topLeft, worm.size)
        clipPath(Path().apply { addRect(worm) }) {
            val ph = frac(turns * 6f) * 4f * k
            var x = worm.left - 8f * k + ph
            while (x < worm.right + 8f * k) {
                drawLine(t.brass[3], Offset(x, worm.bottom), Offset(x + 4f * k, worm.top), 1f * k)
                x += 4f * k
            }
        }
        val fc = p(344f, 78f)
        drawCircle(t.brass[3].copy(alpha = 0.5f), 24f * k, fc, style = Stroke(1f * k))
        rotate(governor, fc) {
            for (sgn in listOf(-1f, 1f)) {
                drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(fc.x - 3.5f * k + 1.5f * k, fc.y + (if (sgn < 0) -22f else 4f) * k + 1.5f * k), Size(7f * k, 18f * k), CornerRadius(3f * k))
                drawRoundRect(brassH(t, fc.x - 3.5f * k, fc.x + 3.5f * k), Offset(fc.x - 3.5f * k, fc.y + (if (sgn < 0) -22f else 4f) * k), Size(7f * k, 18f * k), CornerRadius(3f * k))
            }
        }
        drawCircle(Brush.radialGradient(listOf(t.brass[0], t.brass[2]), fc - Offset(1.5f * k, 1.5f * k), 6f * k), 4.5f * k, fc)
        // Stop lever at (336,150): up against the fan to stop, swung clear while playing.
        val pv = p(336f, 150f)
        val angle = -70f + 95f * lever.coerceIn(0f, 1f)
        rotate(angle, pv) {
            drawLine(Color.Black.copy(alpha = 0.3f), pv + Offset(1.5f * k, 1.5f * k), pv + Offset(34f * k + 1.5f * k, 1.5f * k), 5f * k, StrokeCap.Round)
            drawLine(brassH(t, pv.x, pv.x + 34f * k), pv, pv + Offset(34f * k, 0f), 4.5f * k, StrokeCap.Round)
        }
        drawCircle(Brush.radialGradient(listOf(t.steel[0], t.steel[2]), pv - Offset(1.5f * k, 1.5f * k), 7f * k), 5f * k, pv)
        // Tune slider: dark slot 236 long at (70,214), brass fill and knob at progress, time on the right.
        val slot = Rect(70f * k, 210f * k, 306f * k, 218f * k)
        drawRoundRect(Color(0xFF140A06), slot.topLeft, slot.size, CornerRadius(4f * k))
        val fx = slot.left + slot.width * slider.coerceIn(0f, 1f)
        drawRoundRect(brassV(t, slot.top, slot.bottom), slot.topLeft + Offset(1f * k, 1f * k), Size(max(0f, fx - slot.left - 2f * k), slot.height - 2f * k), CornerRadius(3f * k))
        drawCircle(Color.Black.copy(alpha = 0.35f), 9f * k, Offset(fx, 214f * k + 2f * k))
        drawCircle(Brush.radialGradient(listOf(t.brass[0], t.brass[1], t.brass[3]), Offset(fx - 2.5f * k, 211f * k), 12f * k), 9f * k, Offset(fx, 214f * k))
        // Captions and labels (engraved small caps).
        val canvas = drawContext.canvas.nativeCanvas
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = lerp(t.piping, Color.White, 0.2f).toArgb()
            typeface = FellFace
            textSize = 10f * k
            letterSpacing = 0.12f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        canvas.drawText(words.spring, 42f * k, 126f * k, paint)
        canvas.drawText(words.governor, 344f * k, 118f * k, paint)
        paint.typeface = FellItalic
        canvas.drawText(leverLabel, 352f * k, 188f * k, paint)
        paint.typeface = FellBold
        paint.textSize = 12f * k
        paint.letterSpacing = 0.04f
        canvas.drawText(time, 348f * k, 218.5f * k, paint)
        // Glass sheen, and the warm lamp in dark.
        val v = Rect(14f * k, 14f * k, 386f * k, 246f * k)
        t.lampGlow?.let { g -> drawRect(Brush.radialGradient(listOf(g, Color.Transparent), Offset(185f * k, 110f * k), 220f * k), v.topLeft, v.size) }
        drawRect(
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent, Color.Transparent, Color.White.copy(alpha = 0.05f)), v.topLeft, v.bottomRight),
            v.topLeft, v.size,
        )
    }
}

@Composable
private fun MusicBoxMech(state: PlayerUiState, actions: PlayerActions?, m: BoxMotion, modifier: Modifier) {
    val t = boxTokens()
    val words = boxWords()
    val pins = remember(state.trackKey) { boxPins(state.trackKey) }
    var drag by remember { mutableStateOf<Float?>(null) }
    val idle = state.isIdle
    val slider = drag ?: if (idle) 0f else state.progress
    val time = if (idle) "--:--" else mm2((slider * state.durationMs).toLong())
    val leverLabel = when {
        idle -> words.stopped
        m.lever > 0.5f -> words.playing
        else -> words.stop
    }
    val onSeek = actions?.onSeek
    val canSeek = onSeek != null && !idle && state.canSeek && state.durationMs > 0
    val view = LocalView.current
    BoxWithConstraints(modifier) {
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            drawMusicBoxMech(
                t, pins, m.turns, m.governor, lit = m.playing && !m.reduced, lever = m.lever, key = m.key,
                slider = slider, time = time, leverLabel = leverLabel, words = words,
            )
        }
        // Touch targets in base units (440 x 260), fitted like the drawing.
        val k = minOf(maxWidth / 440f, maxHeight / 260f)
        val ox = (maxWidth - k * 440f) / 2
        val oy = (maxHeight - k * 260f) / 2
        if (canSeek) {
            val h = maxOf(48.dp, k * 30f)
            val seekDesc = stringResource(R.string.mb_seek_desc)
            Box(
                Modifier.offset(ox + k * 60f, oy + k * 214f - h / 2).size(k * 256f, h)
                    .semantics {
                        contentDescription = seekDesc
                        progressBarRangeInfo = ProgressBarRangeInfo(slider, 0f..1f)
                        setProgress { v -> onSeek?.invoke((v.coerceIn(0f, 1f) * state.durationMs).toLong()); true }
                    }
                    .pointerInput(state.durationMs) {
                        val pad = 10f * k.toPx()
                        fun f(x: Float) = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                        detectTapGestures { pos ->
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            onSeek?.invoke((f(pos.x) * state.durationMs).toLong())
                        }
                    }
                    .pointerInput(state.durationMs) {
                        val pad = 10f * k.toPx()
                        fun f(x: Float) = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f)
                        detectHorizontalDragGestures(
                            onDragStart = { drag = f(it.x) },
                            onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, _ ->
                            change.consume()
                            drag = f(change.position.x)
                        }
                    },
            )
        }
        if (actions != null && !idle) {
            val w = maxOf(48.dp, k * 44f)
            val h = maxOf(48.dp, k * 72f)
            val keyDesc = stringResource(R.string.mb_wind_desc)
            Box(
                Modifier.offset(ox + k * 418f - w / 2, oy + k * 130f - h / 2).size(w, h)
                    .semantics { contentDescription = keyDesc }
                    .clickable(interactionSource = null, indication = null, enabled = state.canNext, role = Role.Button) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        actions.onNext()
                    },
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Brass buttons: Back, Start / Stop (larger, latched while playing), Wind

/** A brass push plate at the full DrawScope size with an icon over an engraved caption. */
fun DrawScope.drawBrassButton(t: MusicBoxTokens, icon: String, caption: String, down: Float, latched: Boolean, alpha: Float = 1f) {
    val lip = size.height * 0.08f
    val faceH = size.height - lip
    val dy = lip * 0.8f * down
    val r = CornerRadius(min(size.height * 0.24f, 16f * density))
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(0f, lip + 2f * density), Size(size.width, faceH), r)
    drawRoundRect(t.brass[3], Offset(0f, lip), Size(size.width, faceH), r)
    val face = if (latched) listOf(t.brass[1], t.brass[2], t.brass[1]) else listOf(t.brass[0], t.brass[1], t.brass[2])
    drawRoundRect(Brush.verticalGradient(face, startY = dy, endY = dy + faceH), Offset(0f, dy), Size(size.width, faceH), r, alpha = alpha)
    drawRoundRect(t.brass[3].copy(alpha = 0.7f), Offset(3f * density, dy + 3f * density), Size(size.width - 6f * density, faceH - 6f * density), CornerRadius(r.x * 0.75f), style = Stroke(1f * density))
    if (latched) drawRoundRect(t.velvet.copy(alpha = 0.8f), Offset(0f, dy), Size(size.width, faceH), r, style = Stroke(2.5f * density))
    val ink = lerp(t.brass[3], Color.Black, 0.45f).copy(alpha = alpha)
    val hasCaption = caption.isNotBlank() && faceH > 44f * density
    val s = min(faceH * (if (hasCaption) 0.38f else 0.5f), size.width * 0.36f)
    val iconY = if (hasCaption) dy + faceH * 0.16f else dy + (faceH - s) / 2
    drawIcon(icon, Offset((size.width - s) / 2, iconY), s, ink)
    if (hasCaption) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = ink.toArgb()
            typeface = FellBold
            textSize = min(faceH * 0.17f, 15f * density)
            letterSpacing = 0.14f
            textAlign = android.graphics.Paint.Align.CENTER
        }
        drawContext.canvas.nativeCanvas.drawText(fitText(caption.uppercase(), paint, size.width * 0.86f), size.width / 2, dy + faceH * 0.84f, paint)
    }
}

@Composable
private fun BrassButton(icon: String, caption: String, description: String, onClick: () -> Unit, modifier: Modifier, latched: Boolean = false, enabled: Boolean = true) {
    val t = boxTokens()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed || latched) 1f else 0f, tween(90), label = "brass")
    val view = LocalView.current
    Canvas(
        modifier
            .semantics { contentDescription = description; if (latched) stateDescription = "On" }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            },
    ) { drawBrassButton(t, icon, caption, down, latched, alpha = if (enabled) 1f else 0.5f) }
}

@Composable
private fun MusicBoxKeys(state: PlayerUiState, actions: PlayerActions, modifier: Modifier) {
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    BoxWithConstraints(modifier) {
        val gap = maxWidth * 0.04f
        val extra = minOf(12.dp, maxWidth * 0.05f)
        val side = (maxWidth - gap * 2 - extra) / 3
        val sideH = maxHeight - extra
        val start = side + extra
        BrassButton(IconPaths.SKIP_PREVIOUS, stringResource(R.string.mb_back), stringResource(R.string.cd_previous), { actions.onPrevious() }, Modifier.offset(0.dp, extra / 2).size(side, sideH), enabled = state.canPrevious)
        BrassButton(
            if (playing) IconPaths.STOP else IconPaths.PLAY,
            stringResource(if (playing) R.string.mb_stop_button else R.string.mb_start),
            stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
            { if (playing) actions.onPause() else actions.onPlay() },
            Modifier.offset(side + gap, 0.dp).size(start, maxHeight), latched = playing,
        )
        BrassButton(IconPaths.SKIP_NEXT, stringResource(R.string.mb_wind), stringResource(R.string.cd_next), { actions.onNext() }, Modifier.offset(side + gap + start + gap, extra / 2).size(side, sideH), enabled = state.canNext)
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 18.3). Board y is measured below the top bar (design y - 96).

private class BoxScreen(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val m: BoxMotion,
) {
    val idle get() = state.isIdle
    val noAccess get() = state.status == PlaybackStatus.PermissionMissing

    @Composable
    fun Status(board: BoardScope, x: Float, w: Float, top: Float? = null, bottom: Float = 20f) = with(board) {
        val mod = if (top != null) Modifier.area(x, top, w) else Modifier.align(Alignment.BottomStart).area(x, 0f, w).padding(bottom = u(bottom))
        if (noAccess) AccessCard(stringResource(R.string.mb_access_body), actions, mod) else IdleControls(actions, mod)
    }

    private fun mechH(w: Float) = w * 260f / 440f
    private fun lidH(w: Float) = w * 240f / 400f

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                MusicBoxLid(state, Modifier.slot(39f, 8f, 387f, lidH(387f)))
                when {
                    noAccess -> Status(this, 39f, 387f, top = 262f)
                    idle -> {
                        MusicBoxMech(state, null, m, Modifier.slot(39f, 254f, 426f, mechH(426f)))
                        Status(this, 39f, 387f, top = 520f)
                    }
                    else -> {
                        MusicBoxMech(state, actions, m, Modifier.slot(39f, 254f, 426f, mechH(426f)))
                        MusicBoxKeys(state, actions, Modifier.areaSized(32f, 520f, 401f, 80f))
                    }
                }
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                MusicBoxLid(state, Modifier.slot(85f, 8f, 560f, lidH(560f)))
                MusicBoxMech(state, if (idle) null else actions, m, Modifier.slot(85f, 360f, 616f, mechH(616f)))
                if (!idle) MusicBoxKeys(state, actions, Modifier.areaSized(165f, 740f, 400f, 96f)) else Status(this, 165f, 400f, top = 740f)
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                MusicBoxLid(state, Modifier.slot(24f, 104f, 430f, lidH(430f)))
                MusicBoxMech(state, if (idle) null else actions, m, Modifier.slot(478f, 104f, 473f, mechH(473f)))
                if (!idle) MusicBoxKeys(state, actions, Modifier.areaSized(292f, 408f, 384f, 90f)) else Status(this, 292f, 384f, top = 408f)
            }
        }
    }

    @Composable
    fun Tabletop(hinge: HingeBand?) {
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
            val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
            ArtBoard(968f, 353f, Modifier.height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))) {
                MusicBoxLid(state, Modifier.slot(224f, 20f, 520f, lidH(520f)))
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                MusicBoxMech(state, if (idle) null else actions, m, Modifier.slot(150f, 27f, 506f, mechH(506f)))
                if (!idle) MusicBoxKeys(state, actions, Modifier.areaSized(680f, 93f, 250f, 96f)) else Status(this, 680f, 260f, top = 60f)
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { idle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                MusicBoxLid(state, Modifier.slot(16f, 8f, 340f, lidH(340f)))
                MusicBoxMech(state, if (idle) null else actions, m, Modifier.slot(372f, 8f, 352f, mechH(352f)))
                if (!idle) MusicBoxKeys(state, actions, Modifier.areaSized(200f, 240f, 335f, 84f)) else Status(this, 200f, 335f, top = 232f)
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                MusicBoxLid(state, Modifier.slot(16f, 20f, 308f, lidH(308f)))
                if (noAccess) {
                    Status(this, 16f, 308f, bottom = 30f)
                } else {
                    MusicBoxMech(state, if (idle) null else actions, m, Modifier.slot(16f, 216f, 320f, mechH(320f)))
                    if (!idle) MusicBoxKeys(state, actions, Modifier.areaSized(16f, 420f, 308f, 84f)) else Status(this, 16f, 308f, bottom = 30f)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Frozen frames for widgets

/** A frozen cylinder position per song (pins mid-turn, a few teeth lit). */
fun boxStillTurns(trackKey: String?): Float = 0.31f + PseudoSignal.seedFor(trackKey) * 0.173f

/** A frozen governor angle per song. */
fun boxStillGovernor(trackKey: String?): Float = PseudoSignal.seedFor(trackKey) * 61f % 180f

/** A walnut table top with grain (widget chassis). */
fun DrawScope.drawWalnutPanel(t: MusicBoxTokens) {
    drawRect(lerp(t.walnut, Color.Black, 0.22f))
    var y = 0f
    var i = 0
    while (y < size.height) {
        val wv = sin(i * 2.3f) * 3f
        val p = Path().apply {
            moveTo(0f, y)
            cubicTo(size.width * 0.3f, y + wv, size.width * 0.7f, y - wv, size.width, y + wv * 0.4f)
        }
        drawPath(p, t.grain, style = Stroke(if (i % 3 == 0) 2f else 0.8f))
        y += 5f + (i * 7 % 5)
        i++
    }
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent, Color.Black.copy(alpha = 0.18f))))
}

/** A cream tune card with a ruled double border (widget title column). */
fun DrawScope.drawTuneCardPanel(t: MusicBoxTokens) {
    drawRect(Color.Black.copy(alpha = 0.3f), Offset(0f, 2f), size)
    drawRect(t.tuneCard, size = size)
    drawRect(t.inkSoft.copy(alpha = 0.7f), Offset(4f, 4f), Size(size.width - 8f, size.height - 8f), style = Stroke(1f))
    drawRect(t.inkSoft.copy(alpha = 0.4f), Offset(7f, 7f), Size(size.width - 14f, size.height - 14f), style = Stroke(0.6f))
}

/** Widget mechanism: lever at playing / stop, lit teeth only while playing. */
fun DrawScope.drawMusicBoxMechStill(t: MusicBoxTokens, trackKey: String?, progress: Float, durationMs: Long, status: PlaybackStatus, words: BoxWords) {
    val idle = status == PlaybackStatus.Idle || status == PlaybackStatus.PermissionMissing
    val playing = status == PlaybackStatus.Playing
    drawMusicBoxMech(
        t, boxPins(trackKey), boxStillTurns(trackKey), boxStillGovernor(trackKey), lit = playing,
        lever = if (playing) 1f else 0f, key = 1f, slider = if (idle) 0f else progress,
        time = if (idle) "--:--" else mm2((progress * durationMs).toLong()),
        leverLabel = when { idle -> words.stopped; playing -> words.playing; else -> words.stop },
        words = words,
    )
}
