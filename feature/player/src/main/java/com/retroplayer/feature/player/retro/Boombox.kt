package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.BoomboxTokens
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.vividAccent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/*
 * Boombox (DESIGN.md 16.3): a silver or black ghetto-blaster-style stereo, an original design.
 * Speakers pulse on the engine's beat, the door shows the v1 cassette, the LED EQ doubles as
 * the seek bar, and one accent stripe takes its colour from the album art.
 */

private const val CONE_PULSE = 0.035f
private const val KEY_PRESS_MS = 300L
private const val EQ_SWEEP_MS = 500
private const val EQ_BANDS = 7
private const val EQ_SEGMENTS = 10

private val BoomItalic = android.graphics.Typeface.create("sans-serif-condensed", android.graphics.Typeface.BOLD_ITALIC)
/** Stands in for Barlow 800 italic (device fonts only). */
private val BoomTitleFont = FontFamily(Typeface(BoomItalic))

internal object BoomboxRenderer : ThemeRenderer {
    override val heroAspect = 460f / 900f
    override val shareStory = HeroSlot(24f, 190f, 492f)
    override val sharePost = HeroSlot(14f, 190f, 316f)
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
        val accent = rememberBoomAccent(state.art)
        val sweep = rememberEqSweep(state.trackKey, motion.animate)
        val b = BoomScreen(state, actions, audio, accent, sweep, motion.animate)
        when (layout) {
            PlayerLayout.InnerPortrait -> b.Portrait()
            PlayerLayout.InnerLandscape -> b.Landscape()
            PlayerLayout.Tabletop -> b.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> b.CoverLandscape()
            PlayerLayout.Minimal -> b.Split()
            else -> b.Cover()
        }
    }

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleBoomState)
        val audio = rememberPseudoAudio(s.trackKey, s.status, motion.animate)
        val accent = rememberBoomAccent(s.art)
        FullBoombox(s, audio, accent, null, motion.animate, actions = null, modifier = modifier.width(width).height(width * heroAspect))
    }

    @Composable
    override fun ShareExtras(state: PlayerUiState, story: Boolean, d: (Float) -> Dp) {
        if (!story) return
        val t = boomTokens()
        val accent = rememberBoomAccent(state.art)
        val levels = PseudoSignal.frozen(state.trackKey).bands(EQ_BANDS, PseudoSignal.frozenTime(state.trackKey))
        Canvas(Modifier.offset(d(24f), d(470f)).size(d(492f), d(120f))) {
            drawBoomEq(t, levels, accent, state.progress, labels = true)
        }
    }
}

private val SampleBoomState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 64_000, durationMs = 214_000, trackKey = "boombox-sample",
)

@Composable
private fun boomTokens(): BoomboxTokens = LocalRetroStyle.current.tokens as BoomboxTokens

/** The accent stripe colour: the art's vivid colour, or the red fallback. */
@Composable
fun rememberBoomAccent(art: ImageBitmap?): Color {
    val fallback = boomTokens().fallbackAccent
    val accent by produceState(fallback, art, fallback) {
        value = if (art == null) fallback else withContext(Dispatchers.Default) {
            runCatching { vividAccent(art.asAndroidBitmap()) }.getOrNull()
        } ?: fallback
    }
    return accent
}

/** 0..1 sweep across the EQ after a track change (500 ms), or null when idle. */
@Composable
private fun rememberEqSweep(trackKey: String, animate: Boolean): Animatable<Float, *> {
    val sweep = remember { Animatable(-1f) }
    var lastKey by remember { mutableStateOf(trackKey) }
    LaunchedEffect(trackKey) {
        if (trackKey == lastKey) return@LaunchedEffect
        lastKey = trackKey
        if (!animate) return@LaunchedEffect
        sweep.snapTo(0f)
        sweep.animateTo(1f, tween(EQ_SWEEP_MS))
        sweep.snapTo(-1f)
    }
    return sweep
}

// ---------------------------------------------------------------------------------------------
// Speaker

@Composable
private fun BoomSpeaker(audio: PseudoAudio, accent: Color, animate: Boolean, playing: Boolean, modifier: Modifier = Modifier) {
    val t = boomTokens()
    Canvas(modifier.clearAndSetSemantics { }) {
        val beat = if (animate && playing) audio.beat(audio.time.value) else 0f
        val pulse = 1f + CONE_PULSE * beat * audio.energy.value
        drawBoomSpeaker(t, accent, pulse, glow = if (t.rimGlow) beat * audio.energy.value else 0f)
    }
}

