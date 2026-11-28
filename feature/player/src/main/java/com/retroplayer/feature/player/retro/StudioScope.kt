package com.retroplayer.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoAudio
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.audioviz.rememberPseudoAudio
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.ScopeTokens
import com.retroplayer.core.theme.ThemeOptions
import kotlin.math.max
import kotlin.random.Random

/*
 * Studio Scope (DESIGN.md 15.2): a CRT scope window shows the song as a moving waveform from
 * the Pseudo-Audio Engine, beside a studio control panel.
 */

private const val SCOPE_PAUSED_FLOOR = 0.12f
private const val SCOPE_SEGMENTS = 110
private const val NOISE_MS = 250
private const val DRAW_IN_MS = 400

internal object StudioScopeRenderer : ThemeRenderer {
    override val heroAspect = 300f / 460f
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
        val audio = rememberPseudoAudio(state.trackKey, state.status, motion.animate, SCOPE_PAUSED_FLOOR)
        when (layout) {
            PlayerLayout.InnerPortrait -> ScopeInnerPortrait(state, actions, audio, motion.animate)
            PlayerLayout.InnerLandscape -> ScopeInnerLandscape(state, actions, audio, motion.animate)
            PlayerLayout.Tabletop -> ScopeTabletop(state, actions, audio, motion.animate, hinge)
            PlayerLayout.CoverLandscape -> ScopeCoverLandscape(state, actions, audio, motion.animate)
            PlayerLayout.Minimal -> ScopeSplit(state, actions, audio, motion.animate)
            else -> ScopeCover(state, actions, audio, motion.animate)
        }
    }

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val key = state?.trackKey ?: "studio-scope-sample"
        val status = when {
            state != null && state.isIdle -> state.status
            playing -> PlaybackStatus.Playing
            else -> PlaybackStatus.Paused
        }
        val audio = rememberPseudoAudio(key, status, motion.animate, SCOPE_PAUSED_FLOOR)
        ScopeScreen(
            state = state ?: SampleScopeState,
            audio = audio,
            animate = motion.animate,
            modifier = modifier.width(width).height(width * heroAspect),
            statusOverride = status,
        )
    }
}

private val SampleScopeState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 78_000, durationMs = 222_000, trackKey = "studio-scope-sample",
)

private val ScopeTitleFont = TextStyle(fontWeight = FontWeight.SemiBold)

private val TopAndSides = WindowInsetsSides.Top + WindowInsetsSides.Horizontal
private val BottomAndSides = WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal

@Composable
private fun scopeTokens(): ScopeTokens = LocalRetroStyle.current.tokens as ScopeTokens

// ---------------------------------------------------------------------------------------------
// Scope window (ScopeScreen)

/**
 * The hero. Draws at any size. Track changes play static noise (~250 ms) then draw the new
 * trace in from the left (~400 ms). Horizontal drag moves the progress cursor (seek).
 */
@Composable
fun ScopeScreen(
    state: PlayerUiState,
    audio: PseudoAudio,
    animate: Boolean,
    modifier: Modifier = Modifier,
    onSeek: ((Long) -> Unit)? = null,
    statusOverride: PlaybackStatus? = null,
) {
    val t = scopeTokens()
    val options = LocalRetroStyle.current.options
    val status = statusOverride ?: state.status
    val idle = status == PlaybackStatus.Idle || status == PlaybackStatus.PermissionMissing
    val buffering = status == PlaybackStatus.Buffering

    // Next / previous: noise, then draw-in.
    val noise = remember { Animatable(0f) }
    val reveal = remember { Animatable(1f) }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (!animate) return@LaunchedEffect
        reveal.snapTo(0f)
        noise.snapTo(1f)
        noise.animateTo(1f, tween(NOISE_MS))
        noise.snapTo(0f)
        reveal.animateTo(1f, tween(DRAW_IN_MS, easing = LinearEasing))
    }

    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val noSignal = stringResource(R.string.scope_no_signal)
    val acquiring = stringResource(R.string.scope_acquiring)
    val ch1 = stringResource(R.string.scope_ch1)
    val description = stringResource(R.string.scope_cd_window)

    Canvas(
        modifier
            .semantics { contentDescription = description }
            .then(
                if (onSeek != null && state.canSeek && state.durationMs > 0 && !idle) {
                    Modifier.pointerInput(state.durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                            onDragEnd = {
                                dragFraction?.let { onSeek((it * state.durationMs).toLong()) }
                                dragFraction = null
                            },
                            onDragCancel = { dragFraction = null },
                        ) { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
                    }
                } else Modifier,
            ),
    ) {
        val time = if (animate) audio.time.value else PseudoSignal.frozenTime(state.trackKey)
        val blinkOn = !animate || ((time * 1000).toInt() / 500) % 2 == 0
        drawScopeWindow(
            t = t,
            options = options,
            wave = if (idle) null else audio.waveform(SCOPE_SEGMENTS, time),
            progress = dragFraction ?: state.progress,
            showCursor = !idle && animate,
            noise = noise.value,
            reveal = reveal.value,
            noiseSeed = (time * 60).toInt(),
            ch1 = ch1,
            centerLabel = when {
                idle -> noSignal
                buffering && blinkOn -> acquiring
                else -> null
            },
        )
    }
}

