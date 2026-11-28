package com.retroplayer.feature.player

import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Shared kit for the v1.2 retro themes (Studio Scope, Hi-Fi Receiver, Portable CD and later
 * waves): segment digits, mechanical buttons, knobs, title block, statuses and the art sheet.
 */

/** Condensed system face for engraved panel labels (no bundled fonts; see Type.kt). */
val PanelLabelFont: FontFamily = FontFamily.SansSerif

/** Monospaced system face for readout words ("SYNC", "NO DISC") next to segment digits. */
val ReadoutFont: FontFamily = FontFamily.Monospace

/** mm:ss for readouts; "--:--" when unknown. */
fun clockText(ms: Long?): String {
    if (ms == null || ms < 0) return "--:--"
    val total = ms / 1000
    return "%d:%02d".format(total / 60, total % 60).padStart(5, ' ')
}

// ---------------------------------------------------------------------------------------------
// Seven-segment digits, drawn in code (DESIGN.md 15: stands in for a segment display font)

/*  Segment bits: a=top, b=top right, c=bottom right, d=bottom, e=bottom left, f=top left, g=middle */
private val SegmentMap: Map<Char, Int> = mapOf(
    '0' to 0b0111111, '1' to 0b0000110, '2' to 0b1011011, '3' to 0b1001111, '4' to 0b1100110,
    '5' to 0b1101101, '6' to 0b1111101, '7' to 0b0000111, '8' to 0b1111111, '9' to 0b1101111,
    '-' to 0b1000000, ' ' to 0,
    'A' to 0b1110111, 'b' to 0b1111100, 'C' to 0b0111001, 'd' to 0b1011110, 'E' to 0b1111001,
    'F' to 0b1110001, 'H' to 0b1110110, 'L' to 0b0111000, 'n' to 0b1010100, 'o' to 0b1011100,
    'P' to 0b1110011, 'r' to 0b1010000, 'S' to 0b1101101, 't' to 0b1111000, 'U' to 0b0111110,
    'y' to 0b1101110,
)

/** Width of one segment character cell relative to its height. */
const val SEGMENT_CELL_W = 0.58f

/** Width of [text] at [height], for layout (colons are narrow). */
fun segmentTextWidth(text: String, height: Float): Float =
    text.sumOf { (if (it == ':' || it == '.') 0.24f else SEGMENT_CELL_W).toDouble() * height }.toFloat()

/**
 * Draws [text] as slanted seven-segment characters with its top-left at [topLeft].
 * [ghost] draws every segment unlit first (the "88:88" look); [glow] adds a soft halo (dp px).
 */
fun DrawScope.drawSegmentText(
    text: String,
    topLeft: Offset,
    height: Float,
    color: Color,
    ghost: Color? = null,
    glow: Float = 0f,
) {
    var x = topLeft.x
    val t = height * 0.11f // segment thickness
    for (ch in text) {
        if (ch == ':' || ch == '.') {
            val cw = 0.24f * height
            val dot = t * 1.1f
            val cx = x + cw / 2
            if (ch == ':') {
                drawSegDot(Offset(cx, topLeft.y + height * 0.32f), dot, color, glow)
            }
            drawSegDot(Offset(cx, topLeft.y + height * 0.74f), dot, color, glow)
            x += cw
            continue
        }
        val cw = SEGMENT_CELL_W * height
        val bits = SegmentMap[ch] ?: SegmentMap[ch.uppercaseChar()] ?: SegmentMap[ch.lowercaseChar()] ?: 0
        if (ghost != null) drawDigit(Offset(x, topLeft.y), cw, height, t, 0b1111111, ghost, 0f)
        drawDigit(Offset(x, topLeft.y), cw, height, t, bits, color, glow)
        x += cw
    }
}

private fun DrawScope.drawSegDot(c: Offset, r: Float, color: Color, glow: Float) {
    if (glow > 0f) drawCircle(color.copy(alpha = color.alpha * 0.35f), r + glow * 0.6f, c)
    drawCircle(color, r * 0.6f, c)
}

private fun DrawScope.drawDigit(o: Offset, cw: Float, h: Float, t: Float, bits: Int, color: Color, glow: Float) {
    if (bits == 0) return
    val w = cw * 0.78f
    val slant = h * 0.06f
    val half = h / 2
    fun sx(x: Float, y: Float) = Offset(o.x + x + slant * (1 - y / h), o.y + y)
    // Each segment: from, to (centre line); drawn as a thick rounded line.
    val segs = arrayOf(
        sx(t, t / 2) to sx(w - t, t / 2),                // a
        sx(w - t / 2, t) to sx(w - t / 2, half - t / 2),  // b
        sx(w - t / 2, half + t / 2) to sx(w - t / 2, h - t), // c
        sx(t, h - t / 2) to sx(w - t, h - t / 2),        // d
        sx(t / 2, half + t / 2) to sx(t / 2, h - t),      // e
        sx(t / 2, t) to sx(t / 2, half - t / 2),          // f
        sx(t, half) to sx(w - t, half),                   // g
    )
    for (i in 0 until 7) {
        if (bits and (1 shl i) == 0) continue
        val (a, b) = segs[i]
        if (glow > 0f) drawLine(color.copy(alpha = color.alpha * 0.28f), a, b, t + glow, StrokeCap.Round)
        drawLine(color, a, b, t * 0.86f, StrokeCap.Round)
    }
}