/** A speaker at the full DrawScope size (square): chrome rim, cone (scaled by [pulse]), grille. */
fun DrawScope.drawBoomSpeaker(t: BoomboxTokens, accent: Color, pulse: Float, glow: Float = 0f) {
    val r = size.minDimension / 2
    val c = center
    val k = r / 135f
    if (glow > 0.02f) {
        for (i in 3 downTo 1) drawCircle(accent.copy(alpha = 0.14f * glow * i), r + i * 2.5f * k, c, style = Stroke(5f * k))
    }
    drawCircle(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.25f), r, c + Offset(0f, 4f * k))
    drawCircle(Brush.sweepGradient(t.speakerRim, c), r, c)
    drawCircle(Color.Black.copy(alpha = 0.35f), r, c, style = Stroke(1f * k))
    val inner = 118f * k
    drawCircle(Color.Black.copy(alpha = 0.45f), inner + 2f * k, c)
    // Cone: surround, cone, dust cap; all pulse together.
    scale(pulse, c) {
        drawCircle(Brush.radialGradient(listOf(t.cone[0], t.cone[1]), center = c, radius = inner), inner, c)
        drawCircle(Color.White.copy(alpha = 0.06f), 108f * k, c, style = Stroke(6f * k))
        for (rr in listOf(90f, 72f, 56f)) drawCircle(Color.Black.copy(alpha = 0.22f), rr * k, c, style = Stroke(1.2f * k))
        drawCircle(Brush.radialGradient(listOf(t.cone[0].copy(alpha = 1f), Color.Black), center = c - Offset(8f * k, 10f * k), radius = 44f * k), 34f * k, c)
        drawCircle(Color.White.copy(alpha = 0.14f), 34f * k, c, style = Stroke(1f * k))
    }
    // Perforated grille in front of the cone.
    clipPath(Path().apply { addOval(Rect(c, inner)) }) {
        val step = 8f * k
        var y = c.y - inner
        var row = 0
        while (y < c.y + inner) {
            var x = c.x - inner + if (row % 2 == 0) 0f else step / 2
            while (x < c.x + inner) {
                drawCircle(Color.White.copy(alpha = if (t.isDark) 0.07f else 0.12f), 1.5f * k, Offset(x, y))
                x += step
            }
            y += step * 0.87f
            row++
        }
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent), center = c - Offset(40f * k, 50f * k), radius = inner), inner, c)
    }
    drawCircle(Color.White.copy(alpha = if (t.isDark) 0.18f else 0.55f), inner + 1f * k, c, style = Stroke(1.2f * k))
}

// ---------------------------------------------------------------------------------------------
// Tape door (base 300 x 200): the v1 cassette in a window, sticker strip with art and title

private const val DOOR_W = 300f
private const val DOOR_H = 200f
// The cassette's own window (328 x 144 of its 400 x 260 base) fills this rect.
private val DoorWindow = Rect(30f, 14f, 270f, 119f)
private val CassetteW = DoorWindow.width * 400f / 328f

@Composable
private fun BoomDoor(state: PlayerUiState, animate: Boolean, modifier: Modifier = Modifier) {
    val t = boomTokens()
    val loading = stringResource(R.string.boom_loading_tape)
    val nothing = stringResource(R.string.retro_nothing_playing)
    val startSong = stringResource(R.string.boom_start_song)
    val openArt = rememberArtSheet(state)
    BoxWithConstraints(modifier.clickable(enabled = state.art != null && !state.isIdle, onClick = openArt)) {
        val k = maxWidth.value / DOOR_W
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            drawBoomDoorPanel(t)
            drawBoomSticker(
                t, art = if (state.isIdle) null else state.art,
                title = if (state.isIdle) nothing else state.title,
                artist = when {
                    state.isIdle -> startSong
                    state.status == PlaybackStatus.Buffering -> loading
                    else -> state.artist
                },
            )
        }
        CassettePlayer(
            t.cassette,
            progress = if (state.isIdle) 0f else state.progress,
            isPlaying = state.status == PlaybackStatus.Playing,
            bare = true,
            animate = animate,
            modifier = Modifier.offset(((DoorWindow.left - CassetteW * 36f / 400f) * k).dp, ((DoorWindow.top - CassetteW * 34f / 400f) * k).dp).width((CassetteW * k).dp).clearAndSetSemantics { },
        )
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) { drawBoomDoorGlass() }
    }
}

