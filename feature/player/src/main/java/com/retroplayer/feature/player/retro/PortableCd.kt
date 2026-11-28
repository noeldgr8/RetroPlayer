package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.retroplayer.core.theme.CdTokens
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.ThemeOptions
import kotlin.math.max
import kotlin.math.min

/*
 * Portable CD Player (DESIGN.md 15.4): a round late-90s player seen from above. The disc spins
 * fast under a smoked lid with the album art printed on it; a segmented LCD shows the track
 * number and time. The square art stays unaltered on the jewel-case insert.
 */

private const val CD_REVOLUTION_MS = 700f
private const val CD_SPIN_UP_MS = 300
private const val CD_SPIN_DOWN_MS = 200
private const val SCAN_BLUR_MS = 400
private const val PAUSE_BLINK_MS = 250L

internal object PortableCdRenderer : ThemeRenderer {
    override val heroAspect = 1f
    override val shareStory = HeroSlot(90f, 130f, 360f)
    override val sharePost = HeroSlot(32f, 130f, 280f)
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
        when (layout) {
            PlayerLayout.InnerPortrait -> CdInnerPortrait(state, actions, motion.animate)
            PlayerLayout.InnerLandscape -> CdInnerLandscape(state, actions, motion.animate)
            PlayerLayout.Tabletop -> CdTabletop(state, actions, motion.animate, hinge)
            PlayerLayout.CoverLandscape -> CdCoverLandscape(state, actions, motion.animate)
            PlayerLayout.Minimal -> CdSplit(state, actions, motion.animate)
            else -> CdCover(state, actions, motion.animate)
        }
    }

    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = (state ?: SampleCdState).let {
            if (it.isIdle) it else it.copy(status = if (playing) PlaybackStatus.Playing else PlaybackStatus.Paused, isPlaying = playing)
        }
        CdPlayerObject(s, motion.animate, modifier.size(width))
    }
}

private val SampleCdState = PlayerUiState(
    title = "", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 78_000, durationMs = 222_000, trackNumber = 4, trackKey = "portable-cd-sample",
)

@Composable
private fun cdTokens(): CdTokens = LocalRetroStyle.current.tokens as CdTokens

// ---------------------------------------------------------------------------------------------
// The player object (base 400 x 400, top-down)

/** Spinning disc angle: spins up fast (~300 ms), stops within ~200 ms. Reduced motion: still. */
@Composable
private fun rememberDiscAngle(spinning: Boolean, animate: Boolean): Float {
    var angle by remember { mutableFloatStateOf(0f) }
    val speed = remember { Animatable(0f) } // revolutions per ms, 0..1 of full speed
    LaunchedEffect(spinning, animate) {
        if (!animate) { speed.snapTo(0f); return@LaunchedEffect }
        speed.animateTo(if (spinning) 1f else 0f, tween(if (spinning) CD_SPIN_UP_MS else CD_SPIN_DOWN_MS))
    }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                if (last >= 0 && speed.value > 0f) {
                    angle = (angle + (now - last) / 1_000_000f / CD_REVOLUTION_MS * 360f * speed.value) % 360f
                }
                last = now
            }
        }
    }
    return angle
}

@Composable
fun CdPlayerObject(state: PlayerUiState, animate: Boolean, modifier: Modifier = Modifier, lidOpen: Boolean = false) {
    val t = cdTokens()
    val options = LocalRetroStyle.current.options
    val angle = rememberDiscAngle(state.status == PlaybackStatus.Playing, animate)
    Canvas(modifier.aspectRatio(1f).clearAndSetSemantics { }) {
        drawCdPlayer(t, options, if (state.isIdle) null else state.art, angle, discVisible = !state.isIdle, lidOpen = lidOpen)
    }
}

