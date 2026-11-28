package com.retroplayer.feature.player

import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.retroplayer.core.audioviz.PseudoSignal
import com.retroplayer.core.theme.HandheldTokens
import com.retroplayer.core.theme.LocalRetroStyle
import com.retroplayer.core.theme.PixelPalette
import com.retroplayer.core.theme.PlaybackStatus
import com.retroplayer.core.theme.ThemeOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/*
 * Pocket Game Handheld (DESIGN.md 17.3): an original rounded slab with a pixel screen. The song
 * is a level: Blip (an original 8 x 8 creature with ear cups) walks the map as it plays, and the
 * album art stands on a billboard in four shades. The art also appears unaltered on the face
 * plate or the cartridge in every layout.
 */

private const val WALK_MS = 250L
private const val LEVEL_CARD_MS = 700L
private const val IDLE_BLINK_MS = 500L
private const val HOLD_MS = 450L
private const val SCAN_STEP_MS = 10_000L
private const val SCAN_EVERY_MS = 300L

/** Stands in for Nunito 800 (device fonts only). */
private val HeavyFace = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.NORMAL)

internal object HandheldRenderer : ThemeRenderer {
    override val heroAspect = 0.82f
    override val thumbAspect = 0.8f
    override val shareStory = HeroSlot(40f, 140f, 460f, 420f)
    override val sharePost = HeroSlot(16f, 130f, 312f, 280f)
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
        val m = rememberHandheldMotion(state, motion.animate)
        val s = HandheldScreenLayouts(state, actions, m, motion.animate)
        when (layout) {
            PlayerLayout.InnerPortrait -> s.Portrait()
            PlayerLayout.InnerLandscape -> s.Landscape()
            PlayerLayout.Tabletop -> s.Tabletop(hinge)
            PlayerLayout.CoverLandscape -> s.CoverLandscape()
            PlayerLayout.Minimal -> s.Split()
            else -> s.Cover()
        }
    }

    /** The pixel screen in its face plate, framed by a strip of body colour. */
    @Composable
    override fun Hero(state: PlayerUiState?, width: Dp, playing: Boolean, motion: PlayerMotion, modifier: Modifier) {
        val s = heroState(state, playing, SampleHandheldState)
        val m = rememberHandheldMotion(s, motion.animate)
        val t = handheldTokens()
        val o = LocalRetroStyle.current.options
        BoxWithConstraints(modifier.width(width).height(width * heroAspect)) {
            val w = maxWidth
            val body = w * 0.035f
            Box(Modifier.fillMaxSize().handheldShell(t, o, w * 0.07f, w * 0.07f, w * 0.12f, w * 0.07f))
            Box(Modifier.fillMaxSize().padding(body).facePlate(t, o, w * 0.05f, led = s.status == PlaybackStatus.Playing))
            HandheldScreen(s, m, motion.animate, Modifier.fillMaxSize().padding(body + w * 0.04f))
        }
    }

    @Composable
    override fun Thumb(width: Dp, motion: PlayerMotion, modifier: Modifier) {
        val s = SampleHandheldState.copy(status = PlaybackStatus.Paused, isPlaying = false)
        val m = remember { HandheldMotion() }
        HandheldScreen(s, m, animate = false, modifier.size(width, width * thumbAspect))
    }
}

private val SampleHandheldState = PlayerUiState(
    title = "Level One", artist = "", album = "", sourceLabel = "", art = null,
    isPlaying = true, positionMs = 88_000, durationMs = 214_000, trackKey = "handheld-sample",
)

@Composable
private fun handheldTokens(): HandheldTokens = LocalRetroStyle.current.tokens as HandheldTokens

@Composable
private fun handheldOptions(): ThemeOptions = LocalRetroStyle.current.options

// ---------------------------------------------------------------------------------------------
// Billboard: the art at 24 x 24 in four shades (stylised; the art also appears unaltered)

private val Bayer2 = floatArrayOf(-0.375f, 0.125f, 0.375f, -0.125f)