/** Door panel, recessed window frame. Shared with widgets. */
fun DrawScope.drawBoomDoorPanel(t: BoomboxTokens) {
    val k = size.width / DOOR_W
    drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(0f, 3f * k), size, CornerRadius(12f * k))
    drawRoundRect(Brush.verticalGradient(t.door), size = size, cornerRadius = CornerRadius(12f * k))
    drawRoundRect(Color.White.copy(alpha = if (t.isDark) 0.08f else 0.5f), Offset(1f * k, 1f * k), Size(size.width - 2f * k, size.height - 2f * k), CornerRadius(11f * k), style = Stroke(1.2f * k))
    val w = Rect(DoorWindow.left * k - 6f * k, DoorWindow.top * k - 4f * k, DoorWindow.right * k + 6f * k, DoorWindow.bottom * k + 4f * k)
    drawRoundRect(Color.Black.copy(alpha = 0.55f), w.topLeft, w.size, CornerRadius(10f * k))
}

/** The window's reflection over the cassette. */
private fun DrawScope.drawBoomDoorGlass() {
    val k = size.width / DOOR_W
    val w = Rect(DoorWindow.left * k - 6f * k, DoorWindow.top * k - 4f * k, DoorWindow.right * k + 6f * k, DoorWindow.bottom * k + 4f * k)
    drawRoundRect(
        Brush.linearGradient(0f to Color.White.copy(alpha = 0.16f), 0.4f to Color.Transparent, start = w.topLeft, end = w.bottomRight),
        w.topLeft, w.size, CornerRadius(10f * k),
    )
}

/** Sticker strip under the window: art 36 (unaltered), italic title and artist. */
fun DrawScope.drawBoomSticker(t: BoomboxTokens, art: ImageBitmap?, title: String, artist: String) {
    val k = size.width / DOOR_W
    val strip = Rect(24f * k, 136f * k, 276f * k, 184f * k)
    drawRoundRect(t.sticker, strip.topLeft, strip.size, CornerRadius(4f * k))
    val a = Rect(strip.left + 5f * k, strip.top + 5f * k, strip.left + 43f * k, strip.top + 43f * k)
    if (art != null) {
        clipPath(roundRectPath(a, 2f * k)) {
            drawImage(art, dstOffset = IntOffset(a.left.toInt(), a.top.toInt()), dstSize = IntSize(a.width.toInt(), a.height.toInt()))
        }
    } else {
        drawRoundRect(t.stickerInk.copy(alpha = 0.12f), a.topLeft, a.size, CornerRadius(2f * k))
    }
    val textX = a.right + 10f * k
    val maxW = strip.right - 8f * k - textX
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.stickerInk.toArgb()
        typeface = BoomItalic
        textSize = 15f * k
    }
    drawContext.canvas.nativeCanvas.drawText(fitText(title, paint, maxW), textX, strip.top + 21f * k, paint)
    paint.textSize = 11.5f * k
    paint.color = t.stickerInk.copy(alpha = 0.7f).toArgb()
    drawContext.canvas.nativeCanvas.drawText(fitText(artist, paint, maxW), textX, strip.top + 38f * k, paint)
}

internal fun fitText(text: String, paint: android.graphics.Paint, maxW: Float): String {
    if (maxW <= 0f) return ""
    if (paint.measureText(text) <= maxW) return text
    var end = text.length
    while (end > 0 && paint.measureText(text.substring(0, end) + "…") > maxW) end--
    return text.substring(0, end).trimEnd() + "…"
}

// ---------------------------------------------------------------------------------------------
// LED EQ: 7 bands x 10 segments; the line underneath is the seek control