/** The CD player at the full DrawScope size (square). Shared with widgets and share cards. */
fun DrawScope.drawCdPlayer(
    t: CdTokens,
    options: ThemeOptions,
    art: ImageBitmap?,
    angle: Float,
    discVisible: Boolean,
    lidOpen: Boolean = false,
) {
    val k = size.minDimension / 400f
    val o = Offset((size.width - 400f * k) / 2, (size.height - 400f * k) / 2)
    fun p(x: Float, y: Float) = Offset(o.x + x * k, o.y + y * k)
    val c = p(200f, 200f)
    val body = t.body(options)
    // Body + drop shadow + inner rim.
    drawCircle(Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.25f), 200f * k, c + Offset(0f, 8f * k))
    drawCircle(Brush.radialGradient(body, center = p(150f, 120f), radius = 330f * k), 200f * k, c)
    drawCircle(Color.White.copy(alpha = if (t.isDark) 0.10f else 0.45f), 194f * k, c, style = Stroke(2f * k))
    // Disc well (inset).
    drawCircle(Color.Black.copy(alpha = if (t.isDark) 0.45f else 0.18f), 165f * k, c)
    drawCircle(Brush.radialGradient(0.85f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.25f), center = c, radius = 165f * k), 165f * k, c)
    if (discVisible) {
        rotate(angle, c) {
            drawCircle(Brush.radialGradient(0f to t.disc[0], 0.17f to t.disc[0], 1f to t.disc[1], center = c, radius = 150f * k), 150f * k, c)
            if (art != null) {
                // Album art printed on the disc face (circle d 272).
                val r = 136f * k
                val circle = Path().apply { addOval(Rect(c, r)) }
                clipPath(circle) {
                    drawImage(
                        art,
                        dstOffset = IntOffset((c.x - r).toInt(), (c.y - r).toInt()),
                        dstSize = IntSize((2 * r).toInt(), (2 * r).toInt()),
                    )
                }
            }
            // Hub: clear hole r 12, silver ring 12..30, translucent ring to 41.
            drawCircle(Color.White.copy(alpha = 0.35f), 41f * k, c)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFF4F6F8), Color(0xFFC5CAD1)), center = c, radius = 30f * k), 30f * k, c)
            drawCircle(Color.Black.copy(alpha = 0.55f), 12f * k, c)
            // A printed tick so the spin reads even on plain art.
            drawLine(Color.White.copy(alpha = 0.5f), c + Offset(0f, -46f * k), c + Offset(0f, -60f * k), 3f * k)
        }
        // Rainbow sheen (static): orange, cyan, magenta at ~20% (screen-like on light).
        drawCircle(
            Brush.sweepGradient(
                0f to Color.Transparent,
                0.12f to Color(0x38FF9A3C),
                0.22f to Color.Transparent,
                0.45f to Color(0x3339E1FF),
                0.55f to Color.Transparent,
                0.78f to Color(0x33FF3CD2),
                0.88f to Color.Transparent,
                center = c,
            ),
            150f * k, c, blendMode = BlendMode.Screen,
        )
    }
    // Spindle d 40.
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFF9AA0A8)), center = c - Offset(5f * k, 6f * k), radius = 24f * k), 20f * k, c)
    if (lidOpen) {
        // Lid up: hinge bar at the top.
        drawRoundRect(Brush.verticalGradient(body), p(70f, 6f), Size(260f * k, 26f * k), CornerRadius(13f * k))
    } else {
        // Smoked dome d 360 with a highlight at (38%, 28%).
        drawCircle(Color(0xFF14161A).copy(alpha = if (t.isDark) 0.32f else 0.16f), 180f * k, c)
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.42f), Color.Transparent), center = p(152f, 112f), radius = 120f * k),
            180f * k, c,
        )
        drawCircle(Color.White.copy(alpha = 0.25f), 180f * k, c, style = Stroke(1.5f * k))
    }
    // Bottom hinge pill 120 x 14.
    drawRoundRect(Color.Black.copy(alpha = 0.28f), p(140f, 384f), Size(120f * k, 14f * k), CornerRadius(7f * k))
}

// ---------------------------------------------------------------------------------------------
// LCD