/** 24 x 24 shade indices (0 paper .. 3 ink): downscale, luminance, 2 x 2 ordered dither. */
fun billboardShades(art: ImageBitmap?): ByteArray? {
    art ?: return null
    return runCatching {
        val src = art.asAndroidBitmap().let { if (it.config == Bitmap.Config.HARDWARE) it.copy(Bitmap.Config.ARGB_8888, false) else it }
        val small = Bitmap.createScaledBitmap(src, 24, 24, true)
        val px = IntArray(576)
        small.getPixels(px, 0, 24, 0, 0, 24, 24)
        ByteArray(576) { i ->
            val c = px[i]
            val lum = (0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
            val x = i % 24
            val y = i / 24
            val v = (1f - lum) * 3f + Bayer2[(y % 2) * 2 + x % 2] * 0.9f
            (v + 0.5f).toInt().coerceIn(0, 3).toByte()
        }
    }.getOrNull()
}

// ---------------------------------------------------------------------------------------------
// The pixel screen (logical 80 x 72)

enum class SceneMode { Playing, Paused, Loading, Idle, Level }

class HandheldWords(
    val paused: String,
    val aToPlay: String,
    val loading: String,
    val noCart: String,
    val playASong: String,
    val level: String,
)

@Composable
fun handheldWords() = HandheldWords(
    stringResource(R.string.hh_paused),
    stringResource(R.string.hh_a_to_play),
    stringResource(R.string.hh_loading),
    stringResource(R.string.hh_no_cart),
    stringResource(R.string.hh_play_a_song),
    stringResource(R.string.hh_level),
)

/** Everything the screen needs for one frame. */
class HandheldScene(
    val mode: SceneMode,
    val progress: Float,
    val time: String,
    val title: String,
    val level: Int,
    val billboard: ByteArray?,
    val walkFrame: Int = 0,
    val blinkOn: Boolean = true,
)

// Blip, 8 x 8: ear cups, two eyes, two walk frames.
private val BlipBody = intArrayOf(0b11000011, 0b11111111, 0b01111110, 0b01011010, 0b01111110, 0b00111100)
private val BlipLegsA = intArrayOf(0b01000010, 0b10000001)
private val BlipLegsB = intArrayOf(0b00100100, 0b00100100)

/** The screen at the full DrawScope size. Shared with widgets and share cards. */
fun DrawScope.drawHandheldScreen(pal: PixelPalette, sc: HandheldScene, w: HandheldWords) {
    val u = min(size.width / 80f, size.height / 72f)
    val ox = (size.width - 80f * u) / 2
    val oy = (size.height - 72f * u) / 2
    fun r(x: Float, y: Float, rw: Float, rh: Float, c: Color) = drawRect(c, Offset(ox + x * u, oy + y * u), Size(rw * u, rh * u))
    val glow = pal.glow != null
    fun txt(s: String, x: Float, y: Float, hU: Float, c: Color, center: Boolean = false, maxW: Float = 76f) {
        val px = hU * u / 7f
        val shown = pixelEllipsize(s, px, maxW * u)
        val left = if (center) ox + (80f * u - pixelTextWidth(shown, px)) / 2 else ox + x * u
        drawPixelText(shown, Offset(left, oy + y * u), px, c, glow = glow, dotFrac = 1f)
    }
    fun box(x: Float, y: Float, bw: Float, bh: Float) {
        r(x + 1f, y + 1f, bw, bh, pal.ink)
        r(x, y, bw, bh, pal.paper)
        r(x, y, bw, 1f, pal.ink); r(x, y + bh - 1f, bw, 1f, pal.ink)
        r(x, y, 1f, bh, pal.ink); r(x + bw - 1f, y, 1f, bh, pal.ink)
    }

    drawRect(pal.paper)
    if (glow) {
        drawRect(Brush.radialGradient(listOf(pal.mid.copy(alpha = 0.22f), Color.Transparent), center = center, radius = max(size.width, size.height) * 0.7f))
    }
    when (sc.mode) {
        SceneMode.Idle -> {
            txt(w.noCart, 0f, 26f, 5f, pal.ink, center = true)
            if (sc.blinkOn) txt(w.playASong, 0f, 40f, 4f, pal.mid, center = true)
        }
        SceneMode.Level -> {
            r(0f, 0f, 80f, 72f, pal.ink)
            txt(w.level.format(sc.level), 0f, 22f, 7f, pal.paper, center = true)
            txt(sc.title, 0f, 40f, 3.6f, pal.soft, center = true)
        }
        else -> {
            // Clouds and hills (shade 2).
            for ((cx, cy) in listOf(4f to 12f, 26f to 20f)) {
                r(cx + 2f, cy, 6f, 1f, pal.soft); r(cx, cy + 1f, 10f, 2f, pal.soft); r(cx + 1f, cy + 3f, 8f, 1f, pal.soft)
            }
            for (k in 0 until 5) r(2f + k * 2f, 54f - k * 2f, 24f - k * 4f, 2f, pal.soft)
            for (k in 0 until 3) r(30f + k * 2f, 54f - k * 2f, 16f - k * 4f, 2f, pal.soft)
            // Billboard on a post: the art in four shades.
            r(60f, 35f, 2f, 21f, pal.mid)
            r(48f, 10f, 26f, 26f, pal.ink)
            val bb = sc.billboard
            if (bb != null) {
                val shades = pal.shades
                for (i in 0 until 576) r(49f + i % 24, 11f + i / 24, 1.02f, 1.02f, shades[bb[i].toInt()])
            } else {
                r(49f, 11f, 24f, 24f, pal.soft)
                txt("?", 58f, 19f, 7f, pal.ink)
            }
            // Ground with 16 map dots that fill as the song plays, flag at the end.
            // Ground and title bar run the full width of the glass (the scene is centred in it).
            drawRect(pal.mid, Offset(0f, oy + 56f * u), Size(size.width, 8f * u))
            drawRect(pal.ink, Offset(0f, oy + 56f * u), Size(size.width, u))
            val filled = (sc.progress * 16f).toInt()
            for (i in 0 until 16) r(3f + i * 4.5f, 59f, 2f, 2f, if (i < filled) pal.ink else pal.soft)
            r(76f, 42f, 1f, 14f, pal.ink)
            r(77f, 42f, 3f, 3f, pal.ink)
            // Blip walks from x 3 to 67 over the track.
            val bx = (3f + 64f * sc.progress.coerceIn(0f, 1f))
            val by = 48f - if (sc.mode == SceneMode.Playing && sc.walkFrame == 1) 0.5f else 0f
            val rows = BlipBody + if (sc.walkFrame == 1) BlipLegsB else BlipLegsA
            for ((ry, bits) in rows.withIndex()) {
                for (cx in 0 until 8) if (bits and (1 shl (7 - cx)) != 0) r(bx + cx, by + ry, 1.02f, 1.02f, pal.ink)
            }
            // HUD and title bar.
            txt("LV${sc.level}", 2f, 2f, 4f, pal.ink)
            val tw = pixelTextWidth(sc.time, 4f * u / 7f) / u
            txt(sc.time, 78f - tw, 2f, 4f, pal.ink)
            drawRect(pal.ink, Offset(0f, oy + 64f * u), Size(size.width, size.height - oy - 64f * u))
            txt(sc.title, 2f, 66.4f, 3.2f, pal.paper)
            when (sc.mode) {
                SceneMode.Paused -> {
                    box(16f, 24f, 48f, 18f)
                    txt(w.paused, 0f, 27f, 5f, pal.ink, center = true)
                    txt(w.aToPlay, 0f, 35f, 3.4f, pal.mid, center = true)
                }
                SceneMode.Loading -> {
                    box(16f, 24f, 48f, 18f)
                    txt(w.loading, 0f, 31f, 4f, pal.ink, center = true)
                }
                else -> Unit
            }
        }
    }
    // Scanlines and a soft vignette.
    val line = max(1f, u * 0.2f)
    var y = 0f
    while (y < size.height) {
        drawRect(pal.ink.copy(alpha = 0.05f), Offset(0f, y), Size(size.width, line))
        y += u
    }
    drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (glow) 0.35f else 0.14f)), center = center, radius = max(size.width, size.height) * 0.75f))
}