@Composable
private fun BoomEq(
    state: PlayerUiState,
    audio: PseudoAudio,
    accent: Color,
    sweep: Float,
    animate: Boolean,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
) {
    val t = boomTokens()
    var drag by remember { mutableStateOf<Float?>(null) }
    val canSeek = onSeek != null && state.canSeek && state.durationMs > 0 && !state.isIdle
    val desc = stringResource(R.string.boom_eq_desc)
    BoxWithConstraints(modifier) {
        val labels = maxHeight >= 90.dp && maxWidth >= 240.dp
        Canvas(
            Modifier.fillMaxSize()
                .then(if (canSeek) Modifier.semantics { contentDescription = desc } else Modifier.clearAndSetSemantics { })
                .then(
                    if (canSeek) {
                        Modifier
                            .pointerInput(state.durationMs) {
                                detectTapGestures { o -> onSeek?.invoke((eqFraction(o.x, size.width.toFloat()) * state.durationMs).toLong()) }
                            }
                            .pointerInput(state.durationMs) {
                                detectHorizontalDragGestures(
                                    onDragStart = { o -> drag = eqFraction(o.x, size.width.toFloat()) },
                                    onDragEnd = { drag?.let { onSeek?.invoke((it * state.durationMs).toLong()) }; drag = null },
                                    onDragCancel = { drag = null },
                                ) { change, _ ->
                                    change.consume()
                                    drag = eqFraction(change.position.x, size.width.toFloat())
                                }
                            }
                    } else Modifier,
                ),
        ) {
            val time = audio.time.value
            val levels = if (state.status == PlaybackStatus.Buffering) FloatArray(EQ_BANDS) else audio.bands(EQ_BANDS, time)
            val chase = if (state.status == PlaybackStatus.Buffering) ((if (animate) time else 0f) * 14f).toInt() % (EQ_BANDS * EQ_SEGMENTS) else null
            drawBoomEq(t, levels, accent, drag ?: state.progress, labels = labels, chase = chase, sweep = sweep.takeIf { it >= 0f })
        }
    }
}

private fun eqFraction(x: Float, w: Float): Float {
    val pad = w * 0.04f
    return ((x - pad) / (w - 2 * pad)).coerceIn(0f, 1f)
}

/** The EQ at the full DrawScope size. Shared with widgets and share cards. */
fun DrawScope.drawBoomEq(
    t: BoomboxTokens,
    levels: FloatArray,
    accent: Color,
    progress: Float,
    labels: Boolean = false,
    chase: Int? = null,
    sweep: Float? = null,
    showProgress: Boolean = true,
) {
    val r = CornerRadius(min(8.dp.toPx(), size.height * 0.08f))
    drawRoundRect(Color.Black.copy(alpha = 0.35f), Offset(0f, 2.dp.toPx()), size, r)
    drawRoundRect(t.eqPanel, size = size, cornerRadius = r)
    drawRoundRect(Color.White.copy(alpha = 0.08f), size = size, cornerRadius = r, style = Stroke(1.dp.toPx()))
    val pad = size.width * 0.04f
    val labelH = if (labels) min(16.dp.toPx(), size.height * 0.16f) else 0f
    val lineH = if (showProgress) min(14.dp.toPx(), size.height * 0.16f) else 0f
    val top = size.height * 0.1f
    val bottom = size.height - lineH - labelH - size.height * 0.06f
    val bandW = (size.width - 2 * pad) / EQ_BANDS
    val segGap = max(1.5f, (bottom - top) * 0.025f)
    val segH = ((bottom - top) - segGap * (EQ_SEGMENTS - 1)) / EQ_SEGMENTS
    for (b in 0 until EQ_BANDS) {
        var level = levels.getOrElse(b) { 0f }
        if (sweep != null) level = max(level, (1f - abs(b / (EQ_BANDS - 1f) - sweep) * 3f).coerceIn(0f, 1f))
        val lit = (level * EQ_SEGMENTS + 0.25f).toInt().coerceIn(0, EQ_SEGMENTS)
        val x = pad + b * bandW + bandW * 0.14f
        val w = bandW * 0.72f
        for (s in 0 until EQ_SEGMENTS) {
            val y = bottom - (s + 1) * segH - s * segGap
            val on = s < lit
            val chaseOn = chase != null && chase == b * EQ_SEGMENTS + s
            val c = when {
                chaseOn -> accent
                !on -> t.eqOff
                s >= 8 -> t.eqRed
                s >= 6 -> t.eqYellow
                else -> t.eqGreen
            }
            if (on || chaseOn) drawRoundRect(c.copy(alpha = 0.25f), Offset(x - 1.5f, y - 1.5f), Size(w + 3f, segH + 3f), CornerRadius(2f))
            drawRoundRect(c, Offset(x, y), Size(w, segH), CornerRadius(1.5f))
        }
    }
    if (labels) {
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = t.eqLabel.toArgb()
            textSize = labelH * 0.7f
            typeface = BoomItalic
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val names = listOf("60", "150", "400", "1K", "2.4K", "6K", "15K")
        for (b in 0 until EQ_BANDS) {
            drawContext.canvas.nativeCanvas.drawText(names[b], pad + (b + 0.5f) * bandW, bottom + labelH * 0.85f, paint)
        }
    }
    if (showProgress) {
        val y = size.height - size.height * 0.06f - lineH / 2
        val x0 = pad
        val x1 = size.width - pad
        drawLine(Color.White.copy(alpha = 0.16f), Offset(x0, y), Offset(x1, y), 2.dp.toPx(), StrokeCap.Round)
        val px = x0 + (x1 - x0) * progress.coerceIn(0f, 1f)
        drawLine(accent, Offset(x0, y), Offset(px, y), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(accent, min(5.dp.toPx(), lineH * 0.45f), Offset(px, y))
    }
}

// ---------------------------------------------------------------------------------------------
// Piano keys: REW / PLAY / STOP / FF. Pressed key is shorter with an accent top edge.

@Composable
private fun BoomKeys(state: PlayerUiState, actions: PlayerActions?, accent: Color, modifier: Modifier = Modifier) {
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    BoxWithConstraints(modifier) {
        val gap = maxWidth * 0.015f
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            val mod = Modifier.weight(1f).fillMaxHeight()
            BoomKey(IconPaths.FAST_REWIND, stringResource(R.string.reel_rew), stringResource(R.string.cd_previous), false, accent, actions?.onPrevious, mod, momentary = true, enabled = state.canPrevious)
            BoomKey(IconPaths.PLAY, stringResource(R.string.reel_play), stringResource(R.string.cd_play), playing, accent, actions?.onPlay, mod, accentIcon = true)
            BoomKey(IconPaths.STOP, stringResource(R.string.reel_stop), stringResource(R.string.reel_stop_desc), false, accent, actions?.onPause, mod, momentary = true)
            BoomKey(IconPaths.FAST_FORWARD, stringResource(R.string.reel_ff), stringResource(R.string.cd_next), false, accent, actions?.onNext, mod, momentary = true, enabled = state.canNext)
        }
    }
}