@Composable
fun CdLcd(state: PlayerUiState, animate: Boolean, modifier: Modifier = Modifier, onSeek: ((Long) -> Unit)? = null) {
    val t = cdTokens()
    // PAUSE / READ blink every 250 ms.
    var blink by remember { mutableStateOf(true) }
    val blinking = state.status == PlaybackStatus.Paused || state.status == PlaybackStatus.Buffering
    LaunchedEffect(blinking, animate) {
        blink = true
        if (!blinking || !animate) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(PAUSE_BLINK_MS)
            blink = !blink
        }
    }
    // Track change: digits blur for ~400 ms (scan).
    val scan = remember { Animatable(0f) }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (!animate) return@LaunchedEffect
        scan.snapTo(1f)
        scan.animateTo(0f, tween(SCAN_BLUR_MS))
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val noDisc = stringResource(R.string.cd_no_disc)
    Canvas(
        modifier
            .clearAndSetSemantics { }
            .then(if (scan.value > 0f) Modifier.blur((1.6f * scan.value).dp) else Modifier)
            .then(
                if (onSeek != null && state.canSeek && state.durationMs > 0 && !state.isIdle) {
                    Modifier.pointerInput(state.durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                            onDragEnd = { drag?.let { onSeek((it * state.durationMs).toLong()) }; drag = null },
                            onDragCancel = { drag = null },
                        ) { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) }
                    }
                } else Modifier,
            ),
    ) {
        val positionMs = drag?.let { (it * state.durationMs).toLong() } ?: state.positionMs
        drawCdLcd(
            t,
            track = if (state.isIdle) null else (state.trackNumber ?: 1),
            timeText = when {
                state.isIdle -> null
                state.status == PlaybackStatus.Buffering -> if (blink) "rEAd" else "    "
                else -> clockText(positionMs).trim()
            },
            progress = if (state.isIdle) 0f else drag ?: state.progress,
            playLit = state.status == PlaybackStatus.Playing,
            pauseLit = state.status == PlaybackStatus.Paused && blink,
            noDisc = if (state.isIdle) noDisc else null,
        )
    }
}