// ---------------------------------------------------------------------------------------------
// Mechanical push button (Scope, Hi-Fi): face gradient, hard edge shadow, presses down 4 dp

class MechColors(
    val face: List<Color>,
    val edge: Color,
    val ink: Color,
    val pressedInk: Color,
    /** Small lamp / LED shown while [MechButton]'s lit is true. */
    val led: Color,
)

@Composable
fun MechButton(
    icon: ImageVector,
    label: String?,
    description: String,
    colors: MechColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** Latched down (e.g. play while playing). */
    latched: Boolean = false,
    /** LED or lamp bar lit (play button while playing). */
    lit: Boolean = false,
    corner: Dp = 10.dp,
    iconSize: Dp = 26.dp,
    travel: Dp = 4.dp,
    ledBar: Boolean = false,
    enabled: Boolean = true,
) {
    val source = remember { MutableInteractionSource() }
    val touching by source.collectIsPressedAsState()
    val down = latched || touching
    val shift by animateFloatAsState(if (down) 1f else 0f, tween(90), label = "press")
    val view = LocalView.current
    val shape = RoundedCornerShape(corner)
    val ink = if (latched) colors.pressedInk else colors.ink
    Box(
        modifier
            .semantics {
                contentDescription = description
                if (latched) stateDescription = "Pressed"
            }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            }
            .drawBehind {
                val travelPx = travel.toPx()
                val edgeH = travelPx * (1 - shift) + 1.dp.toPx()
                val r = CornerRadius(corner.toPx())
                // Soft drop shadow, then the hard edge under the face.
                drawRoundRect(Color.Black.copy(alpha = 0.22f * (1 - shift * 0.6f)), Offset(0f, edgeH + 3.dp.toPx()), size, r)
                drawRoundRect(colors.edge, Offset(0f, edgeH), Size(size.width, size.height - edgeH + edgeH), r)
            }
            .graphicsLayer { translationY = shift * travel.toPx() }
            .clip(shape)
            .background(Brush.verticalGradient(colors.face)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(iconSize))
            if (label != null) {
                Text(
                    label,
                    style = TextStyle(fontFamily = PanelLabelFont, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.14.em),
                    color = ink,
                    maxLines = 1,
                )
            }
        }
        if (lit && !ledBar) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(6.dp).size(7.dp)
                    .drawBehind {
                        drawCircle(colors.led.copy(alpha = 0.35f), size.minDimension)
                        drawCircle(colors.led)
                    },
            )
        }
        if (ledBar) {
            Box(
                Modifier.align(Alignment.TopCenter).padding(top = 6.dp).size(16.dp, 3.dp)
                    .background(if (lit) colors.led else colors.edge.copy(alpha = 0.5f), RoundedCornerShape(2.dp)),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Knob: metal cap with an indicator; optionally a seek control (drag round, -angle..+angle)

/**
 * A rotary knob. [value] 0..1 maps to [-sweep, +sweep] degrees. When [onValueChange] is set the
 * knob is a real control: dragging round it changes the value (released value is committed via
 * [onValueCommit]), with a haptic tick every 10 seconds of track for seek knobs.
 */
@Composable
fun RetroKnob(
    value: Float,
    cap: List<Color>,
    indicator: Color,
    modifier: Modifier = Modifier,
    sweep: Float = 135f,
    knurl: Color? = null,
    indicatorWidth: Dp = 4.dp,
    description: String? = null,
    durationMs: Long = 0,
    onValueCommit: ((Float) -> Unit)? = null,
) {
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(value) }
    val shown = if (dragging) dragValue else value
    val view = LocalView.current
    val control = onValueCommit != null
    Canvas(
        modifier
            .then(
                if (control) {
                    Modifier
                        .semantics {
                            if (description != null) contentDescription = description
                            progressBarRangeInfo = ProgressBarRangeInfo(shown, 0f..1f)
                            setProgress { v -> onValueCommit?.invoke(v.coerceIn(0f, 1f)); true }
                        }
                        .pointerInput(Unit) {
                            var lastTick = -1L
                            detectDragGestures(
                                onDragStart = { dragValue = value; dragging = true; lastTick = -1L },
                                onDragEnd = { dragging = false; onValueCommit?.invoke(dragValue) },
                                onDragCancel = { dragging = false },
                            ) { change, _ ->
                                val c = Offset(size.width / 2f, size.height / 2f)
                                val p = change.position - c
                                // 0 deg points up; clockwise positive.
                                val deg = Math.toDegrees(atan2(p.x.toDouble(), -p.y.toDouble())).toFloat()
                                dragValue = ((deg + sweep) / (2 * sweep)).coerceIn(0f, 1f)
                                if (durationMs > 0) {
                                    val tick = (dragValue * durationMs / 10_000).toLong()
                                    if (tick != lastTick) {
                                        if (lastTick >= 0) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                        lastTick = tick
                                    }
                                }
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        val r = size.minDimension / 2
        val c = center
        drawCircle(Color.Black.copy(alpha = 0.28f), r, c + Offset(0f, r * 0.08f))
        if (knurl != null) {
            drawCircle(cap.last(), r, c)
            val ticks = 90
            for (i in 0 until ticks) {
                val a = Math.toRadians(i * 4.0)
                val o = Offset(sin(a).toFloat(), -cos(a).toFloat())
                drawLine(knurl, c + o * (r * 0.86f), c + o * r, 1.2.dp.toPx())
            }
            drawCircle(
                Brush.radialGradient(cap, center = Offset(c.x - r * 0.3f, c.y - r * 0.4f), radius = r * 1.4f),
                r * 0.82f, c,
            )
        } else {
            drawCircle(
                Brush.radialGradient(cap, center = Offset(c.x - r * 0.3f, c.y - r * 0.4f), radius = r * 1.5f),
                r, c,
            )
        }
        drawCircle(Color.White.copy(alpha = 0.18f), r * 0.98f, c, style = Stroke(1.dp.toPx()))
        val angle = -sweep + 2 * sweep * shown
        rotate(angle, c) {
            val iw = indicatorWidth.toPx()
            drawRoundRect(
                indicator,
                topLeft = Offset(c.x - iw / 2, c.y - r * 0.86f),
                size = Size(iw, r * 0.42f),
                cornerRadius = CornerRadius(iw / 2),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Title block with kicker ("NOW ON THE SCOPE" / "NOW TUNED TO")

@Composable
fun RetroTitleBlock(
    kicker: String,
    title: String,
    artistLine: String,
    titleStyle: TextStyle,
    modifier: Modifier = Modifier,
    kickerStyle: TextStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.16.em),
    artistStyle: TextStyle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    maxTitleLines: Int = 1,
    centered: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier,
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(kicker.uppercase(), style = kickerStyle, color = colors.primary, maxLines = 1)
        Text(
            title,
            style = titleStyle,
            color = colors.onSurface,
            maxLines = maxTitleLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        if (artistLine.isNotBlank()) {
            Text(artistLine, style = artistStyle, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Statuses (15.5): what replaces the controls when idle or when access is missing

/** Idle: filled "Open Spotify" (52) and text "Choose source app" (48). */
@Composable
fun IdleControls(actions: PlayerActions, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(onClick = actions.onOpenSpotify, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text(stringResource(R.string.retro_open_spotify))
        }
        TextButton(onClick = actions.onChooseSource, modifier = Modifier.height(48.dp)) {
            Text(stringResource(R.string.retro_choose_source))
        }
    }
}

/** Permission missing: card with icon tile, "Can't read playback", one themed line, "Grant access". */
@Composable
fun AccessCard(body: String, actions: PlayerActions, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainer, shape = RoundedCornerShape(28.dp), modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(48.dp).background(colors.primaryContainer, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(RetroIcons.NotificationsOff, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.retro_cant_read), style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            Button(onClick = actions.onGrantAccess, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(R.string.retro_grant_access))
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Album art: unaltered, with a sheet showing the full cover on tap

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullArtSheet(state: PlayerUiState, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val art = state.art
            if (art != null) {
                Image(
                    art,
                    contentDescription = stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                )
            }
            Text(state.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 16.dp))
            Text(state.artistLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Remembers whether the full-art sheet is open, and shows it. */
@Composable
fun rememberArtSheet(state: PlayerUiState): () -> Unit {
    var open by rememberSaveable { mutableStateOf(false) }
    if (open && state.art != null) FullArtSheet(state) { open = false }
    return { if (state.art != null) open = true }
}

/** Draws [text] with a native paint (used inside Canvas for small engraved labels). */
fun DrawScope.drawLabel(text: String, x: Float, y: Float, sizePx: Float, color: Color, center: Boolean = false, bold: Boolean = true, mono: Boolean = false, tracking: Float = 0.1f) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color.toArgb()
        textSize = sizePx
        letterSpacing = tracking
        typeface = android.graphics.Typeface.create(if (mono) android.graphics.Typeface.MONOSPACE else android.graphics.Typeface.SANS_SERIF, if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        textAlign = if (center) android.graphics.Paint.Align.CENTER else android.graphics.Paint.Align.LEFT
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

/** Rounded rect clip helper for Canvas content. */
fun roundRectPath(rect: Rect, r: Float): Path = Path().apply {
    addRoundRect(androidx.compose.ui.geometry.RoundRect(rect, CornerRadius(r)))
}

/** Smallest of two floats (avoids kotlin.math import clashes in callers). */
internal fun minF(a: Float, b: Float) = min(a, b)