/** The scope window at the full DrawScope size. Also used for widget and share bitmaps. */
fun DrawScope.drawScopeWindow(
    t: ScopeTokens,
    options: ThemeOptions,
    wave: FloatArray?,
    progress: Float,
    showCursor: Boolean,
    noise: Float = 0f,
    reveal: Float = 1f,
    noiseSeed: Int = 0,
    ch1: String? = "CH 1",
    centerLabel: String? = null,
) {
    val trace = t.trace(options)
    val bezelR = 18.dp.toPx()
    val pad = 10.dp.toPx()
    // Bezel with outer shadow and inner highlight.
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.22f), Offset(0f, 4.dp.toPx()), size, CornerRadius(bezelR))
    drawRoundRect(Brush.verticalGradient(t.bezel), size = size, cornerRadius = CornerRadius(bezelR))
    drawRoundRect(Color.White.copy(alpha = if (t.isDark) 0.08f else 0.45f), Offset(1f, 1f), Size(size.width - 2, size.height - 2), CornerRadius(bezelR), style = Stroke(1.dp.toPx()))

    val screen = Rect(pad, pad, size.width - pad, size.height - pad)
    val sr = 14.dp.toPx()
    val clip = roundRectPath(screen, sr)
    clipPath(clip) {
        drawRect(
            Brush.radialGradient(t.screen, center = screen.center, radius = max(screen.width, screen.height) * 0.7f),
            screen.topLeft, screen.size,
        )
        // Graticule: 10 x 8 divisions, centre axes.
        val line = 1.dp.toPx()
        for (i in 1 until 10) {
            val x = screen.left + screen.width * i / 10
            drawLine(if (i == 5) t.axis else t.grid, Offset(x, screen.top), Offset(x, screen.bottom), line)
        }
        for (j in 1 until 8) {
            val y = screen.top + screen.height * j / 8
            drawLine(if (j == 4) t.axis else t.grid, Offset(screen.left, y), Offset(screen.right, y), line)
        }

        val midY = screen.center.y
        val amp = 0.36f * screen.height
        val stroke = 2.6.dp.toPx()
        if (noise > 0f) {
            // Static: random short dashes in the trace colour.
            val rnd = Random(noiseSeed)
            repeat(90) {
                val x = screen.left + rnd.nextFloat() * screen.width
                val y = screen.top + rnd.nextFloat() * screen.height
                val len = (4 + rnd.nextFloat() * 14).dp.toPx()
                drawLine(trace.copy(alpha = 0.35f + 0.5f * rnd.nextFloat()), Offset(x, y), Offset(x + len, y), 1.6.dp.toPx())
            }
        } else {
            val path = Path()
            if (wave == null) {
                path.moveTo(screen.left, midY)
                path.lineTo(screen.right, midY)
            } else {
                val n = wave.size
                val last = ((n - 1) * reveal).toInt().coerceAtLeast(1)
                for (i in 0..last) {
                    val x = screen.left + screen.width * i / (n - 1)
                    val y = midY - wave[i] * amp
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
            }
            if (t.traceGlow > 0f) {
                drawPath(path, trace.copy(alpha = 0.22f), style = Stroke(stroke + 2 * t.traceGlow.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, trace.copy(alpha = 0.35f), style = Stroke(stroke + t.traceGlow.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawPath(path, trace, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        if (showCursor) {
            val cx = screen.left + screen.width * progress.coerceIn(0f, 1f)
            drawLine(trace.copy(alpha = 0.45f), Offset(cx, screen.top), Offset(cx, screen.bottom), 2.dp.toPx())
        }
        if (ch1 != null) {
            drawLabel(ch1, screen.left + 12.dp.toPx(), screen.top + 22.dp.toPx(), 12.sp.toPx(), trace.copy(alpha = 0.7f), mono = true, bold = false)
        }
        if (centerLabel != null) {
            drawLabel(centerLabel, screen.center.x, midY + 36.dp.toPx(), 15.sp.toPx(), trace, center = true, mono = true, tracking = 0.2f)
        }
        // Scanlines, glare and vignette (static).
        val step = 3.dp.toPx()
        var y = screen.top
        val scan = Color.Black.copy(alpha = 0.07f)
        while (y < screen.bottom) {
            drawLine(scan, Offset(screen.left, y), Offset(screen.right, y), 1.dp.toPx())
            y += step
        }
        drawRect(
            Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
                center = Offset(screen.left + screen.width * 0.22f, screen.top + screen.height * 0.12f),
                radius = max(screen.width, screen.height) * 0.42f,
            ),
            screen.topLeft, screen.size,
        )
        drawRect(
            Brush.radialGradient(
                0.55f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.32f),
                center = screen.center, radius = max(screen.width, screen.height) * 0.72f,
            ),
            screen.topLeft, screen.size,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Control panel pieces

@Composable
private fun ScopePanel(modifier: Modifier = Modifier, padding: Dp = 18.dp, content: @Composable ColumnScope.() -> Unit) {
    val t = scopeTokens()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .shadow(if (t.isDark) 10.dp else 6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(t.panel))
            .border(2.dp, t.case, shape)
            .drawBehind {
                val r = 4.dp.toPx()
                val inset = 8.dp.toPx() + r
                for (c in listOf(Offset(inset, inset), Offset(size.width - inset, inset), Offset(inset, size.height - inset), Offset(size.width - inset, size.height - inset))) {
                    drawCircle(Brush.radialGradient(t.screw, center = c - Offset(r * 0.3f, r * 0.4f), radius = r * 1.6f), r, c)
                    drawLine(Color.Black.copy(alpha = 0.35f), c - Offset(r * 0.6f, 0f), c + Offset(r * 0.6f, 0f), 1.dp.toPx())
                }
            }
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(if (padding < 18.dp) 8.dp else 12.dp),
        content = content,
    )
}

private fun scopeButtonColors(t: ScopeTokens, options: ThemeOptions) = MechColors(
    face = t.buttonFace, edge = t.buttonEdge, ink = t.buttonInk, pressedInk = t.trace(options), led = t.trace(options),
)

@Composable
private fun ScopeButtons(state: PlayerUiState, actions: PlayerActions, height: Dp, modifier: Modifier = Modifier) {
    val t = scopeTokens()
    val colors = scopeButtonColors(t, LocalRetroStyle.current.options)
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MechButton(
            RetroIcons.SkipPrevious, stringResource(R.string.scope_prev), stringResource(R.string.cd_previous), colors,
            actions.onPrevious, Modifier.weight(1f).height(height), enabled = state.canPrevious,
        )
        MechButton(
            if (playing) RetroIcons.Pause else RetroIcons.Play,
            stringResource(if (playing) R.string.scope_pause else R.string.scope_play),
            stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
            colors,
            if (playing) actions.onPause else actions.onPlay,
            Modifier.weight(1f).height(height),
            lit = playing,
            iconSize = 28.dp,
        )
        MechButton(
            RetroIcons.SkipNext, stringResource(R.string.scope_next), stringResource(R.string.cd_next), colors,
            actions.onNext, Modifier.weight(1f).height(height), enabled = state.canNext,
        )
    }
}

/** Elapsed mm:ss in segment digits with an unlit "88:88" ghost; "SYNC" buffering, "--:--" idle. */
@Composable
private fun ScopeReadout(state: PlayerUiState, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    val t = scopeTokens()
    val options = LocalRetroStyle.current.options
    val text = when {
        state.isIdle -> "--:--"
        state.status == PlaybackStatus.Buffering -> "SYnC"
        else -> clockText(state.positionMs)
    }
    Canvas(modifier.height(height).clearAndSetSemantics { }) {
        val r = CornerRadius(8.dp.toPx())
        drawRoundRect(t.readout, cornerRadius = r)
        drawRoundRect(Color.Black.copy(alpha = 0.5f), cornerRadius = r, style = Stroke(2.dp.toPx()))
        val h = size.height * 0.56f
        val ghostText = if (text.length == 4) "8888" else "88:88"
        val w = segmentTextWidth(ghostText, h)
        val o = Offset((size.width - w) / 2, (size.height - h) / 2)
        val ink = t.readoutText(options)
        drawSegmentText(ghostText, o, h, ink.copy(alpha = 0.10f))
        drawSegmentText(text.padStart(ghostText.length, ' '), o, h, ink, glow = 6.dp.toPx() * 0.5f)
    }
}

/** SIGNAL lamp: pill, lit with the lamp colour while playing. [round] = 16 dp round lamp only. */
@Composable
private fun SignalLamp(lit: Boolean, modifier: Modifier = Modifier, round: Boolean = false) {
    val t = scopeTokens()
    if (round) {
        Box(
            modifier.size(16.dp).drawBehind {
                if (lit) drawCircle(t.lamp.copy(alpha = 0.35f), size.minDimension * 0.9f)
                drawCircle(if (lit) t.lamp else t.lampOff)
            },
        )
        return
    }
    Box(
        modifier
            .height(36.dp)
            .drawBehind {
                val r = CornerRadius(size.height / 2)
                if (lit) {
                    for (i in 1..4) {
                        val g = (i * 2).dp.toPx()
                        drawRoundRect(t.lamp.copy(alpha = 0.07f), Offset(-g, -g), Size(size.width + 2 * g, size.height + 2 * g), CornerRadius(size.height / 2 + g))
                    }
                }
                drawRoundRect(if (lit) t.lamp else t.lampOff, cornerRadius = r)
            }
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.scope_signal),
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.18.em),
            color = if (lit) Color.White else t.lampOffInk,
            maxLines = 1,
        )
    }
}

/** Album art (unaltered) on a paper "tape label" card, track title underneath. Tap: full art. */
@Composable
private fun ArtCard(state: PlayerUiState, size: Dp, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val t = scopeTokens()
    Column(
        modifier
            .width(size)
            .shadow(3.dp, RoundedCornerShape(4.dp))
            .background(t.artCard, RoundedCornerShape(4.dp))
            .clickable(enabled = state.art != null, onClick = onOpen)
            .padding(6.dp),
    ) {
        val art = state.art
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(Color.Black.copy(alpha = 0.08f))) {
            if (art != null) {
                Image(
                    art,
                    contentDescription = stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(
            state.title.ifBlank { " " },
            style = TextStyle(fontFamily = ReadoutFont, fontSize = 9.sp, lineHeight = 11.sp),
            color = Color(0xFF2B2D2A),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun ScopeKnob(state: PlayerUiState, actions: PlayerActions, size: Dp, seek: Boolean) {
    val t = scopeTokens()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        RetroKnob(
            value = if (seek) state.progress else (40f + 135f) / 270f,
            cap = t.knob,
            indicator = if (seek) t.trace(LocalRetroStyle.current.options) else t.buttonInk,
            modifier = Modifier.size(size),
            description = if (seek) stringResource(R.string.retro_cd_seek_knob) else null,
            durationMs = state.durationMs,
            onValueCommit = if (seek && state.canSeek && state.durationMs > 0 && !state.isIdle) {
                { v -> actions.onSeek((v * state.durationMs).toLong()) }
            } else null,
        )
        Text(
            stringResource(if (seek) R.string.scope_seek else R.string.scope_level),
            style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.14.em),
            color = t.label,
        )
    }
}

private val PlayerUiState.lampLit get() = status == PlaybackStatus.Playing

/** Panel arrangement or, for idle / no access, the status controls (15.5). */
@Composable
private fun ScopeControlsOrStatus(
    state: PlayerUiState,
    actions: PlayerActions,
    modifier: Modifier = Modifier,
    panel: @Composable () -> Unit,
) {
    when (state.status) {
        PlaybackStatus.Idle -> IdleControls(actions, modifier)
        PlaybackStatus.PermissionMissing -> AccessCard(stringResource(R.string.scope_access_body), actions, modifier)
        else -> Box(modifier) { panel() }
    }
}

/** Row (cover): art card + readout + lamp, then 3 buttons. */
@Composable
private fun PanelRow(state: PlayerUiState, actions: PlayerActions, openArt: () -> Unit) {
    ScopePanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ArtCard(state, 58.dp, openArt)
            ScopeReadout(state, Modifier.weight(1f))
            SignalLamp(state.lampLit)
        }
        ScopeButtons(state, actions, 64.dp)
    }
}

/** Grid (inner portrait): 3 buttons + lamp, then 2 knobs + readout + art card. */
@Composable
private fun PanelGrid(state: PlayerUiState, actions: PlayerActions, openArt: () -> Unit) {
    ScopePanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ScopeButtons(state, actions, 76.dp, Modifier.weight(3f))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { SignalLamp(state.lampLit) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ScopeKnob(state, actions, 72.dp, seek = true) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ScopeKnob(state, actions, 72.dp, seek = false) }
            ScopeReadout(state, Modifier.weight(1f))
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { ArtCard(state, 90.dp, openArt) }
        }
    }
}

/** Rack (inner landscape): readout + lamp; art card + knobs; 3 buttons. */
@Composable
private fun PanelRack(state: PlayerUiState, actions: PlayerActions, openArt: () -> Unit, modifier: Modifier = Modifier) {
    ScopePanel(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ScopeReadout(state, Modifier.weight(1f))
            SignalLamp(state.lampLit)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            ArtCard(state, 84.dp, openArt)
            ScopeKnob(state, actions, 64.dp, seek = true)
            ScopeKnob(state, actions, 64.dp, seek = false)
        }
        ScopeButtons(state, actions, 68.dp)
    }
}