/** The LCD at the full DrawScope size. Shared with widgets and share cards. */
fun DrawScope.drawCdLcd(
    t: CdTokens,
    track: Int?,
    timeText: String?,
    progress: Float,
    playLit: Boolean,
    pauseLit: Boolean,
    noDisc: String?,
) {
    val dp = density
    val frame = 6 * dp
    drawRoundRect(Color.Black.copy(alpha = if (t.isDark) 0.55f else 0.28f), cornerRadius = CornerRadius(14 * dp))
    val glass = Rect(frame, frame, size.width - frame, size.height - frame)
    clipPath(roundRectPath(glass, 9 * dp)) {
        drawRect(Brush.verticalGradient(t.lcd, startY = glass.top, endY = glass.bottom), glass.topLeft, glass.size)
        drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.18f), 0.12f to Color.Transparent, startY = glass.top, endY = glass.bottom), glass.topLeft, glass.size)
        val pad = glass.height * 0.10f
        val inner = Rect(glass.left + pad, glass.top + pad, glass.right - pad, glass.bottom - pad)
        val seg = t.segments
        val ghost = t.segmentGhost
        val glow = t.segmentGlow * dp * 0.5f
        // Top row: TRACK + number, elapsed time, PLAY / PAUSE.
        // Fit by height (0.38 x LCD, 26..64 dp) and by width: "88" + gap + "8:88" + PLAY/PAUSE column.
        val indicatorsW = 12 * dp * 4.6f + 8 * dp
        val perHeight = segmentTextWidth("88", 1f) + segmentTextWidth("8:88", 1f)
        val digitH = (0.38f * size.height).coerceIn(26 * dp, 64 * dp)
            .coerceAtMost(inner.height * 0.62f)
            .coerceAtMost((inner.width - 16 * dp - indicatorsW) / perHeight)
        val labelSize = (digitH * 0.24f).coerceIn(9 * dp, 12 * dp)
        drawLabel("TRACK", inner.left, inner.top + labelSize, labelSize, seg.copy(alpha = 0.85f), bold = true, mono = true, tracking = 0.08f)
        val digitTop = inner.top + labelSize + 4 * dp
        drawSegmentText("88", Offset(inner.left, digitTop), digitH, ghost)
        val trackText = track?.let { "%02d".format(it.coerceIn(0, 99)) } ?: "--"
        drawSegmentText(trackText, Offset(inner.left, digitTop), digitH, seg, glow = glow)
        val trackW = segmentTextWidth("88", digitH)
        val timeX = inner.left + trackW + 16 * dp
        if (noDisc != null) {
            drawLabel(noDisc, timeX, digitTop + digitH * 0.72f, digitH * 0.5f, seg, bold = true, mono = true, tracking = 0.1f)
        } else {
            drawSegmentText("8:88", Offset(timeX, digitTop), digitH, ghost)
            if (timeText != null) {
                val padded = timeText.padStart(4, ' ').takeLast(4).let { if (it.contains(':')) it.padStart(4, ' ') else it }
                drawSegmentText(padded, Offset(timeX, digitTop), digitH, seg, glow = glow)
            }
        }
        // PLAY / PAUSE indicators on the right.
        val indSize = labelSize
        val indX = inner.right - indSize * 4.2f
        drawLabel("PLAY", indX, digitTop + indSize, indSize, if (playLit) seg else ghost, bold = true, mono = true)
        drawLabel("PAUSE", indX, digitTop + indSize * 2.6f, indSize, if (pauseLit) seg else ghost, bold = true, mono = true)

        // Bottom row: 20-segment progress bar (gap 3) and, on wide LCDs, ANTI-SKIP cells.
        val barH = max(4 * dp, inner.height * 0.12f)
        val barTop = inner.bottom - barH
        val wide = size.width > 360 * dp
        val barRight = if (wide) inner.right - 110 * dp else inner.right
        val gap = 3 * dp
        val cell = (barRight - inner.left - gap * 19) / 20
        val lit = (progress.coerceIn(0f, 1f) * 20).toInt()
        for (i in 0 until 20) {
            drawRect(if (i < lit) seg else ghost, Offset(inner.left + i * (cell + gap), barTop), Size(cell, barH))
        }
        if (wide) {
            drawLabel("ANTI-SKIP", barRight + 12 * dp, barTop - 2 * dp, labelSize * 0.9f, seg.copy(alpha = 0.8f), bold = true, mono = true)
            val cw = 14 * dp
            for (i in 0 until 4) drawRect(if (i < 3) seg else ghost, Offset(barRight + 12 * dp + i * (cw + 4 * dp), barTop), Size(cw, barH))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Round rim buttons

@Composable
private fun CdButton(icon: ImageVector, description: String, size: Dp, onClick: () -> Unit, ring: Boolean = false, enabled: Boolean = true) {
    val t = cdTokens()
    val body = t.body(LocalRetroStyle.current.options)
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val view = LocalView.current
    Box(
        Modifier
            .size(size)
            .semantics { contentDescription = description }
            .graphicsLayer { val s = if (pressed) 0.96f else 1f; scaleX = s; scaleY = s }
            .shadow(if (pressed) 2.dp else 6.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.radialGradient(body, center = Offset.Unspecified))
            .then(if (ring) Modifier.border(3.dp, t.playRing, CircleShape) else Modifier.border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape))
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = t.buttonInk.copy(alpha = if (enabled) 1f else 0.4f), modifier = Modifier.size(size * 0.4f))
    }
}

@Composable
private fun CdControls(state: PlayerUiState, actions: PlayerActions, big: Boolean, modifier: Modifier = Modifier, grid: Boolean = false) {
    when (state.status) {
        PlaybackStatus.Idle -> { IdleControls(actions, modifier); return }
        PlaybackStatus.PermissionMissing -> { AccessCard(stringResource(R.string.cd_access_body), actions, modifier); return }
        else -> Unit
    }
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    val small = if (big) 84.dp else 64.dp
    val play = if (big) 100.dp else 80.dp
    val prev: @Composable () -> Unit = { CdButton(RetroIcons.SkipPrevious, stringResource(R.string.cd_previous), small, actions.onPrevious, enabled = state.canPrevious) }
    val playBtn: @Composable () -> Unit = {
        CdButton(
            if (playing) RetroIcons.Pause else RetroIcons.Play,
            stringResource(if (playing) R.string.cd_pause else R.string.cd_play),
            play, if (playing) actions.onPause else actions.onPlay, ring = true,
        )
    }
    val next: @Composable () -> Unit = { CdButton(RetroIcons.SkipNext, stringResource(R.string.cd_next), small, actions.onNext, enabled = state.canNext) }
    val stop: @Composable () -> Unit = { CdButton(RetroIcons.Stop, stringResource(R.string.cd_stop), small, actions.onPause) }
    if (grid) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) { prev(); playBtn() }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) { stop(); next() }
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            prev(); playBtn(); next(); stop()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Jewel case and title row