@Composable
private fun BoomKey(
    icon: String,
    label: String,
    description: String,
    latched: Boolean,
    accent: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier,
    momentary: Boolean = false,
    enabled: Boolean = true,
    accentIcon: Boolean = false,
) {
    val t = boomTokens()
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var tapped by remember { mutableStateOf(false) }
    val down by animateFloatAsState(if (latched || tapped) 1f else 0f, tween(90), label = "key")
    Canvas(
        modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .semantics {
                            contentDescription = description
                            if (!momentary) stateDescription = if (latched) "Pressed" else "Not pressed"
                        }
                        .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, role = Role.Button) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                            if (momentary) {
                                tapped = true
                                scope.launch { delay(KEY_PRESS_MS); tapped = false }
                            }
                            onClick()
                        }
                } else Modifier.clearAndSetSemantics { },
            ),
    ) {
        drawBoomKey(t, label, icon, down, accent, alpha = if (enabled) 1f else 0.45f, accentIcon = accentIcon)
    }
}

/** A key at the full DrawScope size; [down] 0..1; [icon] draws the icon at size s in colour c. */
fun DrawScope.drawBoomKey(t: BoomboxTokens, label: String, icon: String?, down: Float, accent: Color, alpha: Float = 1f, accentIcon: Boolean = false) {
    val w = size.width
    val h = size.height
    val drop = h * 0.14f * down
    val faceH = h - h * 0.08f - drop
    val top = drop
    val rr = RoundRect(Rect(0f, top, w, top + faceH), CornerRadius(w * 0.06f), CornerRadius(w * 0.06f), CornerRadius(w * 0.14f), CornerRadius(w * 0.14f))
    val edge = RoundRect(Rect(0f, top + h * 0.05f, w, top + faceH + h * 0.08f * (1 - down * 0.6f)), CornerRadius(w * 0.06f), CornerRadius(w * 0.06f), CornerRadius(w * 0.14f), CornerRadius(w * 0.14f))
    drawPath(Path().apply { addRoundRect(edge) }, Color.Black.copy(alpha = 0.3f * (1 - down * 0.5f)))
    drawPath(Path().apply { addRoundRect(edge) }, t.keyEdge)
    drawPath(Path().apply { addRoundRect(rr) }, Brush.verticalGradient(t.keyFace, startY = top, endY = top + faceH))
    drawPath(Path().apply { addRoundRect(rr) }, Color.White.copy(alpha = if (t.isDark) 0.08f else 0.6f), style = Stroke(1f))
    if (down > 0.5f) drawRect(accent, Offset(w * 0.06f, top), Size(w * 0.88f, max(2f, h * 0.05f)))
    val ink = t.keyInk.copy(alpha = t.keyInk.alpha * alpha)
    val s = min(w * 0.36f, faceH * 0.36f)
    if (icon != null) {
        drawIcon(icon, Offset((w - s) / 2, if (label.isBlank()) top + (faceH - s) / 2 else top + faceH * 0.2f), s, ink)
    }
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = ink.toArgb()
        typeface = BoomItalic
        textSize = min(w * 0.18f, faceH * 0.2f)
        letterSpacing = 0.1f
        textAlign = android.graphics.Paint.Align.CENTER
    }
    drawContext.canvas.nativeCanvas.drawText(label, w / 2, top + faceH * 0.84f, paint)
}