// ---------------------------------------------------------------------------------------------
// Motion: walk frames, level card, idle blink

@Stable
class HandheldMotion {
    var walk by mutableIntStateOf(0)
    var blink by mutableStateOf(true)
    var showLevel by mutableStateOf(false)
    var level by mutableIntStateOf(1)
}

@Composable
fun rememberHandheldMotion(state: PlayerUiState, animate: Boolean): HandheldMotion {
    val m = remember { HandheldMotion().also { it.level = state.trackNumber ?: 1 } }
    val playing = state.status == PlaybackStatus.Playing
    LaunchedEffect(playing, animate) {
        if (!playing || !animate) {
            m.walk = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(WALK_MS)
            m.walk = 1 - m.walk
        }
    }
    LaunchedEffect(state.isIdle, animate) {
        m.blink = true
        if (!state.isIdle || !animate) return@LaunchedEffect
        while (true) {
            delay(IDLE_BLINK_MS)
            m.blink = !m.blink
        }
    }
    var lastKey by remember { mutableStateOf(state.trackKey) }
    LaunchedEffect(state.trackKey) {
        if (state.trackKey == lastKey) return@LaunchedEffect
        lastKey = state.trackKey
        if (state.isIdle) return@LaunchedEffect
        m.level = state.trackNumber ?: (m.level + 1)
        // The LEVEL card shows for ~700 ms; with reduced motion it simply cuts in and out.
        m.showLevel = true
        delay(LEVEL_CARD_MS)
        m.showLevel = false
    }
    return m
}

private fun sceneFor(state: PlayerUiState, m: HandheldMotion, animate: Boolean, billboard: ByteArray?, progress: Float) = HandheldScene(
    mode = when {
        state.isIdle -> SceneMode.Idle
        m.showLevel -> SceneMode.Level
        state.status == PlaybackStatus.Buffering -> SceneMode.Loading
        state.status == PlaybackStatus.Paused -> SceneMode.Paused
        else -> SceneMode.Playing
    },
    progress = progress,
    time = clockText(state.positionMs).trim(),
    title = state.title,
    level = m.level,
    billboard = billboard,
    walkFrame = if (animate) m.walk else 0,
    blinkOn = m.blink,
)

/** The live screen. Drag across it to seek along the map. */
@Composable
private fun HandheldScreen(state: PlayerUiState, m: HandheldMotion, animate: Boolean, modifier: Modifier = Modifier, onSeek: ((Long) -> Unit)? = null) {
    val t = handheldTokens()
    val pal = t.screen(handheldOptions())
    val words = handheldWords()
    val billboard = remember(state.art) { billboardShades(state.art) }
    var drag by remember { mutableStateOf<Float?>(null) }
    val canSeek = onSeek != null && !state.isIdle && state.canSeek && state.durationMs > 0
    val desc = stringResource(R.string.hh_screen_desc)
    Canvas(
        modifier
            .clip(RoundedCornerShape(3.dp))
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
        drawHandheldScreen(pal, sceneFor(state, m, animate, billboard, drag ?: state.progress), words)
    }
}

// ---------------------------------------------------------------------------------------------
// Body, face plate, cartridge

fun shellPath(rect: Rect, tl: Float, tr: Float, br: Float, bl: Float) = Path().apply {
    addRoundRect(RoundRect(rect, CornerRadius(tl), CornerRadius(tr), CornerRadius(br), CornerRadius(bl)))
}