/** Desk (tabletop): art card | readout over lamp | 2 knobs | 3 buttons. */
@Composable
private fun PanelDesk(state: PlayerUiState, actions: PlayerActions, openArt: () -> Unit) {
    ScopePanel(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            ArtCard(state, 96.dp, openArt)
            Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ScopeReadout(state, Modifier.fillMaxWidth())
                SignalLamp(state.lampLit)
            }
            ScopeKnob(state, actions, 72.dp, seek = true)
            ScopeKnob(state, actions, 72.dp, seek = false)
            ScopeButtons(state, actions, 84.dp, Modifier.weight(2.2f))
        }
    }
}

/** Compact (cover landscape, split): art card + readout + round lamp, then 3 buttons 64 tall. */
@Composable
private fun PanelCompact(state: PlayerUiState, actions: PlayerActions, openArt: () -> Unit, tight: Boolean = false) {
    ScopePanel(Modifier.fillMaxWidth(), padding = if (tight) 14.dp else 18.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ArtCard(state, 50.dp, openArt)
            ScopeReadout(state, Modifier.weight(1f), height = if (tight) 44.dp else 50.dp)
            SignalLamp(state.lampLit, round = true)
        }
        ScopeButtons(state, actions, if (tight) 52.dp else 64.dp)
    }
}