/** Translucent jewel case with a darker spine; the art inside is unaltered. Tap: full art. */
@Composable
private fun JewelCase(state: PlayerUiState, size: Dp, modifier: Modifier = Modifier, rotation: Float = 0f) {
    val t = cdTokens()
    val openArt = rememberArtSheet(state)
    val spine = (size.value * 0.06f).coerceIn(10f, 16f).dp
    val inset = (size.value * 0.04f).coerceIn(6f, 10f).dp
    Box(
        modifier
            .size(size)
            .rotate(rotation)
            .shadow(14.dp, RoundedCornerShape(4.dp))
            .clip(RoundedCornerShape(4.dp))
            .background(t.jewelCase)
            .clickable(enabled = state.art != null, onClick = openArt),
    ) {
        Box(Modifier.fillMaxHeight().width(spine).background(Color.Black.copy(alpha = 0.28f)))
        Box(Modifier.padding(start = spine + inset, top = inset, end = inset, bottom = inset).fillMaxSize().background(Color.Black.copy(alpha = 0.08f))) {
            state.art?.let {
                Image(it, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.25f), Color.Transparent, Color.Transparent))) })
    }
}

/** Small unaltered art + title (rounded, heavy) + artist. Hidden when access is missing. */
@Composable
private fun CdTitleRow(state: PlayerUiState, artSize: Dp, titleSize: Int, modifier: Modifier = Modifier, showArt: Boolean = true) {
    if (state.status == PlaybackStatus.PermissionMissing) return
    val colors = MaterialTheme.colorScheme
    val title = when {
        state.isIdle -> stringResource(R.string.retro_nothing_playing)
        state.status == PlaybackStatus.Buffering -> stringResource(R.string.cd_reading)
        else -> state.title
    }
    val sub = if (state.isIdle) stringResource(R.string.retro_idle_body) else state.artistLine
    val openArt = rememberArtSheet(state)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (showArt && state.art != null && !state.isIdle) {
            Image(
                state.art,
                stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(artSize).clip(RoundedCornerShape(6.dp)).clickable(onClick = openArt),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = TextStyle(fontSize = titleSize.sp, lineHeight = (titleSize + 6).sp, fontWeight = FontWeight.ExtraBold), color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, style = TextStyle(fontSize = 16.sp, lineHeight = 22.sp), color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 15.4)

@Composable
private fun CdCover(state: PlayerUiState, actions: PlayerActions, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CdPlayerObject(state, animate, Modifier.size(minOf(maxWidth * 0.76f, maxHeight, 340.dp)))
            }
            CdLcd(state, animate, Modifier.padding(top = 16.dp).fillMaxWidth().height(104.dp), onSeek = actions.onSeek)
            CdTitleRow(state, 56.dp, 24, Modifier.padding(top = 16.dp).fillMaxWidth())
        }
        CdControls(state, actions, big = false, Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 28.dp))
    }
}

@Composable
private fun CdInnerPortrait(state: PlayerUiState, actions: PlayerActions, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, inner = true, startPadding = 32.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 40.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(32.dp)) {
                BoxWithConstraints(Modifier.weight(0.62f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    CdPlayerObject(state, animate, Modifier.size(minOf(maxWidth, maxHeight, 420.dp)))
                }
                Column(Modifier.weight(0.38f), horizontalAlignment = Alignment.CenterHorizontally) {
                    JewelCase(state, 206.dp)
                    Caption(stringResource(R.string.cd_caption_jewel, state.album.ifBlank { state.title }), Modifier.padding(top = 12.dp))
                }
            }
            CdLcd(state, animate, Modifier.padding(top = 20.dp).fillMaxWidth().height(150.dp), onSeek = actions.onSeek)
            CdTitleRow(state, 0.dp, 34, Modifier.padding(top = 20.dp).fillMaxWidth(), showArt = false)
        }
        CdControls(state, actions, big = true, Modifier.fillMaxWidth().padding(start = 120.dp, end = 120.dp, top = 20.dp, bottom = 40.dp))
    }
}