/** The slab: body gradient (or smoked body with faint internal lines), edge light, drop shadow. */
fun DrawScope.drawHandheldShell(t: HandheldTokens, o: ThemeOptions, tl: Float, tr: Float, br: Float, bl: Float, shadow: Boolean = true) {
    val rect = Rect(Offset.Zero, size)
    val path = shellPath(rect, tl, tr, br, bl)
    if (shadow) translate(0f, 5.dp.toPx()) { drawPath(path, Color.Black.copy(alpha = if (t.isDark) 0.5f else 0.18f)) }
    drawPath(path, Brush.verticalGradient(t.body(o)))
    t.smokeLines?.let { line ->
        clipPath(path) {
            val step = 14.dp.toPx()
            var x = step
            while (x < size.width) { drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
            var y = step
            while (y < size.height) { drawLine(line, Offset(0f, y), Offset(size.width, y), 1f); y += step }
        }
    }
    drawPath(path, Color.White.copy(alpha = if (t.isDark) 0.12f else 0.45f), style = Stroke(1.5.dp.toPx()))
}

private fun Modifier.handheldShell(t: HandheldTokens, o: ThemeOptions, tl: Dp, tr: Dp, br: Dp, bl: Dp) =
    drawBehind { drawHandheldShell(t, o, tl.toPx(), tr.toPx(), br.toPx(), bl.toPx()) }

/** The dark face plate around the screen, with the power LED at the top left. */
fun DrawScope.drawFacePlate(t: HandheldTokens, o: ThemeOptions, corner: Float, led: Boolean, showLed: Boolean = true) {
    val rect = Rect(Offset.Zero, size)
    drawPath(shellPath(rect, corner, corner, corner * 2.2f, corner), t.facePlate)
    drawPath(shellPath(rect, corner, corner, corner * 2.2f, corner), Color.Black.copy(alpha = 0.3f), style = Stroke(1.dp.toPx()))
    if (!showLed) return
    val d = 4.5.dp.toPx()
    val c = Offset(max(corner * 0.5f, 7.dp.toPx()), 7.dp.toPx())
    val color = t.ledColor(o)
    if (led) drawCircle(color.copy(alpha = 0.35f), d * 1.3f, c)
    drawCircle(if (led) color else color.copy(alpha = 0.3f), d / 2, c)
}

private fun Modifier.facePlate(t: HandheldTokens, o: ThemeOptions, corner: Dp, led: Boolean) =
    drawBehind { drawFacePlate(t, o, corner.toPx(), led) }

/** The cartridge: grey ridged shell with a label carrying the unaltered art and the title. */
@Composable
private fun HandheldCart(state: PlayerUiState, modifier: Modifier = Modifier) {
    val t = handheldTokens()
    val openArt = rememberArtSheet(state)
    BoxWithConstraints(modifier.clickable(enabled = state.art != null, onClick = openArt)) {
        val w = maxWidth
        Canvas(Modifier.fillMaxSize()) { drawCartShell(t) }
        Column(
            Modifier.padding(start = w * 0.12f, end = w * 0.12f, top = w * 0.24f).fillMaxWidth()
                .background(t.cartLabel, RoundedCornerShape(3.dp)).padding(w * 0.05f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).background(t.cartInk.copy(alpha = 0.1f))) {
                val art = state.art
                if (art != null) Image(art, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            Text(
                state.title.uppercase(),
                style = TextStyle(fontWeight = FontWeight.Black, fontSize = (w.value * 0.075f).coerceIn(7f, 13f).sp, letterSpacing = 0.06.em),
                color = t.cartInk, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = w * 0.03f),
            )
        }
    }
}

fun DrawScope.drawCartShell(t: HandheldTokens) {
    val r = CornerRadius(size.width * 0.06f)
    drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(0f, 4.dp.toPx()), size, r)
    drawRoundRect(Brush.verticalGradient(t.cartridge), size = size, cornerRadius = r)
    // Ridges along the top; a notch at the top right.
    val ridgeH = size.height * 0.16f
    var y = size.height * 0.04f
    while (y < ridgeH) {
        drawLine(Color.Black.copy(alpha = 0.22f), Offset(size.width * 0.12f, y), Offset(size.width * 0.88f, y), 1.dp.toPx())
        y += size.height * 0.03f
    }
    drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(1f, 1f), Size(size.width - 2f, size.height - 2f), r, style = Stroke(1.dp.toPx()))
}

// ---------------------------------------------------------------------------------------------
// Controls: cross pad, A / B, SELECT / START, speaker