// ---------------------------------------------------------------------------------------------
// The whole boombox (base 900 x 460)

private val BoomSpeakers = listOf(Rect(30f, 140f, 300f, 410f), Rect(600f, 140f, 870f, 410f))
private val BoomDoorRect = Rect(315f, 130f, 585f, 310f)
private val BoomEqRect = Rect(315f, 322f, 585f, 430f)
private val BoomKeysRect = Rect(306f, 46f, 594f, 106f)

@Composable
private fun FullBoombox(
    state: PlayerUiState,
    audio: PseudoAudio,
    accent: Color,
    sweep: Animatable<Float, *>?,
    animate: Boolean,
    actions: PlayerActions?,
    modifier: Modifier = Modifier,
) {
    val t = boomTokens()
    val playing = state.status == PlaybackStatus.Playing
    BoxWithConstraints(modifier) {
        val k = maxWidth.value / 900f
        fun Modifier.at(r: Rect) = offset((r.left * k).dp, (r.top * k).dp).size((r.width * k).dp, (r.height * k).dp)
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) { drawBoomBody(t, accent) }
        for (r in BoomSpeakers) BoomSpeaker(audio, accent, animate, playing, Modifier.at(r))
        BoomDoor(state, animate, Modifier.at(BoomDoorRect))
        if (state.isIdle) {
            Canvas(Modifier.at(BoomEqRect).clearAndSetSemantics { }) { drawBoomEq(t, FloatArray(EQ_BANDS), accent, 0f, showProgress = false) }
        } else {
            BoomEq(state, audio, accent, sweep?.value ?: -1f, animate, Modifier.at(BoomEqRect), onSeek = actions?.onSeek)
        }
        BoomKeys(state, actions, accent, Modifier.at(BoomKeysRect))
    }
}