// ---------------------------------------------------------------------------------------------
// Title block

@Composable
private fun kicker(state: PlayerUiState): String = stringResource(
    when (state.status) {
        PlaybackStatus.Buffering -> R.string.scope_kicker_buffering
        PlaybackStatus.Idle -> R.string.scope_kicker_idle
        PlaybackStatus.PermissionMissing -> R.string.scope_kicker_access
        else -> R.string.scope_kicker_playing
    },
)

@Composable
private fun ScopeTitle(state: PlayerUiState, titleSize: Int, modifier: Modifier = Modifier, maxLines: Int = 1) {
    val idleBody = stringResource(
        if (state.status == PlaybackStatus.PermissionMissing) R.string.retro_access_body else R.string.retro_idle_body,
    )
    RetroTitleBlock(
        kicker = kicker(state),
        title = if (state.isIdle) stringResource(R.string.retro_nothing_playing) else state.title,
        artistLine = if (state.isIdle) idleBody else state.artistLine,
        titleStyle = ScopeTitleFont.copy(fontSize = titleSize.sp, lineHeight = (titleSize + 6).sp),
        maxTitleLines = maxLines,
        modifier = modifier,
    )
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 15.2 table; positions from the canvas, flexed with weights)

@Composable
private fun ScopeCover(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    val openArt = rememberArtSheet(state)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(TopAndSides))) {
        RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        // Scope and title at the top, panel pinned to the bottom (cover: panel bottom 20).
        Column(Modifier.weight(1f).fillMaxWidth()) {
            // Grows into spare height on tall screens, never taller than ~0.85 x its width.
            BoxWithConstraints(Modifier.weight(1f, fill = false).padding(horizontal = 16.dp).fillMaxWidth()) {
                val h = minOf(maxWidth * 0.85f, maxOf(maxWidth * 300f / 433f, maxHeight - 120.dp)).coerceAtMost(maxHeight)
                ScopeScreen(state, audio, animate, Modifier.fillMaxWidth().height(h), onSeek = actions.onSeek)
            }
            ScopeTitle(state, 26, Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp))
        }
        ScopeControlsOrStatus(
            state, actions,
            Modifier.padding(horizontal = 16.dp).padding(top = 14.dp, bottom = 20.dp).windowInsetsPadding(WindowInsets.safeDrawing.only(BottomAndSides)),
        ) { PanelRow(state, actions, openArt) }
    }
}