@Composable
private fun CdInnerLandscape(state: PlayerUiState, actions: PlayerActions, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Row(Modifier.fillMaxSize().padding(start = 40.dp, end = 32.dp, bottom = 28.dp), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
            Column(Modifier.weight(0.4f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                JewelCase(state, 300.dp, Modifier.align(Alignment.CenterHorizontally))
                CdTitleRow(state, 0.dp, 30, Modifier.padding(top = 24.dp).fillMaxWidth(), showArt = false)
            }
            Column(Modifier.weight(0.6f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CdPlayerObject(state, animate, Modifier.size(minOf(maxWidth, maxHeight, 320.dp)))
                }
                CdLcd(state, animate, Modifier.fillMaxWidth().height(110.dp), onSeek = actions.onSeek)
                CdControls(state, actions, big = false, Modifier.widthIn(max = 480.dp).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun CdTabletop(state: PlayerUiState, actions: PlayerActions, animate: Boolean, hinge: HingeBand?) {
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
        val top = hinge?.top ?: (maxHeight / 2 - 24.dp)
        val bottom = hinge?.bottom ?: (maxHeight / 2 + 24.dp)
        // Top half: player with the lid open, jewel case leaning beside it.
        Row(
            Modifier.fillMaxWidth().height(top).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JewelCase(state, 170.dp, rotation = -6f)
            Spacer(Modifier.width(32.dp))
            CdPlayerObject(state, animate, Modifier.fillMaxHeight(), lidOpen = true)
        }
        // Bottom half: LCD and title left, big 2 x 2 buttons right.
        Row(
            Modifier.fillMaxWidth().padding(top = bottom).fillMaxHeight()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(start = 40.dp, end = 64.dp, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(40.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                CdLcd(state, animate, Modifier.fillMaxWidth().height(124.dp), onSeek = actions.onSeek)
                CdTitleRow(state, 0.dp, 30, Modifier.padding(top = 16.dp).fillMaxWidth(), showArt = false)
            }
            CdControls(state, actions, big = true, grid = true)
        }
    }
}

@Composable
private fun CdCoverLandscape(state: PlayerUiState, actions: PlayerActions, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
        Row(Modifier.fillMaxSize().padding(start = 24.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            CdPlayerObject(state, animate, Modifier.fillMaxHeight())
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CdLcd(state, animate, Modifier.fillMaxWidth().height(96.dp), onSeek = actions.onSeek)
                CdTitleRow(state, 48.dp, 22, Modifier.fillMaxWidth())
                Spacer(Modifier.weight(1f))
                if (state.isIdle) CdControls(state, actions, big = false)
                else CdCompactButtons(state, actions)
            }
        }
    }
}

/** Prev / play / next at 56 / 64 for short layouts. */
@Composable
private fun CdCompactButtons(state: PlayerUiState, actions: PlayerActions) {
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        CdButton(RetroIcons.SkipPrevious, stringResource(R.string.cd_previous), 56.dp, actions.onPrevious, enabled = state.canPrevious)
        CdButton(if (playing) RetroIcons.Pause else RetroIcons.Play, stringResource(if (playing) R.string.cd_pause else R.string.cd_play), 64.dp, if (playing) actions.onPause else actions.onPlay, ring = true)
        CdButton(RetroIcons.SkipNext, stringResource(R.string.cd_next), 56.dp, actions.onNext, enabled = state.canNext)
    }
}

@Composable
private fun CdSplit(state: PlayerUiState, actions: PlayerActions, animate: Boolean) {
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BoxWithConstraints(Modifier.weight(1f, fill = false).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CdPlayerObject(state, animate, Modifier.size(minOf(maxWidth * 0.7f, maxHeight, 220.dp)))
        }
        CdLcd(state, animate, Modifier.fillMaxWidth().height(96.dp), onSeek = actions.onSeek)
        CdTitleRow(state, 48.dp, 20, Modifier.fillMaxWidth())
        Spacer(Modifier.weight(0.001f))
        if (state.isIdle || state.status == PlaybackStatus.PermissionMissing) CdControls(state, actions, big = false)
        else CdCompactButtons(state, actions)
    }
}