/** Handle, body, inset edge, accent stripe and brand text (everything static). */
fun DrawScope.drawBoomBody(t: BoomboxTokens, accent: Color) {
    val k = size.width / 900f
    fun p(x: Float, y: Float) = Offset(x * k, y * k)
    // Handle
    val handle = Path().apply {
        moveTo(p(230f, 44f).x, p(230f, 44f).y)
        lineTo(p(230f, 14f).x, p(230f, 14f).y)
        lineTo(p(670f, 14f).x, p(670f, 14f).y)
        lineTo(p(670f, 44f).x, p(670f, 44f).y)
    }
    drawPath(handle, Color.Black.copy(alpha = 0.3f), style = Stroke(18f * k, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    drawPath(handle, t.handle, style = Stroke(15f * k, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    drawPath(handle, Color.White.copy(alpha = 0.25f), style = Stroke(3f * k, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    // Body
    val body = Rect(0f, 34f * k, size.width, size.height)
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.55f else 0.25f), body.topLeft + Offset(0f, 6f * k), body.size, CornerRadius(34f * k))
    drawRoundRect(Brush.verticalGradient(t.body, startY = body.top, endY = body.bottom), body.topLeft, body.size, CornerRadius(34f * k))
    drawRoundRect(t.bodyEdge, body.topLeft + Offset(4f * k, 4f * k), Size(body.width - 8f * k, body.height - 8f * k), CornerRadius(30f * k), style = Stroke(2f * k))
    // Accent stripe across the face, behind the speakers.
    drawRect(accent, p(18f, 116f), Size(864f * k, 9f * k))
    drawRect(Color.White.copy(alpha = 0.25f), p(18f, 116f), Size(864f * k, 2f * k))
    // Brand
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.label.toArgb()
        typeface = BoomItalic
        textSize = 22f * k
        letterSpacing = 0.12f
    }
    drawContext.canvas.nativeCanvas.drawText("RETROPLAYER", 44f * k, 96f * k, paint)
    paint.textSize = 13f * k
    paint.textAlign = android.graphics.Paint.Align.RIGHT
    drawContext.canvas.nativeCanvas.drawText("STEREO · AM/FM · CASSETTE", 856f * k, 96f * k, paint)
    // Door / EQ recesses
    for (r in listOf(BoomDoorRect, BoomEqRect)) {
        drawRoundRect(Color.Black.copy(alpha = 0.2f), p(r.left - 4f, r.top - 4f), Size((r.width + 8f) * k, (r.height + 8f) * k), CornerRadius(14f * k))
    }
}

// ---------------------------------------------------------------------------------------------
// Title

@Composable
private fun BoomTitle(state: PlayerUiState, size: Int, modifier: Modifier = Modifier, art: Dp? = null, maxLines: Int = 1) {
    val kicker = stringResource(
        when (state.status) {
            PlaybackStatus.Buffering -> R.string.boom_kicker_buffering
            PlaybackStatus.Idle -> R.string.boom_kicker_idle
            PlaybackStatus.PermissionMissing -> R.string.scope_kicker_access
            else -> R.string.boom_kicker_playing
        },
    )
    val body = stringResource(if (state.status == PlaybackStatus.PermissionMissing) R.string.retro_access_body else R.string.retro_idle_body)
    val openArt = rememberArtSheet(state)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val a = state.art
        if (art != null && a != null && !state.isIdle) {
            Image(
                a, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop,
                modifier = Modifier.size(art).shadow(8.dp, RoundedCornerShape(6.dp)).clip(RoundedCornerShape(6.dp)).clickable(onClick = openArt),
            )
        }
        RetroTitleBlock(
            kicker = kicker,
            title = if (state.isIdle) stringResource(R.string.retro_nothing_playing) else state.title,
            artistLine = if (state.isIdle) body else state.artistLine,
            titleStyle = TextStyle(fontFamily = BoomTitleFont, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = size.sp, lineHeight = (size + 4).sp),
            kickerStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.em),
            artistStyle = TextStyle(fontSize = 17.sp, lineHeight = 23.sp),
            maxTitleLines = maxLines,
            modifier = Modifier.weight(1f),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 16.3). Board y is measured below the top bar (design y - 96).

private class BoomScreen(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val audio: PseudoAudio,
    val accent: Color,
    val sweep: Animatable<Float, *>,
    val animate: Boolean,
) {
    val playing get() = state.status == PlaybackStatus.Playing

    /** EQ + keys, or the idle CTAs / access card in their place (bottom of the board). */
    @Composable
    fun EqAndKeys(board: BoardScope, eq: Rect?, keys: Rect, statusX: Float, statusW: Float, statusBottom: Float) = with(board) {
        when (state.status) {
            PlaybackStatus.Idle -> IdleControls(actions, Modifier.align(Alignment.BottomStart).area(statusX, 0f, statusW).padding(bottom = u(statusBottom)))
            PlaybackStatus.PermissionMissing -> AccessCard(stringResource(R.string.boom_access_body), actions, Modifier.align(Alignment.BottomStart).area(statusX, 0f, statusW).padding(bottom = u(statusBottom)))
            else -> {
                if (eq != null) BoomEq(state, audio, accent, sweep.value, animate, Modifier.slot(eq.left, eq.top, eq.width, eq.height), onSeek = actions.onSeek)
                BoomKeys(state, actions, accent, Modifier.slot(keys.left, keys.top, keys.width, keys.height))
            }
        }
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                BoomSpeaker(audio, accent, animate, playing, Modifier.slot(112f, 4f, 240f, 240f))
                BoomDoor(state, animate, Modifier.slot(82f, 250f, 300f, 200f))
                EqAndKeys(this, Rect(16f, 470f, 449f, 540f), Rect(16f, 559f, 449f, 623f), 16f, 433f, 16f)
            }
        }
    }

    @Composable
    fun Portrait() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(730f, 872f, Modifier.weight(1f)) {
                FullBoombox(state, audio, accent, sweep, animate, actions = null, modifier = Modifier.slot(32f, 8f, 666f, 340f))
                BoomTitle(state, 34, Modifier.area(32f, 380f, 666f), art = u(120f), maxLines = 2)
                EqAndKeys(this, Rect(32f, 524f, 698f, 654f), Rect(32f, 744f, 698f, 832f), 32f, 666f, 40f)
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                // The boombox's own keys and EQ are the controls here.
                FullBoombox(state, audio, accent, sweep, animate, actions = actions, modifier = Modifier.slot(24f, 8f, 920f, 470f))
                if (state.isIdle) {
                    BoomTitle(state, 30, Modifier.area(24f, 504f, 440f), maxLines = 2)
                    Box(Modifier.align(Alignment.BottomEnd).padding(end = u(24f), bottom = u(16f)).width(u(420f))) {
                        if (state.status == PlaybackStatus.PermissionMissing) AccessCard(stringResource(R.string.boom_access_body), actions)
                        else IdleControls(actions)
                    }
                } else {
                    BoomTitle(state, 30, Modifier.area(24f, 504f, 920f), art = u(72f))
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
                FullBoombox(state, audio, accent, sweep, animate, actions = null, modifier = Modifier.slot(164f, 16f, 640f, 327f))
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                BoomTitle(state, 30, Modifier.area(40f, if (state.isIdle) 18f else 133f, 500f), art = u(64f))
                EqAndKeys(this, Rect(568f, 18f, 928f, 168f), Rect(40f, 18f, 540f, 106f), 520f, 408f, 24f)
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                BoomSpeaker(audio, accent, animate, playing, Modifier.slot(16f, 24f, 230f, 230f))
                BoomDoor(state, animate, Modifier.slot(262f, 8f, 270f, 180f))
                if (state.isIdle) {
                    Box(Modifier.align(Alignment.TopStart).area(546f, 8f, 173f)) {
                        if (state.status == PlaybackStatus.PermissionMissing) AccessCard(stringResource(R.string.boom_access_body), actions)
                        else IdleControls(actions)
                    }
                } else {
                    EqAndKeys(this, Rect(546f, 8f, 719f, 128f), Rect(262f, 204f, 719f, 268f), 262f, 457f, 12f)
                }
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                BoomDoor(state, animate, Modifier.slot(16f, 36f, 308f, 205f))
                if (!state.isIdle) BoomSpeaker(audio, accent, animate, playing, Modifier.slot(110f, 352f, 120f, 120f))
                EqAndKeys(this, Rect(16f, 256f, 324f, 346f), Rect(16f, 480f, 324f, 544f), 16f, 308f, 16f)
            }
        }
    }
}