@Composable
private fun ScopeInnerPortrait(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    val openArt = rememberArtSheet(state)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), horizontalAlignment = Alignment.CenterHorizontally) {
        RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Column(Modifier.widthIn(max = 720.dp).padding(horizontal = 32.dp).weight(1f)) {
            Column(Modifier.weight(1f).fillMaxWidth()) {
                ScopeScreen(
                    state, audio, animate,
                    Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(666f / 380f, matchHeightConstraintsFirst = false),
                    onSeek = actions.onSeek,
                )
                ScopeTitle(state, 34, Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp), maxLines = 2)
            }
            ScopeControlsOrStatus(state, actions, Modifier.padding(top = 20.dp, bottom = 40.dp)) { PanelGrid(state, actions, openArt) }
        }
    }
}

@Composable
private fun ScopeInnerLandscape(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    val openArt = rememberArtSheet(state)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Row(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Box(Modifier.weight(0.65f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                ScopeScreen(state, audio, animate, Modifier.fillMaxSize(), onSeek = actions.onSeek)
            }
            Column(Modifier.weight(0.35f).widthIn(max = 340.dp).fillMaxHeight()) {
                ScopeTitle(state, 28, maxLines = 2)
                Spacer(Modifier.weight(1f))
                ScopeControlsOrStatus(state, actions) { PanelRack(state, actions, openArt) }
            }
        }
    }
}