/** Cross pad at the full DrawScope size; [left] / [right] press the arms (0..1). */
fun DrawScope.drawCrossPad(t: HandheldTokens, o: ThemeOptions, left: Float, right: Float) {
    val d = size.minDimension
    val c = center
    drawCircle(t.well, d / 2, c)
    val arm = d * 0.3f
    val reach = d * 0.42f
    val padColor = t.pad
    val shadowOff = d * 0.03f
    val h = Rect(c.x - reach, c.y - arm / 2, c.x + reach, c.y + arm / 2)
    val v = Rect(c.x - arm / 2, c.y - reach, c.x + arm / 2, c.y + reach)
    val rr = CornerRadius(arm * 0.18f)
    for (rect in listOf(h, v)) drawRoundRect(Color.Black.copy(alpha = 0.35f), rect.topLeft + Offset(0f, shadowOff), rect.size, rr)
    for (rect in listOf(h, v)) drawRoundRect(padColor, rect.topLeft, rect.size, rr)
    drawRoundRect(Color.White.copy(alpha = 0.12f), h.topLeft, h.size, rr, style = Stroke(1.dp.toPx()))
    drawRoundRect(Color.White.copy(alpha = 0.12f), v.topLeft, v.size, rr, style = Stroke(1.dp.toPx()))
    if (left > 0f) drawRect(Color.Black.copy(alpha = 0.3f * left), Offset(h.left, h.top), Size(reach - arm / 2, arm))
    if (right > 0f) drawRect(Color.Black.copy(alpha = 0.3f * right), Offset(c.x + arm / 2, h.top), Size(reach - arm / 2, arm))
    drawCircle(Color.Black.copy(alpha = 0.25f), arm * 0.22f, c)
    // Arrows on the arms.
    val ink = t.letters(o).copy(alpha = 0.5f)
    val a = arm * 0.22f
    fun tri(p1: Offset, p2: Offset, p3: Offset) = drawPath(Path().apply { moveTo(p1.x, p1.y); lineTo(p2.x, p2.y); lineTo(p3.x, p3.y); close() }, ink)
    val e = reach - arm * 0.45f
    tri(Offset(c.x - e - a, c.y), Offset(c.x - e + a * 0.4f, c.y - a), Offset(c.x - e + a * 0.4f, c.y + a))
    tri(Offset(c.x + e + a, c.y), Offset(c.x + e - a * 0.4f, c.y - a), Offset(c.x + e - a * 0.4f, c.y + a))
    tri(Offset(c.x, c.y - e - a), Offset(c.x - a, c.y - e + a * 0.4f), Offset(c.x + a, c.y - e + a * 0.4f))
    tri(Offset(c.x, c.y + e + a), Offset(c.x - a, c.y + e - a * 0.4f), Offset(c.x + a, c.y + e - a * 0.4f))
}

/** A round A / B button at the full DrawScope size. [down] 0..1; [glow] rings it in the backlight. */
fun DrawScope.drawHandheldKey(t: HandheldTokens, o: ThemeOptions, letter: String, down: Float, glow: Boolean) {
    val r = size.minDimension / 2 * 0.96f
    val c = center
    val dy = r * 0.1f * down
    if (glow) drawCircle(t.ledColor(o).copy(alpha = 0.4f), r * 1.12f, c)
    drawCircle(Color.Black.copy(alpha = 0.35f), r, c + Offset(0f, r * 0.1f))
    val face = lerp(t.buttons, Color.Black, 0.38f * down)
    drawCircle(Brush.radialGradient(listOf(lerp(face, Color.White, 0.18f), face), center = c + Offset(-r * 0.3f, -r * 0.35f + dy), radius = r * 1.4f), r, c + Offset(0f, dy))
    drawCircle(Color.White.copy(alpha = 0.16f), r, c + Offset(0f, dy), style = Stroke(1.dp.toPx()))
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.letters(o).toArgb()
        textSize = r * 0.8f
        typeface = HeavyFace
        textAlign = android.graphics.Paint.Align.CENTER
        if (t.isDark) setShadowLayer(r * 0.25f, 0f, 0f, t.letters(o).copy(alpha = 0.7f).toArgb())
    }
    drawContext.canvas.nativeCanvas.drawText(letter, c.x, c.y + dy + r * 0.28f, paint)
}

/** The pill-shaped well behind A and B. */
fun DrawScope.drawABWell(t: HandheldTokens) {
    drawRoundRect(t.well, size = size, cornerRadius = CornerRadius(size.height / 2))
}

/** A SELECT / START pill with its caption under it. */
fun DrawScope.drawMenuPill(t: HandheldTokens, label: String, down: Boolean) {
    val pillH = size.height * 0.4f
    val pillW = min(size.width * 0.8f, pillH * 3.4f)
    val left = (size.width - pillW) / 2
    drawRoundRect(Color.Black.copy(alpha = 0.3f), Offset(left, size.height * 0.08f + 2.dp.toPx()), Size(pillW, pillH), CornerRadius(pillH / 2))
    drawRoundRect(if (down) lerp(t.pad, Color.Black, 0.3f) else t.pad, Offset(left, size.height * 0.08f + if (down) 1.dp.toPx() else 0f), Size(pillW, pillH), CornerRadius(pillH / 2))
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = t.bodyInk.toArgb()
        textSize = min(size.height * 0.3f, 13.dp.toPx())
        typeface = HeavyFace
        letterSpacing = 0.12f
        textAlign = android.graphics.Paint.Align.CENTER
    }
    drawContext.canvas.nativeCanvas.drawText(label, size.width / 2, size.height * 0.92f, paint)
}

/** Round-hole speaker grid. */
fun DrawScope.drawSpeaker(t: HandheldTokens) {
    val n = 6
    val cell = size.minDimension / n
    val r0 = size.minDimension / 2
    val hole = if (t.isDark) Color.Black.copy(alpha = 0.55f) else t.bodyInk.copy(alpha = 0.32f)
    for (i in 0 until n) for (j in 0 until n) {
        val p = Offset(cell * (i + 0.5f), cell * (j + 0.5f))
        if ((p - center).getDistance() < r0 * 0.95f) drawCircle(hole, cell * 0.22f, p)
    }
}