/** A frozen boombox for widgets / share: cones at rest (or mid-pulse), EQ frozen. */
fun DrawScope.drawBoomStill(
    t: BoomboxTokens, accent: Color, playing: Boolean, trackKey: String?,
    progress: Float = 0f, art: ImageBitmap? = null, title: String = "", artist: String = "",
    measurer: androidx.compose.ui.text.TextMeasurer? = null,
) {
    drawBoomBody(t, accent)
    val k = size.width / 900f
    val signal = PseudoSignal.frozen(trackKey)
    val time = PseudoSignal.frozenTime(trackKey)
    fun at(r: Rect, block: DrawScope.() -> Unit) = inset(r.left * k, r.top * k, size.width - r.right * k, size.height - r.bottom * k, block)
    for (r in BoomSpeakers) at(r) { drawBoomSpeaker(t, accent, if (playing) 1f + CONE_PULSE * 0.7f else 1f) }
    at(BoomEqRect) { drawBoomEq(t, if (playing) signal.bands(EQ_BANDS, time) else FloatArray(EQ_BANDS), accent, 0f, showProgress = false) }
    // Tape door: panel, the v1 cassette (frozen), sticker strip.
    at(BoomDoorRect) {
        val dk = size.width / DOOR_W
        drawBoomDoorPanel(t)
        if (measurer != null) {
            val cw = CassetteW * dk
            translate((DoorWindow.left - CassetteW * 36f / 400f) * dk, (DoorWindow.top - CassetteW * 34f / 400f) * dk) {
                scale(cw / 400f, Offset.Zero) { drawCassetteStill(t.cassette, progress, playing, measurer, bare = true) }
            }
        }
        drawBoomDoorGlass()
        drawBoomSticker(t, art, title, artist)
    }
    // Piano keys (decorative here; the widget has its own buttons).
    at(BoomKeysRect) {
        val gap = size.width * 0.015f
        val kw = (size.width - 3 * gap) / 4
        val icons = listOf(IconPaths.FAST_REWIND, IconPaths.PLAY, IconPaths.STOP, IconPaths.FAST_FORWARD)
        icons.forEachIndexed { i, ic ->
            inset(i * (kw + gap), 0f, size.width - i * (kw + gap) - kw, 0f) {
                drawBoomKey(t, "", ic, down = if (i == 1 && playing) 1f else 0f, accent = accent)
            }
        }
    }
}

const val BOOM_EQ_BANDS = EQ_BANDS