@Composable
private fun ScopeTabletop(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean, hinge: HingeBand?) {
    val openArt = rememberArtSheet(state)
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
        val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
        // Top half: the scope, nothing in the hinge band.
        Box(
            Modifier.fillMaxWidth().height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            ScopeScreen(state, audio, animate, Modifier.fillMaxSize(), onSeek = actions.onSeek)
        }
        // Bottom half: title and the desk panel like a mixing desk.
        Column(
            Modifier.fillMaxWidth().padding(top = bottom).fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(start = 32.dp, end = 32.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            ScopeTitle(state, 26, Modifier.padding(horizontal = 8.dp))
            ScopeControlsOrStatus(state, actions, Modifier.widthIn(max = 560.dp)) { PanelDesk(state, actions, openArt) }
        }
    }
}

@Composable
private fun ScopeCoverLandscape(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    val openArt = rememberArtSheet(state)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Row(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ScopeScreen(state, audio, animate, Modifier.weight(1.1f).fillMaxHeight(), onSeek = actions.onSeek)
            Column(Modifier.weight(0.9f).fillMaxHeight()) {
                ScopeTitle(state, 24)
                Spacer(Modifier.weight(1f))
                ScopeControlsOrStatus(state, actions) { PanelCompact(state, actions, openArt, tight = true) }
            }
        }
    }
}

@Composable
private fun ScopeSplit(state: PlayerUiState, actions: PlayerActions, audio: PseudoAudio, animate: Boolean) {
    val openArt = rememberArtSheet(state)
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ScopeScreen(
                state, audio, animate,
                Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 120.dp).aspectRatio(308f / 170f, matchHeightConstraintsFirst = false),
                onSeek = actions.onSeek,
            )
            ScopeTitle(state, 22, Modifier.padding(horizontal = 4.dp))
        }
        ScopeControlsOrStatus(state, actions) { PanelCompact(state, actions, openArt) }
    }
}