/** Cross pad: left = previous (hold to rewind), right = next (hold to fast forward); up / down do nothing. */
@Composable
private fun CrossPad(state: PlayerUiState, actions: PlayerActions, modifier: Modifier = Modifier) {
    val t = handheldTokens()
    val o = handheldOptions()
    var left by remember { mutableStateOf(false) }
    var right by remember { mutableStateOf(false) }
    val l by animateFloatAsState(if (left) 1f else 0f, tween(80), label = "left")
    val r by animateFloatAsState(if (right) 1f else 0f, tween(80), label = "right")
    BoxWithConstraints(modifier) {
        val d = minOf(maxWidth, maxHeight)
        val armLen = d * 0.38f
        val touchH = maxOf(48.dp, d * 0.36f)
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) { drawCrossPad(t, o, l, r) }
        PadArm(
            stringResource(R.string.hh_left_desc), state, -1, actions, { left = it }, enabled = state.canPrevious,
            modifier = Modifier.align(Alignment.CenterStart).size(armLen, touchH),
        )
        PadArm(
            stringResource(R.string.hh_right_desc), state, 1, actions, { right = it }, enabled = state.canNext,
            modifier = Modifier.align(Alignment.CenterEnd).size(armLen, touchH),
        )
    }
}

/** One live arm: tap to skip, hold to scan 10 s at a time. */
@Composable
private fun PadArm(
    description: String,
    state: PlayerUiState,
    sign: Int,
    actions: PlayerActions,
    onPressed: (Boolean) -> Unit,
    enabled: Boolean,
    modifier: Modifier,
) {
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val position by rememberUpdatedState(state.positionMs)
    val duration by rememberUpdatedState(state.durationMs)
    val canSeek by rememberUpdatedState(state.canSeek)
    val tap = if (sign < 0) actions.onPrevious else actions.onNext
    Box(
        modifier
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled, role = Role.Button) { tap() }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown()
                    onPressed(true)
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    var held = false
                    val job: Job = scope.launch {
                        delay(HOLD_MS)
                        if (!canSeek || duration <= 0) return@launch
                        held = true
                        var target = position
                        while (true) {
                            target = (target + sign * SCAN_STEP_MS).coerceIn(0L, duration)
                            actions.onSeek(target)
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            delay(SCAN_EVERY_MS)
                        }
                    }
                    val up = waitForUpOrCancellation()
                    job.cancel()
                    onPressed(false)
                    if (held) up?.consume()
                }
            },
    )
}

/** B (show the album art) and A (play / pause, latched down while playing) in a pill well. */
@Composable
private fun ABPad(state: PlayerUiState, actions: PlayerActions, openArt: () -> Unit, modifier: Modifier = Modifier) {
    val t = handheldTokens()
    val playing = state.status == PlaybackStatus.Playing || state.status == PlaybackStatus.Buffering
    BoxWithConstraints(modifier) {
        val d = maxHeight * 0.78f
        val gap = (maxWidth - d * 2) / 3
        Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) { drawABWell(t) }
        RoundKey("B", stringResource(R.string.hh_b_desc), latched = false, glow = false, onClick = openArt, enabled = state.art != null,
            modifier = Modifier.offset(gap, (maxHeight - d) / 2).size(d))
        RoundKey(
            "A", stringResource(if (playing) R.string.cd_pause else R.string.cd_play), latched = playing,
            glow = t.isDark && state.status == PlaybackStatus.Playing,
            onClick = if (playing) actions.onPause else actions.onPlay,
            modifier = Modifier.offset(gap * 2 + d, (maxHeight - d) / 2).size(d),
        )
    }
}

@Composable
private fun RoundKey(letter: String, description: String, latched: Boolean, glow: Boolean, onClick: () -> Unit, modifier: Modifier, enabled: Boolean = true) {
    val t = handheldTokens()
    val o = handheldOptions()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val down by animateFloatAsState(if (pressed || latched) 1f else 0f, tween(90), label = "key")
    val view = LocalView.current
    Canvas(
        modifier
            .semantics { contentDescription = description; if (latched) stateDescription = "On" }
            .clickable(source, indication = null, enabled = enabled, role = Role.Button) {
                view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                onClick()
            },
    ) { drawHandheldKey(t, o, letter, down, glow) }
}

/** SELECT (record crate) and START (settings). */
@Composable
private fun MenuPills(actions: PlayerActions, modifier: Modifier = Modifier) {
    val t = handheldTokens()
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly) {
        for ((label, desc, action) in listOf(
            Triple(stringResource(R.string.hh_select), stringResource(R.string.hh_select_desc), actions.onCrate),
            Triple(stringResource(R.string.hh_start), stringResource(R.string.hh_start_desc), actions.onSettings),
        )) {
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            Canvas(
                Modifier.weight(1f).fillMaxHeight()
                    .semantics { contentDescription = desc }
                    .clickable(source, indication = null, role = Role.Button, onClick = action),
            ) { drawMenuPill(t, label, pressed) }
        }
    }
}

@Composable
private fun Speaker(modifier: Modifier) {
    val t = handheldTokens()
    Canvas(modifier.clearAndSetSemantics { }) { drawSpeaker(t) }
}

/** Art (unaltered) + title / artist printed on the face plate. Tap the art: full art. */
@Composable
private fun PlateStrip(state: PlayerUiState, art: Dp, modifier: Modifier = Modifier) {
    val t = handheldTokens()
    val openArt = rememberArtSheet(state)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(art * 0.28f)) {
        val a = state.art
        Box(Modifier.size(art).clip(RoundedCornerShape(3.dp)).background(t.plateInk.copy(alpha = 0.15f)).clickable(enabled = a != null, onClick = openArt)) {
            if (a != null) Image(a, stringResource(R.string.retro_cd_full_art, state.album.ifBlank { state.title }), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.weight(1f)) {
            Text(state.title, style = TextStyle(fontWeight = FontWeight.Black, fontSize = (art.value * 0.36f).coerceIn(12f, 20f).sp), color = t.plateInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (state.artistLine.isNotBlank()) {
                Text(state.artistLine, style = TextStyle(fontSize = (art.value * 0.28f).coerceIn(11f, 15f).sp), color = t.plateInk.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Layouts (DESIGN.md 17.3). Board y is measured below the top bar (design y - 96).

private class HandheldScreenLayouts(
    val state: PlayerUiState,
    val actions: PlayerActions,
    val m: HandheldMotion,
    val animate: Boolean,
) {
    val idle get() = state.isIdle
    val noAccess get() = state.status == PlaybackStatus.PermissionMissing

    @Composable
    fun Status(board: BoardScope, x: Float, w: Float, top: Float? = null, bottom: Float = 20f) = with(board) {
        val mod = if (top != null) Modifier.area(x, top, w) else Modifier.align(Alignment.BottomStart).area(x, 0f, w).padding(bottom = u(bottom))
        if (noAccess) AccessCard(stringResource(R.string.hh_access_body), actions, mod) else IdleControls(actions, mod)
    }

    @Composable
    fun Title(size: Int, modifier: Modifier, maxLines: Int = 2) {
        val kicker = stringResource(
            when (state.status) {
                PlaybackStatus.Buffering -> R.string.hh_kicker_buffering
                PlaybackStatus.Idle -> R.string.hh_kicker_idle
                PlaybackStatus.PermissionMissing -> R.string.scope_kicker_access
                else -> R.string.hh_kicker_playing
            },
            m.level,
        )
        val body = stringResource(if (noAccess) R.string.retro_access_body else R.string.retro_idle_body)
        RetroTitleBlock(
            kicker = kicker,
            title = if (idle) stringResource(R.string.retro_nothing_playing) else state.title,
            artistLine = if (idle) body else state.artistLine,
            titleStyle = TextStyle(fontWeight = FontWeight.Black, fontSize = size.sp, lineHeight = (size + 6).sp),
            kickerStyle = TextStyle(fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 0.18.em),
            maxTitleLines = maxLines,
            modifier = modifier,
        )
    }

    /** Shell, face plate and screen. Corners in design units. */
    @Composable
    fun Device(board: BoardScope, shell: FloatArray, corners: FloatArray, plate: FloatArray, screen: FloatArray, seek: Boolean = true) = with(board) {
        val t = handheldTokens()
        val o = handheldOptions()
        Box(Modifier.areaSized(shell[0], shell[1], shell[2], shell[3]).handheldShell(t, o, u(corners[0]), u(corners[1]), u(corners[2]), u(corners[3])))
        Box(Modifier.areaSized(plate[0], plate[1], plate[2], plate[3]).facePlate(t, o, u(14f), led = state.status == PlaybackStatus.Playing))
        HandheldScreen(state, m, animate, Modifier.areaSized(screen[0], screen[1], screen[2], screen[3]), if (seek) actions.onSeek else null)
    }

    @Composable
    fun Cover() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(465f, 639f, Modifier.weight(1f)) {
                val corners = floatArrayOf(36f, 36f, 64f, 36f)
                if (!idle) {
                    Device(this, floatArrayOf(16f, 4f, 433f, 615f), corners, floatArrayOf(38f, 24f, 389f, 342f), floatArrayOf(54f, 40f, 357f, 262f))
                    PlateStrip(state, u(44f), Modifier.areaSized(54f, 314f, 357f, 44f))
                    MenuPills(actions, Modifier.slot(116f, 398f, 232f, 44f))
                    CrossPad(state, actions, Modifier.slot(40f, 452f, 150f, 150f))
                    ABPad(state, actions, rememberArtSheet(state), Modifier.slot(244f, 470f, 193f, 92f))
                    Speaker(Modifier.slot(199f, 550f, 44f, 44f))
                } else {
                    Device(this, floatArrayOf(16f, 4f, 433f, 430f), corners, floatArrayOf(38f, 24f, 389f, 300f), floatArrayOf(54f, 40f, 357f, 262f))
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
                Device(this, floatArrayOf(40f, 8f, 470f, 840f), floatArrayOf(40f, 40f, 90f, 40f), floatArrayOf(60f, 28f, 430f, 372f), floatArrayOf(80f, 48f, 390f, 330f))
                if (!idle) {
                    MenuPills(actions, Modifier.slot(157f, 452f, 236f, 44f))
                    CrossPad(state, actions, Modifier.slot(66f, 522f, 200f, 200f))
                    ABPad(state, actions, rememberArtSheet(state), Modifier.slot(270f, 560f, 226f, 108f))
                    Speaker(Modifier.slot(410f, 740f, 72f, 72f))
                    HandheldCart(state, Modifier.slot(548f, 54f, 150f, 175f))
                    Title(30, Modifier.area(540f, 264f, 170f), maxLines = 3)
                } else {
                    Title(30, Modifier.area(540f, 54f, 170f), maxLines = 3)
                    Status(this, 60f, 430f, top = 430f)
                }
            }
        }
    }

    @Composable
    fun Landscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, inner = true, startPadding = 40.dp, endPadding = 16.dp, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(968f, 634f, Modifier.weight(1f)) {
                val t = handheldTokens()
                val o = handheldOptions()
                Device(this, floatArrayOf(24f, 8f, 620f, 470f), floatArrayOf(28f, 28f, 48f, 28f), floatArrayOf(40f, 24f, 588f, 438f), floatArrayOf(52f, 36f, 564f, 414f))
                Box(Modifier.areaSized(668f, 8f, 276f, 602f).handheldShell(t, o, u(28f), u(28f), u(56f), u(28f)))
                if (!idle) {
                    CrossPad(state, actions, Modifier.slot(721f, 36f, 170f, 170f))
                    ABPad(state, actions, rememberArtSheet(state), Modifier.slot(693f, 226f, 226f, 108f))
                    MenuPills(actions, Modifier.slot(690f, 356f, 232f, 44f))
                    Speaker(Modifier.slot(770f, 432f, 72f, 72f))
                    HandheldCart(state, Modifier.slot(24f, 494f, 96f, 112f))
                    Title(26, Modifier.area(140f, 500f, 500f), maxLines = 1)
                } else {
                    Title(26, Modifier.area(40f, 500f, 600f), maxLines = 1)
                    Status(this, 684f, 244f, top = 60f)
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
                Device(this, floatArrayOf(124f, 12f, 720f, 321f), floatArrayOf(36f, 36f, 36f, 36f), floatArrayOf(284f, 28f, 402f, 294f), floatArrayOf(300f, 42f, 370f, 262f))
                if (!idle) HandheldCart(state, Modifier.slot(150f, 40f, 110f, 128f))
                Title(24, Modifier.area(700f, 40f, 132f), maxLines = 3)
            }
            ArtBoard(968f, 353f, Modifier.padding(top = bottom).fillMaxHeight().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))) {
                val t = handheldTokens()
                val o = handheldOptions()
                Box(Modifier.areaSized(124f, 12f, 720f, 321f).handheldShell(t, o, u(36f), u(36f), u(64f), u(36f)))
                if (!idle) {
                    CrossPad(state, actions, Modifier.slot(168f, 59f, 200f, 200f))
                    ABPad(state, actions, rememberArtSheet(state), Modifier.slot(578f, 93f, 226f, 108f))
                    MenuPills(actions, Modifier.slot(384f, 163f, 200f, 40f))
                    Speaker(Modifier.slot(452f, 66f, 64f, 64f))
                } else {
                    Status(this, 300f, 368f, top = 90f)
                }
            }
        }
    }

    @Composable
    fun CoverLandscape() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            RetroTopBar(actions.onSettings, onCrate = actions.onCrate, onShare = actions.onShare.takeUnless { state.isIdle })
            ArtBoard(735f, 369f, Modifier.weight(1f)) {
                if (!idle) {
                    Device(this, floatArrayOf(16f, 4f, 703f, 349f), floatArrayOf(56f, 56f, 72f, 56f), floatArrayOf(198f, 16f, 339f, 330f), floatArrayOf(210f, 28f, 315f, 252f))
                    PlateStrip(state, u(36f), Modifier.areaSized(222f, 290f, 303f, 40f))
                    CrossPad(state, actions, Modifier.slot(40f, 52f, 140f, 140f))
                    MenuPills(actions, Modifier.slot(22f, 232f, 176f, 44f))
                    ABPad(state, actions, rememberArtSheet(state), Modifier.slot(540f, 120f, 172f, 82f))
                } else {
                    Device(this, floatArrayOf(16f, 4f, 380f, 349f), floatArrayOf(40f, 40f, 64f, 40f), floatArrayOf(32f, 16f, 348f, 325f), floatArrayOf(48f, 32f, 316f, 260f))
                    Status(this, 412f, 307f, top = 8f)
                }
            }
        }
    }

    @Composable
    fun Split() {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            ArtBoard(340f, 560f, Modifier.weight(1f)) {
                Device(this, floatArrayOf(12f, 24f, 316f, 512f), floatArrayOf(28f, 28f, 52f, 28f), floatArrayOf(26f, 36f, 288f, 262f), floatArrayOf(38f, 50f, 264f, 198f))
                if (!idle) {
                    PlateStrip(state, u(34f), Modifier.areaSized(38f, 256f, 264f, 36f))
                    CrossPad(state, actions, Modifier.slot(30f, 330f, 124f, 124f))
                    ABPad(state, actions, rememberArtSheet(state), Modifier.slot(166f, 354f, 155f, 74f))
                    MenuPills(actions, Modifier.slot(40f, 478f, 260f, 40f))
                } else {
                    Status(this, 26f, 288f, bottom = 36f)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Frozen frames for widgets

/** A frozen scene: Blip mid-level with the title bar (playing), the PAUSED box, or no cartridge. */
fun handheldStill(playing: Boolean, idle: Boolean, progress: Float, positionMs: Long, title: String, billboard: ByteArray?, level: Int = 1) = HandheldScene(
    mode = when {
        idle -> SceneMode.Idle
        playing -> SceneMode.Playing
        else -> SceneMode.Paused
    },
    progress = progress,
    time = clockText(positionMs).trim(),
    title = title,
    level = level,
    billboard = billboard,
    walkFrame = 1,
)
